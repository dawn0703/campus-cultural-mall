package cn.edu.qhucraft.order.application;

import cn.edu.qhucraft.auth.ActorDirectory;
import cn.edu.qhucraft.common.security.SessionUser;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.order.application.OrderDtos.OrderDetail;
import cn.edu.qhucraft.order.application.OrderDtos.OrderEventView;
import cn.edu.qhucraft.order.application.OrderDtos.OrderItemView;
import cn.edu.qhucraft.order.application.OrderDtos.OrderView;
import cn.edu.qhucraft.order.application.OrderDtos.ReservationView;
import cn.edu.qhucraft.order.persistence.OrderEventRow;
import cn.edu.qhucraft.order.persistence.OrderItemRow;
import cn.edu.qhucraft.order.persistence.OrderMapper;
import cn.edu.qhucraft.order.persistence.OrderReservationRow;
import cn.edu.qhucraft.order.persistence.OrderRow;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@Profile("mysql")
@Transactional(readOnly = true)
public class DatabaseOrderQueries implements OrderQueries {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final Set<String> STATUSES = Set.of("PLACED", "READY", "COMPLETED", "CANCELLED");
    private static final int MAX_SIZE = 100;

    private final OrderMapper mapper;
    private final ActorDirectory actorDirectory;
    private final Clock clock;

    public DatabaseOrderQueries(OrderMapper mapper, ActorDirectory actorDirectory, Clock clock) {
        this.mapper = mapper;
        this.actorDirectory = actorDirectory;
        this.clock = clock;
    }

    @Override
    public PageResult<OrderView> listMine(long userId, String status, int page, int size) {
        SessionUser user = actorDirectory.requireActive(userId);
        if (!"MEMBER".equals(user.role())) {
            throw new DomainException(org.springframework.http.HttpStatus.valueOf(403), "FORBIDDEN", "仅普通用户可查看我的订单");
        }
        String normalized = normalizeStatus(status);
        validatePaging(page, size);
        long offset = (long) (page - 1) * size;
        long total = mapper.countMine(userId, normalized);
        List<OrderRow> rows = mapper.listMine(userId, normalized, offset, size);
        return new PageResult<>(toViews(rows), page, size, total);
    }

    @Override
    public OrderDetail getMine(long userId, String orderNo) {
        SessionUser user = actorDirectory.requireActive(userId);
        if (!"MEMBER".equals(user.role())) {
            throw new DomainException(org.springframework.http.HttpStatus.valueOf(403), "FORBIDDEN", "仅普通用户可查看订单详情");
        }
        OrderRow row = mapper.findMineByNo(userId, orderNo);
        if (row == null) {
            throw new DomainException(org.springframework.http.HttpStatus.valueOf(404), "NOT_FOUND", "订单不存在");
        }
        return buildDetail(row);
    }

    @Override
    public PageResult<OrderView> listForStaff(long actorId, String status, int page, int size) {
        SessionUser user = actorDirectory.requireActive(actorId);
        String role = user.role();
        Long pointId;
        if ("ADMIN".equals(role)) {
            pointId = null;
        } else if ("STAFF".equals(role)) {
            pointId = user.assignedPickupPointId();
            if (pointId == null) {
                throw new DomainException(org.springframework.http.HttpStatus.valueOf(403), "STAFF_NO_POINT", "核销员未分配自提点");
            }
        } else {
            throw new DomainException(org.springframework.http.HttpStatus.valueOf(403), "FORBIDDEN", "无权查看订单列表");
        }
        String normalized = normalizeStatus(status);
        validatePaging(page, size);
        long offset = (long) (page - 1) * size;
        long total = mapper.countForStaff(pointId, normalized);
        List<OrderRow> rows = mapper.listForStaff(pointId, normalized, offset, size);
        return new PageResult<>(toViews(rows), page, size, total);
    }

    private OrderDetail buildDetail(OrderRow row) {
        long orderId = row.getId();
        List<OrderItemRow> itemRows = mapper.items(orderId);
        List<OrderItemView> items = new ArrayList<>(itemRows.size());
        for (OrderItemRow it : itemRows) {
            items.add(new OrderItemView(it.getSkuId(), it.getProductNameSnapshot(), it.getSkuSpecSnapshot(),
                    money(it.getUnitPrice()), it.getQuantity(), it.getImageUrlSnapshot(), money(it.getLineAmount())));
        }
        OrderReservationRow res = mapper.reservation(orderId);
        if (res == null) {
            throw new DomainException(org.springframework.http.HttpStatus.valueOf(409), "ORDER_INCOMPLETE", "订单数据不完整");
        }
        ReservationView reservation = new ReservationView(res.getSlotId(), res.getPointId(), res.getPointName(),
                res.getPointAddress(), toOffset(res.getStartsAt()), toOffset(res.getEndsAt()), res.getStatus());
        List<String> allowed = allowedActions(row.getStatus(), res.getStatus(), res.getStartsAt());
        List<OrderEventRow> eventRows = mapper.events(orderId);
        List<OrderEventView> events = new ArrayList<>(eventRows.size());
        for (OrderEventRow e : eventRows) {
            events.add(new OrderEventView(e.getEventType(), e.getFromStatus(), e.getToStatus(), e.getOldSlotId(),
                    e.getNewSlotId(), e.getReason(), toOffset(e.getCreatedAt())));
        }
        OrderView view = new OrderView(row.getOrderNo(), row.getStatus(), money(row.getTotalAmount()), row.getPaymentMode());
        return new OrderDetail(view, items, res.getPickupCode(), res.getSlotId(), allowed, reservation,
                row.getContactName(), row.getContactPhone(), row.getCustomerNote(), toOffset(row.getCreatedAt()), events);
    }

    private List<String> allowedActions(String orderStatus, String reservationStatus, LocalDateTime startsAt) {
        if (!("PLACED".equals(orderStatus) || "READY".equals(orderStatus))) {
            return List.of();
        }
        if (!"BOOKED".equals(reservationStatus)) {
            return List.of();
        }
        if (startsAt == null) {
            return List.of();
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime start = toOffset(startsAt);
        if (!now.isBefore(start)) {
            return List.of();
        }
        return List.of("CANCEL", "RESCHEDULE");
    }

    private List<OrderView> toViews(List<OrderRow> rows) {
        List<OrderView> views = new ArrayList<>(rows.size());
        for (OrderRow r : rows) {
            views.add(new OrderView(r.getOrderNo(), r.getStatus(), money(r.getTotalAmount()), r.getPaymentMode()));
        }
        return views;
    }

    private static String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String s = status.trim();
        if (!STATUSES.contains(s)) {
            throw new DomainException(org.springframework.http.HttpStatus.valueOf(400), "INVALID_ARGUMENT", "无效的订单状态");
        }
        return s;
    }

    private static void validatePaging(int page, int size) {
        if (page < 1) {
            throw new DomainException(org.springframework.http.HttpStatus.valueOf(400), "INVALID_ARGUMENT", "页码必须大于等于1");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new DomainException(org.springframework.http.HttpStatus.valueOf(400), "INVALID_ARGUMENT", "每页数量必须在1到100之间");
        }
    }

    private static String money(BigDecimal value) {
        if (value == null) {
            return null;
        }
        return value.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
    }

    private static OffsetDateTime toOffset(LocalDateTime value) {
        if (value == null) {
            return null;
        }
        return value.atZone(ZONE).toOffsetDateTime();
    }
}
