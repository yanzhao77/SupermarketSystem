-- Existing legacy databases only. Run after password_hash and an administrator login are verified.
-- Accounts still lacking password_hash remain disabled until reset by an administrator.
ALTER TABLE smbms_user DROP COLUMN userPassword;
