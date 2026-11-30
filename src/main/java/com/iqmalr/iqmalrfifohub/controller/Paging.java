package com.iqmalr.iqmalrfifohub.controller;

import com.iqmalr.iqmalrfifohub.constant.Constant;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

final class Paging {
    private Paging() {
    }

    static Pageable of(int page, int size) {
        return of(page, size, Sort.unsorted());
    }

    static Pageable of(int page, int size, Sort sort) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), Constant.MAX_PAGE_SIZE), sort);
    }
}
