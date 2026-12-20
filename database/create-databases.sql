-- Run once with psql as a PostgreSQL administrator. Set role passwords separately.
\set ON_ERROR_STOP on
CREATE ROLE advertising_app LOGIN;
CREATE ROLE ecommerce_app LOGIN;
CREATE ROLE news_app LOGIN;
CREATE ROLE social_app LOGIN;

CREATE DATABASE advertising_db OWNER advertising_app;
CREATE DATABASE ecommerce_db OWNER ecommerce_app;
CREATE DATABASE news_db OWNER news_app;
CREATE DATABASE social_db OWNER social_app;

REVOKE CONNECT ON DATABASE advertising_db, ecommerce_db, news_db, social_db FROM PUBLIC;

