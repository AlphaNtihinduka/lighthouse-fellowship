package com.lighthousefellowship.backend.model.enums;

// SUPER_ADMIN comes from .env (AdminSeeder) and manages the other admins; it can do
// everything an ADMIN can. Adding a value needs a migration that recreates
// ck_admin_user_role.
public enum AdminRole {
    ADMIN,
    SUPER_ADMIN
}
