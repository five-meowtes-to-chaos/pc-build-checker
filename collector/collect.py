"""상품 여러 개의 가격을 10초 간격으로 모아 날짜별 파일로 저장한다.

실행: py -3.13 collector/collect.py 목록파일 [회차]
  목록파일  한 줄에 다나와 상품번호 하나. #으로 시작하는 줄은 건너뛴다.
  회차      1, 2, 3 중 하나. 목록을 3등분해 그 부분만 받는다. 없으면 전부 받는다.

같은 날 다시 돌리면 이미 받은 상품은 건너뛰고, 실패했던 상품만 다시 받는다.
"""
import json
import os
import sys
import time
from datetime import datetime
from pathlib import Path

import danawa

INTERVAL_SECONDS = 10
BATCHES = 3
MAX_FAILURES_IN_A_ROW = 5  # 페이지 구조가 바뀐 것으로 보고 멈춘다
DATA_DIR = Path(__file__).parent / "data"


class OutOfTime(Exception):
    """실행 시간이 거의 끝나 남은 상품을 받을 수 없음. sleep이 던진다."""


def read_pcodes(path):
    lines = [line.strip() for line in Path(path).read_text(encoding="utf-8-sig").splitlines()]
    pcodes = [line for line in lines if line and not line.startswith("#")]
    wrong = [p for p in pcodes if not p.isdigit()]
    if wrong:
        raise ValueError(f"상품번호가 아닌 줄이 있음: {wrong[:3]}")
    return list(dict.fromkeys(pcodes))  # 순서를 지키며 중복을 뺀다


def pick_batch(pcodes, batch_no):
    """0이면 전부, 1~3이면 3등분한 것 중 하나."""
    if batch_no == 0:
        return pcodes
    size, extra = divmod(len(pcodes), BATCHES)
    start = (batch_no - 1) * size + min(batch_no - 1, extra)
    return pcodes[start : start + size + (batch_no <= extra)]


def collect(pcodes, batch_no, day_dir, sleep=time.sleep):
    """받은 결과를 돌려준다. 하나 받을 때마다 저장해 중간에 꺼져도 남는다."""
    started = datetime.now(danawa.KST)
    path = day_dir / f"batch-{batch_no}.json"
    prices = _load_prices(path)
    done = {p["pcode"] for file in day_dir.glob("batch-*.json") for p in _load_prices(file)}
    todo = [p for p in pcodes if p not in done]
    result = {
        "runDate": started.date().isoformat(),
        "batchNo": batch_no,
        "startedAt": started.isoformat(timespec="seconds"),
        "finishedAt": None,
        "okCount": 0,
        "failCount": 0,
        "skipCount": len(pcodes) - len(todo),
        "stopReason": None,
        "blocked": False,  # 다나와가 막아서 멈췄는지
        "failures": [],
        "prices": prices,
    }
    if not todo:  # 새로 받을 것이 없으면 앞서 남긴 기록을 덮지 않는다
        return result
    in_a_row = 0
    for i, pcode in enumerate(todo):
        try:
            if i > 0:
                sleep(INTERVAL_SECONDS)
            price = danawa.parse(danawa.fetch(pcode), pcode)
        except (danawa.Blocked, OutOfTime) as e:
            result["stopReason"] = str(e)
            result["blocked"] = isinstance(e, danawa.Blocked)
        except danawa.ReadFailed as e:
            in_a_row += 1
            result["failures"].append({"pcode": pcode, "reason": str(e)})
            print(f"[{i + 1}/{len(todo)}] {pcode} 실패: {e}", flush=True)
            if in_a_row == MAX_FAILURES_IN_A_ROW:
                result["stopReason"] = f"{in_a_row}개 연속 실패"
        else:
            in_a_row = 0
            prices.append(price)
            result["okCount"] += 1
            print(f"[{i + 1}/{len(todo)}] {price['name']}: {price['unitPrice']:,}원", flush=True)
        if result["stopReason"]:
            tried = {f["pcode"] for f in result["failures"]}
            result["failures"] += [
                {"pcode": p, "reason": "멈춰서 받지 않음" if p != pcode else result["stopReason"]}
                for p in todo[i:]
                if p not in tried
            ]
        result["failCount"] = len(result["failures"])
        _save(path, result)
        if result["stopReason"]:
            break
    result["finishedAt"] = datetime.now(danawa.KST).isoformat(timespec="seconds")
    _save(path, result)
    return result


def _load_prices(path):
    return json.loads(path.read_text(encoding="utf-8"))["prices"] if path.exists() else []


def _save(path, result):
    """임시 파일에 다 쓴 뒤 바꿔, 쓰다가 꺼져도 앞서 받은 가격이 깨지지 않는다."""
    path.parent.mkdir(parents=True, exist_ok=True)
    temp = path.with_suffix(".tmp")
    temp.write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf-8")
    os.replace(temp, path)


def main(argv):
    if len(argv) not in (2, 3) or (len(argv) == 3 and argv[2] not in ("1", "2", "3")):
        print("사용법: py -3.13 collector/collect.py 목록파일 [1|2|3]")
        return 2
    batch_no = int(argv[2]) if len(argv) == 3 else 0
    try:
        pcodes = pick_batch(read_pcodes(argv[1]), batch_no)
    except (OSError, ValueError) as e:
        print(f"목록을 읽지 못함: {e}")
        return 2
    day_dir = DATA_DIR / datetime.now(danawa.KST).date().isoformat()
    result = collect(pcodes, batch_no, day_dir)
    print(f"성공 {result['okCount']}, 실패 {result['failCount']}, 건너뜀 {result['skipCount']}")
    if result["stopReason"]:
        print(f"멈춤: {result['stopReason']}")
    if result["finishedAt"]:
        print(f"저장: {day_dir / f'batch-{batch_no}.json'}")
    return 1 if result["failCount"] else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
