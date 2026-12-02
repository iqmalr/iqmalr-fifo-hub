package com.iqmalr.iqmalrfifohub.controller;

import com.iqmalr.iqmalrfifohub.constant.ApiBash;
import com.iqmalr.iqmalrfifohub.constant.Roles;
import com.iqmalr.iqmalrfifohub.model.request.CustomerRequest;
import com.iqmalr.iqmalrfifohub.model.response.CommonResponse;
import com.iqmalr.iqmalrfifohub.model.response.CustomerResponse;
import com.iqmalr.iqmalrfifohub.service.CustomerService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Customers")
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiBash.CUSTOMERS)
public class CustomerController {
    private final CustomerService service;

    @PreAuthorize(Roles.ADMINS)
    @PostMapping
    public ResponseEntity<CommonResponse<CustomerResponse>> create(@Valid @RequestBody CustomerRequest request) {
        return CommonResponse.of(HttpStatus.CREATED, ApiBash.SUCCESS_CREATE, service.create(request));
    }

    @GetMapping
    public ResponseEntity<CommonResponse<List<CustomerResponse>>> list(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return CommonResponse.page(ApiBash.SUCCESS_GET, service.list(q, Paging.of(page, size, Sort.by("name"))));
    }

    @GetMapping(ApiBash.GET_BY_ID)
    public ResponseEntity<CommonResponse<CustomerResponse>> get(@PathVariable UUID id) {
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_GET, service.get(id));
    }

    @PreAuthorize(Roles.ADMINS)
    @PutMapping(ApiBash.UPDATE)
    public ResponseEntity<CommonResponse<CustomerResponse>> update(@PathVariable UUID id, @Valid @RequestBody CustomerRequest request) {
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_UPDATE, service.update(id, request));
    }

    @PreAuthorize(Roles.ADMINS)
    @DeleteMapping(ApiBash.DELETE)
    public ResponseEntity<CommonResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_DELETE, null);
    }
}
