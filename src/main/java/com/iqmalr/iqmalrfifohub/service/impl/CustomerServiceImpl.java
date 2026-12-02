package com.iqmalr.iqmalrfifohub.service.impl;

import com.iqmalr.iqmalrfifohub.entity.Customer;
import com.iqmalr.iqmalrfifohub.model.request.CustomerRequest;
import com.iqmalr.iqmalrfifohub.model.response.CustomerResponse;
import com.iqmalr.iqmalrfifohub.repository.CustomerRepository;
import com.iqmalr.iqmalrfifohub.service.CustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CustomerServiceImpl implements CustomerService {
    private final CustomerRepository customerRepository;

    @Override
    @Transactional
    public CustomerResponse create(CustomerRequest request) {
        if (customerRepository.existsByCode(request.code())) {
            throw conflict();
        }
        Customer customer = Customer.builder().build();
        apply(customer, request);
        return CustomerResponse.from(customerRepository.save(customer));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CustomerResponse> list(String q, Pageable pageable) {
        return customerRepository.search(q, pageable).map(CustomerResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerResponse get(UUID id) {
        return CustomerResponse.from(find(id));
    }

    @Override
    @Transactional
    public CustomerResponse update(UUID id, CustomerRequest request) {
        Customer customer = find(id);
        if (customerRepository.existsByCodeAndIdNot(request.code(), id)) {
            throw conflict();
        }
        apply(customer, request);
        return CustomerResponse.from(customer);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        // Delivery notes keep their customer row (soft delete), so history stays intact.
        customerRepository.delete(find(id));
    }

    private Customer find(UUID id) {
        return customerRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found"));
    }

    private static void apply(Customer customer, CustomerRequest request) {
        customer.setCode(request.code());
        customer.setName(request.name());
        customer.setAddress(request.address());
        customer.setPhone(request.phone());
    }

    private static ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "code already exists");
    }
}
