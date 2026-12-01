package com.iqmalr.iqmalrfifohub.model.response;

import com.iqmalr.iqmalrfifohub.entity.UserAccount;
import com.iqmalr.iqmalrfifohub.entity.Warehouse;

import java.util.List;
import java.util.UUID;

/** warehouseIds: where a warehouse admin or staff member may write. Empty and ignored for super admin and manager. */
public record UserResponse(UUID id, String username, String role, String roleName, List<UUID> warehouseIds) {
    public static UserResponse from(UserAccount u) {
        return new UserResponse(u.getId(), u.getUsername(), u.getRole().name(), u.getRole().getDescription(),
                u.getWarehouses().stream().map(Warehouse::getId).sorted().toList());
    }
}
