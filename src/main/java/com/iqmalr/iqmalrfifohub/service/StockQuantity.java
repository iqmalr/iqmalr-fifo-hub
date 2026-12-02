package com.iqmalr.iqmalrfifohub.service;

import com.iqmalr.iqmalrfifohub.constant.QuantityUnit;
import com.iqmalr.iqmalrfifohub.entity.Product;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

// Quantities are stored in slop; cartons convert through the product's slopPerCarton.
public final class StockQuantity {
    private StockQuantity() {
    }

    public static int toSlop(int quantity, QuantityUnit unit, Product product) {
        if (unit == QuantityUnit.SLOP) {
            return quantity;
        }
        try {
            return Math.multiplyExact(quantity, product.getSlopPerCarton());
        } catch (ArithmeticException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity too large");
        }
    }
}
