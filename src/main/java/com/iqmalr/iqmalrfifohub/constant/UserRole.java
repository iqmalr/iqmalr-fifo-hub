package com.iqmalr.iqmalrfifohub.constant;

import lombok.Getter;

@Getter
public enum UserRole {
    ROLE_SUPER_ADMIN("Super Admin"),
    ROLE_MANAGER("Manager"),
    ROLE_WAREHOUSE_ADMIN("Admin Gudang"),
    ROLE_STAFF("Karyawan");
    private final String description;

    UserRole(String description) {
        this.description = description;
    }
}
