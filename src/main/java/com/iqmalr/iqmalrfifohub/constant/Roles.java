package com.iqmalr.iqmalrfifohub.constant;

// SpEL expressions for @PreAuthorize, one place so no role literal is scattered around.
public final class Roles {
    private static final String SUPER_ADMIN = "'ROLE_SUPER_ADMIN'";
    private static final String MANAGER = "'ROLE_MANAGER'";
    private static final String WAREHOUSE_ADMIN = "'ROLE_WAREHOUSE_ADMIN'";
    private static final String STAFF = "'ROLE_STAFF'";

    /** Warehouses and who may work in them. */
    public static final String SUPER_ADMIN_ONLY = "hasAuthority(" + SUPER_ADMIN + ")";
    /** Create/update/delete master data and users. */
    public static final String ADMINS = "hasAnyAuthority(" + SUPER_ADMIN + "," + WAREHOUSE_ADMIN + ")";
    /** Stock in and delivery notes. */
    public static final String OPERATORS = "hasAnyAuthority(" + SUPER_ADMIN + "," + WAREHOUSE_ADMIN + "," + STAFF + ")";
    /** Stock correction. */
    public static final String CORRECTORS = "hasAnyAuthority(" + SUPER_ADMIN + "," + MANAGER + "," + WAREHOUSE_ADMIN + ")";

    private Roles() {
    }
}
