package com.iqmalr.iqmalrfifohub.model.response;

import lombok.*;
import org.springframework.data.domain.Page;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class PagingResponse {
    private Integer totalPages;
    private Long totalElement;
    private Integer page;
    private Integer size;
    private Boolean hasNext;
    private Boolean hasPrevious;

    public static PagingResponse of(Page<?> p) {
        return PagingResponse.builder()
                .totalPages(p.getTotalPages()).totalElement(p.getTotalElements())
                .page(p.getNumber()).size(p.getSize())
                .hasNext(p.hasNext()).hasPrevious(p.hasPrevious()).build();
    }
}
