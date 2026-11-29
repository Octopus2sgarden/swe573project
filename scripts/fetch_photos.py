#!/usr/bin/env python3
"""
Find one freely licensed photo per demo craft on Wikimedia Commons and download it.

For each craft it searches Commons with a search term, keeps only photos with a free license
(public domain, CC0, CC BY, CC BY-SA; no NC/ND), downloads a 1280 px wide version and writes:
  - scripts/demo_photos/<name>.jpg        the photos
  - scripts/demo_photos/photos.json        caption, credit (author + license) and source page
  - scripts/demo_photos/preview.html       open it to look at all photos before uploading

Look at preview.html and delete any photo you do not like (also from photos.json, or just
delete the file: seed_demo.py skips missing files). Then run seed_demo.py to upload them.

Usage:
    python3 scripts/fetch_photos.py            # skips crafts that already have a photo file
    python3 scripts/fetch_photos.py --force    # search again for every craft
    python3 scripts/fetch_photos.py --choices 4
        # for crafts with no photo left: download up to 4 candidates each (<name>-1.jpg …),
        # so you can keep the good ones in preview.html and delete the rest.
        # Photos you deleted earlier are remembered (still in photos.json) and never offered again.
"""

import argparse
import html
import json
import re
import sys
import time
import unicodedata
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

PHOTO_DIR = Path(__file__).parent / "demo_photos"
API = "https://commons.wikimedia.org/w/api.php"
# Wikimedia asks every script to say who it is (https://meta.wikimedia.org/wiki/User-Agent_policy).
USER_AGENT = "IndigenousCraftsDemo/1.0 (SWE573 student project; demo data seeding)"
MAX_BYTES = 5 * 1024 * 1024

# Search terms for Commons, one per craft. Ebru is missing on purpose: it already has a photo.
QUERIES = {
    "Hatip ebrusu": "Hatip ebrusu",
    "Suminagashi": "suminagashi",
    "Hat": "Ottoman calligraphy levha",
    "Tezhip": "tezhip",
    "Ottoman miniature": "Ottoman miniature painting",
    "Kütahya çinisi": "Kütahya çini",
    "İznik çinisi": "Iznik tiles Rüstem Pasha Mosque",
    "Avanos pottery": "Avanos pottery",
    "Talavera pottery": "Talavera poblana",
    "Uşak halısı": "Ushak carpet",
    "Hereke halısı": "Hereke carpet",
    "Anatolian kilim": "Anatolian kilim",
    "Oya": "Turkish oya lace",
    "Tokat yazması": "Tokat yazma",
    "Keçe": "felt making Turkey keçe",
    "Bursa silk": "Bursa silk",
    "Buldan bezi": "Buldan weaving",
    "Bindallı embroidery": "bindallı",
    "Anatolian knitted socks": "Turkish knitted socks",
    "Kente cloth": "kente cloth",
    "Taquile textile art": "Taquile textiles",
    "Navajo weaving": "Navajo rug",
    "Persian knotted carpet": "Kashan carpet",
    "Sedef kakma": "Ottoman mother of pearl inlay",
    "Kündekari": "kündekari",
    "Wood carving": "Turkish wood carving door",
    "Mardin telkarisi": "Midyat telkari",
    "Gaziantep copperware": "Gaziantep copper",
    "Kalemkârlık": "Ottoman engraved copper",
    "Blacksmithing": "blacksmith forge anvil",
    "Nazar boncuğu": "nazar boncuğu",
    "Oltu taşı tespih": "Oltu stone",
    "Beykoz glass": "Beykoz glass",
    "Murano glass": "Murano glass",
    "Hasır örücülüğü": "reed mat weaving",
    "Basket weaving": "willow basket weaving",
    "Yemeni": "yemeni shoes",
    "Bağlama making": "bağlama instrument",
    "Kemençe making": "Black Sea kemençe",
    "Ney making": "ney flute",
    "Darbuka making": "darbuka",
}

# Extra search terms, tried after the one in QUERIES when it gives too few good photos.
MORE_QUERIES = {
    "Hatip ebrusu": ["ebru marbling flower", "Turkish marbling paper"],
    "Bursa silk": ["Bursa ipek", "Koza Han Bursa silk", "silk cocoons"],
    "Buldan bezi": ["Buldan", "Turkish handloom cotton weaving"],
    "Bindallı embroidery": ["bindallı dress", "Ottoman velvet dress gold embroidery"],
    "Anatolian knitted socks": ["Anatolian wool socks", "Turkish patterned socks"],
    "Mardin telkarisi": ["telkari", "Midyat silver filigree", "silver filigree jewellery"],
    "Oltu taşı tespih": ["Oltu taşı", "Turkish prayer beads tespih"],
    "Beykoz glass": ["çeşm-i bülbül", "Ottoman glass Beykoz"],
    "Yemeni": ["yemeni ayakkabı", "Turkish handmade leather shoes"],
}

# Free licenses only. "CC BY-SA 4.0", "CC BY 2.0", "CC0", "Public domain"; not NC (non-commercial) or ND.
FREE_LICENSE = re.compile(r"^(public domain|pd\b|cc0|cc by(-sa)? [0-9.]+)", re.IGNORECASE)


def open_url(url, timeout):
    """GET with Wikimedia's rate limit in mind: on 429 (too many requests) wait and try again."""
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    for attempt in range(5):
        try:
            return urllib.request.urlopen(req, timeout=timeout)
        except urllib.error.HTTPError as e:
            if e.code != 429 or attempt == 4:
                raise
            wait = int(e.headers.get("Retry-After") or 0) or 15 * (attempt + 1)
            print(f"         Wikimedia says slow down, waiting {wait} s …")
            time.sleep(wait)


def get_json(params):
    url = API + "?" + urllib.parse.urlencode({**params, "format": "json", "formatversion": "2"})
    with open_url(url, 30) as res:
        return json.load(res)


def plain(text, limit):
    """Commons metadata is HTML ('<a href=…>Name</a>'): keep only the text."""
    text = html.unescape(re.sub(r"<[^>]+>", "", text or "")).strip()
    text = re.sub(r"\s+", " ", text)
    return text if len(text) <= limit else text[: limit - 1].rstrip() + "…"


def find_photos(query, limit=1, skip=()):
    """Up to `limit` JPEG/PNG photos with a free license for a search term.
    `skip` = source pages not to offer (photos deleted before, or already found)."""
    data = get_json({
        "action": "query", "generator": "search", "gsrnamespace": 6, "gsrlimit": 15,
        "gsrsearch": f"{query} filetype:bitmap",
        "prop": "imageinfo", "iiprop": "url|mime|size|extmetadata", "iiurlwidth": 1280,
    })
    found = []
    pages = sorted(data.get("query", {}).get("pages", []), key=lambda p: p.get("index", 99))
    for page in pages:
        info = (page.get("imageinfo") or [{}])[0]
        if info.get("mime") not in ("image/jpeg", "image/png"):
            continue
        if info.get("descriptionurl", "") in skip:
            continue
        meta = info.get("extmetadata", {})
        license_name = plain(meta.get("LicenseShortName", {}).get("value"), 60)
        if not FREE_LICENSE.match(license_name) or re.search(r"\b(NC|ND)\b", license_name):
            continue
        author = plain(meta.get("Artist", {}).get("value"), 90) or "Unknown author"
        title = page["title"].removeprefix("File:")
        found.append({
            "url": info.get("thumburl") or info["url"],
            "title": plain(re.sub(r"\.[a-zA-Z]+$", "", title).replace("_", " "), 150),
            "credit": plain(f"{author}, {license_name}, via Wikimedia Commons", 200),
            "source": info.get("descriptionurl", ""),
            "ext": ".png" if info["mime"] == "image/png" else ".jpg",
        })
        if len(found) == limit:
            break
    return found


def find_photo(query):
    """The first free photo for a search term, or None."""
    found = find_photos(query)
    return found[0] if found else None


def download(url, path):
    with open_url(url, 60) as res:
        data = res.read(MAX_BYTES + 1)
    if len(data) > MAX_BYTES:
        return False
    path.write_bytes(data)
    return True


def file_stem(name):
    """'Kütahya çinisi' -> 'kutahya-cinisi' (a safe file name)."""
    text = unicodedata.normalize("NFKD", name.lower().replace("ı", "i")).encode("ascii", "ignore").decode()
    return re.sub(r"[^a-z0-9]+", "-", text).strip("-")


def write_preview(photos):
    cards = "\n".join(
        f'<figure><img src="{html.escape(p["file"])}" alt=""><figcaption><b>{html.escape(name)}</b><br>'
        f'{html.escape(p["caption"])}<br><small>{html.escape(p["credit"])}</small><br>'
        f'<small>{html.escape(p["file"])} · <a href="{html.escape(p["source"])}">source</a></small></figcaption></figure>'
        for name, items in sorted(photos.items()) for p in items
        if (PHOTO_DIR / p["file"]).exists())   # deleted photos stay in photos.json but are not shown
    (PHOTO_DIR / "preview.html").write_text(
        "<!doctype html><meta charset=utf-8><title>Demo photos</title><style>"
        "body{font-family:system-ui;margin:2rem}main{display:grid;grid-template-columns:repeat(auto-fill,minmax(16rem,1fr));gap:1rem}"
        "img{width:100%;height:12rem;object-fit:cover}figure{margin:0}</style>"
        f"<h1>Demo photos ({cards.count('<figure>')})</h1>"
        "<p>Delete the files you do not want, then run seed_demo.py.</p><main>" + cards + "</main>",
        encoding="utf-8")


def offer_choices(photos, n):
    """Crafts whose photo files are all deleted get up to n new candidates.
    The deleted entries stay in photos.json: their source pages are skipped (= "rejected"),
    and seed_demo.py ignores them because the files are missing."""
    for name, query in QUERIES.items():
        have = photos.get(name, [])
        if any((PHOTO_DIR / p["file"]).exists() for p in have):
            continue
        skip = {p["source"] for p in have}
        candidates = []
        for q in [query] + MORE_QUERIES.get(name, []):
            try:
                candidates += find_photos(q, n - len(candidates), skip)
            except Exception as e:   # network problems: report and go on
                print(f"  ERROR  {name} '{q}': {e}")
            skip |= {c["source"] for c in candidates}
            time.sleep(3)   # be polite to Wikimedia's servers
            if len(candidates) >= n:
                break
        if not candidates:
            print(f"  none   {name}")
            continue
        start = len(have) + 1   # new file names never reuse a deleted one
        for i, found in enumerate(candidates, start):
            file_name = f"{file_stem(name)}-{i}{found['ext']}"
            if not download(found["url"], PHOTO_DIR / file_name):
                print(f"  big    {name} candidate {i} (larger than 5 MB, skipped)")
                continue
            have.append({"file": file_name, "caption": found["title"], "credit": found["credit"],
                         "source": found["source"]})
            time.sleep(1)
        photos[name] = have
        print(f"  {len(candidates)} candidate(s) for {name}")


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--force", action="store_true", help="search again even if a photo file exists")
    ap.add_argument("--choices", type=int, default=0, metavar="N",
                    help="for crafts with no photo file left: download up to N candidates to choose from")
    args = ap.parse_args()

    PHOTO_DIR.mkdir(exist_ok=True)
    index_file = PHOTO_DIR / "photos.json"
    photos = json.loads(index_file.read_text(encoding="utf-8")) if index_file.exists() else {}

    if args.choices:
        offer_choices(photos, args.choices)
        index_file.write_text(json.dumps(photos, ensure_ascii=False, indent=2), encoding="utf-8")
        write_preview(photos)
        print(f"\nOpen {PHOTO_DIR / 'preview.html'}, delete the candidates you do not want "
              "(keep 1–2 per craft), then run seed_demo.py.")
        return

    for name, query in QUERIES.items():
        have = photos.get(name)
        if have and not args.force and all((PHOTO_DIR / p["file"]).exists() for p in have):
            print(f"  have   {name}")
            continue
        try:
            found = find_photo(query)
        except Exception as e:   # network problems: report and go on with the next craft
            print(f"  ERROR  {name}: {e}")
            continue
        if not found:
            print(f"  none   {name} (no free photo for '{query}')")
            continue
        file_name = file_stem(name) + found["ext"]
        if not download(found["url"], PHOTO_DIR / file_name):
            print(f"  big    {name} (larger than 5 MB, skipped)")
            continue
        photos[name] = [{"file": file_name, "caption": found["title"], "credit": found["credit"],
                         "source": found["source"]}]
        print(f"  saved  {name}: {file_name}  ({found['credit']})")
        time.sleep(3)   # be polite to Wikimedia's servers (too fast -> 429)

    index_file.write_text(json.dumps(photos, ensure_ascii=False, indent=2), encoding="utf-8")
    write_preview(photos)
    print(f"\n{len(photos)} crafts have a photo. Look at {PHOTO_DIR / 'preview.html'}, "
          "delete what you do not like, then run seed_demo.py.")


if __name__ == "__main__":
    sys.exit(main())
