#!/usr/bin/env python3
"""Import riviu-places-moi.csv into destinations, then rebuild Elasticsearch by restarting the API."""

from __future__ import annotations

import argparse
import csv
import io
import re
import subprocess
import sys
import tempfile
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_CSV = ROOT / "riviu-places-moi.csv"
WARD = re.compile(r"(?i)(Phường|Xã|Thị trấn)\s+[^,]+")
VIETNAM = {"việt nam", "viet nam", "vietnam"}
SOUTH, NORTH, WEST, EAST = 8.18, 23.39, 102.14, 109.47
COLUMNS = [
    "id", "name", "description", "address", "city", "ward", "country", "category",
    "latitude", "longitude", "editorial_review", "recommended_menu", "tags", "image_url", "source",
]


def clip(value: str, limit: int) -> str:
    return value[:limit]


def ward_from_address(address: str) -> str:
    ward = None
    for match in WARD.finditer(address):
        ward = re.sub(r"\s+", " ", match.group().strip())
    if not ward:
        return ""
    if ward.lower().startswith("phường"):
        return "Phường" + ward[6:]
    if ward.lower().startswith("thị trấn"):
        return "Thị trấn" + ward[8:]
    if ward.lower().startswith("xã"):
        return "Xã" + ward[2:]
    return ward


def parse_coord(value: str) -> float | None:
    try:
        return float(value)
    except (TypeError, ValueError):
        return None


def in_vietnam(lat: float, lon: float) -> bool:
    return SOUTH <= lat <= NORTH and WEST <= lon <= EAST


def readable_parts(value: str) -> list[str]:
    return [part.strip() for part in value.split(",") if part.strip()]


def merge_tags(tags: str, category: str) -> str:
    seen: list[str] = []
    for part in readable_parts(tags) + readable_parts(category):
        if part not in seen:
            seen.append(part)
    return ", ".join(seen)


def map_row(row: dict[str, str]) -> dict[str, str] | None:
    name = (row.get("name") or "").strip()
    address = (row.get("address") or "").strip()
    city = (row.get("city") or "").strip()
    country = (row.get("country") or "").strip() or "Việt Nam"
    if not name or not address or not city or country.lower() not in VIETNAM:
        return None
    lat = parse_coord((row.get("latitude") or "").strip())
    lon = parse_coord((row.get("longitude") or "").strip())
    if lat is None or lon is None or not in_vietnam(lat, lon):
        lat = lon = None
    source = clip((row.get("source") or "riviu").strip() or "riviu", 80)
    return {
        "id": str(uuid.uuid4()),
        "name": clip(name, 200),
        "description": clip((row.get("description") or "").strip(), 1200),
        "address": clip(address, 400),
        "city": clip(city, 120),
        "ward": clip(ward_from_address(address), 120) or r"\N",
        "country": "Việt Nam",
        "category": "FOOD",
        "latitude": r"\N" if lat is None else str(lat),
        "longitude": r"\N" if lon is None else str(lon),
        "editorial_review": (row.get("editorial_review") or "").strip() or r"\N",
        "recommended_menu": (row.get("recommended_menu") or "").strip() or r"\N",
        "tags": merge_tags(row.get("tags") or "", row.get("category") or ""),
        "image_url": r"\N",
        "source": source,
    }


def map_csv(path: Path) -> tuple[list[dict[str, str]], dict[str, int]]:
    stats = {"read": 0, "skipped": 0, "duplicates": 0, "mapped": 0}
    seen: set[tuple[str, str]] = set()
    mapped: list[dict[str, str]] = []
    with path.open(encoding="utf-8-sig", newline="") as handle:
        for row in csv.DictReader(handle):
            stats["read"] += 1
            item = map_row(row)
            if item is None:
                stats["skipped"] += 1
                continue
            key = (item["name"], item["address"])
            if key in seen:
                stats["duplicates"] += 1
                continue
            seen.add(key)
            mapped.append(item)
    stats["mapped"] = len(mapped)
    return mapped, stats


def write_mapped(rows: list[dict[str, str]], path: Path) -> None:
    with path.open("w", encoding="utf-8", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=COLUMNS, lineterminator="\n")
        writer.writeheader()
        writer.writerows(rows)


def run(command: list[str]) -> None:
    subprocess.run(command, check=True)


def import_rows(rows: list[dict[str, str]], container: str, user: str, database: str) -> str:
    with tempfile.TemporaryDirectory() as tmp:
        mapped = Path(tmp) / "riviu-destinations.csv"
        write_mapped(rows, mapped)
        remote = "/tmp/riviu-destinations.csv"
        run(["docker", "cp", str(mapped), f"{container}:{remote}"])
        sql = rf"""
CREATE TEMP TABLE riviu_import (
    id UUID, name VARCHAR(200), description VARCHAR(1200), address VARCHAR(400),
    city VARCHAR(120), ward VARCHAR(120), country VARCHAR(120), category VARCHAR(40),
    latitude DOUBLE PRECISION, longitude DOUBLE PRECISION, editorial_review TEXT,
    recommended_menu TEXT, tags TEXT, image_url VARCHAR(1000), source VARCHAR(80)
);
\copy riviu_import FROM '{remote}' WITH (FORMAT csv, HEADER true, NULL '\N')
WITH inserted AS (
    INSERT INTO destinations (
        id, name, description, address, city, ward, country, category,
        latitude, longitude, editorial_review, recommended_menu, tags, image_url, source
    )
    SELECT id, name, description, address, city, NULLIF(ward, ''), country, category,
           latitude, longitude, NULLIF(editorial_review, ''), NULLIF(recommended_menu, ''),
           tags, NULLIF(image_url, ''), source
    FROM riviu_import
    ON CONFLICT (name, address) DO NOTHING
    RETURNING 1
)
SELECT COUNT(*) FROM inserted;
"""
        result = subprocess.run(
            ["docker", "exec", "-i", container, "psql", "-U", user, "-d", database, "-v", "ON_ERROR_STOP=1", "-t", "-A"],
            input=sql.encode("utf-8"),
            capture_output=True,
            check=False,
        )
        stdout = result.stdout.decode("utf-8", "replace")
        stderr = result.stderr.decode("utf-8", "replace")
        if result.returncode != 0:
            sys.stderr.write(stderr or stdout)
            raise SystemExit(result.returncode)
        return stdout.strip().splitlines()[-1]


def self_check() -> None:
    sample = {
        "name": "Phở Tứ Hải",
        "description": "",
        "address": "68 Phan Đình Phùng, Phường Trấn Biên, Tỉnh Đồng Nai",
        "city": "Đồng Nai",
        "country": "Việt Nam",
        "category": "Phở, Trà chanh",
        "latitude": "10.948751",
        "longitude": "106.81722",
        "tags": "photuhai, anuongbienhoa",
        "source": "riviu",
    }
    mapped = map_row(sample)
    assert mapped is not None
    assert mapped["category"] == "FOOD"
    assert mapped["ward"] == "Phường Trấn Biên"
    assert mapped["latitude"] == "10.948751"
    assert mapped["description"] == ""
    assert "Phở" in mapped["tags"] and "photuhai" in mapped["tags"]
    assert map_row({**sample, "city": ""}) is None
    outside = map_row({**sample, "latitude": "35.6", "longitude": "139.7"})
    assert outside is not None and outside["latitude"] == r"\N"
    rows, stats = map_csv_text(
        "name,description,address,city,country,category,latitude,longitude,tags,source\n"
        "A,,1 St,Huế,Việt Nam,Phở,16.4,107.5,pho,riviu\n"
        "A,,1 St,Huế,Việt Nam,Phở,16.4,107.5,pho,riviu\n"
        ",,2 St,,Việt Nam,,,,,\n"
    )
    assert stats == {"read": 3, "skipped": 1, "duplicates": 1, "mapped": 1}
    assert rows[0]["category"] == "FOOD"
    print("ok")


def map_csv_text(text: str) -> tuple[list[dict[str, str]], dict[str, int]]:
    stats = {"read": 0, "skipped": 0, "duplicates": 0, "mapped": 0}
    seen: set[tuple[str, str]] = set()
    mapped: list[dict[str, str]] = []
    for row in csv.DictReader(io.StringIO(text)):
        stats["read"] += 1
        item = map_row(row)
        if item is None:
            stats["skipped"] += 1
            continue
        key = (item["name"], item["address"])
        if key in seen:
            stats["duplicates"] += 1
            continue
        seen.add(key)
        mapped.append(item)
    stats["mapped"] = len(mapped)
    return mapped, stats


def main() -> None:
    parser = argparse.ArgumentParser(description="Import Riviu places into the destinations catalog")
    parser.add_argument("--csv", type=Path, default=DEFAULT_CSV)
    parser.add_argument("--container", default="travel-journal-postgres")
    parser.add_argument("--user", default="travel")
    parser.add_argument("--database", default="travel_journal")
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()
    if args.check:
        self_check()
        return
    if not args.csv.is_file():
        raise SystemExit(f"CSV not found: {args.csv}")
    rows, stats = map_csv(args.csv)
    print(f"read={stats['read']} mapped={stats['mapped']} skipped={stats['skipped']} csv_duplicates={stats['duplicates']}")
    if args.dry_run:
        return
    inserted = import_rows(rows, args.container, args.user, args.database)
    print(f"inserted={inserted}")
    print("Restart the backend so Elasticsearch rebuilds from PostgreSQL.")


if __name__ == "__main__":
    main()
