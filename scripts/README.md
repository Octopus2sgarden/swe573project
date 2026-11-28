# Demo data

`seed_demo.py` fills the platform with demo users and crafts **through the REST API**,
the same way a person using the site would.

- **Users:** 15 people made with [Faker](https://faker.readthedocs.io/) (Turkish and international names).
  All have the password `DemoPass123`; the script prints a few of their emails.
- **Crafts:** 42 real crafts from `demo_crafts.py` (ebru, çini, kilim, oya, telkari, kente, Navajo weaving…),
  linked to the ontology terms. Each craft is added by a random demo user.
- **Photos:** files in `demo_photos/` listed under `photos` in `demo_crafts.py`.
  Use only free images (public domain, CC BY, CC BY-SA, e.g. from Wikimedia Commons) and copy the credit line.

**Photos from Wikimedia Commons:** `fetch_photos.py` searches Commons for each craft, keeps only free
licenses (public domain, CC0, CC BY, CC BY-SA), downloads a 1280 px version into `demo_photos/` and
writes the credit (author + license) to `demo_photos/photos.json`. Open `demo_photos/preview.html`,
delete the photos you do not like, then run `seed_demo.py`: it uploads them, also to crafts that
already exist (as the demo user who added the craft).

```bash
pip3 install -r scripts/requirements.txt
python3 scripts/fetch_photos.py                                # download photos, then check preview.html
python3 scripts/seed_demo.py                                   # local site, http://localhost:8000
python3 scripts/seed_demo.py --base https://<ip>.sslip.io      # the server
```

Running it again is safe: existing users log in again and crafts with the same name are skipped.
