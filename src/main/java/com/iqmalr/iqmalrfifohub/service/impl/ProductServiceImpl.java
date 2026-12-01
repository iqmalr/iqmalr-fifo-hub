package com.iqmalr.iqmalrfifohub.service.impl;

import com.iqmalr.iqmalrfifohub.entity.Product;
import com.iqmalr.iqmalrfifohub.model.request.ProductRequest;
import com.iqmalr.iqmalrfifohub.model.response.ProductResponse;
import com.iqmalr.iqmalrfifohub.repository.ProductRepository;
import com.iqmalr.iqmalrfifohub.repository.StockEntryRepository;
import com.iqmalr.iqmalrfifohub.repository.StockMovementRepository;
import com.iqmalr.iqmalrfifohub.service.ProductService;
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
public class ProductServiceImpl implements ProductService {
    private final ProductRepository productRepository;
    private final StockEntryRepository stockEntryRepository;
    private final StockMovementRepository stockMovementRepository;

    @Override
    @Transactional
    public ProductResponse create(ProductRequest request) {
        if (productRepository.existsBySku(request.sku())) {
            throw conflict("sku already exists");
        }
        Product product = Product.builder().build();
        apply(product, request);
        return ProductResponse.from(productRepository.save(product));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductResponse> list(String q, Pageable pageable) {
        return productRepository.search(q, pageable).map(ProductResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse get(UUID id) {
        return ProductResponse.from(find(id));
    }

    @Override
    @Transactional
    public ProductResponse update(UUID id, ProductRequest request) {
        Product product = find(id);
        if (productRepository.existsBySkuAndIdNot(request.sku(), id)) {
            throw conflict("sku already exists");
        }
        if (!request.slopPerCarton().equals(product.getSlopPerCarton()) && stockEntryRepository.existsByProductId(id)) {
            throw conflict("slopPerCarton cannot change once the product has stock batches");
        }
        apply(product, request);
        return ProductResponse.from(product);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        Product product = find(id);
        if (stockEntryRepository.existsByProductIdAndQuantityRemainingGreaterThan(id, 0)) {
            throw conflict("product still has stock");
        }
        // shipped but not received yet: no batch holds it, and receiving needs the product
        if (stockMovementRepository.existsInTransit(id)) {
            throw conflict("product still has stock in transit");
        }
        productRepository.delete(product);
    }

    private Product find(UUID id) {
        return productRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private static void apply(Product product, ProductRequest request) {
        product.setSku(request.sku());
        product.setName(request.name());
        product.setCategory(request.category());
        product.setSlopPerCarton(request.slopPerCarton());
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
