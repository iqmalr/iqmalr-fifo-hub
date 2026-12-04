package com.iqmalr.iqmalrfifohub.unit;

import com.iqmalr.iqmalrfifohub.constant.MovementType;
import com.iqmalr.iqmalrfifohub.constant.QuantityUnit;
import com.iqmalr.iqmalrfifohub.constant.UserRole;
import com.iqmalr.iqmalrfifohub.entity.*;
import com.iqmalr.iqmalrfifohub.exception.InsufficientStockException;
import com.iqmalr.iqmalrfifohub.model.request.DeliveryNoteRequest;
import com.iqmalr.iqmalrfifohub.model.response.DeliveryNoteResponse;
import com.iqmalr.iqmalrfifohub.repository.*;
import com.iqmalr.iqmalrfifohub.service.CurrentUser;
import com.iqmalr.iqmalrfifohub.service.WarehouseAccess;
import com.iqmalr.iqmalrfifohub.service.impl.DocumentNumberGenerator;
import com.iqmalr.iqmalrfifohub.service.impl.FifoAllocator;
import com.iqmalr.iqmalrfifohub.service.impl.DeliveryNoteServiceImpl;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class DeliveryNoteServiceUnitTest {
    private final ProductRepository products = mock(ProductRepository.class);
    private final CustomerRepository customers = mock(CustomerRepository.class);
    private final StockEntryRepository entries = mock(StockEntryRepository.class);
    private final StockMovementRepository movements = mock(StockMovementRepository.class);
    private final DeliveryNoteRepository notes = mock(DeliveryNoteRepository.class);
    private final DocumentNumberGenerator numbers = mock(DocumentNumberGenerator.class);
    private final WarehouseAccess access = mock(WarehouseAccess.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final DeliveryNoteServiceImpl service = new DeliveryNoteServiceImpl(customers, movements, notes, numbers,
            new FifoAllocator(products, entries), access, current, TestData.CLOCK);
    private final UUID warehouseId = TestData.WAREHOUSE.getId();
    private Customer customer;
    private Product product;
    private Location rackOld, rackNew;
    private StockEntry oldBatch, newBatch;

    @BeforeEach
    void setUp() {
        customer = TestData.customer();
        product = TestData.product(20);
        rackOld = TestData.location("A-01-01-1");
        rackNew = TestData.location("A-01-01-2");
        oldBatch = TestData.entry(product, rackOld, 10, 10, TestData.NOW.minusDays(5));
        newBatch = TestData.entry(product, rackNew, 40, 40, TestData.NOW.minusDays(1));
        when(current.get()).thenReturn(TestData.user(UserRole.ROLE_STAFF));
        when(customers.findByIdAndDeletedAtIsNull(customer.getId())).thenReturn(Optional.of(customer));
        when(products.findByIdForUpdate(product.getId())).thenReturn(Optional.of(product));
        when(access.resolve(any())).thenReturn(TestData.WAREHOUSE);
        when(entries.findFifo(product.getId(), warehouseId)).thenReturn(List.of(oldBatch, newBatch));
        when(numbers.next(eq("SJ"), eq("GDG-01"), any())).thenReturn("SJ/GDG-01/2026/11/0001");
        when(notes.save(any())).thenAnswer(i -> {
            DeliveryNote n = i.getArgument(0);
            n.setId(UUID.randomUUID());
            return n;
        });
        when(movements.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private DeliveryNoteRequest req(int qty, QuantityUnit unit) {
        return new DeliveryNoteRequest(customer.getId(), null, "catatan", List.of(new DeliveryNoteRequest.Item(product.getId(), qty, unit)));
    }

    @Test
    void takesOldestBatchFirstThenNext() {
        DeliveryNoteResponse r = service.create(req(25, QuantityUnit.SLOP));
        assertEquals("SJ/GDG-01/2026/11/0001", r.number());
        assertEquals("GDG-01", r.warehouseCode());
        assertEquals(25, r.items().get(0).totalSlop());
        List<DeliveryNoteResponse.Pick> picks = r.items().get(0).picks();
        assertEquals(2, picks.size());
        assertEquals("A-01-01-1", picks.get(0).locationCode());
        assertEquals(10, picks.get(0).slop());
        assertEquals("A-01-01-2", picks.get(1).locationCode());
        assertEquals(15, picks.get(1).slop());
        assertEquals(0, oldBatch.getQuantityRemaining());
        assertEquals(25, newBatch.getQuantityRemaining());
        ArgumentCaptor<StockMovement> m = ArgumentCaptor.forClass(StockMovement.class);
        verify(movements, times(2)).save(m.capture());
        assertTrue(m.getAllValues().stream().allMatch(x -> x.getType() == MovementType.OUT && x.getDeliveryNote() != null));
    }

    @Test
    void exactFinishOfOneBatchTouchesOnlyThatBatch() {
        DeliveryNoteResponse r = service.create(req(10, QuantityUnit.SLOP));
        assertEquals(1, r.items().get(0).picks().size());
        assertEquals(0, oldBatch.getQuantityRemaining());
        assertEquals(40, newBatch.getQuantityRemaining());
    }

    @Test
    void cartonRequestConvertsAndShowsCartonsAndRest() {
        DeliveryNoteResponse r = service.create(req(1, QuantityUnit.CARTON));
        assertEquals(20, r.items().get(0).totalSlop());
        assertEquals(1, r.items().get(0).cartons());
        assertEquals(0, r.items().get(0).slopRest());
        assertEquals(10, r.items().get(0).picks().get(0).slopRest() + r.items().get(0).picks().get(0).cartons() * 20);
    }

    @Test
    void shortageChangesNothingAndListsProduct() {
        when(entries.sumRemaining(product.getId())).thenReturn(80L); // 50 here, 30 in other warehouses
        InsufficientStockException e = assertThrows(InsufficientStockException.class, () -> service.create(req(51, QuantityUnit.SLOP)));
        assertEquals(1, e.getShortages().size());
        assertEquals(51, e.getShortages().get(0).requestedSlop());
        assertEquals(50, e.getShortages().get(0).availableSlop());
        assertEquals(30, e.getShortages().get(0).availableElsewhereSlop());
        assertEquals(10, oldBatch.getQuantityRemaining());
        assertEquals(40, newBatch.getQuantityRemaining());
        verify(notes, never()).save(any());
        verify(movements, never()).save(any());
    }

    @Test
    void duplicateProductUnknownCustomerUnknownProduct() {
        DeliveryNoteRequest dup = new DeliveryNoteRequest(customer.getId(), null, null, List.of(
                new DeliveryNoteRequest.Item(product.getId(), 1, QuantityUnit.SLOP),
                new DeliveryNoteRequest.Item(product.getId(), 2, QuantityUnit.SLOP)));
        assertEquals(400, assertThrows(ResponseStatusException.class, () -> service.create(dup)).getStatusCode().value());

        DeliveryNoteRequest noCustomer = new DeliveryNoteRequest(UUID.randomUUID(), null, null, req(1, QuantityUnit.SLOP).items());
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> service.create(noCustomer)).getStatusCode().value());

        DeliveryNoteRequest noProduct = new DeliveryNoteRequest(customer.getId(), null, null,
                List.of(new DeliveryNoteRequest.Item(UUID.randomUUID(), 1, QuantityUnit.SLOP)));
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> service.create(noProduct)).getStatusCode().value());
    }

    @Test
    void locksProductsInSortedOrder() {
        Product a = TestData.product(20), b = TestData.product(20);
        Product first = a.getId().compareTo(b.getId()) < 0 ? a : b, second = first == a ? b : a;
        for (Product p : List.of(a, b)) {
            when(products.findByIdForUpdate(p.getId())).thenReturn(Optional.of(p));
            when(entries.findFifo(p.getId(), warehouseId)).thenReturn(List.of(TestData.entry(p, rackOld, 5, 5, TestData.NOW)));
        }
        // request lists them in the opposite order
        service.create(new DeliveryNoteRequest(customer.getId(), null, null, List.of(
                new DeliveryNoteRequest.Item(second.getId(), 1, QuantityUnit.SLOP),
                new DeliveryNoteRequest.Item(first.getId(), 1, QuantityUnit.SLOP))));
        var order = inOrder(products);
        order.verify(products).findByIdForUpdate(first.getId());
        order.verify(products).findByIdForUpdate(second.getId());
    }

    @Test
    void getRebuildsPickListFromMovements() {
        DeliveryNote n = DeliveryNote.builder().id(UUID.randomUUID()).number("SJ/2026/11/0007").customer(customer).warehouse(TestData.WAREHOUSE).issuedAt(TestData.NOW).build();
        StockMovement m = StockMovement.builder().stockEntry(oldBatch).type(MovementType.OUT).quantity(7).deliveryNote(n).build();
        when(notes.findById(n.getId())).thenReturn(Optional.of(n));
        when(movements.findByDeliveryNote(n.getId())).thenReturn(List.of(m));
        DeliveryNoteResponse r = service.get(n.getId());
        assertEquals("SJ/2026/11/0007", r.number());
        assertEquals(7, r.items().get(0).totalSlop());
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> service.get(UUID.randomUUID())).getStatusCode().value());
    }

    @Test
    void listMapsNotes() {
        DeliveryNote n = DeliveryNote.builder().id(UUID.randomUUID()).number("SJ/1").customer(customer).warehouse(TestData.WAREHOUSE).issuedAt(TestData.NOW).build();
        when(notes.findAll(any(Specification.class), any(org.springframework.data.domain.Pageable.class))).thenReturn(new PageImpl<>(List.of(n)));
        var page = service.list(null, null, null, null, PageRequest.of(0, 5));
        assertEquals("C1", page.getContent().get(0).customerCode());
    }

    @Test
    void numberGeneratorFormatsKeyAndNumber() {
        EntityManager em = mock(EntityManager.class);
        Query q = mock(Query.class);
        when(em.createNativeQuery(anyString())).thenReturn(q);
        when(q.setParameter(anyString(), any())).thenReturn(q);
        when(q.getSingleResult()).thenReturn(12L);
        String number = new DocumentNumberGenerator(em).next("SJ", "GDG-02", LocalDateTime.of(2026, 3, 9, 10, 0));
        assertEquals("SJ/GDG-02/2026/03/0012", number);
        // one counter per document type, warehouse and month
        verify(q).setParameter("key", "SJ-GDG-02-2026-03");
    }

    @Test
    void takesOnlyFromTheRequestedWarehouse() {
        Warehouse other = TestData.warehouse("GDG-02");
        when(access.resolve(other.getId())).thenReturn(other);
        when(entries.findFifo(product.getId(), other.getId())).thenReturn(List.of());
        DeliveryNoteRequest fromOther = new DeliveryNoteRequest(customer.getId(), other.getId(), null,
                List.of(new DeliveryNoteRequest.Item(product.getId(), 1, QuantityUnit.SLOP)));
        assertThrows(InsufficientStockException.class, () -> service.create(fromOther));
        assertEquals(10, oldBatch.getQuantityRemaining());
        verify(entries, never()).findFifo(product.getId(), warehouseId);
    }

    @Test
    void userWithoutAccessToTheWarehouseChangesNothing() {
        doThrow(new ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "no")).when(access).check(any(), any());
        assertEquals(403, assertThrows(ResponseStatusException.class, () -> service.create(req(1, QuantityUnit.SLOP))).getStatusCode().value());
        verify(products, never()).findByIdForUpdate(any());
        verify(notes, never()).save(any());
    }
}
