package com.iqmalr.iqmalrfifohub.service;

import com.iqmalr.iqmalrfifohub.model.request.ProductRequest;
import com.iqmalr.iqmalrfifohub.model.response.ProductResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface ProductService {
    ProductResponse create(ProductRequest request);

    Page<ProductResponse> list(String q, Pageable pageable);

    ProductResponse get(UUID id);

    ProductResponse update(UUID id, ProductRequest request);

    void delete(UUID id);
}
