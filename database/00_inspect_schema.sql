-- READ-ONLY helper queries. Run these in MySQL Workbench after the first start
-- to confirm that Flyway created everything. They change nothing.
USE peopledesk;

SHOW TABLES;
SELECT version, description, success, installed_on FROM flyway_schema_history ORDER BY installed_rank;
SELECT TABLE_NAME, TABLE_ROWS FROM information_schema.TABLES WHERE TABLE_SCHEMA = 'peopledesk' ORDER BY TABLE_NAME;
SELECT id, username, email, role, enabled FROM users;   -- never shows passwords
