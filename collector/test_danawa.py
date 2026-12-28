"""실행: py -3.13 -m unittest discover collector  (다나와에 접속하지 않는다)"""
import json
import unittest
import urllib.error
from datetime import datetime
from unittest.mock import patch

import danawa

NOW = datetime(2026, 12, 28, 4, 0, tzinfo=danawa.KST)


def page(sku="1", low=1000, rows=None):
    offers = {"@type": "AggregateOffer", "offerCount": 3}
    if low is not None:
        offers["lowPrice"] = low
    product = {"@type": "Product", "sku": sku, "name": "시험 상품", "offers": offers}
    html = f'<script type="application/ld+json">{json.dumps(product)}</script>'
    if rows is not None:
        text = '5:{"shopTableRows":' + json.dumps(rows, ensure_ascii=False) + "}"
        half = len(text) // 2  # 실제 페이지처럼 여러 조각으로 나눈다
        for part in (text[:half], text[half:]):
            html += f"<script>self.__next_f.push({json.dumps([1, part], ensure_ascii=False, separators=(',', ':'))})</script>"
    return html


def row(name, price, fee=2500, cash=False):
    return {"logo": name, "price": price, "deliveryPrice": fee, "isCash": cash}


class ParseTest(unittest.TestCase):
    def test_reads_price_and_sorted_offers(self):
        rows = [row("나몰", "1,200", None), row("가몰", "1,000", 0), row("현금몰", "900", cash=True)]
        r = danawa.parse(page(rows=rows), "1", NOW)
        self.assertEqual((r["unitPrice"], r["mallCount"], r["priceDate"]), (1000, 3, "2026-12-28"))
        self.assertEqual(r["offers"], [
            {"mallName": "가몰", "unitPrice": 1000, "shippingFee": 0},
            {"mallName": "나몰", "unitPrice": 1200, "shippingFee": None},
        ])

    def test_missing_offers_keeps_lowest_price(self):
        self.assertEqual(danawa.parse(page(), "1", NOW)["offers"], [])

    def test_failures_are_not_reported_as_price(self):
        for html in (page(low=None), page(low=0), page(sku="2"), "<html></html>"):
            with self.subTest(html=html[:40]), self.assertRaises(danawa.ReadFailed):
                danawa.parse(html, "1", NOW)


class FetchTest(unittest.TestCase):
    def test_403_and_429_stop(self):
        for code, expected in ((403, danawa.Blocked), (429, danawa.Blocked), (500, danawa.ReadFailed)):
            error = urllib.error.HTTPError("u", code, "", {}, None)
            with self.subTest(code=code), patch("urllib.request.urlopen", side_effect=error) as call:
                with self.assertRaises(expected):
                    danawa.fetch("1")
                self.assertEqual(call.call_count, 1)


if __name__ == "__main__":
    unittest.main()
