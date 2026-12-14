-- Existing legacy databases only. Back up first; check for duplicate codes before applying.
-- MySQL DDL commits implicitly: if any step fails, inspect the schema before retrying.
ALTER TABLE smbms_user
    ADD COLUMN password_hash VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD UNIQUE KEY uk_user_code (userCode);
ALTER TABLE smbms_bill ADD UNIQUE KEY uk_bill_code (billCode);
ALTER TABLE smbms_provider ADD UNIQUE KEY uk_provider_code (proCode);
