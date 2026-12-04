package com.iqmalr.iqmalrfifohub.unit;

import com.iqmalr.iqmalrfifohub.constant.AdjustDirection;
import com.iqmalr.iqmalrfifohub.constant.MovementType;
import com.iqmalr.iqmalrfifohub.constant.QuantityUnit;
import com.iqmalr.iqmalrfifohub.constant.UserRole;
import com.iqmalr.iqmalrfifohub.entity.Location;
import com.iqmalr.iqmalrfifohub.entity.Product;
import com.iqmalr.iqmalrfifohub.entity.StockEntry;
import com.iqmalr.iqmalrfifohub.entity.StockMovement;
import com.iqmalr.iqmalrfifohub.model.request.AdjustRequest;
import com.iqmalr.iqmalrfifohub.model.request.StockInRequest;
import com.iqmalr.iqmalrfifohub.model.response.MovementResponse;
import com.iqmalr.iqmalrfifohub.model.response.StockEntryResponse;
import com.iqmalr.iqmalrfifohub.model.response.StockSummaryResponse;
import com.iqmalr.iqmalrfifohub.repository.*;
import com.iqmalr.iqmalrfifohub.service.CurrentUser;
import com.iqmalr.iqmalrfifohub.service.StockQuantity;
import com.iqmalr.iqmalrfifohub.service.WarehouseAccess;
import com.iqmalr.iqmalrfifohub.service.impl.StockServiceImpl;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class StockServiceUnitTest {
    private final ProductRepository products = mock(ProductRepository.class);
    private final LocationRepository locations = mock(LocationRepository.class);
    private final StockEntryRepository entries = mock(StockEntryRepository.class);
    private final StockMovementRepository movements = mock(StockMovementRepository.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final EntityManager em = mock(EntityManager.class);
    private final WarehouseAccess access = mock(WarehouseAccess.class);
    private final StockServiceImpl service = new StockServiceImpl(products, locations, entries, movements, current, access, em, TestData.CLOCK);
    private Product product;
    private Location location;

    @BeforeEach
    void setUp() {
        product = TestData.product(20);
        location = TestData.location("A-01-01-1");
        when(current.get()).thenReturn(TestData.user(UserRole.ROLE_STAFF));
        when(products.findByIdForUpdate(product.getId())).thenReturn(Optional.of(product));
        when(locations.findByIdAndDeletedAtIsNull(location.getId())).thenReturn(Optional.of(location));
        when(entries.save(any())).thenAnswer(i -> i.getArgument(0));
        when(movements.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private StockInRequest in(int qty, QuantityUnit unit, LocalDateTime at) {
        return new StockInRequest("INV-1", List.of(new StockInRequest.Item(product.getId(), location.getId(), qty, unit, at, 2026)));
    }

    private int statusOf(Runnable r) {
        return assertThrows(ResponseStatusException.class, r::run).getStatusCode().value();
    }

    @Test
    void stockInConvertsCartonsAndWritesInMovement() {
        List<StockEntryResponse> r = service.stockIn(in(2, QuantityUnit.CARTON, null));
        assertEquals(40, r.get(0).quantityReceived());
        assertEquals(2, r.get(0).remainingCartons());
        ArgumentCaptor<StockMovement> m = ArgumentCaptor.forClass(StockMovement.class);
        verify(movements).save(m.capture());
        assertEquals(MovementType.IN, m.getValue().getType());
        assertEquals(40, m.getValue().getQuantity());
        assertEquals("INV-1", m.getValue().getReference());
    }

    @Test
    void stockInDefaultsReceivedAtToNowAndAcceptsBackdate() {
        ArgumentCaptor<StockEntry> e = ArgumentCaptor.forClass(StockEntry.class);
        service.stockIn(in(5, QuantityUnit.SLOP, null));
        service.stockIn(in(5, QuantityUnit.SLOP, TestData.NOW.minusDays(9)));
        verify(entries, times(2)).save(e.capture());
        assertEquals(TestData.NOW, e.getAllValues().get(0).getReceivedAt());
        assertEquals(TestData.NOW.minusDays(9), e.getAllValues().get(1).getReceivedAt());
    }

    @Test
    void stockInRejectsFutureUnknownLocationAndUnknownProduct() {
        assertEquals(400, statusOf(() -> service.stockIn(in(5, QuantityUnit.SLOP, TestData.NOW.plusSeconds(1)))));
        UUID ghost = UUID.randomUUID();
        assertEquals(404, statusOf(() -> service.stockIn(new StockInRequest(null,
                List.of(new StockInRequest.Item(product.getId(), ghost, 1, QuantityUnit.SLOP, null, null))))));
        assertEquals(404, statusOf(() -> service.stockIn(new StockInRequest(null,
                List.of(new StockInRequest.Item(ghost, location.getId(), 1, QuantityUnit.SLOP, null, null))))));
    }

    @Test
    void adjustDecreaseAndIncreaseWithinBounds() {
        StockEntry e = TestData.entry(product, location, 10, 10, TestData.NOW);
        when(entries.findById(e.getId())).thenReturn(Optional.of(e));
        StockEntryResponse r = service.adjust(new AdjustRequest(e.getId(), AdjustDirection.DECREASE, 4, "rusak"));
        assertEquals(6, r.quantityRemaining());
        service.adjust(new AdjustRequest(e.getId(), AdjustDirection.INCREASE, 4, "batal SJ"));
        assertEquals(10, e.getQuantityRemaining());
        verify(em, times(2)).refresh(e);
        verify(movements, times(2)).save(argThat(m -> m.getType() == MovementType.ADJUST && m.getDirection() != null));
    }

    @Test
    void adjustRejectsOutOfBoundsAndUnknownBatch() {
        StockEntry e = TestData.entry(product, location, 10, 3, TestData.NOW);
        when(entries.findById(e.getId())).thenReturn(Optional.of(e));
        assertEquals(422, statusOf(() -> service.adjust(new AdjustRequest(e.getId(), AdjustDirection.DECREASE, 4, "x"))));
        assertEquals(422, statusOf(() -> service.adjust(new AdjustRequest(e.getId(), AdjustDirection.INCREASE, 8, "x"))));
        assertEquals(3, e.getQuantityRemaining());
        assertEquals(404, statusOf(() -> service.adjust(new AdjustRequest(UUID.randomUUID(), AdjustDirection.INCREASE, 1, "x"))));
    }

    @Test
    void summaryGroupsBatchesPerProduct() {
        Product other = TestData.product(10);
        product.setSku("A-1");
        other.setSku("B-1");
        Location rackElsewhere = TestData.location("A-01-01-1", TestData.warehouse("GDG-02"));
        when(movements.sumInTransitByProduct()).thenReturn(List.<Object[]>of(new Object[]{other.getId(), 8L}));
        when(entries.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(
                TestData.entry(product, location, 30, 30, TestData.NOW),
                TestData.entry(product, rackElsewhere, 15, 15, TestData.NOW),
                TestData.entry(other, location, 5, 5, TestData.NOW)));
        List<StockSummaryResponse> s = service.summary(null, null, null);
        assertEquals(2, s.size());
        assertEquals(45, s.get(0).totalSlop());
        assertEquals(2, s.get(0).cartons());
        assertEquals(5, s.get(0).slopRest());
        assertEquals(5, s.get(1).totalSlop());
        // split per warehouse, and stock on the road is reported apart from stock on racks
        assertEquals(2, s.get(0).warehouses().size());
        assertEquals("GDG-01", s.get(0).warehouses().get(0).warehouseCode());
        assertEquals(30, s.get(0).warehouses().get(0).slop());
        assertEquals(15, s.get(0).warehouses().get(1).slop());
        assertEquals(0, s.get(0).inTransitSlop());
        assertEquals(8, s.get(1).inTransitSlop());
    }

    @Test
    void batchesAndMovementsMapToResponses() {
        StockEntry e = TestData.entry(product, location, 10, 7, TestData.NOW);
        when(entries.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(e));
        assertEquals(7, service.batches(product.getId(), location.getId(), null).get(0).quantityRemaining());

        StockMovement m = StockMovement.builder().id(UUID.randomUUID()).stockEntry(e).type(MovementType.IN).quantity(10)
                .createdBy(UUID.randomUUID()).build();
        when(movements.findAll(any(Specification.class), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(m)));
        MovementResponse r = service.movements(null, null, null, MovementType.IN, null, null, PageRequest.of(0, 5)).getContent().get(0);
        assertEquals(location.getCode(), r.locationCode());
        assertNull(r.deliveryNoteNumber());
    }

    @Test
    void stockQuantityOverflowIsBadRequest() {
        assertEquals(5, StockQuantity.toSlop(5, QuantityUnit.SLOP, product));
        assertEquals(400, statusOf(() -> StockQuantity.toSlop(Integer.MAX_VALUE, QuantityUnit.CARTON, product)));
    }

    @Test
    void specificationsBuildForEveryFilterCombination() {
        UUID id = UUID.randomUUID();
        assertNotNull(StockSpecifications.batches(null, null, null));
        assertNotNull(StockSpecifications.batches(id, id, id));
        assertNotNull(StockSpecifications.movements(null, null, null, null, null, null));
        assertNotNull(StockSpecifications.movements(id, id, id, MovementType.OUT, java.time.LocalDate.now(), java.time.LocalDate.now()));
        assertNotNull(StockSpecifications.notes(null, null, null, null));
        assertNotNull(StockSpecifications.notes(id, id, java.time.LocalDate.now(), java.time.LocalDate.now()));
        assertNotNull(StockSpecifications.transfers(null, null, null, null));
        assertNotNull(StockSpecifications.transfers(id, com.iqmalr.iqmalrfifohub.constant.TransferStatus.SHIPPED,
                java.time.LocalDate.now(), java.time.LocalDate.now()));
    }
}
