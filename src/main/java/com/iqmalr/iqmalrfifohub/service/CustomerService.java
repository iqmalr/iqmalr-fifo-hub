package com.iqmalr.iqmalrfifohub.service;

import com.iqmalr.iqmalrfifohub.model.request.CustomerRequest;
import com.iqmalr.iqmalrfifohub.model.response.CustomerResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface CustomerService {
    CustomerResponse create(CustomerRequest request);

    Page<CustomerResponse> list(String q, Pageable pageable);

    CustomerResponse get(UUID id);

    CustomerResponse update(UUID id, CustomerRequest request);

    void delete(UUID id);
}
