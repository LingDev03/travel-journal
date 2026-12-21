"""Collect publicly exposed Riviu Huế place metadata using Python only.

The crawler follows Riviu's robots.txt, stays on riviu.vn, uses a polite delay,
and exports factual place fields with source URLs. It does not use AI, copy
images, or save the full user review text.
"""

from __future__ import annotations

import argparse
import csv
import json
import re
import sys
import time
from dataclasses import asdict, dataclass
from html.parser import HTMLParser
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.parse import urljoin, urlparse
from urllib.request import Request, urlopen
from urllib.robotparser import RobotFileParser

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")
if hasattr(sys.stderr, "reconfigure"):
    sys.stderr.reconfigure(encoding="utf-8")


BASE_URL = "https://riviu.vn"
START_URL = f"{BASE_URL}/hue"
USER_AGENT = "TravelJournalCrawler/1.0 (+https://github.com/LingDev03/traveljournal)"
SKIP_PATHS = {
    "/", "/hue", "/lien-he", "/about", "/policy", "/terms", "/login",
    "/register", "/search", "/download-app",
}
CSV_FIELDS = [
    "name", "address", "telephone", "cuisine", "price_range",
    "rating", "review_count", "source_url",
]


@dataclass
class Place:
    name: str
    address: str
    telephone: str
    cuisine: str
    price_range: str
    rating: str
    review_count: str
    source_url: str


class RiviuHTMLParser(HTMLParser):
    def __init__(self) -> None:
        super().__init__(convert_charrefs=True)
        self.links: list[str] = []
        self.jsonld: list[str] = []
        self.title_parts: list[str] = []
        self.title_open = False
        self.meta: dict[str, str] = {}
        self.address_parts: list[str] = []
        self.address_open = False
        self.script_open = False
        self.script_is_jsonld = False
        self.script_parts: list[str] = []

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        values = dict(attrs)
        if tag == "a":
            href = values.get("href") or ""
            if href.startswith("/") and not href.startswith("//"):
                self.links.append(href.split("?", 1)[0].split("#", 1)[0])
        elif tag == "title":
            self.title_open = True
        elif tag == "meta":
            key = values.get("property") or values.get("name")
            content = values.get("content")
            if key and content:
                self.meta[key.lower()] = content.strip()
        elif tag == "span" and "full-address" in (values.get("class") or "").split():
            self.address_open = True
        elif tag == "script":
            self.script_open = True
            self.script_is_jsonld = values.get("type", "").lower() == "application/ld+json"
            self.script_parts = []

    def handle_endtag(self, tag: str) -> None:
        if tag == "title":
            self.title_open = False
        elif tag == "span" and self.address_open:
            self.address_open = False
        elif tag == "script" and self.script_open:
            if self.script_is_jsonld:
                self.jsonld.append("".join(self.script_parts))
            self.script_open = False
            self.script_is_jsonld = False
            self.script_parts = []

    def handle_data(self, data: str) -> None:
        if self.title_open:
            self.title_parts.append(data)
        if self.address_open:
            self.address_parts.append(data)
        if self.script_open and self.script_is_jsonld:
            self.script_parts.append(data)


def fetch(url: str, delay_seconds: float) -> str:
    request = Request(url, headers={"User-Agent": USER_AGENT, "Accept": "text/html,*/*;q=0.8"})
    try:
        with urlopen(request, timeout=30) as response:
            content_type = response.headers.get_content_charset() or "utf-8"
            body = response.read().decode(content_type, errors="replace")
    except HTTPError as error:
        raise RuntimeError(f"HTTP {error.code} while fetching {url}") from error
    except URLError as error:
        raise RuntimeError(f"Could not fetch {url}: {error.reason}") from error
    time.sleep(delay_seconds)
    return body


def load_robots(delay_seconds: float) -> RobotFileParser:
    robots_url = f"{BASE_URL}/robots.txt"
    lines = fetch(robots_url, delay_seconds).splitlines()
    robots = RobotFileParser()
    robots.set_url(robots_url)
    robots.parse(lines)
    return robots


def candidate_links(html: str, max_items: int) -> list[str]:
    parser = RiviuHTMLParser()
    parser.feed(html)
    found: list[str] = []
    seen: set[str] = set()
    for path in parser.links:
        parts = [part for part in path.split("/") if part]
        if len(parts) != 1 or path in SKIP_PATHS or path in seen:
            continue
        if parts[0].startswith(("_", "api", "cdn", "static")):
            continue
        seen.add(path)
        found.append(urljoin(BASE_URL, path))
        if len(found) >= max_items:
            break
    return found


def jsonld_objects(parser: RiviuHTMLParser) -> list[dict[str, object]]:
    objects: list[dict[str, object]] = []
    for raw in parser.jsonld:
        try:
            value = json.loads(raw)
        except json.JSONDecodeError:
            continue
        pending = value if isinstance(value, list) else [value]
        while pending:
            current = pending.pop()
            if not isinstance(current, dict):
                continue
            graph = current.get("@graph")
            if isinstance(graph, list):
                pending.extend(graph)
            objects.append(current)
    return objects


def address_text(value: object) -> str:
    if isinstance(value, str):
        return value.strip()
    if isinstance(value, dict):
        return ", ".join(
            str(value[key]).strip()
            for key in ("streetAddress", "addressLocality", "addressRegion", "postalCode", "addressCountry")
            if value.get(key)
        )
    return ""


def clean_name(value: str) -> str:
    return re.sub(r"\s*\|\s*riviu\.vn\s*$", "", value, flags=re.IGNORECASE).strip()


def parse_place(url: str, html: str) -> Place:
    parser = RiviuHTMLParser()
    parser.feed(html)
    title = parser.meta.get("og:title") or " ".join(parser.title_parts)
    name = clean_name(title)
    address = " ".join(" ".join(parser.address_parts).split())
    phone = cuisine = price = rating = review_count = ""

    for item in jsonld_objects(parser):
        item_type = item.get("@type", "")
        types = item_type if isinstance(item_type, list) else [item_type]
        if not any(str(kind).lower() in {"restaurant", "cafeorcoffeeshop", "foodestablishment", "localbusiness"} for kind in types):
            continue
        name = str(item.get("name") or name).strip()
        address = address_text(item.get("address")) or address
        phone = str(item.get("telephone") or "")
        serves = item.get("servesCuisine", "")
        cuisine = ", ".join(map(str, serves)) if isinstance(serves, list) else str(serves or "")
        price = str(item.get("priceRange") or "")
        aggregate = item.get("aggregateRating")
        if isinstance(aggregate, dict):
            rating = str(aggregate.get("ratingValue") or "")
            review_count = str(aggregate.get("reviewCount") or aggregate.get("ratingCount") or "")
        break

    if not address:
        match = re.search(r"Địa chỉ:\s*([^<\n]+)", html, flags=re.IGNORECASE)
        if match:
            address = " ".join(match.group(1).split())
    return Place(name, address, phone, cuisine, price, rating, review_count, url)


def main() -> int:
    cli = argparse.ArgumentParser(description="Crawl Riviu Huế place metadata using Python (no AI).")
    cli.add_argument("--output", type=Path, default=Path("docs/riviu-hue-places.csv"))
    cli.add_argument("--max-items", type=int, default=40, help="Maximum detail pages to fetch from /hue (default: 40)")
    cli.add_argument("--delay", type=float, default=1.2, help="Seconds between HTTP requests; minimum is 1 (default: 1.2)")
    cli.add_argument("--confirm-riviu-permission", action="store_true", help="Confirm you have permission to reuse Riviu content")
    args = cli.parse_args()
    if args.max_items < 1 or args.delay < 1:
        cli.error("--max-items must be positive and --delay must be at least 1 second")
    if not args.confirm_riviu_permission:
        cli.error("Riviu's terms require approval to reuse site content. Obtain permission, then pass --confirm-riviu-permission.")

    robots = load_robots(args.delay)
    if not robots.can_fetch(USER_AGENT, START_URL):
        raise SystemExit(f"robots.txt disallows crawling {START_URL}")
    index_html = fetch(START_URL, args.delay)
    links = [url for url in candidate_links(index_html, args.max_items) if robots.can_fetch(USER_AGENT, url)]

    places: list[Place] = []
    for index, url in enumerate(links, start=1):
        try:
            html = fetch(url, args.delay)
            place = parse_place(url, html)
            if place.name:
                places.append(place)
            print(f"[{index}/{len(links)}] {place.name or url}")
        except RuntimeError as error:
            print(f"Skipping {url}: {error}", file=sys.stderr)

    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("w", encoding="utf-8-sig", newline="") as output:
        writer = csv.DictWriter(output, fieldnames=CSV_FIELDS)
        writer.writeheader()
        writer.writerows(asdict(place) for place in places)
    print(f"Saved {len(places)} rows to {args.output.resolve()}")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (RuntimeError, OSError) as error:
        print(error, file=sys.stderr)
        raise SystemExit(1)
