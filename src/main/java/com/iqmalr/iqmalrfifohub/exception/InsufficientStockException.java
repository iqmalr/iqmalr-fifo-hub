package com.iqmalr.iqmalrfifohub.exception;

import com.iqmalr.iqmalrfifohub.model.response.ShortageResponse;
import lombok.Getter;

import java.util.List;

@Getter
public class InsufficientStockException extends RuntimeException {
    private final transient List<ShortageResponse> shortages;

    public InsufficientStockException(List<ShortageResponse> shortages) {
        super("Insufficient stock");
        this.shortages = shortages;
    }
}
