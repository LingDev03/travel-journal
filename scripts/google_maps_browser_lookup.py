"""Open a visible Chrome window at a Google Maps place search.

This helper only opens the search page. It does not inspect or extract Google
Maps results. Select the result in Chrome and copy coordinates manually if
needed.
"""

from __future__ import annotations

import argparse
from urllib.parse import urlencode

from playwright.sync_api import Error as PlaywrightError
from playwright.sync_api import sync_playwright


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Open Google Maps in Chrome and search for a place."
    )
    parser.add_argument("place", help="Place name or address to search")
    args = parser.parse_args()

    maps_url = "https://www.google.com/maps/search/?" + urlencode(
        {"api": "1", "query": args.place}
    )

    try:
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(channel="chrome", headless=False)
            page = browser.new_page(no_viewport=True)
            page.goto(maps_url, wait_until="domcontentloaded", timeout=60_000)
            print(f"Đã mở Google Maps để tìm: {args.place}")
            print("Chọn địa điểm phù hợp trong Chrome. Tool không đọc/cào dữ liệu trang.")
            input("Nhấn Enter tại đây khi bạn đã xem xong để đóng Chrome...")
            browser.close()
    except PlaywrightError as error:
        print("Không mở được Chrome bằng Playwright.")
        print("Hãy cài Playwright và đảm bảo Google Chrome đã được cài trên máy.")
        print(f"Chi tiết: {error}")
        return 1

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
