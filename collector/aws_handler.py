"""AWS Lambda에서 가격을 모아 S3에 저장하고, 실패하면 팀 Slack에 알린다. 설정 순서는 README.md.

받는 값
  {"batch": 1}             예약 실행. 1, 2, 3 중 하나
  {"pcode": "21694499"}    상품 1개 시험. 성공해도 Slack에 알린다

S3에 두는 것
  products.txt                      받을 상품번호 목록
  prices/2026-12-28/batch-1.json    받은 가격
  blocked.txt                       다나와가 막았다는 표시. 있으면 아무것도 받지 않는다. 사람이 지워야 다시 받는다
"""
import html
import json
import os
import tempfile
import time
import urllib.request
from datetime import datetime
from pathlib import Path

import collect
import danawa

SPARE_SECONDS = 60  # 저장하고 알릴 시간을 남긴다


def handler(event, context):
    import boto3  # Lambda에 들어 있다. 시험할 때는 없어도 된다

    store = Store(boto3.client("s3"), os.environ["BUCKET"])
    return run(event, store, notify, context.get_remaining_time_in_millis)


def run(event, store, notify, remaining_ms, sleep=time.sleep):
    pcode = event.get("pcode")
    name = f"상품 {pcode} 시험" if pcode else f"{event.get('batch')}회차"
    try:
        result = _collect(event, store, remaining_ms, sleep)
    except Exception as e:
        notify(f"[가격 수집] {name} 오류: {type(e).__name__}: {e}")
        raise
    if result is None:
        message = "다나와가 막은 표시(blocked.txt)가 있어서 받지 않음"
    else:
        message = _summary(result)
    print(message)
    if pcode or result is None or result["failCount"]:
        notify(f"[가격 수집] {name}: {message}")
    return message


def _collect(event, store, remaining_ms, sleep):
    """막힌 표시가 있으면 None. 도중에 오류가 나도 받은 데까지는 S3에 올린다."""
    pcode, batch_no = event.get("pcode"), event.get("batch")
    if not pcode and batch_no not in (1, 2, 3):
        raise ValueError(f"batch는 1, 2, 3 중 하나여야 함: {batch_no}")
    if store.is_blocked():
        return None

    def sleep_if_time_left(seconds):
        if remaining_ms() < (seconds + SPARE_SECONDS) * 1000:
            raise collect.OutOfTime("실행 시간이 모자라 멈춤")
        sleep(seconds)

    day = datetime.now(danawa.KST).date().isoformat()
    # Lambda는 폴더를 다음 실행까지 남길 수 있어서 매번 새 폴더를 쓴다
    with tempfile.TemporaryDirectory() as temp:
        day_dir = Path(temp) / day
        store.download_day(day, day_dir)
        if pcode:
            pcodes, batch_no = [str(pcode)], 0
        else:
            pcodes = collect.pick_batch(store.read_products(Path(temp)), batch_no)
            if not pcodes:
                raise ValueError("products.txt에 받을 상품이 없음")
        path = day_dir / f"batch-{batch_no}.json"
        try:
            result = collect.collect(pcodes, batch_no, day_dir, sleep_if_time_left)
            if result["blocked"]:
                store.mark_blocked(f"{day} {batch_no}회차: {result['stopReason']}")
        finally:
            if path.exists():
                store.upload(day, path)
    return result


def _summary(result):
    text = f"성공 {result['okCount']}, 실패 {result['failCount']}, 건너뜀 {result['skipCount']}"
    if result["stopReason"]:
        text += f"\n멈춤: {result['stopReason']}"
    if result["blocked"]:
        text += "\n다음 실행부터 받지 않음. 다시 시도하지 말고 PM에게 알릴 것"
    elif result["failures"]:
        text += "".join(f"\n- {f['pcode']}: {f['reason']}" for f in result["failures"][:5])
        if len(result["failures"]) > 5:
            text += f"\n- 그 밖에 {len(result['failures']) - 5}개"
    return text


def notify(text):
    """주소는 비밀번호처럼 다룬다. 아는 사람은 누구나 우리 채널에 글을 쓸 수 있다."""
    body = json.dumps({"text": html.escape(text, quote=False)}).encode("utf-8")
    request = urllib.request.Request(
        os.environ["SLACK_WEBHOOK_URL"], data=body, headers={"Content-Type": "application/json"}
    )
    with urllib.request.urlopen(request, timeout=20):
        pass


class Store:
    def __init__(self, s3, bucket):
        self.s3 = s3
        self.bucket = bucket

    def _keys(self, prefix):
        found = self.s3.list_objects_v2(Bucket=self.bucket, Prefix=prefix)
        return [item["Key"] for item in found.get("Contents", [])]

    def is_blocked(self):
        return "blocked.txt" in self._keys("blocked.txt")

    def mark_blocked(self, reason):
        self.s3.put_object(Bucket=self.bucket, Key="blocked.txt", Body=reason.encode("utf-8"))

    def read_products(self, temp):
        path = temp / "products.txt"
        self.s3.download_file(self.bucket, "products.txt", str(path))
        return collect.read_pcodes(path)

    def download_day(self, day, day_dir):
        """오늘 이미 받은 것을 건너뛰려면 다른 회차 파일도 필요하다."""
        day_dir.mkdir()
        for key in self._keys(f"prices/{day}/batch-"):
            self.s3.download_file(self.bucket, key, str(day_dir / Path(key).name))

    def upload(self, day, path):
        self.s3.upload_file(str(path), self.bucket, f"prices/{day}/{path.name}")
