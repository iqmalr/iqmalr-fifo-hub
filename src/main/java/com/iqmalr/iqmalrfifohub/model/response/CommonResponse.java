package com.iqmalr.iqmalrfifohub.model.response;

import lombok.*;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CommonResponse<T> {
    private Integer statusCode;
    private String message;
    private T data;
    private PagingResponse pagination;

    public static <T> ResponseEntity<CommonResponse<T>> of(HttpStatus status, String message, T data) {
        return ResponseEntity.status(status).body(CommonResponse.<T>builder()
                .statusCode(status.value()).message(message).data(data).build());
    }

    public static <T> ResponseEntity<CommonResponse<java.util.List<T>>> page(String message, Page<T> page) {
        return ResponseEntity.ok(CommonResponse.<java.util.List<T>>builder()
                .statusCode(HttpStatus.OK.value()).message(message).data(page.getContent())
                .pagination(PagingResponse.of(page)).build());
    }
}
