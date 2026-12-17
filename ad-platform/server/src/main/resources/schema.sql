CREATE TABLE IF NOT EXISTS accounts (
 id BIGSERIAL PRIMARY KEY, username VARCHAR(64) NOT NULL UNIQUE, password_hash VARCHAR(100) NOT NULL,
 role VARCHAR(20) NOT NULL CHECK(role IN ('ADMIN','ADVERTISER','PUBLISHER')),
 status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK(status IN ('ACTIVE','DISABLED')), created_at TIMESTAMPTZ NOT NULL DEFAULT now());
CREATE TABLE IF NOT EXISTS members (
 id BIGSERIAL PRIMARY KEY, account_id BIGINT NOT NULL UNIQUE REFERENCES accounts(id),
 member_name VARCHAR(160) NOT NULL, member_type VARCHAR(20) NOT NULL CHECK(member_type IN ('ADVERTISER','PUBLISHER')),
 website_name VARCHAR(160) NOT NULL, website_url VARCHAR(500) NOT NULL, contact_name VARCHAR(80) NOT NULL, contact_info VARCHAR(160) NOT NULL,
 review_status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK(review_status IN ('PENDING','APPROVED','REJECTED')),
 status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK(status IN ('ACTIVE','DISABLED')),
 rejection_reason VARCHAR(1000), reviewed_by BIGINT REFERENCES accounts(id), reviewed_at TIMESTAMPTZ,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 CHECK(review_status <> 'REJECTED' OR length(trim(rejection_reason))>0));
CREATE INDEX IF NOT EXISTS members_filter_idx ON members(member_type,review_status);
CREATE INDEX IF NOT EXISTS members_name_idx ON members(member_name);
CREATE TABLE IF NOT EXISTS member_reviews (
 id BIGSERIAL PRIMARY KEY, member_id BIGINT NOT NULL REFERENCES members(id), reviewer_id BIGINT NOT NULL REFERENCES accounts(id),
 result VARCHAR(20) NOT NULL CHECK(result IN ('APPROVED','REJECTED')), reason VARCHAR(1000), created_at TIMESTAMPTZ NOT NULL DEFAULT now());
CREATE TABLE IF NOT EXISTS site_credentials (
 id BIGSERIAL PRIMARY KEY, member_id BIGINT NOT NULL UNIQUE REFERENCES members(id), site_id UUID NOT NULL UNIQUE,
 api_key VARCHAR(100) NOT NULL UNIQUE, secret_ciphertext TEXT NOT NULL, status VARCHAR(20) NOT NULL CHECK(status IN ('ACTIVE','DISABLED')),
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now());
