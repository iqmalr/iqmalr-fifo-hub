package com.iqmalr.iqmalrfifohub.constant;

public class ApiBash {
    public static final String GET_BY_ID="/{id}";
    public static final String DELETE="/{id}";
    public static final String UPDATE="/{id}";
    public static final String SUCCESS_LOGIN="Login successful";
    public static final String SUCCESS_LOGOUT="Logout success";
    public static final String SUCCESS_CREATE="Created successfully";
    public static final String SUCCESS_GET="Success";
    public static final String SUCCESS_UPDATE="Updated successfully";
    public static final String SUCCESS_DELETE="Deleted successfully";
    public static final String SUCCESS_DEACTIVATE="User deactivated";
    public static final String SUCCESS_PASSWORD="Password changed";

    public static final String AUTH="/api/v1/auth";
    public static final String LOGIN="/login";
    public static final String LOGOUT="/logout";
    public static final String AUTH_LOGIN=AUTH+LOGIN;

    public static final String USERS="/api/v1/users";
    public static final String DEACTIVATE="/{id}/deactivate";
    public static final String PASSWORD="/{id}/password";

    public static final String PRODUCTS="/api/v1/products";
    public static final String LOCATIONS="/api/v1/locations";
    public static final String CUSTOMERS="/api/v1/customers";

    public static final String STOCK="/api/v1/stock";
    public static final String STOCK_IN="/in";
    public static final String STOCK_ADJUST="/adjust";
    public static final String STOCK_BATCHES="/batches";
    public static final String STOCK_MOVEMENTS="/movements";
    public static final String DELIVERY_NOTES="/api/v1/delivery-notes";
    public static final String WAREHOUSES="/api/v1/warehouses";
    public static final String USER_WAREHOUSES="/{id}/warehouses";
    public static final String STOCK_TRANSFERS=STOCK+"/transfers";
    public static final String RECEIVE="/{id}/receive";

    public static final String[] SWAGGER_PATHS={"/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**"};
    public static final String[] ACTUATOR_PUBLIC_PATHS={"/actuator/health", "/actuator/health/**", "/actuator/info"};
}
