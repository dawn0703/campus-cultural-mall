package cn.edu.qhucraft.order;

import cn.edu.qhucraft.auth.ActorDirectory;
import cn.edu.qhucraft.catalog.application.CatalogDtos.LockedSku;
import cn.edu.qhucraft.catalog.application.InventoryPort;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.security.SessionUser;
import cn.edu.qhucraft.order.application.OrderCartPort;
import cn.edu.qhucraft.order.application.OrderCartPort.CheckoutLine;
import cn.edu.qhucraft.order.application.OrderCartPort.SkuSnapshot;
import cn.edu.qhucraft.order.application.OrderDtos.CancelRequest;
import cn.edu.qhucraft.order.application.OrderDtos.CreateOrderRequest;
import cn.edu.qhucraft.order.application.OrderDtos.CreateOutcome;
import cn.edu.qhucraft.order.application.OrderDtos.ReservationRequest;
import cn.edu.qhucraft.order.application.OrderDtos.VerifyPickupRequest;
import cn.edu.qhucraft.order.application.OrderPickupPort;
import cn.edu.qhucraft.order.application.OrderPickupPort.Reservation;
import cn.edu.qhucraft.order.application.OrderPickupPort.SlotSnapshot;
import cn.edu.qhucraft.order.application.TransactionalOrderCommands;
import cn.edu.qhucraft.order.persistence.OrderItemRow;
import cn.edu.qhucraft.order.persistence.OrderMapper;
import cn.edu.qhucraft.order.persistence.OrderRow;
import cn.edu.qhucraft.pickup.application.PickupDtos.LockedSlot;
import cn.edu.qhucraft.pickup.application.PickupPolicy;
import cn.edu.qhucraft.pickup.application.SlotCapacityPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Coordinator-only unit tests for {@link TransactionalOrderCommands}. These tests
 * exercise transaction boundaries and port interactions with mocks; they are NOT
 * real-database concurrency tests.
 */
class OrderCommandsTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-21T00:00:00Z"), ZONE);
    private static final long USER_ID = 7L;
    private static final long POINT_ID = 3L;
    private static final long SLOT_ID = 11L;
    private static final long SKU_ID = 501L;
    private static final long PRODUCT_ID = 900L;
    private static final long CART_ID = 41L;
    private static final String KEY = "a1b2c3d4-2222-4333-8444-555555555555";

    private OrderMapper mapper;
    private ActorDirectory actors;
    private InventoryPort inventory;
    private SlotCapacityPort capacity;
    private PickupPolicy policy;
    private OrderCartPort cart;
    private OrderPickupPort pickup;
    private TrackingTxManager txManager;
    private TransactionalOrderCommands commands;

    @BeforeEach
    void setUp() {
        mapper = mock(OrderMapper.class);
        actors = mock(ActorDirectory.class);
        inventory = mock(InventoryPort.class);
        capacity = mock(SlotCapacityPort.class);
        policy = mock(PickupPolicy.class);
        cart = mock(OrderCartPort.class);
        pickup = mock(OrderPickupPort.class);
        txManager = new TrackingTxManager();
        commands = new TransactionalOrderCommands(mapper, actors, inventory, capacity, policy, cart, pickup,
                txManager, CLOCK);
        when(actors.requireActive(USER_ID)).thenReturn(new SessionUser(USER_ID, "alice", "MEMBER", null));
    }

    // ---------------------------------------------------------------- helpers

    private static LocalDateTime at(String iso) {
        return LocalDateTime.parse(iso);
    }

    private SlotSnapshot slot(long id, long pointId, String start, String end, int cap, int booked) {
        return new SlotSnapshot(id, pointId, "Point", "Addr", "ACTIVE", at(start), at(end), cap, booked, "OPEN");
    }

    private LockedSlot locked(long id, long pointId, String start, String end, int cap, int booked) {
        return new LockedSlot(id, pointId, at(start), at(end), cap, booked, "OPEN");
    }

    private void stubCreateHappyPath(AtomicReference<OrderRow> captured) {
        when(cart.lockSelected(eq(USER_ID), anyList())).thenReturn(List.of(new CheckoutLine(CART_ID, SKU_ID, 2)));
        when(pickup.describeSlot(SLOT_ID)).thenReturn(slot(SLOT_ID, POINT_ID, "2026-11-22T09:00:00", "2026-11-22T11:00:00", 10, 0));
        when(capacity.lockSlots(anyList())).thenReturn(List.of(locked(SLOT_ID, POINT_ID, "2026-11-22T09:00:00", "2026-11-22T11:00:00", 10, 0)));
        when(pickup.snapshotAfterLocks(SLOT_ID)).thenReturn(slot(SLOT_ID, POINT_ID, "2026-11-22T09:00:00", "2026-11-22T11:00:00", 10, 0));
        when(inventory.lockSkus(anyList())).thenReturn(List.of(new LockedSku(SKU_ID, PRODUCT_ID, new BigDecimal("20.00"), 50, "ON_SALE", "ACTIVE")));
        when(cart.snapshots(anyList())).thenReturn(List.of(new SkuSnapshot(SKU_ID, PRODUCT_ID, "Mug", "Red", null)));
        when(mapper.insertOrder(any(OrderRow.class))).thenAnswer(inv -> {
            OrderRow row = inv.getArgument(0);
            row.setId(1000L);
            captured.set(row);
            return 1;
        });
        when(mapper.insertItem(any(OrderItemRow.class))).thenReturn(1);


        when(pickup.createReservation(anyLong(), anyString(), any(SlotSnapshot.class))).thenReturn(1);
        when(mapper.insertEvent(anyLong(), any(), anyString(), any(), anyString(), any(), any(), anyString(), any())).thenReturn(1);
        when(cart.removeSelected(eq(USER_ID), anyList())).thenReturn(1);
    }

    private CreateOrderRequest request(List<Long> cartIds, long slotId, String name, String phone, String note) {
        return new CreateOrderRequest(cartIds, slotId, name, phone, note);
    }

    // ---------------------------------------------------------------- create

    @Test
    void createSuccessCanonicalizesAndComputesTotal() {
        AtomicReference<OrderRow> captured = new AtomicReference<>();
        stubCreateHappyPath(captured);

        String upperKey = KEY.toUpperCase();
        CreateOutcome outcome = commands.createWithOutcome(USER_ID, upperKey,
                request(List.of(CART_ID, CART_ID), SLOT_ID, "  Alice  ", " 13800000000 ", " note "));

        assertTrue(outcome.created());
        assertEquals("PLACED", outcome.order().status());
        assertEquals("40.00", outcome.order().totalAmount());
        OrderRow row = captured.get();
        assertNotNull(row);
        assertEquals(KEY, row.getIdempotencyKey());
        assertEquals("Alice", row.getContactName());
        assertEquals("13800000000", row.getContactPhone());
        assertEquals("note", row.getCustomerNote());
        assertEquals(new BigDecimal("40.00"), row.getTotalAmount());
        assertEquals(64, row.getRequestHash().length());
        verify(cart, times(1)).removeSelected(eq(USER_ID), anyList());
        verify(pickup, times(1)).createReservation(anyLong(), anyString(), any(SlotSnapshot.class));
        verify(capacity, times(1)).reserve(SLOT_ID);
        verify(inventory, times(1)).deduct(eq(SKU_ID), eq(2));
        assertEquals(1, txManager.commits.get());
        assertEquals(0, txManager.rollbacks.get());
    }

    @Test
    void createReplaySameRequestBypassesCartAndInventory() {
        AtomicReference<OrderRow> captured = new AtomicReference<>();
        stubCreateHappyPath(captured);
        commands.createWithOutcome(USER_ID, KEY, request(List.of(CART_ID), SLOT_ID, "Alice", "13800000000", ""));
        OrderRow saved = captured.get();

        when(mapper.findByRequest(USER_ID, KEY)).thenReturn(saved);
        CreateOutcome replay = commands.createWithOutcome(USER_ID, KEY,
                request(List.of(CART_ID), SLOT_ID, "Alice", "13800000000", ""));

        assertFalse(replay.created());
        assertEquals(saved.getOrderNo(), replay.order().orderNo());
        verify(cart, times(1)).lockSelected(eq(USER_ID), anyList());
        verify(inventory, times(1)).lockSkus(anyList());
    }

    @Test
    void createDifferentRequestSameKeyConflicts() {
        AtomicReference<OrderRow> captured = new AtomicReference<>();
        stubCreateHappyPath(captured);
        commands.createWithOutcome(USER_ID, KEY, request(List.of(CART_ID), SLOT_ID, "Alice", "13800000000", ""));
        OrderRow saved = captured.get();

        when(mapper.findByRequest(USER_ID, KEY)).thenReturn(saved);
        DomainException ex = assertThrows(DomainException.class, () -> commands.createWithOutcome(USER_ID, KEY,
                request(List.of(CART_ID), SLOT_ID, "Bob", "13800000000", "")));
        assertEquals(HttpStatus.CONFLICT.value(), ex.getStatus().value());
        assertEquals("IDEMPOTENCY_CONFLICT", ex.getCode());
    }

    @Test
    void createMissingCartRollsBackWithoutSideEffects() {
        when(cart.lockSelected(eq(USER_ID), anyList())).thenReturn(List.of());

        DomainException ex = assertThrows(DomainException.class, () -> commands.createWithOutcome(USER_ID, KEY,
                request(List.of(CART_ID), SLOT_ID, "Alice", "13800000000", "")));
        assertEquals(HttpStatus.CONFLICT.value(), ex.getStatus().value());
        verify(cart, never()).removeSelected(anyLong(), anyList());
        verify(pickup, never()).createReservation(anyLong(), anyString(), any(SlotSnapshot.class));
        verify(capacity, never()).reserve(anyLong());
        assertEquals(0, txManager.commits.get());
        assertEquals(1, txManager.rollbacks.get());
    }

    @Test
    void createFailedReserveRollsBack() {
        AtomicReference<OrderRow> captured = new AtomicReference<>();
        stubCreateHappyPath(captured);
        org.mockito.Mockito.doThrow(new IllegalStateException("boom")).when(capacity).reserve(SLOT_ID);

        assertThrows(IllegalStateException.class, () -> commands.createWithOutcome(USER_ID, KEY,
                request(List.of(CART_ID), SLOT_ID, "Alice", "13800000000", "")));
        verify(cart, never()).removeSelected(anyLong(), anyList());
        verify(pickup, never()).createReservation(anyLong(), anyString(), any(SlotSnapshot.class));
        assertEquals(0, txManager.commits.get());
        assertEquals(1, txManager.rollbacks.get());
    }

    @Test
    void createDuplicateKeyReplaysOnlyAfterRollback() {
        AtomicReference<OrderRow> captured = new AtomicReference<>();
        stubCreateHappyPath(captured);
        when(mapper.insertOrder(any(OrderRow.class))).thenThrow(new DuplicateKeyException("dup"));
        OrderRow existing = new OrderRow();
        existing.setOrderNo("QHEXISTING");
        existing.setStatus("PLACED");
        existing.setTotalAmount(new BigDecimal("40.00"));
        existing.setPaymentMode("PAY_AT_PICKUP");
        existing.setRequestHash("placeholder");
        when(mapper.findByRequest(USER_ID, KEY)).thenAnswer(inv -> txManager.rollbacks.get() > 0 ? existing : null);

        // hash mismatch -> conflict, but rollback must have happened first
        DomainException ex = assertThrows(DomainException.class, () -> commands.createWithOutcome(USER_ID, KEY,
                request(List.of(CART_ID), SLOT_ID, "Alice", "13800000000", "")));
        assertEquals(HttpStatus.CONFLICT.value(), ex.getStatus().value());
        assertEquals(1, txManager.rollbacks.get());
        assertEquals(0, txManager.commits.get());
    }

    // ---------------------------------------------------------------- cancel

    private OrderRow placedOrder(long ownerId) {
        OrderRow row = new OrderRow();
        row.setId(2000L);
        row.setOrderNo("QHORDER1");
        row.setUserId(ownerId);
        row.setStatus("PLACED");
        row.setTotalAmount(new BigDecimal("40.00"));
        row.setPaymentMode("PAY_AT_PICKUP");
        return row;
    }

    private void stubCancelHappyPath(OrderRow order) {
        when(mapper.lockByNo(order.getOrderNo())).thenReturn(order);
        when(pickup.findReservation(order.getId())).thenReturn(new Reservation(order.getId(), SLOT_ID, "ABCDEFGHIJKL", "BOOKED"));
        when(pickup.describeSlot(SLOT_ID)).thenReturn(slot(SLOT_ID, POINT_ID, "2026-11-22T09:00:00", "2026-11-22T11:00:00", 10, 1));
        when(capacity.lockSlots(anyList())).thenReturn(List.of(locked(SLOT_ID, POINT_ID, "2026-11-22T09:00:00", "2026-11-22T11:00:00", 10, 1)));
        OrderItemRow item = new OrderItemRow();
        item.setSkuId(SKU_ID);
        item.setQuantity(2);
        when(mapper.items(order.getId())).thenReturn(List.of(item));
        when(inventory.lockSkus(anyList())).thenReturn(List.of(new LockedSku(SKU_ID, PRODUCT_ID, new BigDecimal("20.00"), 50, "ON_SALE", "ACTIVE")));


        when(pickup.cancelReservation(order.getId())).thenReturn(1);
        when(mapper.setCancelled(eq(order.getId()), anyString(), any())).thenReturn(1);
        when(mapper.insertEvent(anyLong(), any(), anyString(), any(), anyString(), any(), any(), anyString(), any())).thenReturn(1);
    }

    @Test
    void cancelAlreadyCancelledOwnScopeNoSideEffects() {
        OrderRow order = placedOrder(USER_ID);
        order.setStatus("CANCELLED");
        when(mapper.lockByNo(order.getOrderNo())).thenReturn(order);
        when(pickup.findReservation(order.getId())).thenReturn(new Reservation(order.getId(), SLOT_ID, "ABCDEFGHIJKL", "CANCELLED"));
        when(pickup.describeSlot(SLOT_ID)).thenReturn(slot(SLOT_ID, POINT_ID, "2026-11-22T09:00:00", "2026-11-22T11:00:00", 10, 1));

        commands.cancel(USER_ID, order.getOrderNo(), new CancelRequest("dup"));
        verify(inventory, never()).restore(anyLong(), anyInt());
        verify(capacity, never()).release(anyLong());
        verify(mapper, never()).insertEvent(anyLong(), any(), anyString(), any(), anyString(), any(), any(), anyString(), any());
    }

    @Test
    void cancelCrossPointStaffForbiddenEvenCancelled() {
        OrderRow order = placedOrder(USER_ID);
        order.setStatus("CANCELLED");
        when(actors.requireActive(99L)).thenReturn(new SessionUser(99L, "staff", "STAFF", 999L));
        when(mapper.lockByNo(order.getOrderNo())).thenReturn(order);
        when(pickup.findReservation(order.getId())).thenReturn(new Reservation(order.getId(), SLOT_ID, "ABCDEFGHIJKL", "CANCELLED"));
        when(pickup.describeSlot(SLOT_ID)).thenReturn(slot(SLOT_ID, POINT_ID, "2026-11-22T09:00:00", "2026-11-22T11:00:00", 10, 1));

        DomainException ex = assertThrows(DomainException.class,
                () -> commands.cancelByStaff(99L, order.getOrderNo(), new CancelRequest("x")));
        assertEquals(HttpStatus.FORBIDDEN.value(), ex.getStatus().value());
    }

    @Test
    void cancelByStaffRejectsMember() {
        DomainException ex = assertThrows(DomainException.class,
                () -> commands.cancelByStaff(USER_ID, "QHORDER1", new CancelRequest("x")));
        assertEquals(HttpStatus.FORBIDDEN.value(), ex.getStatus().value());
    }

    @Test
    void cancelWrongOwnerNotFound() {
        when(actors.requireActive(USER_ID + 1)).thenReturn(new SessionUser(USER_ID + 1, "other", "MEMBER", null));
        OrderRow order = placedOrder(USER_ID);
        when(mapper.lockByNo(order.getOrderNo())).thenReturn(order);
        DomainException ex = assertThrows(DomainException.class,
                () -> commands.cancel(USER_ID + 1, order.getOrderNo(), new CancelRequest("x")));
        assertEquals(HttpStatus.NOT_FOUND.value(), ex.getStatus().value());
    }

    @Test
    void cancelFirstRestoresAndReleasesExactlyOnce() {
        OrderRow order = placedOrder(USER_ID);
        stubCancelHappyPath(order);

        commands.cancel(USER_ID, order.getOrderNo(), new CancelRequest("changed mind"));
        commands.cancel(USER_ID, order.getOrderNo(), new CancelRequest("same request"));
        verify(inventory, times(1)).restore(eq(SKU_ID), eq(2));
        verify(capacity, times(1)).release(SLOT_ID);
        verify(pickup, times(1)).cancelReservation(order.getId());
        verify(mapper, times(1)).insertEvent(eq(order.getId()), eq(USER_ID), eq("CANCEL"), eq("PLACED"), eq("CANCELLED"), eq(SLOT_ID), any(), anyString(), any());
        assertEquals(2, txManager.commits.get());
    }

    // ------------------------------------------------------------ reschedule

    @Test
    void rescheduleFullNewSlotRollsBack() {
        OrderRow order = placedOrder(USER_ID);
        long newSlot = 12L;
        when(mapper.lockByNo(order.getOrderNo())).thenReturn(order);
        when(pickup.findReservation(order.getId())).thenReturn(new Reservation(order.getId(), SLOT_ID, "ABCDEFGHIJKL", "BOOKED"));
        when(pickup.describeSlot(SLOT_ID)).thenReturn(slot(SLOT_ID, POINT_ID, "2026-11-22T09:00:00", "2026-11-22T11:00:00", 10, 1));
        when(pickup.describeSlot(newSlot)).thenReturn(slot(newSlot, POINT_ID, "2026-11-23T09:00:00", "2026-11-23T11:00:00", 5, 5));
        when(capacity.lockSlots(anyList())).thenReturn(List.of(
                locked(SLOT_ID, POINT_ID, "2026-11-22T09:00:00", "2026-11-22T11:00:00", 10, 1),
                locked(newSlot, POINT_ID, "2026-11-23T09:00:00", "2026-11-23T11:00:00", 5, 5)));
        when(pickup.snapshotAfterLocks(SLOT_ID)).thenReturn(slot(SLOT_ID, POINT_ID, "2026-11-22T09:00:00", "2026-11-22T11:00:00", 10, 1));
        when(pickup.snapshotAfterLocks(newSlot)).thenReturn(slot(newSlot, POINT_ID, "2026-11-23T09:00:00", "2026-11-23T11:00:00", 5, 5));
        org.mockito.Mockito.doThrow(new DomainException(HttpStatus.CONFLICT, "SLOT_FULL", "full")).when(capacity).reserve(newSlot);

        assertThrows(DomainException.class, () -> commands.reschedule(USER_ID, order.getOrderNo(), new ReservationRequest(newSlot)));
        verify(capacity, never()).release(anyLong());
        verify(pickup, never()).rescheduleReservation(anyLong(), any(SlotSnapshot.class));
        assertEquals(1, txManager.rollbacks.get());
        assertEquals(0, txManager.commits.get());
    }

    @Test
    void rescheduleLocksPointsAndSlotsInSortedOrder() {
        OrderRow order = placedOrder(USER_ID);
        long newSlot = 5L;
        long otherPoint = 2L;
        when(mapper.lockByNo(order.getOrderNo())).thenReturn(order);
        when(pickup.findReservation(order.getId())).thenReturn(new Reservation(order.getId(), SLOT_ID, "ABCDEFGHIJKL", "BOOKED"));
        when(pickup.describeSlot(SLOT_ID)).thenReturn(slot(SLOT_ID, POINT_ID, "2026-11-22T09:00:00", "2026-11-22T11:00:00", 10, 1));
        when(pickup.describeSlot(newSlot)).thenReturn(slot(newSlot, otherPoint, "2026-11-23T09:00:00", "2026-11-23T11:00:00", 5, 0));
        when(capacity.lockSlots(anyList())).thenReturn(List.of(
                locked(newSlot, otherPoint, "2026-11-23T09:00:00", "2026-11-23T11:00:00", 5, 0),
                locked(SLOT_ID, POINT_ID, "2026-11-22T09:00:00", "2026-11-22T11:00:00", 10, 1)));
        when(pickup.snapshotAfterLocks(SLOT_ID)).thenReturn(slot(SLOT_ID, POINT_ID, "2026-11-22T09:00:00", "2026-11-22T11:00:00", 10, 1));
        when(pickup.snapshotAfterLocks(newSlot)).thenReturn(slot(newSlot, otherPoint, "2026-11-23T09:00:00", "2026-11-23T11:00:00", 5, 0));


        when(pickup.rescheduleReservation(anyLong(), any(SlotSnapshot.class))).thenReturn(1);
        when(mapper.insertEvent(anyLong(), any(), anyString(), any(), anyString(), any(), any(), anyString(), any())).thenReturn(1);

        commands.reschedule(USER_ID, order.getOrderNo(), new ReservationRequest(newSlot));

        List<Long> expectedPoints = new ArrayList<>(List.of(otherPoint, POINT_ID));
        expectedPoints.sort(Long::compareTo);
        verify(capacity).lockPoints(expectedPoints);
        List<Long> expectedSlots = new ArrayList<>(List.of(newSlot, SLOT_ID));
        expectedSlots.sort(Long::compareTo);
        verify(capacity).lockSlots(expectedSlots);
        verify(capacity, times(1)).reserve(newSlot);
        verify(capacity, times(1)).release(SLOT_ID);
    }

    // ---------------------------------------------------------------- verify

    private OrderRow readyOrder() {
        OrderRow row = placedOrder(USER_ID);
        row.setStatus("READY");
        return row;
    }

    private void stubVerifyBase(OrderRow order, String code, String start, String end) {
        when(actors.requireActive(50L)).thenReturn(new SessionUser(50L, "staff", "STAFF", POINT_ID));
        when(pickup.findOrderIdByPickupCode(code)).thenReturn(order.getId());
        when(mapper.lockById(order.getId())).thenReturn(order);
        when(pickup.findReservation(order.getId())).thenReturn(new Reservation(order.getId(), SLOT_ID, code, "BOOKED"));
        when(pickup.describeSlot(SLOT_ID)).thenReturn(slot(SLOT_ID, POINT_ID, start, end, 10, 1));
        when(capacity.lockSlots(anyList())).thenReturn(List.of(locked(SLOT_ID, POINT_ID, start, end, 10, 1)));
        when(pickup.snapshotAfterLocks(SLOT_ID)).thenReturn(slot(SLOT_ID, POINT_ID, start, end, 10, 1));
    }

    @Test
    void verifyCompletedCollectedReplayNoWrites() {
        OrderRow order = readyOrder();
        order.setStatus("COMPLETED");
        String code = "ABCDEFGHIJKL";
        when(actors.requireActive(50L)).thenReturn(new SessionUser(50L, "staff", "STAFF", POINT_ID));
        when(pickup.findOrderIdByPickupCode(code)).thenReturn(order.getId());
        when(mapper.lockById(order.getId())).thenReturn(order);
        when(pickup.findReservation(order.getId())).thenReturn(new Reservation(order.getId(), SLOT_ID, code, "COLLECTED"));
        when(pickup.describeSlot(SLOT_ID)).thenReturn(slot(SLOT_ID, POINT_ID, "2026-11-22T09:00:00", "2026-11-22T11:00:00", 10, 1));

        commands.verify(50L, new VerifyPickupRequest(code, true));
        verify(mapper, never()).setCompleted(anyLong(), anyLong(), any());
        verify(pickup, never()).collectReservation(anyLong(), anyLong(), any());
        verify(capacity, never()).release(anyLong());
        verify(capacity, never()).reserve(anyLong());
    }

    @Test
    void verifyCrossPointForbiddenEvenCompleted() {
        OrderRow order = readyOrder();
        order.setStatus("COMPLETED");
        String code = "ABCDEFGHIJKL";
        when(actors.requireActive(51L)).thenReturn(new SessionUser(51L, "staff", "STAFF", 999L));
        when(pickup.findOrderIdByPickupCode(code)).thenReturn(order.getId());
        when(mapper.lockById(order.getId())).thenReturn(order);
        when(pickup.findReservation(order.getId())).thenReturn(new Reservation(order.getId(), SLOT_ID, code, "COLLECTED"));
        when(pickup.describeSlot(SLOT_ID)).thenReturn(slot(SLOT_ID, POINT_ID, "2026-11-22T09:00:00", "2026-11-22T11:00:00", 10, 1));

        DomainException ex = assertThrows(DomainException.class,
                () -> commands.verify(51L, new VerifyPickupRequest(code, true)));
        assertEquals(HttpStatus.FORBIDDEN.value(), ex.getStatus().value());
    }

    @Test
    void verifyAtStartInclusiveSucceeds() {
        OrderRow order = readyOrder();
        String code = "ABCDEFGHIJKL";
        // window starts exactly at fixed clock instant (2026-11-21T08:00 Asia/Shanghai)
        stubVerifyBase(order, code, "2026-11-21T08:00:00", "2026-11-21T10:00:00");
        when(pickup.collectReservation(anyLong(), anyLong(), any())).thenReturn(1);
        when(mapper.setCompleted(anyLong(), anyLong(), any())).thenReturn(1);
        when(mapper.insertEvent(anyLong(), any(), anyString(), any(), anyString(), any(), any(), anyString(), any())).thenReturn(1);

        commands.verify(50L, new VerifyPickupRequest(code, true));
        verify(pickup, times(1)).collectReservation(eq(order.getId()), eq(50L), any());
        verify(mapper, times(1)).setCompleted(eq(order.getId()), eq(50L), any());
        verify(capacity, never()).release(anyLong());
        verify(inventory, never()).deduct(anyLong(), anyInt());
    }

    @Test
    void verifyAtEndExclusiveFails() {
        OrderRow order = readyOrder();
        String code = "ABCDEFGHIJKL";
        stubVerifyBase(order, code, "2026-11-21T06:00:00", "2026-11-21T08:00:00");

        DomainException ex = assertThrows(DomainException.class,
                () -> commands.verify(50L, new VerifyPickupRequest(code, true)));
        assertEquals(HttpStatus.CONFLICT.value(), ex.getStatus().value());
        verify(pickup, never()).collectReservation(anyLong(), anyLong(), any());
    }

    @Test
    void verifyConfirmPaidFalseRejected() {
        when(actors.requireActive(50L)).thenReturn(new SessionUser(50L,"staff","STAFF",POINT_ID));
        DomainException ex = assertThrows(DomainException.class,
                () -> commands.verify(50L, new VerifyPickupRequest("ABCDEFGHIJKL", false)));
        assertEquals(HttpStatus.BAD_REQUEST.value(), ex.getStatus().value());
    }

    // ---------------------------------------------------------------- tx mgr

    static final class TrackingTxManager extends AbstractPlatformTransactionManager {
        final AtomicInteger commits = new AtomicInteger();
        final AtomicInteger rollbacks = new AtomicInteger();

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            commits.incrementAndGet();
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
            rollbacks.incrementAndGet();
        }
    }
}
