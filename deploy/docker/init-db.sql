\set ON_ERROR_STOP on
\set app_user `printenv DB_APP_USER`
\set app_password `printenv DB_APP_PASSWORD`
\set app_database `printenv DB_APP_DATABASE`
CREATE ROLE :"app_user" LOGIN PASSWORD :'app_password';
CREATE DATABASE :"app_database" OWNER :"app_user";
REVOKE CONNECT ON DATABASE :"app_database" FROM PUBLIC;
GRANT CONNECT ON DATABASE :"app_database" TO :"app_user";
