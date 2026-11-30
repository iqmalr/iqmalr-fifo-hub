package com.iqmalr.iqmalrfifohub.constant;

public class Constant {
    public static final String USERNAME_DUPLICATE="USERNAME DUPLICATE";
    public static final String INVALID_CREDENTIAL="Invalid credentials";
    public static final String LOGOUT_SUCCESS_MESSAGE = "You have been logged out successfully";
    public static final String BEARER_PREFIX="Bearer ";
    public static final String ROLE_CLAIM="role";
    public static final String TOKEN_LOGGED_OUT="Token has been logged out";
    public static final String TOKEN_INVALID="Invalid or expired token";
    public static final String VALIDATION_FAILED="Validation failed";
    public static final String USER_NOT_FOUND="User Not Found";
    public static final String BLACKLISTED_VALUE="blacklisted";
    public static final String UNAUTHENTICATED="Authentication required";
    public static final String ACCESS_DENIED="Access denied";
    public static final String INTERNAL_ERROR="Internal server error";
    public static final String DATA_CONFLICT="Data conflicts with an existing record";
    public static final String MALFORMED_REQUEST="Malformed request body or parameter";
    public static final String TOO_MANY_LOGIN="Too many failed login attempts, try again later";
    public static final String SECRET_TOO_SHORT="iqmalrfifohub.secret-key (env JWT_SECRET) must be at least 32 characters";
    public static final String SUPER_ADMIN_MISSING="No user exists: set env SUPER_ADMIN_USERNAME and SUPER_ADMIN_PASSWORD to create the first super admin";

    public static final String UNIT_SLOP="SLOP";
    public static final String ZONE_ID="Asia/Jakarta";
    public static final String REQUEST_ID_HEADER="X-Request-Id";
    public static final String MDC_REQUEST_ID="requestId";
    public static final String MDC_USER="user";
    public static final String LOGIN_FAIL_KEY_PREFIX="login:fail:";
    public static final int LOGIN_MAX_FAILURES=5;
    public static final long LOGIN_WINDOW_SECONDS=60;
    public static final String LOCATION_CODE_REGEX="^[A-Z]{1,2}-\\d{2}-\\d{2}-\\d$";
    public static final String DELIVERY_NOTE_CODE="SJ";
    public static final String TRANSFER_CODE="TR";
    // The code is part of every document number, so it stays printable and never changes.
    public static final String WAREHOUSE_CODE_REGEX="^[A-Z0-9]+(-[A-Z0-9]+)*$";
    public static final String WAREHOUSE_REQUIRED="warehouseId is required when more than one warehouse exists";
    public static final String WAREHOUSE_NOT_FOUND="Warehouse not found";
    public static final String WAREHOUSE_FORBIDDEN="You are not assigned to this warehouse";
    public static final int MAX_PAGE_SIZE=100;
}
