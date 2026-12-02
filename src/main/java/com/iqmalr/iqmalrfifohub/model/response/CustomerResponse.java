package com.iqmalr.iqmalrfifohub.model.response;

import com.iqmalr.iqmalrfifohub.entity.Customer;

import java.util.UUID;

public record CustomerResponse(UUID id, String code, String name, String address, String phone) {
    public static CustomerResponse from(Customer c) {
        return new CustomerResponse(c.getId(), c.getCode(), c.getName(), c.getAddress(), c.getPhone());
    }
}
