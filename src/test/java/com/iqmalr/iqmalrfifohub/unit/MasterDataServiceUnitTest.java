package com.iqmalr.iqmalrfifohub.unit;

import com.iqmalr.iqmalrfifohub.entity.Customer;
import com.iqmalr.iqmalrfifohub.entity.Location;
import com.iqmalr.iqmalrfifohub.entity.Product;
import com.iqmalr.iqmalrfifohub.model.request.CustomerRequest;
import com.iqmalr.iqmalrfifohub.model.request.LocationRequest;
import com.iqmalr.iqmalrfifohub.model.request.ProductRequest;
import com.iqmalr.iqmalrfifohub.model.response.CustomerResponse;
import com.iqmalr.iqmalrfifohub.model.response.LocationResponse;
import com.iqmalr.iqmalrfifohub.model.response.ProductResponse;
import com.iqmalr.iqmalrfifohub.repository.CustomerRepository;
import com.iqmalr.iqmalrfifohub.repository.LocationRepository;
import com.iqmalr.iqmalrfifohub.repository.ProductRepository;
import com.iqmalr.iqmalrfifohub.repository.StockEntryRepository;
import com.iqmalr.iqmalrfifohub.repository.StockMovementRepository;
import com.iqmalr.iqmalrfifohub.service.CurrentUser;
import com.iqmalr.iqmalrfifohub.service.WarehouseAccess;
import com.iqmalr.iqmalrfifohub.service.impl.CustomerServiceImpl;
import com.iqmalr.iqmalrfifohub.service.impl.LocationServiceImpl;
import com.iqmalr.iqmalrfifohub.service.impl.ProductServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class MasterDataServiceUnitTest {
    private final StockEntryRepository stock = mock(StockEntryRepository.class);

    private int statusOf(Runnable r) {
        return assertThrows(ResponseStatusException.class, r::run).getStatusCode().value();
    }

    // ---- product
    private final ProductRepository productRepo = mock(ProductRepository.class);
    private final StockMovementRepository movementRepo = mock(StockMovementRepository.class);
    private final ProductServiceImpl products = new ProductServiceImpl(productRepo, stock, movementRepo);

    @Test
    void productCreateChecksSkuAndDefaultsToSlop() {
        when(productRepo.existsBySku("DUP")).thenReturn(true);
        assertEquals(409, statusOf(() -> products.create(new ProductRequest("DUP", "n", "c", 20))));

        when(productRepo.save(any())).thenAnswer(i -> i.getArgument(0));
        ProductResponse r = products.create(new ProductRequest("NEW", "n", "c", 20));
        assertEquals("SLOP", r.unit());
        assertEquals(20, r.slopPerCarton());
    }

    @Test
    void productUpdateRules() {
        Product p = TestData.product(20);
        when(productRepo.findByIdAndDeletedAtIsNull(p.getId())).thenReturn(Optional.of(p));
        when(productRepo.existsBySkuAndIdNot("TAKEN", p.getId())).thenReturn(true);
        assertEquals(409, statusOf(() -> products.update(p.getId(), new ProductRequest("TAKEN", "n", "c", 20))));

        when(stock.existsByProductId(p.getId())).thenReturn(true);
        assertEquals(409, statusOf(() -> products.update(p.getId(), new ProductRequest("S", "n", "c", 12))));
        // same slopPerCarton stays editable even with stock
        assertEquals("renamed", products.update(p.getId(), new ProductRequest("S", "renamed", "c", 20)).name());

        when(stock.existsByProductId(p.getId())).thenReturn(false);
        assertEquals(12, products.update(p.getId(), new ProductRequest("S", "n", "c", 12)).slopPerCarton());
    }

    @Test
    void productDeleteBlockedByStockAndGetListNotFound() {
        Product p = TestData.product(20);
        when(productRepo.findByIdAndDeletedAtIsNull(p.getId())).thenReturn(Optional.of(p));
        when(stock.existsByProductIdAndQuantityRemainingGreaterThan(p.getId(), 0)).thenReturn(true);
        assertEquals(409, statusOf(() -> products.delete(p.getId())));
        when(stock.existsByProductIdAndQuantityRemainingGreaterThan(p.getId(), 0)).thenReturn(false);
        when(movementRepo.existsInTransit(p.getId())).thenReturn(true);
        assertEquals(409, statusOf(() -> products.delete(p.getId())));
        when(movementRepo.existsInTransit(p.getId())).thenReturn(false);
        products.delete(p.getId());
        verify(productRepo).delete(p);

        assertEquals(p.getSku(), products.get(p.getId()).sku());
        assertEquals(404, statusOf(() -> products.get(UUID.randomUUID())));
        when(productRepo.search(anyString(), any())).thenReturn(new PageImpl<>(List.of(p)));
        assertEquals(1, products.list("", PageRequest.of(0, 10)).getContent().size());
    }

    // ---- location
    private final LocationRepository locationRepo = mock(LocationRepository.class);
    private final WarehouseAccess access = mock(WarehouseAccess.class);
    private final LocationServiceImpl locations = new LocationServiceImpl(locationRepo, stock, access, mock(CurrentUser.class));

    @Test
    void locationCrudRules() {
        UUID wh = TestData.WAREHOUSE.getId();
        when(access.resolve(any())).thenReturn(TestData.WAREHOUSE);
        when(locationRepo.existsByWarehouseIdAndCode(wh, "A-01-01-1")).thenReturn(true);
        assertEquals(409, statusOf(() -> locations.create(new LocationRequest("A-01-01-1", null, null, null))));
        when(locationRepo.save(any())).thenAnswer(i -> i.getArgument(0));
        LocationResponse r = locations.create(new LocationRequest("B-01-01-1", "d", 100, null));
        assertEquals(100, r.capacity());
        assertEquals("GDG-01", r.warehouseCode());

        Location l = TestData.location("C-01-01-1");
        when(locationRepo.findByIdAndDeletedAtIsNull(l.getId())).thenReturn(Optional.of(l));
        when(locationRepo.existsByWarehouseIdAndCodeAndIdNot(wh, "TAKEN", l.getId())).thenReturn(true);
        assertEquals(409, statusOf(() -> locations.update(l.getId(), new LocationRequest("TAKEN", null, null, null))));
        // a rack never moves to another warehouse
        assertEquals(400, statusOf(() -> locations.update(l.getId(), new LocationRequest("D-01-01-1", null, null, UUID.randomUUID()))));
        assertEquals("D-01-01-1", locations.update(l.getId(), new LocationRequest("D-01-01-1", null, null, wh)).code());
        assertEquals("D-01-01-1", locations.get(l.getId()).code());
        assertEquals(404, statusOf(() -> locations.get(UUID.randomUUID())));

        when(stock.existsByLocationIdAndQuantityRemainingGreaterThan(l.getId(), 0)).thenReturn(true);
        assertEquals(409, statusOf(() -> locations.delete(l.getId())));
        when(stock.existsByLocationIdAndQuantityRemainingGreaterThan(l.getId(), 0)).thenReturn(false);
        locations.delete(l.getId());
        verify(locationRepo).delete(l);
        when(locationRepo.search(anyString(), any())).thenReturn(new PageImpl<>(List.of(l)));
        assertEquals(1, locations.list("x", null, PageRequest.of(0, 5)).getTotalElements());
        when(locationRepo.searchInWarehouse(anyString(), any(), any())).thenReturn(new PageImpl<>(List.of()));
        assertEquals(0, locations.list("x", wh, PageRequest.of(0, 5)).getTotalElements());
    }

    // ---- customer
    private final CustomerRepository customerRepo = mock(CustomerRepository.class);
    private final CustomerServiceImpl customers = new CustomerServiceImpl(customerRepo);

    @Test
    void customerCrudRules() {
        when(customerRepo.existsByCode("DUP")).thenReturn(true);
        assertEquals(409, statusOf(() -> customers.create(new CustomerRequest("DUP", "n", null, null))));
        when(customerRepo.save(any())).thenAnswer(i -> i.getArgument(0));
        CustomerResponse r = customers.create(new CustomerRequest("NEW", "Toko", "alamat", "0812"));
        assertEquals("0812", r.phone());

        Customer c = TestData.customer();
        when(customerRepo.findByIdAndDeletedAtIsNull(c.getId())).thenReturn(Optional.of(c));
        when(customerRepo.existsByCodeAndIdNot("TAKEN", c.getId())).thenReturn(true);
        assertEquals(409, statusOf(() -> customers.update(c.getId(), new CustomerRequest("TAKEN", "n", null, null))));
        assertEquals("Baru", customers.update(c.getId(), new CustomerRequest("OK", "Baru", null, null)).name());
        assertEquals("Baru", customers.get(c.getId()).name());
        assertEquals(404, statusOf(() -> customers.get(UUID.randomUUID())));
        customers.delete(c.getId());
        verify(customerRepo).delete(c);
        when(customerRepo.search(anyString(), any())).thenReturn(new PageImpl<>(List.of(c)));
        assertEquals(1, customers.list("", PageRequest.of(0, 5)).getTotalElements());
        verify(stock, never()).existsByProductId(any());
        verify(stock, never()).existsByLocationIdAndQuantityRemainingGreaterThan(any(), anyInt());
    }
}
