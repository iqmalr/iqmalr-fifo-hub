package com.iqmalr.iqmalrfifohub.unit;

import com.iqmalr.iqmalrfifohub.constant.TransferStatus;
import com.iqmalr.iqmalrfifohub.constant.UserRole;
import com.iqmalr.iqmalrfifohub.entity.UserAccount;
import com.iqmalr.iqmalrfifohub.entity.Warehouse;
import com.iqmalr.iqmalrfifohub.model.request.CreateUserRequest;
import com.iqmalr.iqmalrfifohub.model.request.UserWarehousesRequest;
import com.iqmalr.iqmalrfifohub.model.request.WarehouseRequest;
import com.iqmalr.iqmalrfifohub.repository.LocationRepository;
import com.iqmalr.iqmalrfifohub.repository.StockTransferRepository;
import com.iqmalr.iqmalrfifohub.repository.UserAccountRepository;
import com.iqmalr.iqmalrfifohub.repository.WarehouseRepository;
import com.iqmalr.iqmalrfifohub.service.CurrentUser;
import com.iqmalr.iqmalrfifohub.service.WarehouseAccess;
import com.iqmalr.iqmalrfifohub.service.impl.UserServiceImpl;
import com.iqmalr.iqmalrfifohub.service.impl.WarehouseServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class WarehouseUnitTest {
    private final WarehouseRepository warehouseRepo = mock(WarehouseRepository.class);
    private final UserAccountRepository userRepo = mock(UserAccountRepository.class);
    private final Warehouse a = TestData.warehouse("GDG-01"), b = TestData.warehouse("GDG-02");

    private int statusOf(Runnable r) {
        return assertThrows(ResponseStatusException.class, r::run).getStatusCode().value();
    }

    // ---- which warehouse, and may this user write there
    private final WarehouseAccess access = new WarehouseAccess(warehouseRepo, userRepo);

    @Test
    void resolveFallsBackToTheOnlyWarehouse_andDemandsAnIdWhenThereAreSeveral() {
        when(warehouseRepo.findByIdAndDeletedAtIsNull(a.getId())).thenReturn(Optional.of(a));
        assertSame(a, access.resolve(a.getId()));
        assertEquals(404, statusOf(() -> access.resolve(UUID.randomUUID())));

        when(warehouseRepo.findByDeletedAtIsNull()).thenReturn(List.of(a));
        assertSame(a, access.resolve(null));
        when(warehouseRepo.findByDeletedAtIsNull()).thenReturn(List.of(a, b));
        assertEquals(400, statusOf(() -> access.resolve(null)));
        when(warehouseRepo.findByDeletedAtIsNull()).thenReturn(List.of());
        assertEquals(400, statusOf(() -> access.resolve(null)));
    }

    @Test
    void superAdminAndManagerWriteEverywhere_othersOnlyWhereAssigned() {
        access.check(TestData.user(UserRole.ROLE_SUPER_ADMIN), a);
        access.check(TestData.user(UserRole.ROLE_MANAGER), a);
        verifyNoInteractions(userRepo);

        for (UserRole role : List.of(UserRole.ROLE_WAREHOUSE_ADMIN, UserRole.ROLE_STAFF)) {
            UserAccount user = TestData.user(role);
            when(userRepo.hasWarehouse(user.getId(), a.getId())).thenReturn(true);
            access.check(user, a);
            assertEquals(403, statusOf(() -> access.check(user, b)));
        }
    }

    // ---- warehouse master data
    private final LocationRepository locationRepo = mock(LocationRepository.class);
    private final StockTransferRepository transferRepo = mock(StockTransferRepository.class);
    private final WarehouseServiceImpl warehouses = new WarehouseServiceImpl(warehouseRepo, locationRepo, transferRepo);

    @Test
    void warehouseCreateUpdateGetList() {
        when(warehouseRepo.existsByCode("GDG-01")).thenReturn(true);
        assertEquals(409, statusOf(() -> warehouses.create(new WarehouseRequest("GDG-01", "n", null))));
        when(warehouseRepo.save(any())).thenAnswer(i -> i.getArgument(0));
        assertEquals("Kota C", warehouses.create(new WarehouseRequest("GDG-03", "Kota C", "Jl. 1")).name());

        when(warehouseRepo.findByIdAndDeletedAtIsNull(a.getId())).thenReturn(Optional.of(a));
        assertEquals(400, statusOf(() -> warehouses.update(a.getId(), new WarehouseRequest("GDG-09", "n", null))));
        assertEquals("Baru", warehouses.update(a.getId(), new WarehouseRequest("GDG-01", "Baru", "alamat")).name());
        assertEquals("alamat", warehouses.get(a.getId()).address());
        assertEquals(404, statusOf(() -> warehouses.get(UUID.randomUUID())));
        when(warehouseRepo.search(anyString(), any())).thenReturn(new PageImpl<>(List.of(a)));
        assertEquals(1, warehouses.list("", PageRequest.of(0, 5)).getTotalElements());
    }

    @Test
    void warehouseDeleteIsBlockedByRacksTransfersInTransitAndBeingTheLastOne() {
        when(warehouseRepo.findByIdAndDeletedAtIsNull(a.getId())).thenReturn(Optional.of(a));
        when(warehouseRepo.countByDeletedAtIsNull()).thenReturn(2L);

        when(locationRepo.existsByWarehouseIdAndDeletedAtIsNull(a.getId())).thenReturn(true);
        assertEquals(409, statusOf(() -> warehouses.delete(a.getId())));
        when(locationRepo.existsByWarehouseIdAndDeletedAtIsNull(a.getId())).thenReturn(false);

        when(transferRepo.existsByWarehouseAndStatus(a.getId(), TransferStatus.SHIPPED)).thenReturn(true);
        assertEquals(409, statusOf(() -> warehouses.delete(a.getId())));
        when(transferRepo.existsByWarehouseAndStatus(a.getId(), TransferStatus.SHIPPED)).thenReturn(false);

        when(warehouseRepo.countByDeletedAtIsNull()).thenReturn(1L);
        assertEquals(409, statusOf(() -> warehouses.delete(a.getId())));
        verify(warehouseRepo, never()).delete(any());

        when(warehouseRepo.countByDeletedAtIsNull()).thenReturn(2L);
        warehouses.delete(a.getId());
        verify(warehouseRepo).delete(a);
    }

    // ---- assigning users to warehouses
    private final CurrentUser current = mock(CurrentUser.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final UserServiceImpl users = new UserServiceImpl(userRepo, warehouseRepo, encoder, current);

    @Test
    void setWarehousesReplacesTheAssignment_andRejectsUnknownOrDeletedWarehouses() {
        UserAccount staff = TestData.user(UserRole.ROLE_STAFF);
        staff.getWarehouses().add(a);
        when(userRepo.findById(staff.getId())).thenReturn(Optional.of(staff));
        when(warehouseRepo.findAllById(Set.of(b.getId()))).thenReturn(List.of(b));
        assertEquals(List.of(b.getId()), users.setWarehouses(staff.getId(), new UserWarehousesRequest(Set.of(b.getId()))).warehouseIds());
        assertEquals(Set.of(b), staff.getWarehouses());

        UUID ghost = UUID.randomUUID();
        when(warehouseRepo.findAllById(Set.of(ghost))).thenReturn(List.of());
        assertEquals(404, statusOf(() -> users.setWarehouses(staff.getId(), new UserWarehousesRequest(Set.of(ghost)))));
        Warehouse deleted = TestData.warehouse("GDG-08");
        deleted.setDeletedAt(LocalDateTime.now());
        when(warehouseRepo.findAllById(Set.of(deleted.getId()))).thenReturn(List.of(deleted));
        assertEquals(404, statusOf(() -> users.setWarehouses(staff.getId(), new UserWarehousesRequest(Set.of(deleted.getId())))));
        assertEquals(Set.of(b), staff.getWarehouses(), "a rejected request changes nothing");

        when(warehouseRepo.findAllById(Set.of())).thenReturn(List.of());
        assertTrue(users.setWarehouses(staff.getId(), new UserWarehousesRequest(Set.of())).warehouseIds().isEmpty());
        assertEquals(404, statusOf(() -> users.setWarehouses(UUID.randomUUID(), new UserWarehousesRequest(Set.of()))));
    }

    @Test
    void newOperatorGetsTheCreatorsWarehouses_orTheOnlyWarehouse_orNone() {
        CreateUserRequest staff = new CreateUserRequest("bob", "password1", UserRole.ROLE_STAFF);
        UserAccount warehouseAdmin = TestData.user(UserRole.ROLE_WAREHOUSE_ADMIN);
        warehouseAdmin.getWarehouses().add(b);
        when(current.get()).thenReturn(warehouseAdmin);
        assertEquals(List.of(b.getId()), users.create(staff).warehouseIds());

        when(current.get()).thenReturn(TestData.user(UserRole.ROLE_SUPER_ADMIN));
        when(warehouseRepo.findByDeletedAtIsNull()).thenReturn(List.of(a));
        assertEquals(List.of(a.getId()), users.create(staff).warehouseIds());
        when(warehouseRepo.findByDeletedAtIsNull()).thenReturn(List.of(a, b));
        assertTrue(users.create(staff).warehouseIds().isEmpty(), "with several warehouses the super admin chooses");
        assertTrue(users.create(new CreateUserRequest("mia", "password1", UserRole.ROLE_MANAGER)).warehouseIds().isEmpty());
    }
}
