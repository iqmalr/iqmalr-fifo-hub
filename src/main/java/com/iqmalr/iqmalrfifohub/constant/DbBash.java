package com.iqmalr.iqmalrfifohub.constant;

public class DbBash {
    public static final String USER_ACCOUNT="m_user_account";
    public static final String PRODUCT="m_product";
    public static final String LOCATION="m_location";
    public static final String CUSTOMER="m_customer";
    public static final String STOCK_ENTRY="t_stock_entry";
    public static final String STOCK_MOVEMENT="t_stock_movement";
    public static final String DELIVERY_NOTE="t_delivery_note";
    public static final String SEQUENCE="t_sequence";
    public static final String WAREHOUSE="m_warehouse";
    public static final String USER_WAREHOUSE="m_user_warehouse";
    public static final String STOCK_TRANSFER="t_stock_transfer";
    public static final String SOFT_DELETE_FILTER="deleted_at IS NULL";
    public static final String SOFT_DELETE_SQL=" SET deleted_at = now() WHERE id = ?";
}
