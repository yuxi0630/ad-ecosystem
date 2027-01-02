CREATE TABLE IF NOT EXISTS accounts (
 id BIGSERIAL PRIMARY KEY, username VARCHAR(64) NOT NULL UNIQUE, password_hash VARCHAR(100) NOT NULL,
 role VARCHAR(20) NOT NULL CHECK(role IN ('ADMIN','ADVERTISER','PUBLISHER')),
 status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK(status IN ('ACTIVE','DISABLED')), created_at TIMESTAMPTZ NOT NULL DEFAULT now());
CREATE TABLE IF NOT EXISTS members (
 id BIGSERIAL PRIMARY KEY, account_id BIGINT NOT NULL UNIQUE REFERENCES accounts(id),
 member_name VARCHAR(160) NOT NULL,
 website_name VARCHAR(160) NOT NULL, website_url VARCHAR(500) NOT NULL,
 review_status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK(review_status IN ('PENDING','APPROVED','REJECTED')),
 status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK(status IN ('ACTIVE','DISABLED')),
 rejection_reason VARCHAR(1000), reviewed_by BIGINT REFERENCES accounts(id), reviewed_at TIMESTAMPTZ,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 CHECK(review_status <> 'REJECTED' OR length(trim(rejection_reason))>0));
-- Allow existing databases to accept applications without the retired contact fields.
DO '
BEGIN
 IF EXISTS (SELECT 1 FROM pg_attribute WHERE attrelid = ''members''::regclass AND attname = ''contact_name'' AND attnotnull AND NOT attisdropped) THEN
  ALTER TABLE members ALTER COLUMN contact_name DROP NOT NULL;
 END IF;
 IF EXISTS (SELECT 1 FROM pg_attribute WHERE attrelid = ''members''::regclass AND attname = ''contact_info'' AND attnotnull AND NOT attisdropped) THEN
  ALTER TABLE members ALTER COLUMN contact_info DROP NOT NULL;
 END IF;
END;
';
-- Consolidate legacy membership roles while preserving the account role.
DO '
BEGIN
 IF EXISTS (SELECT 1 FROM pg_attribute WHERE attrelid=''members''::regclass AND attname=''member_type'' AND NOT attisdropped) THEN
  LOCK TABLE accounts IN SHARE ROW EXCLUSIVE MODE;
  IF EXISTS (SELECT 1 FROM pg_attribute WHERE attrelid=''members''::regclass AND attname=''member_type'' AND NOT attisdropped) THEN
   LOCK TABLE members IN ACCESS EXCLUSIVE MODE;
   IF EXISTS (SELECT 1 FROM members m JOIN accounts a ON a.id=m.account_id WHERE m.member_type IS DISTINCT FROM a.role) THEN
    RAISE EXCEPTION ''Reconcile member and account roles before upgrading'';
   END IF;
   ALTER TABLE members DROP COLUMN member_type;
  END IF;
 END IF;
END;
';
CREATE INDEX IF NOT EXISTS members_review_status_idx ON members(review_status);
CREATE INDEX IF NOT EXISTS members_name_idx ON members(member_name);
CREATE TABLE IF NOT EXISTS member_reviews (
 id BIGSERIAL PRIMARY KEY, member_id BIGINT NOT NULL REFERENCES members(id), reviewer_id BIGINT NOT NULL REFERENCES accounts(id),
 result VARCHAR(20) NOT NULL CHECK(result IN ('APPROVED','REJECTED')), reason VARCHAR(1000), created_at TIMESTAMPTZ NOT NULL DEFAULT now());
CREATE TABLE IF NOT EXISTS site_credentials (
 id BIGSERIAL PRIMARY KEY, member_id BIGINT NOT NULL UNIQUE REFERENCES members(id), site_id UUID NOT NULL UNIQUE,
 api_key VARCHAR(100) NOT NULL UNIQUE, secret_ciphertext TEXT NOT NULL, status VARCHAR(20) NOT NULL CHECK(status IN ('ACTIVE','DISABLED')),
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now());

CREATE TABLE IF NOT EXISTS merchant_connection_codes (
 code UUID PRIMARY KEY,
 member_id BIGINT NOT NULL REFERENCES members(id),
 api_key VARCHAR(100) NOT NULL,
 callback VARCHAR(600) NOT NULL,
 challenge VARCHAR(43) NOT NULL,
 expires_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX IF NOT EXISTS merchant_connection_expiry_idx ON merchant_connection_codes(expires_at);

CREATE TABLE IF NOT EXISTS operation_logs (
    id BIGSERIAL PRIMARY KEY,
    operator_id BIGINT REFERENCES accounts(id),
    operator_role VARCHAR(32) NOT NULL CHECK (operator_role IN ('ADMIN','ADVERTISER','PUBLISHER','SYSTEM')),
    module VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL,
    target_id VARCHAR(128),
    description TEXT NOT NULL DEFAULT '',
    result VARCHAR(16) NOT NULL CHECK (result IN ('SUCCESS','FAILURE')),
    trace_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS operation_logs_time_idx ON operation_logs(created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS operation_logs_operator_idx ON operation_logs(operator_id, created_at DESC);
CREATE INDEX IF NOT EXISTS operation_logs_module_idx ON operation_logs(module, created_at DESC);
CREATE INDEX IF NOT EXISTS operation_logs_trace_idx ON operation_logs(trace_id);

CREATE TABLE IF NOT EXISTS site_request_nonces (
    site_id UUID NOT NULL REFERENCES site_credentials(site_id),
    nonce UUID NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (site_id, nonce)
);
CREATE INDEX IF NOT EXISTS site_request_nonce_expiry_idx ON site_request_nonces(expires_at);

CREATE TABLE IF NOT EXISTS site_products (
    site_id UUID NOT NULL REFERENCES site_credentials(site_id),
    product_id BIGINT NOT NULL,
    category VARCHAR(60) NOT NULL,
    tags TEXT[] NOT NULL,
    target_url VARCHAR(1000) NOT NULL,
    promotable BOOLEAN NOT NULL,
    version TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (site_id,product_id)
);
ALTER TABLE site_products ADD COLUMN IF NOT EXISTS name VARCHAR(160);
ALTER TABLE site_products ADD COLUMN IF NOT EXISTS description VARCHAR(6000);
ALTER TABLE site_products ADD COLUMN IF NOT EXISTS image_url VARCHAR(1000);
ALTER TABLE site_products ADD COLUMN IF NOT EXISTS bound_at TIMESTAMPTZ;
ALTER TABLE site_products ADD COLUMN IF NOT EXISTS deleted BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE IF NOT EXISTS ads (
    id BIGSERIAL PRIMARY KEY,
    advertiser_id BIGINT NOT NULL REFERENCES members(id),
    site_id UUID NOT NULL,
    submission_id UUID,
    product_id BIGINT NOT NULL,
    title VARCHAR(160) NOT NULL,
    description TEXT NOT NULL,
    image_url VARCHAR(1000) NOT NULL,
    target_url VARCHAR(1000) NOT NULL,
    category VARCHAR(60) NOT NULL,
    tags TEXT[] NOT NULL,
    billing_type VARCHAR(3) NOT NULL CHECK(billing_type IN ('CPM','CPC')),
    unit_price NUMERIC(14,4) NOT NULL CHECK(unit_price>0),
    total_budget NUMERIC(14,2) NOT NULL CHECK(total_budget>0),
    spent_amount NUMERIC(20,7) NOT NULL DEFAULT 0 CHECK(spent_amount >= 0 AND spent_amount <= total_budget),
    start_time TIMESTAMPTZ NOT NULL,
    end_time TIMESTAMPTZ NOT NULL CHECK(end_time > start_time),
    audit_status VARCHAR(16) NOT NULL CHECK(audit_status IN ('DRAFT','PENDING','APPROVED','REJECTED')),
    delivery_status VARCHAR(20) NOT NULL DEFAULT 'INACTIVE' CHECK(delivery_status IN
        ('INACTIVE','ACTIVE','PAUSED','FINISHED','BUDGET_EXHAUSTED')),
    reason VARCHAR(1000),
    UNIQUE(site_id,submission_id),
    FOREIGN KEY (site_id,product_id) REFERENCES site_products(site_id,product_id)
);
CREATE INDEX IF NOT EXISTS ads_owner_idx ON ads(advertiser_id,id DESC);
-- Preserve the binding of products promoted before platform-side product binding was introduced.
UPDATE site_products p SET bound_at=now() WHERE p.bound_at IS NULL AND EXISTS (
    SELECT 1 FROM ads a WHERE a.site_id=p.site_id AND a.product_id=p.product_id
);
ALTER TABLE ads DROP CONSTRAINT IF EXISTS ads_audit_status_check, ADD CONSTRAINT ads_audit_status_check
    CHECK(audit_status IN ('DRAFT','PENDING','APPROVED','REJECTED','WITHDRAWN','DELETED'));
CREATE INDEX IF NOT EXISTS ads_delivery_idx ON ads(site_id,product_id) WHERE audit_status='APPROVED' AND delivery_status='ACTIVE';
CREATE TABLE IF NOT EXISTS ad_audit_records (
    id BIGSERIAL PRIMARY KEY,
    ad_id BIGINT NOT NULL REFERENCES ads(id),
    reviewer_id BIGINT NOT NULL REFERENCES accounts(id),
    result VARCHAR(16) NOT NULL CHECK(result IN ('APPROVED','REJECTED')),
    reason VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS platform_visitors (
    id UUID PRIMARY KEY,
    authorized BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS cookie_identity_mapping (
    site_id UUID NOT NULL REFERENCES site_credentials(site_id),
    local_visitor_id UUID NOT NULL,
    platform_visitor_id UUID NOT NULL REFERENCES platform_visitors(id),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY(site_id,local_visitor_id)
);
CREATE INDEX IF NOT EXISTS cookie_mapping_visitor_idx ON cookie_identity_mapping(platform_visitor_id);
CREATE TABLE IF NOT EXISTS site_visitor_consents (
    site_id UUID NOT NULL REFERENCES site_credentials(site_id),
    local_visitor_id UUID NOT NULL,
    allowed BOOLEAN NOT NULL,
    version BIGINT NOT NULL CHECK(version>0),
    PRIMARY KEY(site_id,local_visitor_id)
);
CREATE TABLE IF NOT EXISTS verified_account_contacts (
    site_id UUID NOT NULL REFERENCES site_credentials(site_id),
    account_subject UUID NOT NULL,
    channel VARCHAR(5) NOT NULL CHECK (channel IN ('email','phone')),
    contact_key VARCHAR(64) NOT NULL,
    profile_id UUID REFERENCES platform_visitors(id),
    verified_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY(site_id,account_subject,channel),
    UNIQUE(site_id,channel,contact_key)
);
CREATE INDEX IF NOT EXISTS verified_contacts_matching_idx ON verified_account_contacts(channel,contact_key);
CREATE TABLE IF NOT EXISTS registered_account_contacts (
    site_id UUID NOT NULL REFERENCES site_credentials(site_id),
    account_subject UUID NOT NULL,
    channel VARCHAR(5) NOT NULL CHECK (channel IN ('email','phone')),
    contact_key VARCHAR(64) NOT NULL,
    profile_id UUID REFERENCES platform_visitors(id),
    PRIMARY KEY(site_id,account_subject),
    UNIQUE(site_id,channel,contact_key)
);
CREATE INDEX IF NOT EXISTS registered_contacts_matching_idx ON registered_account_contacts(channel,contact_key);
ALTER TABLE registered_account_contacts ADD COLUMN IF NOT EXISTS advertising_allowed BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE registered_account_contacts ADD COLUMN IF NOT EXISTS consent_version BIGINT NOT NULL DEFAULT 1;
CREATE TABLE IF NOT EXISTS cookie_sync_tickets (
    ticket UUID PRIMARY KEY,
    site_id UUID NOT NULL REFERENCES site_credentials(site_id),
    local_visitor_id UUID NOT NULL,
    state UUID NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL DEFAULT now() + interval '2 minutes',
    callback VARCHAR(500) NOT NULL,
    platform_visitor_id UUID REFERENCES platform_visitors(id),
    code UUID UNIQUE
);
CREATE INDEX IF NOT EXISTS cookie_sync_expiry_idx ON cookie_sync_tickets(expires_at);
CREATE TABLE IF NOT EXISTS browse_events (
    site_id UUID NOT NULL REFERENCES site_credentials(site_id),
    event_id UUID NOT NULL,
    platform_visitor_id UUID NOT NULL REFERENCES platform_visitors(id),
    product_id BIGINT NOT NULL,
    category VARCHAR(60) NOT NULL,
    tags TEXT[] NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY(site_id,event_id)
);
CREATE INDEX IF NOT EXISTS browse_visitor_time_idx ON browse_events(platform_visitor_id,occurred_at DESC);
ALTER TABLE browse_events ADD COLUMN IF NOT EXISTS account_profile_id UUID REFERENCES platform_visitors(id);
CREATE INDEX IF NOT EXISTS browse_account_time_idx ON browse_events(account_profile_id,occurred_at DESC)
    WHERE account_profile_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS browse_expiry_idx ON browse_events(occurred_at);
CREATE TABLE IF NOT EXISTS user_interest_profiles (
    visitor_id UUID PRIMARY KEY REFERENCES platform_visitors(id),
    categories JSONB NOT NULL,
    tags JSONB NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS ad_slots (
    id BIGSERIAL PRIMARY KEY,
    site_id UUID NOT NULL REFERENCES site_credentials(site_id),
    code VARCHAR(16) NOT NULL CHECK(code IN ('banner','sidebar','feed')),
    title VARCHAR(100) NOT NULL,
    format VARCHAR(12) NOT NULL,
    size VARCHAR(12) NOT NULL,
    status VARCHAR(12) NOT NULL CHECK(status IN ('ACTIVE','DISABLED')),
    UNIQUE(site_id,code)
);
-- Keep historical deliveries while allowing a deleted position to be bound again.
ALTER TABLE ad_slots ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;
ALTER TABLE ad_slots DROP CONSTRAINT IF EXISTS ad_slots_code_check;
ALTER TABLE ad_slots ALTER COLUMN code TYPE VARCHAR(64);
ALTER TABLE ad_slots DROP CONSTRAINT IF EXISTS ad_slots_site_id_code_key;
CREATE UNIQUE INDEX IF NOT EXISTS ad_slots_live_position_idx ON ad_slots(site_id,code) WHERE deleted_at IS NULL;


CREATE TABLE IF NOT EXISTS ad_delivery_records (
    id UUID PRIMARY KEY,
    ad_id BIGINT NOT NULL REFERENCES ads(id),
    media_site_id UUID NOT NULL REFERENCES site_credentials(site_id),
    slot_id BIGINT NOT NULL REFERENCES ad_slots(id),
    visitor_id UUID REFERENCES platform_visitors(id),
    delivered_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    billing_type VARCHAR(3) NOT NULL CHECK(billing_type IN ('CPM','CPC')),
    unit_price NUMERIC(14,4) NOT NULL CHECK(unit_price>0),
    media_share NUMERIC(5,4) NOT NULL CHECK(media_share BETWEEN 0 AND 1)
);
CREATE INDEX IF NOT EXISTS delivery_ad_idx ON ad_delivery_records(ad_id,delivered_at);
CREATE INDEX IF NOT EXISTS delivery_site_idx ON ad_delivery_records(media_site_id,delivered_at);
CREATE TABLE IF NOT EXISTS impression_records (
    delivery_id UUID PRIMARY KEY REFERENCES ad_delivery_records(id),
    event_id UUID NOT NULL UNIQUE,
    occurred_at TIMESTAMPTZ NOT NULL,
    received_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS click_records (
    delivery_id UUID PRIMARY KEY REFERENCES ad_delivery_records(id),
    event_id UUID NOT NULL UNIQUE,
    occurred_at TIMESTAMPTZ NOT NULL,
    received_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS billing_records (
    id BIGSERIAL PRIMARY KEY,
    delivery_id UUID NOT NULL UNIQUE REFERENCES ad_delivery_records(id),
    event_id UUID NOT NULL UNIQUE,
    billing_type VARCHAR(3) NOT NULL CHECK(billing_type IN ('CPM','CPC')),
    unit_price NUMERIC(14,4) NOT NULL CHECK(unit_price>0),
    media_share NUMERIC(5,4) NOT NULL CHECK(media_share BETWEEN 0 AND 1),
    attempted_amount NUMERIC(20,7) NOT NULL CHECK(attempted_amount>0),
    amount NUMERIC(20,7) NOT NULL CHECK(amount>=0),
    media_amount NUMERIC(24,11) NOT NULL CHECK(media_amount>=0),
    platform_amount NUMERIC(24,11) NOT NULL CHECK(platform_amount>=0),
    result VARCHAR(16) NOT NULL CHECK(result IN ('CHARGED','SKIPPED_BUDGET')),
    charged_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK(amount=media_amount+platform_amount),
    CHECK((result='CHARGED' AND amount=attempted_amount) OR (result='SKIPPED_BUDGET' AND amount=0))
);
CREATE INDEX IF NOT EXISTS billing_date_idx ON billing_records(charged_at);
CREATE TABLE IF NOT EXISTS settlements (
    id BIGSERIAL PRIMARY KEY,
    statement_date DATE NOT NULL,
    kind VARCHAR(12) NOT NULL CHECK(kind IN ('ADVERTISER','PUBLISHER')),
    member_id BIGINT NOT NULL REFERENCES members(id),
    amount NUMERIC(20,2) NOT NULL CHECK(amount>=0),
    UNIQUE(statement_date,kind,member_id)
);

ALTER TABLE ads ADD COLUMN IF NOT EXISTS slot_format VARCHAR(16) NOT NULL DEFAULT 'responsive'
    CHECK(slot_format IN ('responsive','banner','sidebar','feed'));
ALTER TABLE ads ADD COLUMN IF NOT EXISTS creative_size VARCHAR(12);

-- Trusted ownership bindings are provisioned after verifying website control.
CREATE TABLE IF NOT EXISTS publisher_site_owners (
    origin VARCHAR(500) PRIMARY KEY,
    member_id BIGINT NOT NULL UNIQUE REFERENCES members(id),
    verified_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS publisher_connections (
    member_id BIGINT PRIMARY KEY REFERENCES members(id),
    api_key VARCHAR(100) NOT NULL,
    connected_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS publisher_registration_requests (
    id UUID PRIMARY KEY,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(100),
    website_name VARCHAR(160) NOT NULL,
    website_url VARCHAR(500) NOT NULL,
    origin VARCHAR(500) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' CHECK(status IN ('PENDING','COMPLETED','DENIED')),
    expires_at TIMESTAMPTZ NOT NULL DEFAULT now()+interval '10 minutes'
);
CREATE TABLE IF NOT EXISTS publisher_registration_consents (
    request_id UUID PRIMARY KEY,
    member_id BIGINT NOT NULL UNIQUE REFERENCES members(id),
    origin VARCHAR(500) NOT NULL,
    token_hash VARCHAR(100) NOT NULL,
    authorized_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE publisher_registration_requests ADD COLUMN IF NOT EXISTS role VARCHAR(16) NOT NULL DEFAULT 'PUBLISHER' CHECK(role IN ('PUBLISHER','ADVERTISER'));
ALTER TABLE publisher_registration_consents ADD COLUMN IF NOT EXISTS token_ciphertext TEXT;
CREATE TABLE IF NOT EXISTS credential_push_jobs (
    member_id BIGINT PRIMARY KEY REFERENCES members(id) ON DELETE CASCADE,
    api_key VARCHAR(100) NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE publisher_registration_consents ADD COLUMN IF NOT EXISTS positions_allowed BOOLEAN NOT NULL DEFAULT true;
CREATE TABLE IF NOT EXISTS media_reserved_positions(
 site_id UUID NOT NULL REFERENCES site_credentials(site_id),code VARCHAR(64) NOT NULL,name VARCHAR(100) NOT NULL,
 format VARCHAR(12) NOT NULL,size VARCHAR(20) NOT NULL,mount_point VARCHAR(64) NOT NULL,status VARCHAR(12) NOT NULL,
 PRIMARY KEY(site_id,code)
);
CREATE TABLE IF NOT EXISTS media_position_snapshots(
 site_id UUID PRIMARY KEY REFERENCES site_credentials(site_id),api_key VARCHAR(100) NOT NULL,version BIGINT NOT NULL,synced_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
-- Preserve existing platform IDs, delivery records and billing. A live authorized pull confirms availability.
INSERT INTO media_reserved_positions(site_id,code,name,format,size,mount_point,status)
 SELECT site_id,code,title,format,size,code,'DISABLED' FROM ad_slots WHERE deleted_at IS NULL ON CONFLICT DO NOTHING;

ALTER TABLE browse_events ADD COLUMN IF NOT EXISTS event_type VARCHAR(16) NOT NULL DEFAULT 'BROWSE' CHECK(event_type IN ('BROWSE','FAVORITE'));
CREATE UNIQUE INDEX IF NOT EXISTS favorite_interest_once_idx ON browse_events(site_id,account_profile_id,product_id) WHERE event_type='FAVORITE';
ALTER TABLE browse_events ADD COLUMN IF NOT EXISTS favorite_active BOOLEAN NOT NULL DEFAULT true;
CREATE TABLE IF NOT EXISTS favorite_interest_states (
 site_id UUID NOT NULL REFERENCES site_credentials(site_id),account_profile_id UUID NOT NULL,product_id BIGINT NOT NULL,
 state_version BIGINT NOT NULL CHECK(state_version>0),active BOOLEAN NOT NULL,
 PRIMARY KEY(site_id,account_profile_id,product_id)
);

-- Persistent login lockout and password-change session revocation.
ALTER TABLE accounts ADD COLUMN IF NOT EXISTS security_version BIGINT NOT NULL DEFAULT 0;
CREATE TABLE IF NOT EXISTS login_attempts (
 username VARCHAR(64) PRIMARY KEY,failures INTEGER NOT NULL DEFAULT 0 CHECK(failures>=0),
 locked_until TIMESTAMPTZ,last_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS login_attempts_expiry_idx ON login_attempts(last_attempt_at);

-- Anonymous history can be claimed once; event keys remain unchanged for deduplication.
ALTER TABLE cookie_sync_tickets ADD COLUMN IF NOT EXISTS fresh_identity BOOLEAN NOT NULL DEFAULT false;
CREATE TABLE IF NOT EXISTS anonymous_history_claims (
 visitor_id UUID PRIMARY KEY REFERENCES platform_visitors(id),
 account_profile_id UUID NOT NULL REFERENCES platform_visitors(id),
 site_id UUID NOT NULL REFERENCES site_credentials(site_id), account_subject UUID NOT NULL,
 account_version BIGINT NOT NULL, linked_at TIMESTAMPTZ NOT NULL
);
-- Browser identity epochs: follow explicit logout across already-synced sites.
CREATE TABLE IF NOT EXISTS visitor_identity_rotations (
 previous_id UUID PRIMARY KEY REFERENCES platform_visitors(id),
 next_id UUID NOT NULL REFERENCES platform_visitors(id),
 rotated_at TIMESTAMPTZ NOT NULL,
 CHECK(previous_id<>next_id)
);
-- Non-destructive login association: original guest events remain browser-owned.
CREATE TABLE IF NOT EXISTS anonymous_history_links (
 visitor_id UUID NOT NULL REFERENCES platform_visitors(id),
 account_profile_id UUID NOT NULL REFERENCES platform_visitors(id),
 site_id UUID NOT NULL REFERENCES site_credentials(site_id),account_subject UUID NOT NULL,
 account_version BIGINT NOT NULL,linked_at TIMESTAMPTZ NOT NULL,
 PRIMARY KEY(visitor_id,account_profile_id)
);
INSERT INTO anonymous_history_links SELECT * FROM anonymous_history_claims ON CONFLICT DO NOTHING;
CREATE TABLE IF NOT EXISTS anonymous_event_accounts (
 site_id UUID NOT NULL,event_id UUID NOT NULL,
 account_profile_id UUID NOT NULL REFERENCES platform_visitors(id),
 PRIMARY KEY(site_id,event_id),
 FOREIGN KEY(site_id,event_id) REFERENCES browse_events(site_id,event_id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS anonymous_event_account_idx ON anonymous_event_accounts(account_profile_id);