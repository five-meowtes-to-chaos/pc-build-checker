"""다나와 상품 페이지 1개에서 최저가와 쇼핑몰별 가격을 읽는다.

실행: py -3.13 collector/danawa.py 21694499

지킬 것 (문서 레포 01-problem.md 6-1)
- 상품 페이지(/info/)만 요청한다. /bridge/, /info/ajax/, /api/는 요청하지 않는다.
- 프로그램 이름은 Python 기본값 그대로 쓴다. 브라우저인 척하지 않는다.
- 막히면(403, 429) 다시 시도하지 않고 멈춘다.
"""
import json
import re
import sys
import urllib.error
import urllib.request
from datetime import datetime, timedelta, timezone
from pathlib import Path

KST = timezone(timedelta(hours=9))
PAGE_URL = "https://prod.danawa.com/info/?pcode={}"


class Blocked(Exception):
    """다나와가 접속을 거부함. 수집 전체를 멈춰야 한다."""


class ReadFailed(Exception):
    """이 상품의 가격을 읽지 못함. 품절이라는 뜻이 아니다."""


def fetch(pcode):
    try:
        with urllib.request.urlopen(PAGE_URL.format(pcode), timeout=20) as res:
            return res.read().decode("utf-8")
    except urllib.error.HTTPError as e:
        if e.code in (403, 429):
            raise Blocked(f"다나와가 접속을 거부함 (HTTP {e.code})") from e
        raise ReadFailed(f"HTTP {e.code}") from e
    except (OSError, UnicodeDecodeError) as e:
        raise ReadFailed(f"페이지를 받지 못함: {e}") from e


def parse(html, pcode, now=None):
    now = now or datetime.now(KST)
    product = _find_product(html, pcode)
    aggregate = product.get("offers") or {}
    price = _to_won(aggregate.get("lowPrice"))
    if not price:
        raise ReadFailed("최저가가 없음 (품절인지 페이지가 바뀐 것인지 확인 필요)")
    return {
        "pcode": str(pcode),
        "name": product.get("name"),
        "priceDate": now.date().isoformat(),
        "unitPrice": price,  # 배송비를 뺀 최저가
        "mallCount": aggregate.get("offerCount"),
        "offers": _find_offers(html),
        "productUrl": PAGE_URL.format(pcode),
        "collectedAt": now.isoformat(timespec="seconds"),
    }


def _find_product(html, pcode):
    pattern = r'<script[^>]*application/ld\+json[^>]*>(.*?)</script>'
    for text in re.findall(pattern, html, re.S):
        try:
            data = json.loads(text)
        except ValueError:
            continue
        if isinstance(data, dict) and data.get("@type") == "Product":
            if str(data.get("sku")) != str(pcode):
                raise ReadFailed(f"다른 상품 페이지가 열림 ({data.get('sku')})")
            return data
    raise ReadFailed("상품 정보를 찾지 못함 (페이지 구조가 바뀌었을 수 있음)")


def _find_offers(html):
    """쇼핑몰별 가격. 현금 전용 가격은 뺀다. 못 찾으면 빈 목록."""
    chunks = re.findall(r'self\.__next_f\.push\((\[1,".*?"\])\)</script>', html, re.S)
    try:
        text = "".join(json.loads(c)[1] for c in chunks)
        start = text.index('"shopTableRows":[') + len('"shopTableRows":')
        rows, _ = json.JSONDecoder().raw_decode(text[start:])
    except ValueError:
        return []
    offers = [
        {
            "mallName": row["logo"],
            "unitPrice": _to_won(row.get("price")),
            "shippingFee": row.get("deliveryPrice"),  # 0=무료, None=모름
        }
        for row in rows
        if row.get("logo") and not row.get("isCash") and _to_won(row.get("price"))
    ]
    return sorted(offers, key=lambda o: o["unitPrice"])


def _to_won(value):
    digits = re.sub(r"[^\d]", "", str(value or ""))
    return int(digits) if digits else None


def main(argv):
    if len(argv) != 2 or not argv[1].isdigit():
        print("사용법: py -3.13 collector/danawa.py 상품번호")
        return 2
    try:
        result = parse(fetch(argv[1]), argv[1])
    except (Blocked, ReadFailed) as e:
        print(f"실패: {e}")
        return 1
    # data/는 .gitignore에 있어 공개 레포에 올라가지 않는다.
    path = Path(__file__).parent / "data" / f"{result['priceDate']}-{result['pcode']}.json"
    path.parent.mkdir(exist_ok=True)
    path.write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"{result['name']}: {result['unitPrice']:,}원 (판매몰 {result['mallCount']}곳)")
    for offer in result["offers"][:5]:
        fee = offer["shippingFee"]
        fee_text = "모름" if fee is None else "무료" if fee == 0 else f"{fee:,}원"
        print(f"  {offer['mallName']}: {offer['unitPrice']:,}원, 배송비 {fee_text}")
    print(f"저장: {path}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
