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
import cn.edu.qhucraft.order.application.OrderDtos.OrderView;
import cn.edu.qhucraft.order.application.OrderDtos.ReservationRequest;
import cn.edu.qhucraft.order.application.OrderDtos.VerifyPickupRequest;
import cn.edu.qhucraft.order.application.OrderPickupPort;
import cn.edu.qhucraft.order.application.OrderPickupPort.Reservation;
import cn.edu.qhucraft.order.application.OrderPickupPort.SlotSnapshot;
import cn.edu.qhucraft.order.application.TransactionalOrderCommands;
import cn.edu.qhucraft.order.persistence.OrderMapper;
import cn.edu.qhucraft.pickup.application.PickupDtos.LockedSlot;
import cn.edu.qhucraft.pickup.application.PickupDtos.SlotView;
import cn.edu.qhucraft.pickup.application.PickupPolicy;
import cn.edu.qhucraft.pickup.application.SlotCapacityPort;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CONTRACT integration test for the order coordination lifecycle against a real MySQL
 * database. This test does NOT prove the final MZC production implementation nor the
 * full HTTP flow: the MZC adapters (SlotCapacityPort, OrderPickupPort, PickupPolicy)
 * are not yet submitted, so this test injects TEST-ONLY real JdbcTemplate-backed
 * implementations directly into a NEW TransactionalOrderCommands instance. The real
 * production OrderMapper, ActorDirectory, InventoryPort and OrderCartPort are taken
 * from the Spring context, and the real PlatformTransactionManager drives the
 * TransactionTemplate. The test ports perform real row locks / conditional capacity /
 * appointment SQL with checked affected counts, all inside the caller transaction.
 *
 * Requires RUN_MYSQL_TESTS=true and a dedicated campus_test_* database.
 */
@SpringBootTest
@ActiveProfiles("mysql")
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_TESTS", matches = "true")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MySqlOrderLifecycleTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2031-06-01T02:00:00Z"), ZONE);
    private static final String FIXTURE_HASH = "$2a$10$fixturefixturefixturefixturefixturefixturefixturefixtu";

    @Autowired
    private DataSource dataSource;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager txManager;
    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private ActorDirectory actorDirectory;
    @Autowired
    private InventoryPort inventoryPort;
    @Autowired
    private OrderCartPort orderCartPort;

    private ExecutorService executor;
    private TransactionalOrderCommands commands;

    @BeforeAll
    void guardAndInit() {
        String db = jdbc.queryForObject("SELECT DATABASE()", String.class);
        assertNotNull(db);
        assertTrue(db.matches("^campus_test_[A-Za-z0-9_]+$"), "refusing non-test database: " + db);
        Integer tables = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE()", Integer.class);
        if (tables != null && tables == 0) {
            ResourceDatabasePopulator pop = new ResourceDatabasePopulator();
            pop.addScript(new FileSystemResource("database/001_schema.sql"));
            pop.addScript(new FileSystemResource("database/002_categories.sql"));
            pop.execute(dataSource);
        } else {
            assertEquals(14, tables, "expected 14 tables in test database");
        }
        executor = Executors.newFixedThreadPool(4);
        commands = newCommands(new TestSlotCapacityPort(jdbc), new TestOrderPickupPort(jdbc),
                new TestPickupPolicy());
    }

    @AfterAll
    void shutdown() throws Exception {
        if (executor != null) {
            executor.shutdownNow();
            executor.awaitTermination(10, TimeUnit.SECONDS);
        }
    }

    private TransactionalOrderCommands newCommands(SlotCapacityPort capacity, OrderPickupPort pickup,
                                                   PickupPolicy policy) {
        return new TransactionalOrderCommands(orderMapper, actorDirectory, inventoryPort, capacity, policy,
                orderCartPort, pickup, txManager, FIXED_CLOCK);
    }

    // ================================================================ fixtures

    private String unique(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private long insert(String sql, Object... args) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            return ps;
        }, kh);
        Number key = kh.getKey();
        assertNotNull(key);
        return key.longValue();
    }

    private long createUser(String role, Long pointId) {
        String username = unique("u");
        return insert("INSERT INTO app_user (username, password_hash, display_name, role, assigned_pickup_point_id, status) "
                        + "VALUES (?,?,?,?,?, 'ACTIVE')",
                username, FIXTURE_HASH, "Fixture", role, pointId);
    }

    private long createPoint() {
        return insert("INSERT INTO pickup_point (name, address, status) VALUES (?,?, 'ACTIVE')",
                unique("P"), "Addr");
    }

    private long createSlot(long pointId, LocalDateTime start, LocalDateTime end, int capacity, int booked) {
        return insert("INSERT INTO pickup_slot (point_id, starts_at, ends_at, capacity, booked_count, status) "
                        + "VALUES (?,?,?,?,?, 'OPEN')",
                pointId, start, end, capacity, booked);
    }

    private long createProduct(String status) {
        Long catId = jdbc.queryForObject("SELECT id FROM category WHERE id = 21", Long.class);
        Long formId = jdbc.queryForObject("SELECT id FROM product_form WHERE id = 6", Long.class);
        return insert("INSERT INTO product (category_id, form_id, name, status) VALUES (?,?,?,?)",
                catId == null ? 21L : catId, formId == null ? 6L : formId, unique("Prod"), status);
    }

    private long createSku(long productId, BigDecimal price, int stock, String status) {
        return insert("INSERT INTO product_sku (product_id, sku_code, variant_code, spec_label, price, stock, status) "
                        + "VALUES (?,?,?,?,?,?,?)",
                productId, unique("SKU"), unique("V"), "Default", price, stock, status);
    }

    private long createCartItem(long userId, long skuId, int qty) {
        return insert("INSERT INTO cart_item (user_id, sku_id, quantity) VALUES (?,?,?)", userId, skuId, qty);
    }

    private LocalDateTime futureStart() {
        return LocalDateTime.now(FIXED_CLOCK).plusDays(3).withNano(0);
    }

    private record Fixture(long userId, long pointId, long slotId, long productId, long skuId, long cartItemId) {
    }

    private Fixture seed(String productStatus, String skuStatus, int stock, int qty) {
        long userId = createUser("MEMBER", null);
        long pointId = createPoint();
        LocalDateTime start = futureStart();
        long slotId = createSlot(pointId, start, start.plusHours(2), 10, 0);
        long productId = createProduct(productStatus);
        long skuId = createSku(productId, new BigDecimal("12.50"), stock, skuStatus);
        long cartItemId = createCartItem(userId, skuId, qty);
        return new Fixture(userId, pointId, slotId, productId, skuId, cartItemId);
    }

    private CreateOrderRequest request(Fixture fx) {
        return new CreateOrderRequest(List.of(fx.cartItemId()), fx.slotId(), "Contact", "13800000000", "note");
    }

    private int orderCount(long userId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM mall_order WHERE user_id = ?", Integer.class, userId);
    }

    private int stock(long skuId) {
        return jdbc.queryForObject("SELECT stock FROM product_sku WHERE id = ?", Integer.class, skuId);
    }

    private int booked(long slotId) {
        return jdbc.queryForObject("SELECT booked_count FROM pickup_slot WHERE id = ?", Integer.class, slotId);
    }

    private String orderStatus(String orderNo) {
        return jdbc.queryForObject("SELECT status FROM mall_order WHERE order_no = ?", String.class, orderNo);
    }

    private String pickupCode(long orderId) {
        return jdbc.queryForObject("SELECT pickup_code FROM pickup_reservation WHERE order_id = ?", String.class, orderId);
    }

    private long orderId(String orderNo) {
        return jdbc.queryForObject("SELECT id FROM mall_order WHERE order_no = ?", Long.class, orderNo);
    }

    // ================================================================ tests

    @Test
    void sequentialSameKeyReplayAfterCartRemovedReturnsSameOrder() {
        Fixture fx = seed("ON_SALE", "ACTIVE", 10, 2);
        String key = UUID.randomUUID().toString();
        CreateOutcome first = commands.createWithOutcome(fx.userId(), key, request(fx));
        assertTrue(first.created());
        assertEquals(1, orderCount(fx.userId()));
        assertEquals(8, stock(fx.skuId()));
        assertEquals(1, booked(fx.slotId()));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM cart_item WHERE id = ?", Integer.class, fx.cartItemId()));

        CreateOutcome replay = commands.createWithOutcome(fx.userId(), key, request(fx));
        assertFalse(replay.created());
        assertEquals(first.order().orderNo(), replay.order().orderNo());
        assertEquals(1, orderCount(fx.userId()));
        assertEquals(8, stock(fx.skuId()));
        assertEquals(1, booked(fx.slotId()));
    }

    @Test
    void changedPayloadSameKeyConflicts() {
        Fixture fx = seed("ON_SALE", "ACTIVE", 10, 1);
        String key = UUID.randomUUID().toString();
        commands.createWithOutcome(fx.userId(), key, request(fx));
        CreateOrderRequest changed = new CreateOrderRequest(List.of(fx.cartItemId()), fx.slotId(),
                "Other", "13800000000", "note");
        DomainException ex = assertThrows(DomainException.class,
                () -> commands.createWithOutcome(fx.userId(), key, changed));
        assertEquals("IDEMPOTENCY_CONFLICT", ex.getCode());
        assertEquals(1, orderCount(fx.userId()));
    }

    @Test
    void amountAndSnapshotsComeFromActualPrices() {
        Fixture fx = seed("ON_SALE", "ACTIVE", 10, 3);
        CreateOutcome outcome = commands.createWithOutcome(fx.userId(), UUID.randomUUID().toString(), request(fx));
        assertEquals("37.50", outcome.order().totalAmount());
        BigDecimal total = jdbc.queryForObject("SELECT total_amount FROM mall_order WHERE order_no = ?",
                BigDecimal.class, outcome.order().orderNo());
        assertEquals(0, new BigDecimal("37.50").compareTo(total));
        BigDecimal unit = jdbc.queryForObject("SELECT unit_price FROM order_item WHERE order_id = ?",
                BigDecimal.class, orderId(outcome.order().orderNo()));
        assertEquals(0, new BigDecimal("12.50").compareTo(unit));
        int qty = jdbc.queryForObject("SELECT quantity FROM order_item WHERE order_id = ?", Integer.class,
                orderId(outcome.order().orderNo()));
        assertEquals(3, qty);
    }

    @Test
    void differentUsersCartRejectedWithoutMutations() {
        Fixture fx = seed("ON_SALE", "ACTIVE", 10, 1);
        long otherUser = createUser("MEMBER", null);
        DomainException ex = assertThrows(DomainException.class,
                () -> commands.createWithOutcome(otherUser, UUID.randomUUID().toString(), request(fx)));
        assertEquals("NOT_FOUND", ex.getCode());
        assertEquals(0, orderCount(otherUser));
        assertEquals(10, stock(fx.skuId()));
        assertEquals(0, booked(fx.slotId()));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM cart_item WHERE id = ?", Integer.class, fx.cartItemId()));
    }

    @Test
    void offSaleSkuRefusesCreation() {
        Fixture fx = seed("OFF_SALE", "ACTIVE", 10, 1);
        DomainException ex = assertThrows(DomainException.class,
                () -> commands.createWithOutcome(fx.userId(), UUID.randomUUID().toString(), request(fx)));
        assertEquals("SKU_UNAVAILABLE", ex.getCode());
        assertEquals(0, orderCount(fx.userId()));
        assertEquals(10, stock(fx.skuId()));
        assertEquals(0, booked(fx.slotId()));
    }

    @Test
    void insufficientStockRollsBackWholeTransaction() {
        Fixture fx = seed("ON_SALE", "ACTIVE", 1, 5);
        DomainException ex = assertThrows(DomainException.class,
                () -> commands.createWithOutcome(fx.userId(), UUID.randomUUID().toString(), request(fx)));
        assertEquals("OUT_OF_STOCK", ex.getCode());
        assertEquals(0, orderCount(fx.userId()));
        assertEquals(1, stock(fx.skuId()));
        assertEquals(0, booked(fx.slotId()));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM cart_item WHERE id = ?", Integer.class, fx.cartItemId()));
    }

    @Test
    void injectedFailureAfterReserveRollsBackEverything() {
        Fixture fx = seed("ON_SALE", "ACTIVE", 10, 2);
        TestSlotCapacityPort failingCapacity = new TestSlotCapacityPort(jdbc);
        failingCapacity.failAfterReserve = true;
        TransactionalOrderCommands failing = newCommands(failingCapacity, new TestOrderPickupPort(jdbc),
                new TestPickupPolicy());
        assertThrows(RuntimeException.class,
                () -> failing.createWithOutcome(fx.userId(), UUID.randomUUID().toString(), request(fx)));
        assertEquals(0, orderCount(fx.userId()));
        assertEquals(10, stock(fx.skuId()));
        assertEquals(0, booked(fx.slotId()));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM order_event WHERE order_id IN "
                + "(SELECT id FROM mall_order WHERE user_id = ?)", Integer.class, fx.userId()));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM cart_item WHERE id = ?", Integer.class, fx.cartItemId()));
    }

    @Test
    void failureAfterCartDeletionRollsBackOrderReservationStockCapacityAndCart() {
        Fixture fx = seed("ON_SALE", "ACTIVE", 10, 2);
        OrderCartPort failingCart = new OrderCartPort() {
            public List<CheckoutLine> lockSelected(long userId, List<Long> ids) {
                return orderCartPort.lockSelected(userId, ids);
            }
            public List<SkuSnapshot> snapshots(List<Long> ids) { return orderCartPort.snapshots(ids); }
            public int removeSelected(long userId, List<Long> ids) {
                orderCartPort.removeSelected(userId, ids);
                throw new IllegalStateException("injected after all SQL mutations");
            }
        };
        var failing = new TransactionalOrderCommands(orderMapper, actorDirectory, inventoryPort,
                new TestSlotCapacityPort(jdbc), new TestPickupPolicy(), failingCart,
                new TestOrderPickupPort(jdbc), txManager, FIXED_CLOCK);
        assertThrows(IllegalStateException.class,
                () -> failing.createWithOutcome(fx.userId(), UUID.randomUUID().toString(), request(fx)));
        assertEquals(0, orderCount(fx.userId()));
        assertEquals(10, stock(fx.skuId()));
        assertEquals(0, booked(fx.slotId()));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM cart_item WHERE id=?",Integer.class,fx.cartItemId()));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM pickup_reservation WHERE slot_id=?",Integer.class,fx.slotId()));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM order_event WHERE actor_id=?",Integer.class,fx.userId()));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM order_item WHERE sku_id=?",Integer.class,fx.skuId()));
    }

    @Test
    void cancelTwiceRestoresOnceIncludingOffSaleAndDisabledSku() {
        Fixture fx = seed("ON_SALE", "ACTIVE", 10, 2);
        CreateOutcome outcome = commands.createWithOutcome(fx.userId(), UUID.randomUUID().toString(), request(fx));
        assertEquals(8, stock(fx.skuId()));
        jdbc.update("UPDATE product SET status='OFF_SALE' WHERE id = ?", fx.productId());
        jdbc.update("UPDATE product_sku SET status='DISABLED' WHERE id = ?", fx.skuId());

        commands.cancel(fx.userId(), outcome.order().orderNo(), new CancelRequest("changed mind"));
        assertEquals("CANCELLED", orderStatus(outcome.order().orderNo()));
        assertEquals(10, stock(fx.skuId()));
        assertEquals(0, booked(fx.slotId()));

        commands.cancel(fx.userId(), outcome.order().orderNo(), new CancelRequest("again"));
        assertEquals(10, stock(fx.skuId()));
        assertEquals(0, booked(fx.slotId()));
        assertEquals("CANCELLED", orderStatus(outcome.order().orderNo()));
    }

    @Test
    void fullTargetRescheduleLeavesOriginalReservationAndCapacity() {
        Fixture fx = seed("ON_SALE", "ACTIVE", 10, 1);
        CreateOutcome outcome = commands.createWithOutcome(fx.userId(), UUID.randomUUID().toString(), request(fx));
        LocalDateTime start = futureStart().plusDays(1);
        long fullSlot = createSlot(fx.pointId(), start, start.plusHours(2), 1, 1);
        DomainException ex = assertThrows(DomainException.class,
                () -> commands.reschedule(fx.userId(), outcome.order().orderNo(), new ReservationRequest(fullSlot)));
        assertEquals("SLOT_FULL", ex.getCode());
        assertEquals(1, booked(fx.slotId()));
        assertEquals(1, booked(fullSlot));
        long reservationSlot = jdbc.queryForObject("SELECT slot_id FROM pickup_reservation WHERE order_id = ?",
                Long.class, orderId(outcome.order().orderNo()));
        assertEquals(fx.slotId(), reservationSlot);
    }

    @Test
    void successfulReschedulePreservesSnapshotsAndHistory() {
        Fixture fx = seed("ON_SALE", "ACTIVE", 10, 1);
        CreateOutcome outcome = commands.createWithOutcome(fx.userId(), UUID.randomUUID().toString(), request(fx));
        long orderId = orderId(outcome.order().orderNo());
        String originalName = jdbc.queryForObject("SELECT product_name_snapshot FROM order_item WHERE order_id = ?",
                String.class, orderId);
        LocalDateTime start = futureStart().plusDays(1);
        long newSlot = createSlot(fx.pointId(), start, start.plusHours(2), 5, 0);

        commands.reschedule(fx.userId(), outcome.order().orderNo(), new ReservationRequest(newSlot));
        assertEquals(0, booked(fx.slotId()));
        assertEquals(1, booked(newSlot));
        long reservationSlot = jdbc.queryForObject("SELECT slot_id FROM pickup_reservation WHERE order_id = ?",
                Long.class, orderId);
        assertEquals(newSlot, reservationSlot);
        String afterName = jdbc.queryForObject("SELECT product_name_snapshot FROM order_item WHERE order_id = ?",
                String.class, orderId);
        assertEquals(originalName, afterName);
        int reschedules = jdbc.queryForObject("SELECT COUNT(*) FROM order_event WHERE order_id = ? AND event_type = 'RESCHEDULE'",
                Integer.class, orderId);
        assertEquals(1, reschedules);
    }

    @Test
    void staffCrossPointRejectsReadyCancelVerify() {
        Fixture fx = seed("ON_SALE", "ACTIVE", 10, 1);
        CreateOutcome outcome = commands.createWithOutcome(fx.userId(), UUID.randomUUID().toString(), request(fx));
        long otherPoint = createPoint();
        long staff = createUser("STAFF", otherPoint);
        String orderNo = outcome.order().orderNo();

        DomainException ready = assertThrows(DomainException.class, () -> commands.markReady(staff, orderNo));
        assertEquals("FORBIDDEN", ready.getCode());
        DomainException cancel = assertThrows(DomainException.class,
                () -> commands.cancelByStaff(staff, orderNo, new CancelRequest("x")));
        assertEquals("FORBIDDEN", cancel.getCode());
        long orderId = orderId(orderNo);
        String code = pickupCode(orderId);
        DomainException verify = assertThrows(DomainException.class,
                () -> commands.verify(staff, new VerifyPickupRequest(code, true)));
        assertEquals("FORBIDDEN", verify.getCode());
        assertEquals("PLACED", orderStatus(orderNo));
    }

    @Test
    void markReadyThenVerifyWindowAndDuplicateVerify() {
        Fixture fx = seed("ON_SALE", "ACTIVE", 10, 1);
        CreateOutcome outcome = commands.createWithOutcome(fx.userId(), UUID.randomUUID().toString(), request(fx));
        long orderId = orderId(outcome.order().orderNo());
        String code = pickupCode(orderId);
        long staff = createUser("STAFF", fx.pointId());

        commands.markReady(staff, outcome.order().orderNo());
        assertEquals("READY", orderStatus(outcome.order().orderNo()));

        // Fixed clock is before the slot start -> verify window rejects.
        DomainException early = assertThrows(DomainException.class,
                () -> commands.verify(staff, new VerifyPickupRequest(code, true)));
        assertEquals("VERIFY_WINDOW", early.getCode());

        // Change server test clock; persisted slot identity/time remains immutable.
        Clock startClock = Clock.fixed(futureStart().atZone(ZONE).toInstant(), ZONE);
        var startCommands = new TransactionalOrderCommands(orderMapper, actorDirectory, inventoryPort,
                new TestSlotCapacityPort(jdbc), new TestPickupPolicy(startClock),
                orderCartPort, new TestOrderPickupPort(jdbc), txManager, startClock);
        Clock endClock = Clock.fixed(futureStart().plusHours(2).atZone(ZONE).toInstant(), ZONE);
        var endCommands = new TransactionalOrderCommands(orderMapper, actorDirectory, inventoryPort,
                new TestSlotCapacityPort(jdbc), new TestPickupPolicy(endClock), orderCartPort,
                new TestOrderPickupPort(jdbc), txManager, endClock);
        DomainException atEnd = assertThrows(DomainException.class,
                () -> endCommands.verify(staff, new VerifyPickupRequest(code, true)));
        assertEquals("VERIFY_WINDOW", atEnd.getCode());
        OrderView verified = startCommands.verify(staff, new VerifyPickupRequest(code, true));
        assertEquals("COMPLETED", verified.status());
        BigDecimal paid = jdbc.queryForObject("SELECT paid_amount FROM mall_order WHERE id = ?", BigDecimal.class, orderId);
        assertEquals(0, new BigDecimal("12.50").compareTo(paid));
        assertNotNull(jdbc.queryForObject("SELECT paid_at FROM mall_order WHERE id = ?", LocalDateTime.class, orderId));
        assertEquals(staff, jdbc.queryForObject("SELECT paid_by FROM mall_order WHERE id = ?", Long.class, orderId));

        int eventsBefore = jdbc.queryForObject("SELECT COUNT(*) FROM order_event WHERE order_id = ?", Integer.class, orderId);
        int stockBefore = stock(fx.skuId());
        int bookedBefore = booked(fx.slotId());
        OrderView again = startCommands.verify(staff, new VerifyPickupRequest(code, true));
        assertEquals("COMPLETED", again.status());
        assertEquals(eventsBefore, jdbc.queryForObject("SELECT COUNT(*) FROM order_event WHERE order_id = ?", Integer.class, orderId));
        assertEquals(stockBefore, stock(fx.skuId()));
        assertEquals(bookedBefore, booked(fx.slotId()));
    }

    @Test
    void concurrentSameKeyCreatesExactlyOneOrder() throws Exception {
        Fixture fx = seed("ON_SALE", "ACTIVE", 10, 1);
        String key = UUID.randomUUID().toString();
        CountDownLatch start = new CountDownLatch(1);
        Callable<CreateOutcome> task = () -> {
            start.await();
            return createWithRetry(fx.userId(), key, request(fx));
        };
        Future<CreateOutcome> f1 = executor.submit(task);
        Future<CreateOutcome> f2 = executor.submit(task);
        start.countDown();
        CreateOutcome r1 = f1.get(30, TimeUnit.SECONDS);
        CreateOutcome r2 = f2.get(30, TimeUnit.SECONDS);
        assertEquals(r1.order().orderNo(), r2.order().orderNo());
        assertTrue(r1.created() ^ r2.created(), "exactly one first creation");
        assertEquals(1, orderCount(fx.userId()));
        assertEquals(9, stock(fx.skuId()));
        assertEquals(1, booked(fx.slotId()));
    }

    @Test
    void concurrentLastStockNoOverselling() throws Exception { race(1, 10, "OUT_OF_STOCK"); }

    @Test
    void concurrentLastCapacityNoOverbooking() throws Exception { race(10, 1, "SLOT_FULL"); }

    private void race(int initialStock, int initialCapacity, String expectedCode) throws Exception {
        // Two distinct users compete for the last stock unit and last capacity seat.
        long pointId = createPoint();
        LocalDateTime start = futureStart();
        long slotId = createSlot(pointId, start, start.plusHours(2), initialCapacity, 0);
        long productId = createProduct("ON_SALE");
        long skuId = createSku(productId, new BigDecimal("9.99"), initialStock, "ACTIVE");
        long userA = createUser("MEMBER", null);
        long userB = createUser("MEMBER", null);
        long cartA = createCartItem(userA, skuId, 1);
        long cartB = createCartItem(userB, skuId, 1);
        CreateOrderRequest reqA = new CreateOrderRequest(List.of(cartA), slotId, "A", "1", "");
        CreateOrderRequest reqB = new CreateOrderRequest(List.of(cartB), slotId, "B", "2", "");

        CountDownLatch startLatch = new CountDownLatch(1);
        Callable<Object> taskA = () -> {
            startLatch.await();
            try {
                return createWithRetry(userA, UUID.randomUUID().toString(), reqA);
            } catch (DomainException ex) {
                return ex.getCode();
            }
        };
        Callable<Object> taskB = () -> {
            startLatch.await();
            try {
                return createWithRetry(userB, UUID.randomUUID().toString(), reqB);
            } catch (DomainException ex) {
                return ex.getCode();
            }
        };
        Future<Object> fa = executor.submit(taskA);
        Future<Object> fb = executor.submit(taskB);
        startLatch.countDown();
        Object ra = fa.get(30, TimeUnit.SECONDS);
        Object rb = fb.get(30, TimeUnit.SECONDS);

        int successes = (ra instanceof CreateOutcome ? 1 : 0) + (rb instanceof CreateOutcome ? 1 : 0);
        assertEquals(1, successes, "exactly one order wins last stock/capacity");
        assertEquals(initialStock - 1, stock(skuId));
        assertEquals(1, booked(slotId));
        assertEquals(1, orderCount(userA) + orderCount(userB));
        Object loser = ra instanceof CreateOutcome ? rb : ra;
        assertTrue(loser instanceof String, "loser must surface a domain error code");
        assertEquals(expectedCode, loser);
    }

    private CreateOutcome createWithRetry(long userId, String key, CreateOrderRequest request) {
        int attempts = 0;
        while (true) {
            try {
                return commands.createWithOutcome(userId, key, request);
            } catch (ConcurrencyFailureException ex) {
                if (++attempts >= 5) {
                    throw ex;
                }
            }
        }
    }

    // ====================================================== test-only adapters

    /**
     * TEST-ONLY real JdbcTemplate-backed SlotCapacityPort. Performs real row locks and
     * conditional capacity SQL with checked affected counts inside the caller transaction.
     * This does NOT prove the final MZC implementation.
     */
    static final class TestSlotCapacityPort implements SlotCapacityPort {
        private final JdbcTemplate jdbc;
        volatile boolean failAfterReserve = false;

        TestSlotCapacityPort(JdbcTemplate jdbc) {
            this.jdbc = jdbc;
        }

        @Override
        public void lockPoints(List<Long> pointIds) {
            for (Long id : pointIds) {
                jdbc.queryForList("SELECT id FROM pickup_point WHERE id = ? FOR UPDATE", id);
            }
        }

        @Override
        public List<LockedSlot> lockSlots(List<Long> slotIds) {
            List<LockedSlot> result = new ArrayList<>();
            for (Long id : slotIds) {
                List<LockedSlot> rows = jdbc.query(
                        "SELECT id, point_id, starts_at, ends_at, capacity, booked_count, status "
                                + "FROM pickup_slot WHERE id = ? FOR UPDATE",
                        (rs, i) -> new LockedSlot(rs.getLong("id"), rs.getLong("point_id"),
                                rs.getObject("starts_at", LocalDateTime.class),
                                rs.getObject("ends_at", LocalDateTime.class),
                                rs.getInt("capacity"), rs.getInt("booked_count"), rs.getString("status")),
                        id);
                result.addAll(rows);
            }
            return result;
        }

        @Override
        public void reserve(long slotId) {
            int affected = jdbc.update("UPDATE pickup_slot SET booked_count = booked_count + 1 "
                    + "WHERE id = ? AND status = 'OPEN' AND booked_count < capacity", slotId);
            if (affected != 1) {
                throw new DomainException(org.springframework.http.HttpStatus.CONFLICT, "SLOT_FULL", "时段已满");
            }
            if (failAfterReserve) {
                throw new IllegalStateException("injected failure after reserve");
            }
        }

        @Override
        public void release(long slotId) {
            int affected = jdbc.update("UPDATE pickup_slot SET booked_count = booked_count - 1 "
                    + "WHERE id = ? AND booked_count > 0", slotId);
            if (affected != 1) {
                throw new DomainException(org.springframework.http.HttpStatus.CONFLICT, "SLOT_CHANGED", "时段数据异常");
            }
        }
    }

    /**
     * TEST-ONLY real JdbcTemplate-backed OrderPickupPort. Real appointment SQL with
     * checked affected counts inside the caller transaction. Does NOT prove final MZC.
     */
    static final class TestOrderPickupPort implements OrderPickupPort {
        private final JdbcTemplate jdbc;

        TestOrderPickupPort(JdbcTemplate jdbc) {
            this.jdbc = jdbc;
        }

        @Override
        public SlotSnapshot describeSlot(long slotId) {
            List<SlotSnapshot> rows = jdbc.query(
                    "SELECT s.id, s.point_id, p.name AS point_name, p.address AS point_address, "
                            + "p.status AS point_status, s.starts_at, s.ends_at, s.capacity, s.booked_count, "
                            + "s.status AS slot_status FROM pickup_slot s JOIN pickup_point p ON p.id = s.point_id "
                            + "WHERE s.id = ? FOR SHARE",
                    (rs, i) -> new SlotSnapshot(rs.getLong("id"), rs.getLong("point_id"),
                            rs.getString("point_name"), rs.getString("point_address"), rs.getString("point_status"),
                            rs.getObject("starts_at", LocalDateTime.class),
                            rs.getObject("ends_at", LocalDateTime.class),
                            rs.getInt("capacity"), rs.getInt("booked_count"), rs.getString("slot_status")),
                    slotId);
            return rows.isEmpty() ? null : rows.get(0);
        }

        @Override
        public SlotSnapshot snapshotAfterLocks(long slotId) {
            return describeSlot(slotId);
        }

        @Override
        public Reservation findReservation(long orderId) {
            List<Reservation> rows = jdbc.query(
                    "SELECT order_id, slot_id, pickup_code, status FROM pickup_reservation WHERE order_id = ?",
                    (rs, i) -> new Reservation(rs.getLong("order_id"), rs.getLong("slot_id"),
                            rs.getString("pickup_code"), rs.getString("status")),
                    orderId);
            return rows.isEmpty() ? null : rows.get(0);
        }

        @Override
        public Long findOrderIdByPickupCode(String normalizedCode) {
            List<Long> rows = jdbc.queryForList(
                    "SELECT order_id FROM pickup_reservation WHERE pickup_code = ?", Long.class, normalizedCode);
            return rows.isEmpty() ? null : rows.get(0);
        }

        @Override
        public int createReservation(long orderId, String code, SlotSnapshot slot) {
            return jdbc.update("INSERT INTO pickup_reservation (order_id, slot_id, pickup_code, status, "
                            + "point_name_snapshot, point_address_snapshot, starts_at_snapshot, ends_at_snapshot) "
                            + "VALUES (?,?,?, 'BOOKED', ?,?,?,?)",
                    orderId, slot.slotId(), code, slot.pointName(), slot.pointAddress(),
                    slot.startsAt(), slot.endsAt());
        }

        @Override
        public int cancelReservation(long orderId) {
            return jdbc.update("UPDATE pickup_reservation SET status = 'CANCELLED' "
                    + "WHERE order_id = ? AND status = 'BOOKED'", orderId);
        }

        @Override
        public int rescheduleReservation(long orderId, SlotSnapshot slot) {
            return jdbc.update("UPDATE pickup_reservation SET slot_id = ?, point_name_snapshot = ?, "
                            + "point_address_snapshot = ?, starts_at_snapshot = ?, ends_at_snapshot = ? "
                            + "WHERE order_id = ? AND status = 'BOOKED'",
                    slot.slotId(), slot.pointName(), slot.pointAddress(), slot.startsAt(), slot.endsAt(), orderId);
        }

        @Override
        public int collectReservation(long orderId, long actorId, LocalDateTime now) {
            return jdbc.update("UPDATE pickup_reservation SET status = 'COLLECTED', verified_by = ?, verified_at = ? "
                    + "WHERE order_id = ? AND status = 'BOOKED'", actorId, now, orderId);
        }
    }

    /**
     * TEST-ONLY PickupPolicy. Enforces staff point scope and [start, end) window using
     * the shared fixed clock. Does NOT prove the final MZC implementation.
     */
    static final class TestPickupPolicy implements PickupPolicy {
        private final Clock clock;
        TestPickupPolicy() { this(FIXED_CLOCK); }
        TestPickupPolicy(Clock clock) { this.clock = clock; }
        @Override
        public void validateVerification(SessionUser actor, OrderView order, SlotView slot) {
            LocalDateTime now = LocalDateTime.now(clock);
            if (now.isBefore(slot.startsAt().toLocalDateTime()) || !now.isBefore(slot.endsAt().toLocalDateTime())) {
                throw new DomainException(org.springframework.http.HttpStatus.CONFLICT, "VERIFY_WINDOW", "不在核销时间窗口内");
            }
        }

        @Override
        public void validateReschedule(SessionUser actor, SlotView oldSlot, SlotView newSlot) {
            // No additional constraints beyond coordinator checks in this contract test.
        }
    }
}
