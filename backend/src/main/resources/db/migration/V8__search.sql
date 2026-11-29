-- Craft search (#43).
-- unaccent removes accents ("Çini" -> "Cini", "Kütahya" -> "Kutahya", "ı" -> "i"), so a search
-- typed without Turkish letters still finds the craft. It is a standard PostgreSQL extension
-- (contrib), already included in the postgis image.
-- (Planned in the wiki as V8 audit; audit #57 becomes V9.)
CREATE EXTENSION IF NOT EXISTS unaccent;
