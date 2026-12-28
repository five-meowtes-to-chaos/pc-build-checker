"""실행: py -3.13 -m unittest discover collector  (다나와에 접속하지 않는다)"""
import contextlib
import io
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import collect
import danawa


class CollectTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.dir = Path(temp.name) / "2026-12-28"
        self.sleeps, self.fetched = [], []

    def run_collect(self, pcodes, bad=None, batch_no=1):
        bad = bad or {}

        def fetch(pcode):
            self.fetched.append(pcode)
            if pcode in bad:
                raise bad[pcode]
            return pcode

        def parse(html, pcode):
            return {"pcode": pcode, "name": pcode, "unitPrice": 1000}

        with patch.object(danawa, "fetch", fetch), patch.object(danawa, "parse", parse):
            with contextlib.redirect_stdout(io.StringIO()):
                return collect.collect(pcodes, batch_no, self.dir, self.sleeps.append)

    def saved(self, batch_no=1):
        return json.loads((self.dir / f"batch-{batch_no}.json").read_text(encoding="utf-8"))

    def test_waits_between_requests_only(self):
        r = self.run_collect(["1", "2", "3"])
        self.assertEqual((r["okCount"], self.sleeps), (3, [10, 10]))
        self.assertEqual(self.saved(), r)

    def test_rerun_only_retries_failed(self):
        self.run_collect(["1", "2", "3"], {"2": danawa.ReadFailed("x")})
        self.fetched.clear()
        r = self.run_collect(["1", "2", "3"])
        self.assertEqual((self.fetched, r["skipCount"], r["failCount"]), (["2"], 2, 0))
        self.assertEqual([p["pcode"] for p in self.saved()["prices"]], ["1", "3", "2"])

    def test_rerun_with_nothing_left_keeps_the_record(self):
        first = self.run_collect(["1", "2"])
        self.run_collect(["1", "2"])
        self.assertEqual((self.fetched, self.saved()), (["1", "2"], first))

    def test_skips_products_from_other_batches_today(self):
        self.run_collect(["1"], batch_no=1)
        self.run_collect(["1", "2"], batch_no=2)
        self.assertEqual(self.fetched, ["1", "2"])

    def test_blocked_stops_and_keeps_earlier_prices(self):
        r = self.run_collect(["1", "2", "3"], {"2": danawa.Blocked("막힘")})
        self.assertEqual(self.fetched, ["1", "2"])
        self.assertEqual([p["pcode"] for p in self.saved()["prices"]], ["1"])
        self.assertEqual([(f["pcode"], f["reason"]) for f in r["failures"]], [("2", "막힘"), ("3", "멈춰서 받지 않음")])

    def test_stops_after_five_failures_in_a_row(self):
        pcodes = [str(n) for n in range(8)]
        r = self.run_collect(pcodes, {p: danawa.ReadFailed("x") for p in pcodes})
        self.assertEqual((len(self.fetched), r["failCount"], len(r["failures"])), (5, 8, 8))
        self.assertIn("연속", r["stopReason"])


class ListTest(unittest.TestCase):
    def test_batches_cover_everything_once(self):
        for count in (0, 1, 5, 275):
            items = [str(n) for n in range(count)]
            parts = [collect.pick_batch(items, n) for n in (1, 2, 3)]
            self.assertEqual(sum(parts, []), items)
            self.assertLessEqual(max(map(len, parts)) - min(map(len, parts)), 1)

    def test_reads_list(self):
        with tempfile.TemporaryDirectory() as d:
            path = Path(d) / "list.txt"
            path.write_text("# CPU\n1\n\n2\n1\n", encoding="utf-8-sig")
            self.assertEqual(collect.read_pcodes(path), ["1", "2"])
            path.write_text("abc\n", encoding="utf-8")
            with self.assertRaises(ValueError):
                collect.read_pcodes(path)


if __name__ == "__main__":
    unittest.main()
