-- Super admin (from .env, creates the other admins) and temporary passwords: an admin
-- created by the super admin must choose their own password at first sign-in.

ALTER TABLE admin_user DROP CONSTRAINT ck_admin_user_role;
ALTER TABLE admin_user ADD CONSTRAINT ck_admin_user_role CHECK (role IN ('ADMIN', 'SUPER_ADMIN'));

-- true while the account still has a temporary password; until it is changed the
-- admin can only read their account and change the password.
ALTER TABLE admin_user ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT false;
