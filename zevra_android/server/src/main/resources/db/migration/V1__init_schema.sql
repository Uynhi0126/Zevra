-- ZEVRA MVP - SQLite schema v1.1 (based on Business Rules v1.1)
-- [Proposed] items are technical proposals, not Business Rules.
-- Run per connection: PRAGMA foreign_keys=ON; PRAGMA journal_mode=WAL; PRAGMA busy_timeout=5000;
-- Time: UTC ISO-8601 TEXT 'YYYY-MM-DDTHH:MM:SSZ'. Working hours: local 'HH:MM'. Money: INTEGER VND.

-- PRAGMA foreign_keys = ON is enforced per connection by DatabaseConfig (Hikari connectionInitSql).

-- ---------------------------------------------------------------- users
CREATE TABLE users (
  id            INTEGER PRIMARY KEY,
  email         TEXT NOT NULL COLLATE NOCASE UNIQUE,                       -- BR-ACC-003
  password_hash TEXT NOT NULL,                                             -- BR-ACC-006
  role          TEXT NOT NULL CHECK (role IN ('CUSTOMER','STAFF','PROVIDER','ADMIN')),
  status        TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','LOCKED','DISABLED')),
  full_name     TEXT NOT NULL,
  phone_number  TEXT,
  avatar_url    TEXT,
  created_at    TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
  updated_at    TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now'))
) STRICT;

-- ---------------------------------------------------------------- categories
CREATE TABLE categories (
  id     INTEGER PRIMARY KEY,
  domain TEXT NOT NULL CHECK (domain IN ('BEAUTY','FOOD_DRINK')),
  name   TEXT NOT NULL UNIQUE
) STRICT;

INSERT INTO categories (domain, name) VALUES
  ('BEAUTY','Hair Salon'), ('BEAUTY','Nail'), ('BEAUTY','Spa / Skincare'), ('BEAUTY','Makeup'),
  ('FOOD_DRINK','Restaurant'), ('FOOD_DRINK','Cafe'), ('FOOD_DRINK','Beverage / Tea'),
  ('FOOD_DRINK','Dessert / Bakery');

-- ---------------------------------------------------------------- businesses
CREATE TABLE businesses (
  id                INTEGER PRIMARY KEY,
  provider_id       INTEGER NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
  category_id       INTEGER NOT NULL REFERENCES categories(id) ON DELETE RESTRICT,
  name              TEXT NOT NULL,
  description       TEXT,
  phone_number      TEXT,
  province_name     TEXT,
  ward_name         TEXT,          -- DEC-07: two-level address
  address_detail    TEXT,
  latitude          REAL CHECK (latitude  BETWEEN -90  AND 90),
  longitude         REAL CHECK (longitude BETWEEN -180 AND 180),
  avatar_url        TEXT,
  status            TEXT NOT NULL DEFAULT 'DRAFT'
                    CHECK (status IN ('DRAFT','PENDING_APPROVAL','APPROVED','REJECTED','SUSPENDED')),
  is_active         INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0,1)),
  is_demo           INTEGER NOT NULL DEFAULT 0 CHECK (is_demo IN (0,1)),
  data_source       TEXT NOT NULL DEFAULT 'INTERNAL'
                    CHECK (data_source IN ('INTERNAL','MOCK','OSM','GOOGLE_MAPS')),   -- [Proposed]
  external_place_id TEXT,
  rating_avg        REAL    NOT NULL DEFAULT 0 CHECK (rating_avg BETWEEN 0 AND 5),    -- [Proposed] cache
  rating_count      INTEGER NOT NULL DEFAULT 0 CHECK (rating_count >= 0),             -- [Proposed] cache
  created_at        TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
  updated_at        TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
  CHECK ((latitude IS NULL) = (longitude IS NULL)),
  CHECK ((data_source IN ('OSM','GOOGLE_MAPS')) OR external_place_id IS NULL),
  -- BR-BUS-006: required info before leaving DRAFT [Proposed field list]
  CHECK (status = 'DRAFT' OR (description IS NOT NULL AND phone_number IS NOT NULL
         AND province_name IS NOT NULL AND ward_name IS NOT NULL AND address_detail IS NOT NULL
         AND latitude IS NOT NULL AND longitude IS NOT NULL AND avatar_url IS NOT NULL))
) STRICT;
CREATE UNIQUE INDEX ux_businesses_external ON businesses(data_source, external_place_id)
  WHERE external_place_id IS NOT NULL;
CREATE INDEX ix_businesses_public ON businesses(status, is_active, category_id);
CREATE INDEX ix_businesses_geo    ON businesses(latitude, longitude);
CREATE INDEX ix_businesses_provider ON businesses(provider_id);

CREATE TABLE business_images (
  id          INTEGER PRIMARY KEY,
  business_id INTEGER NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
  image_url   TEXT NOT NULL,
  sort_order  INTEGER NOT NULL DEFAULT 0
) STRICT;
CREATE INDEX ix_business_images ON business_images(business_id, sort_order);

CREATE TABLE business_hours (                                              -- BR-AVL-011
  id          INTEGER PRIMARY KEY,
  business_id INTEGER NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
  day_of_week INTEGER NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
  open_time   TEXT NOT NULL CHECK ((open_time GLOB '[0-2][0-9]:[0-5][0-9]' AND open_time <= '23:59')),
  close_time  TEXT NOT NULL CHECK ((close_time GLOB '[0-2][0-9]:[0-5][0-9]' AND close_time <= '23:59')),
  CHECK (open_time < close_time),                                          -- DEC-03: no overnight hours
  UNIQUE (business_id, day_of_week)
) STRICT;

-- ---------------------------------------------------------------- Beauty
CREATE TABLE services (
  id               INTEGER PRIMARY KEY,
  business_id      INTEGER NOT NULL REFERENCES businesses(id) ON DELETE RESTRICT,
  name             TEXT NOT NULL,
  description      TEXT,
  price_vnd        INTEGER NOT NULL CHECK (price_vnd > 0),
  duration_minutes INTEGER NOT NULL CHECK (duration_minutes > 0),
  image_url        TEXT,
  is_active        INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0,1)),
  created_at       TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
  updated_at       TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
  UNIQUE (id, business_id)
) STRICT;
CREATE INDEX ix_services_business ON services(business_id, is_active);

CREATE TABLE staff_profiles (
  id          INTEGER PRIMARY KEY,
  user_id     INTEGER NOT NULL UNIQUE REFERENCES users(id) ON DELETE RESTRICT,
  business_id INTEGER NOT NULL REFERENCES businesses(id) ON DELETE RESTRICT,
  is_active   INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0,1)),
  created_at  TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
  updated_at  TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
  UNIQUE (id, business_id)
) STRICT;
CREATE INDEX ix_staff_business ON staff_profiles(business_id, is_active);

CREATE TABLE staff_services (
  staff_id    INTEGER NOT NULL,
  service_id  INTEGER NOT NULL,
  business_id INTEGER NOT NULL,
  PRIMARY KEY (staff_id, service_id),
  FOREIGN KEY (staff_id,   business_id) REFERENCES staff_profiles(id, business_id) ON DELETE CASCADE,
  FOREIGN KEY (service_id, business_id) REFERENCES services(id, business_id)       ON DELETE CASCADE
) STRICT;

CREATE TABLE staff_working_hours (                                         -- BR-AVL-012
  id          INTEGER PRIMARY KEY,
  staff_id    INTEGER NOT NULL REFERENCES staff_profiles(id) ON DELETE CASCADE,
  day_of_week INTEGER NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
  start_time  TEXT NOT NULL CHECK ((start_time GLOB '[0-2][0-9]:[0-5][0-9]' AND start_time <= '23:59')),
  end_time    TEXT NOT NULL CHECK ((end_time GLOB '[0-2][0-9]:[0-5][0-9]' AND end_time <= '23:59')),
  CHECK (start_time < end_time),
  UNIQUE (staff_id, day_of_week)
) STRICT;

-- ---------------------------------------------------------------- Food & Drink
CREATE TABLE dining_areas (
  id          INTEGER PRIMARY KEY,
  business_id INTEGER NOT NULL REFERENCES businesses(id) ON DELETE RESTRICT,
  name        TEXT NOT NULL,
  is_active   INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0,1)),
  UNIQUE (business_id, name),
  UNIQUE (id, business_id)
) STRICT;

CREATE TABLE dining_tables (
  id             INTEGER PRIMARY KEY,
  business_id    INTEGER NOT NULL,
  dining_area_id INTEGER NOT NULL,
  code           TEXT NOT NULL,
  capacity       INTEGER NOT NULL CHECK (capacity > 0),                    -- BR-FD-006
  is_active      INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0,1)),
  UNIQUE (business_id, code),
  UNIQUE (id, business_id),
  UNIQUE (id, dining_area_id),
  FOREIGN KEY (dining_area_id, business_id) REFERENCES dining_areas(id, business_id) ON DELETE RESTRICT
) STRICT;

CREATE TABLE menu_preview_images (
  id          INTEGER PRIMARY KEY,
  business_id INTEGER NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
  image_url   TEXT NOT NULL,
  sort_order  INTEGER NOT NULL DEFAULT 0
) STRICT;

-- ---------------------------------------------------------------- bookings
CREATE TABLE bookings (
  id               INTEGER PRIMARY KEY,
  customer_id      INTEGER NOT NULL REFERENCES users(id)      ON DELETE RESTRICT,
  business_id      INTEGER NOT NULL REFERENCES businesses(id) ON DELETE RESTRICT,
  booking_type     TEXT NOT NULL CHECK (booking_type IN ('BEAUTY','FOOD_DRINK')),
  status           TEXT NOT NULL DEFAULT 'CONFIRMED' CHECK (status IN ('CONFIRMED','COMPLETED','CANCELLED')),
  start_at         TEXT NOT NULL,
  end_at           TEXT NOT NULL,                                          -- computed by Backend (BR-BKG-006)
  duration_minutes INTEGER NOT NULL CHECK (duration_minutes > 0),          -- snapshot
  total_price_vnd  INTEGER CHECK (total_price_vnd IS NULL OR total_price_vnd >= 0),  -- snapshot (Beauty)
  staff_id         INTEGER,
  dining_area_id   INTEGER,
  dining_table_id  INTEGER,
  party_size       INTEGER,
  created_at       TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
  updated_at       TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
  CHECK (start_at < end_at),
  CHECK (strftime('%Y-%m-%dT%H:%M:%SZ', start_at, '+0 seconds') IS start_at),
  CHECK (strftime('%Y-%m-%dT%H:%M:%SZ', end_at, '+0 seconds') IS end_at),
  CHECK (substr(start_at,15,5) IN ('00:00','30:00')),
  CHECK (unixepoch(end_at) - unixepoch(start_at) = duration_minutes * 60),
  CHECK (
    (booking_type = 'BEAUTY' AND staff_id IS NOT NULL AND total_price_vnd IS NOT NULL
       AND dining_area_id IS NULL AND dining_table_id IS NULL AND party_size IS NULL)
    OR
    (booking_type = 'FOOD_DRINK' AND staff_id IS NULL AND total_price_vnd IS NULL
       AND dining_area_id IS NOT NULL AND dining_table_id IS NOT NULL AND party_size IS NOT NULL AND party_size > 0 AND duration_minutes = 90)
  ),
  UNIQUE (id, business_id),
  UNIQUE (id, customer_id, business_id),
  FOREIGN KEY (staff_id,        business_id)    REFERENCES staff_profiles(id, business_id),
  FOREIGN KEY (dining_area_id,  business_id)    REFERENCES dining_areas(id, business_id),
  FOREIGN KEY (dining_table_id, business_id)    REFERENCES dining_tables(id, business_id),
  FOREIGN KEY (dining_table_id, dining_area_id) REFERENCES dining_tables(id, dining_area_id)
) STRICT;
CREATE INDEX ix_bookings_customer ON bookings(customer_id, start_at);
CREATE INDEX ix_bookings_business ON bookings(business_id, start_at);
CREATE INDEX ix_bookings_staff    ON bookings(staff_id, start_at, end_at)        WHERE staff_id IS NOT NULL;
CREATE INDEX ix_bookings_table    ON bookings(dining_table_id, start_at, end_at) WHERE dining_table_id IS NOT NULL;

CREATE TABLE booking_services (
  id                        INTEGER PRIMARY KEY,
  booking_id                INTEGER NOT NULL,
  service_id                INTEGER NOT NULL,
  business_id               INTEGER NOT NULL,
  service_name_snapshot     TEXT    NOT NULL,
  price_vnd_snapshot        INTEGER NOT NULL CHECK (price_vnd_snapshot >= 0),
  duration_minutes_snapshot INTEGER NOT NULL CHECK (duration_minutes_snapshot > 0),
  UNIQUE (booking_id, service_id),
  FOREIGN KEY (booking_id, business_id) REFERENCES bookings(id, business_id) ON DELETE RESTRICT,
  FOREIGN KEY (service_id, business_id) REFERENCES services(id, business_id) ON DELETE RESTRICT
) STRICT;

CREATE TABLE booking_history (
  id            INTEGER PRIMARY KEY,
  booking_id    INTEGER NOT NULL REFERENCES bookings(id) ON DELETE RESTRICT,
  event_type    TEXT NOT NULL CHECK (event_type IN ('STATUS_CHANGE','STAFF_REASSIGN','ADMIN_EXCEPTION')),
  actor_user_id INTEGER NOT NULL REFERENCES users(id),
  actor_role    TEXT NOT NULL CHECK (actor_role IN ('CUSTOMER','STAFF','PROVIDER','ADMIN')),
  old_status    TEXT CHECK (old_status IS NULL OR old_status IN ('CONFIRMED','COMPLETED','CANCELLED')),
  new_status    TEXT CHECK (new_status IS NULL OR new_status IN ('CONFIRMED','COMPLETED','CANCELLED')),
  old_staff_id  INTEGER REFERENCES staff_profiles(id),
  new_staff_id  INTEGER REFERENCES staff_profiles(id),
  reason        TEXT,
  created_at    TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
  CHECK (event_type <> 'STATUS_CHANGE'  OR new_status IS NOT NULL),
  CHECK (event_type <> 'STAFF_REASSIGN' OR (old_staff_id IS NOT NULL AND new_staff_id IS NOT NULL)),
  CHECK (event_type <> 'ADMIN_EXCEPTION' OR (reason IS NOT NULL AND length(trim(reason)) > 0)),   -- BR-AUD-003
  CHECK (NOT (event_type = 'STATUS_CHANGE' AND new_status = 'CANCELLED'
              AND actor_role IN ('PROVIDER','ADMIN')
              AND (reason IS NULL OR length(trim(reason)) = 0)))                                  -- BR-CAN-007
) STRICT;
CREATE INDEX ix_booking_history ON booking_history(booking_id, created_at);

-- ---------------------------------------------------------------- reviews & favorites
CREATE TABLE reviews (
  id          INTEGER PRIMARY KEY,
  booking_id  INTEGER NOT NULL UNIQUE,                                     -- BR-REV-002
  customer_id INTEGER NOT NULL,
  business_id INTEGER NOT NULL,
  rating      INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 5),
  comment     TEXT,                                                        -- DEC-05: optional
  created_at  TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
  FOREIGN KEY (booking_id, customer_id, business_id)
    REFERENCES bookings(id, customer_id, business_id) ON DELETE RESTRICT
) STRICT;
CREATE INDEX ix_reviews_business ON reviews(business_id, created_at);

CREATE TABLE favorites (
  customer_id INTEGER NOT NULL REFERENCES users(id)      ON DELETE CASCADE,
  business_id INTEGER NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
  created_at  TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
  PRIMARY KEY (customer_id, business_id)                                   -- BR-FAV-002
) STRICT;
CREATE INDEX ix_favorites_business ON favorites(business_id);

-- ================================================================ TRIGGERS
-- Double-booking guard. Blocking statuses: CONFIRMED + COMPLETED DEC-04.
-- Overlap rule BR-AVL-010: existing_start < new_end AND existing_end > new_start.

CREATE TRIGGER trg_bk_staff_overlap_ins BEFORE INSERT ON bookings
WHEN NEW.staff_id IS NOT NULL AND NEW.status IN ('CONFIRMED','COMPLETED')
BEGIN
  SELECT RAISE(ABORT, 'STAFF_DOUBLE_BOOKING')
  WHERE EXISTS (SELECT 1 FROM bookings b
                WHERE b.staff_id = NEW.staff_id AND b.status IN ('CONFIRMED','COMPLETED')
                  AND b.start_at < NEW.end_at AND b.end_at > NEW.start_at);
END;

CREATE TRIGGER trg_bk_staff_overlap_upd BEFORE UPDATE OF staff_id, start_at, end_at, status ON bookings
WHEN NEW.staff_id IS NOT NULL AND NEW.status IN ('CONFIRMED','COMPLETED')
BEGIN
  SELECT RAISE(ABORT, 'STAFF_DOUBLE_BOOKING')
  WHERE EXISTS (SELECT 1 FROM bookings b
                WHERE b.id <> NEW.id AND b.staff_id = NEW.staff_id
                  AND b.status IN ('CONFIRMED','COMPLETED')
                  AND b.start_at < NEW.end_at AND b.end_at > NEW.start_at);
END;

CREATE TRIGGER trg_bk_table_overlap_ins BEFORE INSERT ON bookings
WHEN NEW.dining_table_id IS NOT NULL AND NEW.status IN ('CONFIRMED','COMPLETED')
BEGIN
  SELECT RAISE(ABORT, 'TABLE_DOUBLE_BOOKING')
  WHERE EXISTS (SELECT 1 FROM bookings b
                WHERE b.dining_table_id = NEW.dining_table_id AND b.status IN ('CONFIRMED','COMPLETED')
                  AND b.start_at < NEW.end_at AND b.end_at > NEW.start_at);
END;

CREATE TRIGGER trg_bk_table_overlap_upd BEFORE UPDATE OF dining_table_id, start_at, end_at, status ON bookings
WHEN NEW.dining_table_id IS NOT NULL AND NEW.status IN ('CONFIRMED','COMPLETED')
BEGIN
  SELECT RAISE(ABORT, 'TABLE_DOUBLE_BOOKING')
  WHERE EXISTS (SELECT 1 FROM bookings b
                WHERE b.id <> NEW.id AND b.dining_table_id = NEW.dining_table_id
                  AND b.status IN ('CONFIRMED','COMPLETED')
                  AND b.start_at < NEW.end_at AND b.end_at > NEW.start_at);
END;

-- Table capacity >= party size (BR-FD-007)
CREATE TRIGGER trg_bk_table_capacity BEFORE INSERT ON bookings
WHEN NEW.dining_table_id IS NOT NULL
BEGIN
  SELECT RAISE(ABORT, 'TABLE_CAPACITY_EXCEEDED')
  WHERE (SELECT capacity FROM dining_tables WHERE id = NEW.dining_table_id) < NEW.party_size;
END;

-- Business domain must match booking type
CREATE TRIGGER trg_bk_domain BEFORE INSERT ON bookings
BEGIN
  SELECT RAISE(ABORT, 'BOOKING_TYPE_MISMATCH')
  WHERE NOT EXISTS (SELECT 1 FROM businesses b JOIN categories c ON c.id = b.category_id
                    WHERE b.id = NEW.business_id
                      AND c.domain = CASE NEW.booking_type WHEN 'BEAUTY' THEN 'BEAUTY' ELSE 'FOOD_DRINK' END);
END;

-- Service only for Beauty businesses (BR-SRV-001, BR-SRV-009)
CREATE TRIGGER trg_services_beauty_only BEFORE INSERT ON services
BEGIN
  SELECT RAISE(ABORT, 'SERVICE_REQUIRES_BEAUTY_BUSINESS')
  WHERE NOT EXISTS (SELECT 1 FROM businesses b JOIN categories c ON c.id = b.category_id
                    WHERE b.id = NEW.business_id AND c.domain = 'BEAUTY');
END;

-- Dining areas only for Food & Drink businesses
CREATE TRIGGER trg_dining_areas_fd_only BEFORE INSERT ON dining_areas
BEGIN
  SELECT RAISE(ABORT, 'DINING_REQUIRES_FOOD_DRINK_BUSINESS')
  WHERE NOT EXISTS (SELECT 1 FROM businesses b JOIN categories c ON c.id = b.category_id
                    WHERE b.id = NEW.business_id AND c.domain = 'FOOD_DRINK');
END;

-- Staff must be qualified for each service in the booking (BR-STF-006, BR-BEA-005)
CREATE TRIGGER trg_booking_services_staff_qualified BEFORE INSERT ON booking_services
BEGIN
  SELECT RAISE(ABORT, 'STAFF_NOT_QUALIFIED')
  WHERE NOT EXISTS (SELECT 1 FROM bookings bk
                    JOIN staff_services ss ON ss.staff_id = bk.staff_id AND ss.service_id = NEW.service_id
                    WHERE bk.id = NEW.booking_id);
END;

-- Snapshots are immutable (BR-BKG-030)
CREATE TRIGGER trg_booking_services_immutable BEFORE UPDATE ON booking_services
BEGIN SELECT RAISE(ABORT, 'SNAPSHOT_IMMUTABLE'); END;

-- Append-only history
CREATE TRIGGER trg_history_no_update BEFORE UPDATE ON booking_history
BEGIN SELECT RAISE(ABORT, 'HISTORY_APPEND_ONLY'); END;
CREATE TRIGGER trg_history_no_delete BEFORE DELETE ON booking_history
BEGIN SELECT RAISE(ABORT, 'HISTORY_APPEND_ONLY'); END;

-- No physical delete of bookings (BR-DAT-008)
CREATE TRIGGER trg_bookings_no_delete BEFORE DELETE ON bookings
BEGIN SELECT RAISE(ABORT, 'BOOKING_NO_PHYSICAL_DELETE'); END;

-- Review only after COMPLETED (BR-REV-001) + rating cache [Proposed]
CREATE TRIGGER trg_reviews_completed_only BEFORE INSERT ON reviews
BEGIN
  SELECT RAISE(ABORT, 'BOOKING_NOT_COMPLETED')
  WHERE NOT EXISTS (SELECT 1 FROM bookings WHERE id = NEW.booking_id AND status = 'COMPLETED');
END;

CREATE TRIGGER trg_reviews_rating_cache AFTER INSERT ON reviews
BEGIN
  UPDATE businesses
     SET rating_count = (SELECT COUNT(*)    FROM reviews WHERE business_id = NEW.business_id),
         rating_avg   = (SELECT AVG(rating) FROM reviews WHERE business_id = NEW.business_id)
   WHERE id = NEW.business_id;
END;

-- Not enforced in DB (Backend): role per FK user, 2h cancel limit, 30-day window, business/staff hours,
-- status flow incl. Admin exception, "no complete before start", availability search.

CREATE TRIGGER trg_bk_table_capacity_upd BEFORE UPDATE OF party_size, dining_table_id ON bookings
WHEN NEW.dining_table_id IS NOT NULL
BEGIN
  SELECT RAISE(ABORT, 'TABLE_CAPACITY_EXCEEDED')
  WHERE (SELECT capacity FROM dining_tables WHERE id = NEW.dining_table_id) < NEW.party_size;
END;

CREATE TRIGGER trg_bk_domain_upd BEFORE UPDATE OF booking_type, business_id ON bookings
BEGIN
  SELECT RAISE(ABORT, 'BOOKING_TYPE_MISMATCH')
  WHERE NOT EXISTS (SELECT 1 FROM businesses b JOIN categories c ON c.id = b.category_id
                    WHERE b.id = NEW.business_id
                      AND c.domain = CASE NEW.booking_type WHEN 'BEAUTY' THEN 'BEAUTY' ELSE 'FOOD_DRINK' END);
END;

CREATE TRIGGER trg_services_beauty_only_upd BEFORE UPDATE OF business_id ON services
BEGIN
  SELECT RAISE(ABORT, 'SERVICE_REQUIRES_BEAUTY_BUSINESS')
  WHERE NOT EXISTS (SELECT 1 FROM businesses b JOIN categories c ON c.id = b.category_id
                    WHERE b.id = NEW.business_id AND c.domain = 'BEAUTY');
END;

CREATE TRIGGER trg_dining_areas_fd_only_upd BEFORE UPDATE OF business_id ON dining_areas
BEGIN
  SELECT RAISE(ABORT, 'DINING_REQUIRES_FOOD_DRINK_BUSINESS')
  WHERE NOT EXISTS (SELECT 1 FROM businesses b JOIN categories c ON c.id = b.category_id
                    WHERE b.id = NEW.business_id AND c.domain = 'FOOD_DRINK');
END;

CREATE TRIGGER trg_menu_preview_images_insert BEFORE INSERT ON menu_preview_images BEGIN SELECT RAISE(ABORT,'DOMAIN_MISMATCH') WHERE NOT EXISTS (SELECT 1 FROM businesses b JOIN categories c ON c.id=b.category_id WHERE b.id=NEW.business_id AND c.domain='FOOD_DRINK'); END;

CREATE TRIGGER trg_menu_preview_images_update BEFORE UPDATE ON menu_preview_images BEGIN SELECT RAISE(ABORT,'DOMAIN_MISMATCH') WHERE NOT EXISTS (SELECT 1 FROM businesses b JOIN categories c ON c.id=b.category_id WHERE b.id=NEW.business_id AND c.domain='FOOD_DRINK'); END;

CREATE TRIGGER trg_staff_working_hours_insert BEFORE INSERT ON staff_working_hours BEGIN SELECT RAISE(ABORT,'DOMAIN_MISMATCH') WHERE NOT EXISTS (SELECT 1 FROM businesses b JOIN categories c ON c.id=b.category_id WHERE b.id=(SELECT business_id FROM staff_profiles WHERE id=NEW.staff_id) AND c.domain='BEAUTY'); END;

CREATE TRIGGER trg_staff_working_hours_update BEFORE UPDATE ON staff_working_hours BEGIN SELECT RAISE(ABORT,'DOMAIN_MISMATCH') WHERE NOT EXISTS (SELECT 1 FROM businesses b JOIN categories c ON c.id=b.category_id WHERE b.id=(SELECT business_id FROM staff_profiles WHERE id=NEW.staff_id) AND c.domain='BEAUTY'); END;

CREATE TRIGGER trg_booking_services_no_delete BEFORE DELETE ON booking_services BEGIN SELECT RAISE(ABORT,'IMMUTABLE_RECORD'); END;

CREATE TRIGGER trg_reviews_no_update BEFORE UPDATE ON reviews BEGIN SELECT RAISE(ABORT,'IMMUTABLE_RECORD'); END;

CREATE TRIGGER trg_reviews_no_delete BEFORE DELETE ON reviews BEGIN SELECT RAISE(ABORT,'IMMUTABLE_RECORD'); END;

-- Domain is fixed once dependent operational data exists.
CREATE TRIGGER trg_business_domain_guard BEFORE UPDATE OF category_id ON businesses
WHEN (SELECT domain FROM categories WHERE id=OLD.category_id) <> (SELECT domain FROM categories WHERE id=NEW.category_id)
BEGIN
 SELECT RAISE(ABORT,'BUSINESS_DOMAIN_IMMUTABLE') WHERE
 EXISTS(SELECT 1 FROM services WHERE business_id=OLD.id) OR
 EXISTS(SELECT 1 FROM staff_profiles WHERE business_id=OLD.id) OR
 EXISTS(SELECT 1 FROM dining_areas WHERE business_id=OLD.id) OR
 EXISTS(SELECT 1 FROM menu_preview_images WHERE business_id=OLD.id) OR
 EXISTS(SELECT 1 FROM bookings WHERE business_id=OLD.id);
END;
CREATE TRIGGER trg_category_domain_guard BEFORE UPDATE OF domain ON categories
WHEN OLD.domain <> NEW.domain
BEGIN SELECT RAISE(ABORT,'CATEGORY_DOMAIN_IMMUTABLE'); END;
CREATE TRIGGER trg_booking_fixed_fields BEFORE UPDATE ON bookings
WHEN NEW.id IS NOT OLD.id OR NEW.customer_id IS NOT OLD.customer_id OR NEW.business_id IS NOT OLD.business_id OR NEW.booking_type IS NOT OLD.booking_type OR NEW.start_at IS NOT OLD.start_at OR NEW.end_at IS NOT OLD.end_at OR NEW.duration_minutes IS NOT OLD.duration_minutes OR NEW.total_price_vnd IS NOT OLD.total_price_vnd OR NEW.dining_area_id IS NOT OLD.dining_area_id OR NEW.dining_table_id IS NOT OLD.dining_table_id OR NEW.party_size IS NOT OLD.party_size
BEGIN SELECT RAISE(ABORT,'BOOKING_FIXED_FIELDS'); END;
CREATE TRIGGER trg_reassign_qualified BEFORE UPDATE OF staff_id ON bookings
WHEN NEW.staff_id IS NOT OLD.staff_id
BEGIN
 SELECT RAISE(ABORT,'STAFF_NOT_QUALIFIED') WHERE OLD.status <> 'CONFIRMED' OR EXISTS(SELECT 1 FROM booking_services bs WHERE bs.booking_id=OLD.id AND NOT EXISTS(SELECT 1 FROM staff_services ss WHERE ss.staff_id=NEW.staff_id AND ss.service_id=bs.service_id));
END;
-- Initial STATUS_CHANGE history seals the service list. Backend must insert it last.
CREATE TRIGGER trg_snapshot_sealed BEFORE INSERT ON booking_services
WHEN EXISTS(SELECT 1 FROM booking_history WHERE booking_id=NEW.booking_id AND event_type='STATUS_CHANGE')
BEGIN SELECT RAISE(ABORT,'SNAPSHOT_SEALED'); END;
CREATE TRIGGER trg_initial_history_validate BEFORE INSERT ON booking_history
WHEN NEW.event_type='STATUS_CHANGE' AND NEW.old_status IS NULL
BEGIN
 SELECT RAISE(ABORT,'INVALID_INITIAL_HISTORY') WHERE NEW.new_status <> 'CONFIRMED' OR EXISTS(SELECT 1 FROM booking_history WHERE booking_id=NEW.booking_id) OR NOT EXISTS(SELECT 1 FROM bookings b WHERE b.id=NEW.booking_id AND b.status='CONFIRMED' AND b.customer_id=NEW.actor_user_id AND NEW.actor_role='CUSTOMER' AND (b.booking_type='FOOD_DRINK' OR (EXISTS(SELECT 1 FROM booking_services WHERE booking_id=b.id) AND b.duration_minutes=(SELECT SUM(duration_minutes_snapshot) FROM booking_services WHERE booking_id=b.id) AND b.total_price_vnd=(SELECT SUM(price_vnd_snapshot) FROM booking_services WHERE booking_id=b.id))));
END;
