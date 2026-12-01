package com.iqmalr.iqmalrfifohub.service;

import com.iqmalr.iqmalrfifohub.constant.Constant;
import com.iqmalr.iqmalrfifohub.constant.UserRole;
import com.iqmalr.iqmalrfifohub.entity.UserAccount;
import com.iqmalr.iqmalrfifohub.entity.Warehouse;
import com.iqmalr.iqmalrfifohub.repository.UserAccountRepository;
import com.iqmalr.iqmalrfifohub.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

// Which warehouse a request is about, and whether the caller may change stock there.
@Component
@RequiredArgsConstructor
public class WarehouseAccess {
    private final WarehouseRepository warehouseRepository;
    private final UserAccountRepository userAccountRepository;

    /** The given warehouse, or the only active one when the id is omitted and exactly one exists. */
    public Warehouse resolve(UUID id) {
        if (id != null) {
            return warehouseRepository.findByIdAndDeletedAtIsNull(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, Constant.WAREHOUSE_NOT_FOUND));
        }
        List<Warehouse> active = warehouseRepository.findByDeletedAtIsNull();
        if (active.size() != 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, Constant.WAREHOUSE_REQUIRED);
        }
        return active.get(0);
    }

    /**
     * Super admin and manager write everywhere; warehouse admin and staff only where assigned.
     * Read from the database on every call, not from the JWT, so removing an assignment takes effect at once.
     */
    public void check(UserAccount user, Warehouse warehouse) {
        if (user.getRole() == UserRole.ROLE_SUPER_ADMIN || user.getRole() == UserRole.ROLE_MANAGER) {
            return;
        }
        if (!userAccountRepository.hasWarehouse(user.getId(), warehouse.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, Constant.WAREHOUSE_FORBIDDEN);
        }
    }
}
