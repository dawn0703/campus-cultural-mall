package cn.edu.qhucraft.order;

import cn.edu.qhucraft.auth.ActorDirectory;
import cn.edu.qhucraft.common.security.SessionUser;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.order.application.DatabaseOrderQueries;
import cn.edu.qhucraft.order.application.OrderDtos.OrderDetail;
import cn.edu.qhucraft.order.application.OrderDtos.OrderView;
import cn.edu.qhucraft.order.persistence.OrderEventRow;
import cn.edu.qhucraft.order.persistence.OrderItemRow;
import cn.edu.qhucraft.order.persistence.OrderMapper;
import cn.edu.qhucraft.order.persistence.OrderReservationRow;
import cn.edu.qhucraft.order.persistence.OrderRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrderQueriesTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final Instant NOW = Instant.parse("2025-01-01T00:00:00Z");

    private OrderMapper mapper;
    private FakeActorDirectory actors;
    private DatabaseOrderQueries queries;

    @BeforeEach
    void setUp() {
        mapper = mock(OrderMapper.class);
        actors = new FakeActorDirectory();
        Clock clock = Clock.fixed(NOW, ZONE);
        queries = new DatabaseOrderQueries(mapper, actors, clock);
    }

    @Test
    void getMineUnknownOrderIs404() {
        actors.add(new SessionUser(1L, "test_user", "MEMBER", null));
        when(mapper.findMineByNo(1L, "X")).thenReturn(null);
        DomainException ex = assertThrows(DomainException.class, () -> queries.getMine(1L, "X"));
        assertEquals(404, ex.getStatus().value());
    }

    @Test
    void getMineNonMemberIs403() {
        actors.add(new SessionUser(2L, "test_user", "STAFF", 5L));
        DomainException ex = assertThrows(DomainException.class, () -> queries.getMine(2L, "X"));
        assertEquals(403, ex.getStatus().value());
    }

    @Test
    void listForStaffUsesAssignedPoint() {
        actors.add(new SessionUser(3L, "test_user", "STAFF", 7L));
        when(mapper.countForStaff(7L, null)).thenReturn(0L);
        when(mapper.listForStaff(eq(7L), isNull(), anyLong(), anyInt())).thenReturn(List.of());
        PageResult<OrderView> result = queries.listForStaff(3L, null, 1, 12);
        assertEquals(0, result.items().size());
    }

    @Test
    void listForStaffMissingAssignmentIs403() {
        actors.add(new SessionUser(4L, "test_user", "STAFF", null));
        DomainException ex = assertThrows(DomainException.class, () -> queries.listForStaff(4L, null, 1, 12));
        assertEquals(403, ex.getStatus().value());
    }

    @Test
    void listForAdminUsesNullPoint() {
        actors.add(new SessionUser(5L, "test_user", "ADMIN", null));
        when(mapper.countForStaff(isNull(), isNull())).thenReturn(0L);
        when(mapper.listForStaff(isNull(), isNull(), anyLong(), anyInt())).thenReturn(List.of());
        PageResult<OrderView> result = queries.listForStaff(5L, null, 1, 12);
        assertEquals(0, result.items().size());
    }

    @Test
    void invalidPaginationIs400() {
        actors.add(new SessionUser(1L, "test_user", "MEMBER", null));
        assertEquals(400, assertThrows(DomainException.class, () -> queries.listMine(1L, null, 0, 12)).getStatus().value());
        assertEquals(400, assertThrows(DomainException.class, () -> queries.listMine(1L, null, 1, 0)).getStatus().value());
        assertEquals(400, assertThrows(DomainException.class, () -> queries.listMine(1L, null, 1, 101)).getStatus().value());
    }

    @Test
    void invalidStatusIs400() {
        actors.add(new SessionUser(1L, "test_user", "MEMBER", null));
        assertEquals(400, assertThrows(DomainException.class, () -> queries.listMine(1L, "BOGUS", 1, 12)).getStatus().value());
    }

    @Test
    void detailFormatsPriceAndAllowsActionsBeforeStart() {
        actors.add(new SessionUser(1L, "test_user", "MEMBER", null));
        OrderRow row = new OrderRow();
        row.setId(10L);
        row.setUserId(1L);
        row.setOrderNo("NO1");
        row.setStatus("PLACED");
        row.setTotalAmount(new BigDecimal("12.50"));
        row.setPaymentMode("PAY_AT_PICKUP");
        row.setContactName("A");
        row.setContactPhone("123");
        row.setCustomerNote("");
        row.setCreatedAt(LocalDateTime.of(2024, 12, 31, 0, 0));
        when(mapper.findMineByNo(1L, "NO1")).thenReturn(row);

        OrderItemRow item = new OrderItemRow();
        item.setSkuId(100L);
        item.setProductNameSnapshot("P");
        item.setSkuSpecSnapshot("S");
        item.setUnitPrice(new BigDecimal("5.00"));
        item.setQuantity(2);
        item.setLineAmount(new BigDecimal("10.00"));
        when(mapper.items(10L)).thenReturn(List.of(item));

        OrderReservationRow res = new OrderReservationRow();
        res.setSlotId(20L);
        res.setPickupCode("CODE12345678");
        res.setStatus("BOOKED");
        res.setPointId(30L);
        res.setPointName("PN");
        res.setPointAddress("PA");
        res.setStartsAt(LocalDateTime.of(2025, 1, 2, 10, 0));
        res.setEndsAt(LocalDateTime.of(2025, 1, 2, 12, 0));
        when(mapper.reservation(10L)).thenReturn(res);

        OrderEventRow ev = new OrderEventRow();
        ev.setEventType("CREATE");
        ev.setToStatus("PLACED");
        ev.setReason("");
        ev.setCreatedAt(LocalDateTime.of(2024, 12, 31, 0, 0));
        when(mapper.events(10L)).thenReturn(List.of(ev));

        OrderDetail detail = queries.getMine(1L, "NO1");
        assertEquals("12.50", detail.order().totalAmount());
        assertEquals("5.00", detail.items().get(0).unitPrice());
        assertEquals("CODE12345678", detail.pickupCode());
        assertEquals(20L, detail.slotId());
        assertTrue(detail.allowedActions().contains("CANCEL"));
        assertTrue(detail.allowedActions().contains("RESCHEDULE"));
        assertEquals(1, detail.events().size());
    }

    @Test
    void detailMissingReservationIs409() {
        actors.add(new SessionUser(1L, "test_user", "MEMBER", null));
        OrderRow row = new OrderRow();
        row.setId(11L);
        row.setOrderNo("NO2");
        row.setStatus("PLACED");
        row.setTotalAmount(new BigDecimal("1.00"));
        row.setPaymentMode("PAY_AT_PICKUP");
        when(mapper.findMineByNo(1L, "NO2")).thenReturn(row);
        when(mapper.items(11L)).thenReturn(List.of());
        when(mapper.reservation(11L)).thenReturn(null);
        DomainException ex = assertThrows(DomainException.class, () -> queries.getMine(1L, "NO2"));
        assertEquals(409, ex.getStatus().value());
    }

    @Test
    void allowedActionsEmptyAfterStart() {
        actors.add(new SessionUser(1L, "test_user", "MEMBER", null));
        OrderRow row = new OrderRow();
        row.setId(12L);
        row.setOrderNo("NO3");
        row.setStatus("READY");
        row.setTotalAmount(new BigDecimal("1.00"));
        row.setPaymentMode("PAY_AT_PICKUP");
        when(mapper.findMineByNo(1L, "NO3")).thenReturn(row);
        when(mapper.items(12L)).thenReturn(List.of());
        OrderReservationRow res = new OrderReservationRow();
        res.setSlotId(21L);
        res.setPickupCode("CODE12345678");
        res.setStatus("BOOKED");
        res.setPointId(31L);
        res.setPointName("PN");
        res.setPointAddress("PA");
        res.setStartsAt(LocalDateTime.of(2024, 12, 31, 0, 0));
        res.setEndsAt(LocalDateTime.of(2024, 12, 31, 2, 0));
        when(mapper.reservation(12L)).thenReturn(res);
        when(mapper.events(12L)).thenReturn(List.of());
        OrderDetail detail = queries.getMine(1L, "NO3");
        assertTrue(detail.allowedActions().isEmpty());
    }

    private static final class FakeActorDirectory implements ActorDirectory {
        private final java.util.Map<Long, SessionUser> users = new java.util.HashMap<>();

        void add(SessionUser user) {
            users.put(user.id(), user);
        }

        @Override
        public SessionUser requireActive(long id) {
            SessionUser user = users.get(id);
            if (user == null) {
                throw new DomainException(org.springframework.http.HttpStatus.valueOf(401), "UNAUTHENTICATED", "未登录");
            }
            return user;
        }
    }
}
