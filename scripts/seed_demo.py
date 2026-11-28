#!/usr/bin/env python3
"""
Fill the platform with demo data through the public REST API.

- Creates demo users with Faker (realistic names, usernames, emails).
- Each craft in demo_crafts.py is added by one of these users, the same way the form does it:
  log in, POST /api/crafts, then upload the photos.

Because it uses the API, every rule of the backend is checked, and the same script works
locally and on the server. Running it twice is safe: existing users log in, existing crafts
(same name) are skipped.

Usage:
    pip3 install faker
    python3 scripts/seed_demo.py                                  # local: http://localhost:8000
    python3 scripts/seed_demo.py --base https://1-2-3-4.sslip.io  # the server
"""

import argparse
import http.cookiejar
import json
import mimetypes
import random
import re
import sys
import unicodedata
import urllib.error
import urllib.request
import uuid
from pathlib import Path

from faker import Faker

from demo_crafts import CRAFTS

PHOTO_DIR = Path(__file__).parent / "demo_photos"
VOCABULARIES = {
    "CATEGORY": "/categories", "MATERIAL": "/materials", "TECHNIQUE": "/techniques", "TOOL": "/tools",
    "COLOR": "/colors", "REGION": "/regions", "PERIOD": "/periods",
}


class Client:
    """One logged-in browser: keeps the access_token cookie between requests."""

    def __init__(self, base):
        self.base = base.rstrip("/") + "/api"
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))

    def request(self, method, path, body=None, headers=None):
        data = None
        headers = dict(headers or {})
        if isinstance(body, (dict, list)):
            data = json.dumps(body).encode()
            headers["Content-Type"] = "application/json"
        elif isinstance(body, bytes):
            data = body
        req = urllib.request.Request(self.base + path, data=data, method=method, headers=headers)
        try:
            with self.opener.open(req) as res:
                raw = res.read()
                return res.status, (json.loads(raw) if raw else None)
        except urllib.error.HTTPError as e:
            raw = e.read()
            try:
                return e.code, json.loads(raw)
            except ValueError:
                return e.code, raw.decode(errors="replace")

    def upload(self, path, file_path, fields):
        """multipart/form-data by hand, so the script needs nothing but the standard library and Faker."""
        boundary = uuid.uuid4().hex
        parts = []
        for name, value in fields.items():
            if value:
                parts.append(f'--{boundary}\r\nContent-Disposition: form-data; name="{name}"\r\n\r\n{value}\r\n'.encode())
        mime = mimetypes.guess_type(file_path.name)[0] or "application/octet-stream"
        parts.append(f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{file_path.name}"\r\n'
                     f"Content-Type: {mime}\r\n\r\n".encode() + file_path.read_bytes() + b"\r\n")
        parts.append(f"--{boundary}--\r\n".encode())
        return self.request("POST", path, b"".join(parts),
                            {"Content-Type": f"multipart/form-data; boundary={boundary}"})


def ascii_slug(text):
    """'Ayşe Yılmaz' -> 'ayseyilmaz' (usernames and emails without Turkish letters)."""
    text = text.replace("ı", "i").replace("İ", "I")
    text = unicodedata.normalize("NFKD", text).encode("ascii", "ignore").decode()
    return re.sub(r"[^a-z0-9]", "", text.lower())


def make_users(count, password, seed):
    # Mostly Turkish names, some international ones: the crafts come from many places.
    fake = Faker(["tr_TR", "tr_TR", "en_US", "de_DE", "es_ES", "ja_JP"])
    Faker.seed(seed)
    users, taken = [], set()
    while len(users) < count:
        first, last = fake.first_name(), fake.last_name()
        username = ascii_slug(first) + "_" + ascii_slug(last)[:1] + str(fake.random_int(10, 99))
        if len(username) < 5 or username in taken:
            continue
        taken.add(username)
        users.append({"username": username, "email": f"{username}@example.com", "password": password})
    return users


def login_or_register(base, user):
    client = Client(base)
    status, body = client.request("POST", "/auth/register", user)
    if status not in (201, 409):
        sys.exit(f"Register {user['username']} failed: {status} {body}")
    status, body = client.request("POST", "/auth/login", {"email": user["email"], "password": user["password"]})
    if status != 204:
        sys.exit(f"Login {user['email']} failed: {status} {body}")
    return client


def flatten(nodes):
    for n in nodes:
        yield n
        yield from flatten(n.get("children") or [])


def load_term_ids(client):
    """slug -> id for all seven vocabularies (GET endpoints are public)."""
    ids = {}
    for path in VOCABULARIES.values():
        status, body = client.request("GET", path)
        if status != 200:
            sys.exit(f"GET {path} failed: {status}")
        ids.update({t["slug"]: t["id"] for t in flatten(body)})
    return ids


def existing_crafts(client):
    """name -> id of crafts already on the site, page by page."""
    names, page = {}, 0
    while True:
        status, body = client.request("GET", f"/crafts?page={page}&size=50")
        if status != 200:
            sys.exit(f"GET /crafts failed: {status} {body}")
        names.update({c["name"]: c["id"] for c in body["items"]})
        page += 1
        if page >= body["totalPages"]:
            return names


def craft_payload(c, term_ids, parent_id):
    def ids(slugs):
        return [term_ids[s] for s in slugs]
    return {
        "name": c["name"], "localName": c.get("local_name"), "altNames": c.get("alt_names", []),
        "description": c["description"], "culturalRelevance": c.get("cultural_relevance"),
        "history": c.get("history"), "distinctiveFeatures": c.get("distinctive"),
        "dyeMaking": c.get("dye_making"), "transmission": c.get("transmission"),
        "heritageRecognition": c.get("heritage"), "parentCraftId": parent_id,
        "shape": c.get("shape"), "lengthUnit": c.get("length_unit"), "weightUnit": None, "sizeNote": None,
        "dimensions": [{"type": t, "valueFrom": a, "valueTo": b} for t, a, b in c.get("dimensions", [])],
        "steps": c.get("steps", []),
        "categoryIds": ids(c["categories"]), "materialIds": ids(c.get("materials", [])),
        "techniqueIds": ids(c.get("techniques", [])), "toolIds": ids(c.get("tools", [])),
        "colorIds": ids(c.get("colors", [])), "periodIds": ids([c["period"]] if c.get("period") else []),
        "regions": [{"termId": term_ids[s], "role": role} for s, role in c.get("regions", [])],
        "tags": c.get("tags", []),
    }


def photos_for(c):
    """Photos listed in demo_crafts.py plus the ones fetch_photos.py found (demo_photos/photos.json)."""
    listed = list(c.get("photos", []))
    index_file = PHOTO_DIR / "photos.json"
    if index_file.exists():
        found = json.loads(index_file.read_text(encoding="utf-8")).get(c["name"], [])
        listed += [(p["file"], p["caption"], p["credit"]) for p in found]
    return listed


def upload_photos(client, craft_id, c):
    """Uploads the photos of a craft; returns how many worked. Deleted files are skipped."""
    count = 0
    for file_name, caption, credit in photos_for(c):
        path = PHOTO_DIR / file_name
        if not path.exists():
            print(f"         photo {file_name} not in {PHOTO_DIR.name}/ (deleted?), skipped")
            continue
        status, res = client.upload(f"/crafts/{craft_id}/images", path, {"caption": caption, "credit": credit})
        if status == 201:
            count += 1
        else:
            print(f"         photo {file_name}: {status} {res}")
    return count


def add_missing_photos(c, craft_id, by_username, reader):
    """For a craft that is already on the site: add its photos if it has none yet.
    Only the owner may upload, so we use the demo user who added it."""
    if not photos_for(c):
        print(f"  skip   {c['name']} (exists)")
        return
    status, detail = reader.request("GET", f"/crafts/{craft_id}")
    if status != 200:
        print(f"  skip   {c['name']} (could not read it: {status})")
        return
    if detail["images"]:
        print(f"  skip   {c['name']} (exists, has photos)")
        return
    owner = by_username.get(detail["author"])
    if owner is None:
        print(f"  skip   {c['name']} (added by {detail['author']}, not a demo user: add its photos in the form)")
        return
    count = upload_photos(owner, craft_id, c)
    print(f"  photos {c['name']}: {count} added")


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--base", default="http://localhost:8000", help="site address (default: %(default)s)")
    ap.add_argument("--users", type=int, default=15, help="number of demo users (default: %(default)s)")
    ap.add_argument("--password", default="DemoPass123", help="password of every demo user (default: %(default)s)")
    ap.add_argument("--seed", type=int, default=573, help="random seed, so every run makes the same users")
    args = ap.parse_args()

    users = make_users(args.users, args.password, args.seed)
    print(f"Logging in {len(users)} demo users at {args.base} …")
    clients = [login_or_register(args.base, u) for u in users]

    term_ids = load_term_ids(clients[0])
    done = existing_crafts(clients[0])
    print(f"{len(term_ids)} vocabulary terms, {len(done)} crafts already on the site.")

    by_username = {u["username"]: c for u, c in zip(users, clients)}
    rng = random.Random(args.seed)
    # Parents first, so "Kind of" can point to them.
    ordered = sorted(CRAFTS, key=lambda c: 1 if c.get("parent") else 0)
    added = 0
    for c in ordered:
        if c["name"] in done:
            add_missing_photos(c, done[c["name"]], by_username, clients[0])
            continue
        i = rng.randrange(len(clients))
        client, user = clients[i], users[i]
        status, body = client.request("POST", "/crafts", craft_payload(c, term_ids, done.get(c.get("parent"))))
        if status != 201:
            print(f"  ERROR  {c['name']}: {status} {body}")
            continue
        done[c["name"]] = body["id"]
        added += 1
        photos = upload_photos(client, body["id"], c)
        print(f"  added  {c['name']} by {user['username']}" + (f", {photos} photo(s)" if photos else ""))

    print(f"\nDone: {added} crafts added. Demo users log in with their email and password '{args.password}', e.g.")
    for u in users[:3]:
        print(f"  {u['email']}")


if __name__ == "__main__":
    main()
