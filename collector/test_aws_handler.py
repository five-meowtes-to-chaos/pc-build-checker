"""실행: py -3.13 -m unittest discover collector  (다나와, AWS, Slack에 접속하지 않는다)"""
import contextlib
import io
import json
import unittest
from datetime import datetime
from pathlib import Path
from unittest.mock import patch

import aws_handler
import danawa


class FakeS3:
    """메모리에 파일을 담는 가짜 S3"""

    def __init__(self):
        self.files = {"products.txt": b"1\n2\n3\n4\n5\n6\n"}

    def list_objects_v2(self, Bucket, Prefix):
        keys = [k for k in self.files if k.startswith(Prefix)]
        return {"Contents": [{"Key": k} for k in keys]} if keys else {}

    def put_object(self, Bucket, Key, Body):
        self.files[Key] = Body

    def download_file(self, bucket, key, path):
        Path(path).write_bytes(self.files[key])

    def upload_file(self, path, bucket, key):
        self.files[key] = Path(path).read_bytes()


class HandlerTest(unittest.TestCase):
    def setUp(self):
        self.s3, self.sent, self.fetched, self.bad = FakeS3(), [], [], {}
        self.remaining_ms = lambda: 1_800_000

    def run_handler(self, event):
        def fetch(pcode):
            self.fetched.append(pcode)
            if pcode in self.bad:
                raise self.bad[pcode]
            return pcode

        def parse(html, pcode):
            return {"pcode": pcode, "name": pcode, "unitPrice": 1000}

        store = aws_handler.Store(self.s3, "bucket")
        with patch.object(danawa, "fetch", fetch), patch.object(danawa, "parse", parse):
            with contextlib.redirect_stdout(io.StringIO()):
                return aws_handler.run(event, store, self.sent.append, self.remaining_ms, lambda s: None)

    def saved(self, batch_no):
        day = datetime.now(danawa.KST).date().isoformat()
        return json.loads(self.s3.files[f"prices/{day}/batch-{batch_no}.json"])

    def test_three_batches_save_everything_without_alert(self):
        for n in (1, 2, 3):
            self.run_handler({"batch": n})
        self.assertEqual(self.fetched, ["1", "2", "3", "4", "5", "6"])
        self.assertEqual([p["pcode"] for p in self.saved(3)["prices"]], ["5", "6"])
        self.assertEqual(self.sent, [])

    def test_rerun_gets_only_failed_ones(self):
        self.bad = {"2": danawa.ReadFailed("HTTP 500")}
        self.run_handler({"batch": 1})
        self.assertIn("1회차: 성공 1, 실패 1", self.sent[0])
        self.assertIn("2: HTTP 500", self.sent[0])
        self.bad = {}
        self.run_handler({"batch": 1})
        self.assertEqual(self.fetched, ["1", "2", "2"])
        self.assertEqual([p["pcode"] for p in self.saved(1)["prices"]], ["1", "2"])

    def test_blocked_keeps_prices_and_stops_later_batches(self):
        self.bad = {"2": danawa.Blocked("접속을 거부함 (HTTP 403)")}
        self.run_handler({"batch": 1})
        self.run_handler({"batch": 2})
        self.run_handler({"pcode": "9"})
        self.assertEqual(self.fetched, ["1", "2"])
        self.assertEqual([p["pcode"] for p in self.saved(1)["prices"]], ["1"])
        self.assertIn("403", self.sent[0])
        self.assertEqual(len(self.sent), 3)
        del self.s3.files["blocked.txt"]
        self.run_handler({"batch": 2})
        self.assertEqual(self.fetched, ["1", "2", "3", "4"])

    def test_many_failures_do_not_leave_blocked_mark(self):
        self.s3.files["products.txt"] = "\n".join(map(str, range(30))).encode()
        self.bad = {str(n): danawa.ReadFailed("x") for n in range(30)}
        self.run_handler({"batch": 1})
        self.assertEqual(len(self.fetched), 5)
        self.assertNotIn("blocked.txt", self.s3.files)
        self.assertIn("그 밖에 5개", self.sent[0])

    def test_saves_and_alerts_before_time_runs_out(self):
        self.remaining_ms = lambda: 65_000
        self.run_handler({"batch": 1})
        self.assertEqual(self.fetched, ["1"])
        self.assertEqual([p["pcode"] for p in self.saved(1)["prices"]], ["1"])
        self.assertIn("시간이 모자라", self.sent[0])
        self.assertNotIn("blocked.txt", self.s3.files)

    def test_unexpected_error_keeps_prices_and_alerts(self):
        self.bad = {"2": KeyError("logo")}
        with self.assertRaises(KeyError):
            self.run_handler({"batch": 1})
        self.assertEqual([p["pcode"] for p in self.saved(1)["prices"]], ["1"])
        self.assertIn("KeyError", self.sent[0])

    def test_wrong_batch_or_empty_list_alerts(self):
        self.s3.files["products.txt"] = b""
        for event in ({}, {"batch": 4}, {"batch": 1}):
            with self.assertRaises(ValueError):
                self.run_handler(event)
        self.assertEqual((len(self.sent), self.fetched), (3, []))

    def test_single_product_reports_success(self):
        self.run_handler({"pcode": "21694499"})
        self.assertEqual(self.fetched, ["21694499"])
        self.assertIn("성공 1", self.sent[0])


class NotifyTest(unittest.TestCase):
    def test_sends_slack_message(self):
        with patch.dict("os.environ", SLACK_WEBHOOK_URL="https://example.com/hook"):
            with patch("urllib.request.urlopen") as urlopen:
                aws_handler.notify("실패 <1개>")
        request = urlopen.call_args.args[0]
        self.assertEqual(json.loads(request.data), {"text": "실패 &lt;1개&gt;"})


if __name__ == "__main__":
    unittest.main()
