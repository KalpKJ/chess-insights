-- Creates the database the tests use, owned by the app's account.
-- Run once, as the postgres superuser, after db/local-setup.sql:
--   psql -U postgres -f db/create-test-database.sql
CREATE DATABASE chess_insights_test OWNER chess_insights;
