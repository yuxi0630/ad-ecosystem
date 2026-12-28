CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    nickname VARCHAR(80) NOT NULL,
    role VARCHAR(16) NOT NULL CHECK (role IN ('CONSUMER','MERCHANT'))
);
ALTER TABLE users ADD COLUMN IF NOT EXISTS ad_subject UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE users ADD COLUMN IF NOT EXISTS registration_channel VARCHAR(5) CHECK (registration_channel IN ('email','phone'));
ALTER TABLE users ADD COLUMN IF NOT EXISTS registration_recipient VARCHAR(254);
CREATE UNIQUE INDEX IF NOT EXISTS users_registration_contact_idx ON users(registration_channel,registration_recipient);
ALTER TABLE users ADD COLUMN IF NOT EXISTS registration_contact_published BOOLEAN NOT NULL DEFAULT false;
CREATE INDEX IF NOT EXISTS users_pending_ad_contact_idx ON users(id)
    WHERE registration_recipient IS NOT NULL AND NOT registration_contact_published;
CREATE TABLE IF NOT EXISTS merchants (
    user_id BIGINT PRIMARY KEY REFERENCES users(id),
    platform_site_id UUID UNIQUE
);
CREATE TABLE IF NOT EXISTS categories (
    name VARCHAR(60) PRIMARY KEY
);
CREATE TABLE IF NOT EXISTS tags (
    name VARCHAR(60) PRIMARY KEY
);
CREATE TABLE IF NOT EXISTS products (
    id BIGSERIAL PRIMARY KEY,
    merchant_id BIGINT NOT NULL REFERENCES merchants(user_id),
    name VARCHAR(160) NOT NULL,
    price NUMERIC(16,2) NOT NULL CHECK (price >= 0),
    category VARCHAR(60) NOT NULL REFERENCES categories(name),
    description TEXT NOT NULL,
    image_url VARCHAR(1000) NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('ON_SHELF','OFF_SHELF','DELETED')),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS products_status_category_idx ON products(status, category, id);
CREATE INDEX IF NOT EXISTS products_owner_idx ON products(merchant_id, id);
CREATE TABLE IF NOT EXISTS product_tags (
    product_id BIGINT REFERENCES products(id),
    tag VARCHAR(60) REFERENCES tags(name),
    PRIMARY KEY (product_id, tag)
);

INSERT INTO categories(name) VALUES ('数码'), ('出行'), ('家居'), ('运动') ON CONFLICT DO NOTHING;
INSERT INTO tags(name) VALUES ('设计'), ('日常'), ('轻量'), ('无线') ON CONFLICT DO NOTHING;


ALTER TABLE products ADD COLUMN IF NOT EXISTS synced_version TIMESTAMPTZ;
ALTER TABLE products ADD COLUMN IF NOT EXISTS catalog_sync_revision SMALLINT NOT NULL DEFAULT 0;
ALTER TABLE products ADD COLUMN IF NOT EXISTS synced_target VARCHAR(100);

-- PostgreSQL delivers NOTIFY only after commit. Sync bookkeeping does not emit events.
-- Use a SQL string body so Spring's startup script parser keeps internal semicolons together.
CREATE OR REPLACE FUNCTION notify_catalog_product_change() RETURNS trigger AS '
BEGIN
    IF TG_OP = ''INSERT'' THEN
        PERFORM pg_notify(''ecommerce_catalog_changed'', '''');
    ELSIF ROW(NEW.name,NEW.price,NEW.category,NEW.description,NEW.image_url,NEW.status,NEW.merchant_id,NEW.updated_at)
        IS DISTINCT FROM ROW(OLD.name,OLD.price,OLD.category,OLD.description,OLD.image_url,OLD.status,OLD.merchant_id,OLD.updated_at) THEN
        NEW.updated_at := GREATEST(clock_timestamp(),OLD.updated_at + interval ''1 microsecond'');
        PERFORM pg_notify(''ecommerce_catalog_changed'', '''');
    END IF;
    RETURN NEW;
END;
' LANGUAGE plpgsql;
DROP TRIGGER IF EXISTS catalog_product_changed ON products;
CREATE TRIGGER catalog_product_changed BEFORE INSERT OR UPDATE ON products
FOR EACH ROW EXECUTE FUNCTION notify_catalog_product_change();

CREATE OR REPLACE FUNCTION notify_catalog_tag_change() RETURNS trigger AS '
BEGIN
    IF TG_OP <> ''INSERT'' THEN
        UPDATE products SET updated_at=GREATEST(clock_timestamp(),updated_at+interval ''1 microsecond'') WHERE id=OLD.product_id;
    END IF;
    IF TG_OP <> ''DELETE'' THEN
        UPDATE products SET updated_at=GREATEST(clock_timestamp(),updated_at+interval ''1 microsecond'') WHERE id=NEW.product_id;
    END IF;
    RETURN NULL;
END;
' LANGUAGE plpgsql;
DROP TRIGGER IF EXISTS catalog_tag_changed ON product_tags;
CREATE TRIGGER catalog_tag_changed AFTER INSERT OR UPDATE OR DELETE ON product_tags
FOR EACH ROW EXECUTE FUNCTION notify_catalog_tag_change();
CREATE TABLE IF NOT EXISTS ad_submissions (
    id UUID PRIMARY KEY,
    merchant_id BIGINT NOT NULL REFERENCES merchants(user_id),
    product_id BIGINT NOT NULL REFERENCES products(id),
    title VARCHAR(160) NOT NULL,
    total_budget NUMERIC(14,2) NOT NULL CHECK(total_budget>0),
    platform_ad_id BIGINT NOT NULL UNIQUE,
    audit_status VARCHAR(16) NOT NULL CHECK(audit_status IN ('DRAFT','PENDING','APPROVED','REJECTED')),
    reason VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS ad_submissions_owner_idx ON ad_submissions(merchant_id, created_at DESC);
ALTER TABLE ad_submissions DROP CONSTRAINT IF EXISTS ad_submissions_audit_status_check, ADD CONSTRAINT ad_submissions_audit_status_check
    CHECK(audit_status IN ('DRAFT','PENDING','APPROVED','REJECTED','WITHDRAWN','DELETED'));
CREATE TABLE IF NOT EXISTS visitors (
    id UUID PRIMARY KEY,
    consent VARCHAR(8) NOT NULL CHECK(consent IN ('granted','denied')),
    synced BOOLEAN NOT NULL DEFAULT false,
    pending_revoke BOOLEAN NOT NULL DEFAULT false,
    sync_state UUID,
    return_path VARCHAR(2048),
    state_expiry TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS browse_records (
    event_id UUID PRIMARY KEY,
    visitor_id UUID NOT NULL REFERENCES visitors(id),
    product_id BIGINT NOT NULL REFERENCES products(id),
    occurred_at TIMESTAMPTZ NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    reported_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS browse_pending_idx ON browse_records(occurred_at) WHERE reported_at IS NULL;

-- Display-only shop catalog. Stable seed keys preserve existing products, edits and shelf status.
ALTER TABLE users ADD COLUMN IF NOT EXISTS login_enabled BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE products ADD COLUMN IF NOT EXISTS seed_key VARCHAR(32);
ALTER TABLE products ADD COLUMN IF NOT EXISTS source_url VARCHAR(1000);
ALTER TABLE products ADD COLUMN IF NOT EXISTS photo_credit VARCHAR(200);
ALTER TABLE products ADD COLUMN IF NOT EXISTS photo_source_url VARCHAR(1000);
ALTER TABLE products ADD COLUMN IF NOT EXISTS photo_license_url VARCHAR(1000);
ALTER TABLE products ADD COLUMN IF NOT EXISTS editorial_revision SMALLINT NOT NULL DEFAULT 0;

ALTER TABLE browse_records ADD COLUMN IF NOT EXISTS account_subject UUID;
CREATE TABLE IF NOT EXISTS product_merchandising (
    product_id BIGINT PRIMARY KEY REFERENCES products(id) ON DELETE CASCADE,
    brand TEXT NOT NULL, shop_name TEXT NOT NULL,
    list_price NUMERIC(16,2) NOT NULL CHECK (list_price >= 0),
    sales_count INTEGER NOT NULL CHECK (sales_count >= 0),
    stock INTEGER NOT NULL CHECK (stock >= 0),
    specifications TEXT[] NOT NULL
);
CREATE TABLE IF NOT EXISTS product_reviews (
    product_id BIGINT REFERENCES products(id) ON DELETE CASCADE,
    review_no SMALLINT,
    nickname TEXT NOT NULL,
    rating SMALLINT NOT NULL CHECK (rating BETWEEN 1 AND 5),
    body TEXT NOT NULL,
    published_at DATE NOT NULL,
    PRIMARY KEY (product_id, review_no)
);
CREATE UNIQUE INDEX IF NOT EXISTS products_seed_key_idx ON products(seed_key);

INSERT INTO users(username,password_hash,nickname,role,login_enabled)
VALUES ('@qiwu-catalog','!disabled','栖物设计商店','MERCHANT',false)
ON CONFLICT (username) DO NOTHING;
INSERT INTO merchants(user_id)
SELECT id FROM users WHERE username='@qiwu-catalog' AND NOT login_enabled
ON CONFLICT (user_id) DO NOTHING;

INSERT INTO tags(name) VALUES
('主动降噪'),('通勤'),('阅读'),('手冲'),('透气'),('陶瓷'),('收纳')
ON CONFLICT (name) DO NOTHING;

WITH catalog(seed_key, name, price, category, description, image_url, tags) AS (
    VALUES
      ('qiwu-headphones','静听 · 无线降噪耳机',399.00,'数码',
       '深灰色头戴式耳机，软质耳垫包覆耳廓，支持无线连接与主动降噪。通勤时可开启降噪，办公时可切换通透模式；包装含充电线和收纳袋。',
       '/visuals/headphones-photo.jpg', ARRAY['无线','主动降噪','通勤']),
      ('qiwu-backpack','远行 · 轻量通勤双肩包',259.00,'出行',
       '橄榄石色哑光帆布，约 16 升容量。主仓带独立电脑夹层，可放常见 14 英寸笔记本；侧袋可收纳水杯或折叠伞。',
       '/visuals/backpack-photo.jpg', ARRAY['轻量','通勤','收纳']),
      ('qiwu-lamp','留白 · 调光桌面阅读灯',189.00,'家居',
       '雾绿色金属灯罩，灯头角度可调，支持三档亮度。底座适合放在小书桌或床头柜上，随灯附电源线。',
       '/visuals/lamp-photo.jpg', ARRAY['阅读','设计','日常']),
      ('qiwu-sneakers','漫步 · 透气日常运动鞋',329.00,'运动',
       '米白网面搭配灰色绒面拼接，鞋底采用带纹路的橡胶。偏日常步行和通勤场景，挑选尺码时可按平时运动鞋尺码参考。',
       '/visuals/sneaker-photo.jpg', ARRAY['轻量','透气','日常']),
      ('qiwu-mug','日常 · 260 mL 陶瓷咖啡杯',89.00,'家居',
       '暖白釉面带细竖纹，宽杯把便于持握。约 260 毫升容量，适合一杯手冲或加奶咖啡，建议用柔软海绵手洗。',
       '/visuals/cup-photo.jpg', ARRAY['手冲','陶瓷','日常'])
), inserted AS (
    INSERT INTO products(merchant_id,name,price,category,description,image_url,status,seed_key)
    SELECT u.id,c.name,c.price,c.category,c.description,c.image_url,'ON_SHELF',c.seed_key
    FROM catalog c CROSS JOIN users u
    WHERE u.username='@qiwu-catalog' AND NOT u.login_enabled
    ON CONFLICT (seed_key) DO NOTHING
    RETURNING id, seed_key
)
INSERT INTO product_tags(product_id,tag)
SELECT i.id, tag FROM inserted i JOIN catalog c USING(seed_key) CROSS JOIN unnest(c.tags) AS tag;

CREATE TABLE IF NOT EXISTS website_administrators (
    user_id BIGINT PRIMARY KEY REFERENCES users(id),
    granted_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS publisher_authorization_grants (
    code UUID PRIMARY KEY,
    request_id UUID NOT NULL UNIQUE,
    username VARCHAR(64) NOT NULL,
    origin VARCHAR(500) NOT NULL,
    approved BOOLEAN NOT NULL,
    administrator_id BIGINT NOT NULL REFERENCES users(id),
    expires_at TIMESTAMPTZ NOT NULL DEFAULT now()+interval '2 minutes'
);

ALTER TABLE publisher_authorization_grants ADD COLUMN IF NOT EXISTS connection_token VARCHAR(36);
ALTER TABLE publisher_authorization_grants ADD COLUMN IF NOT EXISTS full_access BOOLEAN NOT NULL DEFAULT false;
CREATE TABLE IF NOT EXISTS media_registration_consents (
 request_id UUID PRIMARY KEY,connection_token VARCHAR(36) NOT NULL,
 administrator_id BIGINT NOT NULL REFERENCES users(id),authorized_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE media_registration_consents ADD COLUMN IF NOT EXISTS credential_version TIMESTAMPTZ;

-- Consent version zero denotes the former automatic opt-in; ask for an explicit choice after upgrade.
ALTER TABLE visitors ADD COLUMN IF NOT EXISTS consent_version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE visitors ADD COLUMN IF NOT EXISTS reported_version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE visitors ADD COLUMN IF NOT EXISTS consent_account UUID;
ALTER TABLE browse_records ADD COLUMN IF NOT EXISTS consent_version BIGINT NOT NULL DEFAULT 0;

UPDATE visitors SET consent='denied',consent_version=1,synced=false WHERE pending_revoke AND consent_version=0;
CREATE INDEX IF NOT EXISTS visitors_consent_pending_idx ON visitors(pending_revoke DESC,id) WHERE consent_version>reported_version;

-- Registered users keep the existing default authorization; new registrations must explicitly submit the checkbox.
ALTER TABLE users ADD COLUMN IF NOT EXISTS advertising_allowed BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE users ADD COLUMN IF NOT EXISTS advertising_version BIGINT NOT NULL DEFAULT 1;

ALTER TABLE browse_records ADD COLUMN IF NOT EXISTS account_consent_version BIGINT NOT NULL DEFAULT 0;

-- Account-owned favorites; repeat saves reuse the original interest event.
CREATE TABLE IF NOT EXISTS product_favorites (
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    active BOOLEAN NOT NULL DEFAULT true,
    saved_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    event_id UUID NOT NULL UNIQUE,
    account_subject UUID,
    consent_version BIGINT NOT NULL DEFAULT 0,
    attempts INTEGER NOT NULL DEFAULT 0,
    reported_at TIMESTAMPTZ,
    PRIMARY KEY(user_id,product_id)
);
CREATE INDEX IF NOT EXISTS product_favorites_pending_idx ON product_favorites(created_at) WHERE reported_at IS NULL AND account_subject IS NOT NULL;
ALTER TABLE product_favorites ADD COLUMN IF NOT EXISTS state_version BIGINT NOT NULL DEFAULT 1;
ALTER TABLE product_favorites ADD COLUMN IF NOT EXISTS reported_version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE product_favorites ADD COLUMN IF NOT EXISTS next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now();
ALTER TABLE product_favorites ADD COLUMN IF NOT EXISTS interest_active BOOLEAN NOT NULL DEFAULT true;
UPDATE product_favorites SET interest_active=false WHERE NOT active OR account_subject IS NULL;
CREATE INDEX IF NOT EXISTS product_favorites_state_pending_idx ON product_favorites(next_attempt_at) WHERE reported_version<state_version AND account_subject IS NOT NULL;

-- Persistent login lockout and password-change session revocation.
ALTER TABLE users ADD COLUMN IF NOT EXISTS security_version BIGINT NOT NULL DEFAULT 0;
CREATE TABLE IF NOT EXISTS login_attempts (
 username VARCHAR(64) PRIMARY KEY,failures INTEGER NOT NULL DEFAULT 0 CHECK(failures>=0),
 locked_until TIMESTAMPTZ,last_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS login_attempts_expiry_idx ON login_attempts(last_attempt_at);
