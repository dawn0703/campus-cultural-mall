package cn.edu.qhucraft.order.application;

import cn.edu.qhucraft.auth.ActorDirectory;
import cn.edu.qhucraft.catalog.application.CatalogDtos.LockedSku;
import cn.edu.qhucraft.catalog.application.InventoryPort;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.security.SessionUser;
import cn.edu.qhucraft.order.application.OrderCartPort.CheckoutLine;
import cn.edu.qhucraft.order.application.OrderCartPort.SkuSnapshot;
import cn.edu.qhucraft.order.application.OrderDtos.CancelRequest;
import cn.edu.qhucraft.order.application.OrderDtos.CreateOrderRequest;
import cn.edu.qhucraft.order.application.OrderDtos.CreateOutcome;
import cn.edu.qhucraft.order.application.OrderDtos.OrderView;
import cn.edu.qhucraft.order.application.OrderDtos.ReservationRequest;
import cn.edu.qhucraft.order.application.OrderDtos.VerifyPickupRequest;
import cn.edu.qhucraft.order.application.OrderPickupPort.Reservation;
import cn.edu.qhucraft.order.application.OrderPickupPort.SlotSnapshot;
import cn.edu.qhucraft.order.persistence.OrderItemRow;
import cn.edu.qhucraft.order.persistence.OrderMapper;
import cn.edu.qhucraft.order.persistence.OrderRow;
import cn.edu.qhucraft.pickup.application.PickupDtos.LockedSlot;
import cn.edu.qhucraft.pickup.application.PickupDtos.SlotView;
import cn.edu.qhucraft.pickup.application.PickupPolicy;
import cn.edu.qhucraft.pickup.application.SlotCapacityPort;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Transactional order coordinator. Plain class (no bean annotation); wired by
 * {@code OrderCommandConfiguration} in mysql profile.
 */
public class TransactionalOrderCommands implements OrderCommands {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final BigDecimal MAX_TOTAL = new BigDecimal("99999999.99");
    private static final int MAX_CART_IDS = 50;
    private static final int MAX_QTY = 99;
    private static final String CODE_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int CODE_LEN = 12;

    private final OrderMapper mapper;
    private final ActorDirectory actors;
    private final InventoryPort inventory;
    private final SlotCapacityPort capacity;
    private final PickupPolicy policy;
    private final OrderCartPort cart;
    private final OrderPickupPort pickup;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public TransactionalOrderCommands(OrderMapper mapper, ActorDirectory actors, InventoryPort inventory,
                                      SlotCapacityPort capacity, PickupPolicy policy, OrderCartPort cart,
                                      OrderPickupPort pickup, PlatformTransactionManager txManager, Clock clock) {
        this.mapper = mapper;
        this.actors = actors;
        this.inventory = inventory;
        this.capacity = capacity;
        this.policy = policy;
        this.cart = cart;
        this.pickup = pickup;
        this.tx = new TransactionTemplate(txManager);
        this.tx.setPropagationBehavior(TransactionTemplate.PROPAGATION_REQUIRED);
        this.clock = clock;
    }

    // ------------------------------------------------------------------ create

    @Override
    public OrderView create(long userId, String idempotencyKey, CreateOrderRequest request) {
        return createWithOutcome(userId, idempotencyKey, request).order();
    }

    @Override
    public CreateOutcome createWithOutcome(long userId, String idempotencyKey, CreateOrderRequest request) {
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Order submission must own its outer transaction");
        }
        SessionUser actor = actors.requireActive(userId);
        if (!"MEMBER".equals(actor.role())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "FORBIDDEN", "仅普通用户可下单");
        }
        String key = canonicalKey(idempotencyKey);
        if (request == null || request.slotId() == null || request.slotId() <= 0) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "请选择取货时段");
        }
        List<Long> cartIds = normalizeCartIds(request.cartItemIds());
        long slotId = request.slotId();
        String contactName = trimCap(request.contactName(), 60);
        String contactPhone = trimCap(request.contactPhone(), 30);
        String note = request.note() == null ? "" : trimCap(request.note(), 300);
        if (contactName.isEmpty() || contactPhone.isEmpty()) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "联系人信息不能为空");
        }
        String hash = requestHash(cartIds, slotId, contactName, contactPhone, note);

        OrderRow existing = mapper.findByRequest(userId, key);
        if (existing != null) {
            return replay(existing, hash);
        }

        try {
            CreateOutcome outcome = tx.execute(status -> doCreate(userId, key, hash, cartIds, slotId,
                    contactName, contactPhone, note));
            if (outcome == null) {
                throw new DomainException(HttpStatus.CONFLICT, "ORDER_CONFLICT", "订单创建失败");
            }
            return outcome;
        } catch (DuplicateKeyException dup) {
            OrderRow replay = mapper.findByRequest(userId, key);
            if (replay != null) {
                return replay(replay, hash);
            }
            throw new DomainException(HttpStatus.CONFLICT, "ORDER_CONFLICT", "订单号或提货码冲突，请重试");
        } catch (RuntimeException ex) {
            OrderRow replay = mapper.findByRequest(userId, key);
            if (replay != null) {
                return replay(replay, hash);
            }
            throw ex;
        }
    }

    private CreateOutcome doCreate(long userId, String key, String hash, List<Long> cartIds, long slotId,
                                   String contactName, String contactPhone, String note) {
        OrderRow pre = mapper.findByRequest(userId, key);
        if (pre != null) {
            return replay(pre, hash);
        }

        List<CheckoutLine> lines = cart.lockSelected(userId, cartIds);
        if (lines == null || lines.size() != cartIds.size()) {
            throw new DomainException(HttpStatus.CONFLICT, "CART_CHANGED", "购物车已变化，请刷新后重试");
        }
        Map<Long, CheckoutLine> byCart = new HashMap<>();
        Set<Long> checkoutSkus = new HashSet<>();
        for (CheckoutLine line : lines) {
            if (line == null || !cartIds.contains(line.cartItemId()) || byCart.put(line.cartItemId(), line) != null) {
                throw new DomainException(HttpStatus.CONFLICT, "CART_CHANGED", "购物车数据异常");
            }
            if (line.quantity() < 1 || line.quantity() > MAX_QTY) {
                throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "购买数量超出范围");
            }
            if (line.skuId() <= 0 || !checkoutSkus.add(line.skuId())) {
                throw new DomainException(HttpStatus.CONFLICT, "CART_CHANGED", "购物车款式数据异常");
            }
        }

        OrderRow post = mapper.lockByRequest(userId, key);
        if (post != null) {
            return replay(post, hash);
        }

        SlotSnapshot hint = pickup.describeSlot(slotId);
        if (hint == null || hint.slotId() != slotId) {
            throw new DomainException(HttpStatus.NOT_FOUND, "SLOT_NOT_FOUND", "取货时段不存在");
        }
        long pointId = hint.pointId();
        capacity.lockPoints(List.of(pointId));
        List<LockedSlot> lockedSlots = capacity.lockSlots(List.of(slotId));
        if (lockedSlots == null || lockedSlots.size() != 1) {
            throw new DomainException(HttpStatus.CONFLICT, "SLOT_CHANGED", "时段数据异常");
        }
        LockedSlot locked = lockedSlots.get(0);
        if (locked.id() != slotId || locked.pointId() != pointId) {
            throw new DomainException(HttpStatus.CONFLICT, "SLOT_CHANGED", "时段数据不一致");
        }
        SlotSnapshot snap = pickup.snapshotAfterLocks(slotId);
        if (snap == null || snap.slotId() != slotId || snap.pointId() != pointId
                || !snap.startsAt().equals(locked.startsAt()) || !snap.endsAt().equals(locked.endsAt())) {
            throw new DomainException(HttpStatus.CONFLICT, "SLOT_CHANGED", "时段数据不一致");
        }
        LocalDateTime now = LocalDateTime.now(clock.withZone(ZONE));
        if (!"ACTIVE".equals(snap.pointStatus())) {
            throw new DomainException(HttpStatus.CONFLICT, "POINT_INACTIVE", "自提点不可用");
        }
        if (!"OPEN".equals(snap.slotStatus())) {
            throw new DomainException(HttpStatus.CONFLICT, "SLOT_CLOSED", "时段不可预约");
        }
        if (!snap.startsAt().isAfter(now) || !snap.endsAt().isAfter(snap.startsAt())) {
            throw new DomainException(HttpStatus.CONFLICT, "SLOT_EXPIRED", "时段已过期");
        }

        TreeSet<Long> skuIds = new TreeSet<>();
        for (CheckoutLine line : lines) {
            skuIds.add(line.skuId());
        }
        List<Long> sortedSkuIds = new ArrayList<>(skuIds);
        List<LockedSku> lockedSkus = inventory.lockSkus(sortedSkuIds);
        if (lockedSkus == null || lockedSkus.size() != sortedSkuIds.size()) {
            throw new DomainException(HttpStatus.CONFLICT, "SKU_CHANGED", "商品数据异常");
        }
        Map<Long, LockedSku> skuMap = new HashMap<>();
        for (LockedSku sku : lockedSkus) {
            if (sku == null || skuMap.put(sku.id(), sku) != null) {
                throw new DomainException(HttpStatus.CONFLICT, "SKU_CHANGED", "商品数据异常");
            }
        }
        for (Long id : sortedSkuIds) {
            if (!skuMap.containsKey(id)) {
                throw new DomainException(HttpStatus.CONFLICT, "SKU_CHANGED", "商品数据异常");
            }
        }

        List<SkuSnapshot> snaps = cart.snapshots(sortedSkuIds);
        if (snaps == null || snaps.size() != sortedSkuIds.size()) {
            throw new DomainException(HttpStatus.CONFLICT, "SKU_CHANGED", "商品快照异常");
        }
        Map<Long, SkuSnapshot> snapMap = new HashMap<>();
        for (SkuSnapshot s : snaps) {
            if (s == null || snapMap.put(s.skuId(), s) != null) {
                throw new DomainException(HttpStatus.CONFLICT, "SKU_CHANGED", "商品快照异常");
            }
        }

        Map<Long, Integer> qtyBySku = new HashMap<>();
        for (CheckoutLine line : lines) {
            qtyBySku.merge(line.skuId(), line.quantity(), Integer::sum);
        }

        BigDecimal total = BigDecimal.ZERO;
        List<OrderItemRow> items = new ArrayList<>();
        for (Long skuId : sortedSkuIds) {
            LockedSku sku = skuMap.get(skuId);
            SkuSnapshot s = snapMap.get(skuId);
            if (s == null || s.productId() != sku.productId()) {
                throw new DomainException(HttpStatus.CONFLICT, "SKU_CHANGED", "商品快照不一致");
            }
            if (!"ON_SALE".equals(sku.productStatus()) || !"ACTIVE".equals(sku.skuStatus())) {
                throw new DomainException(HttpStatus.CONFLICT, "SKU_UNAVAILABLE", "商品已下架");
            }
            int qty = qtyBySku.getOrDefault(skuId, 0);
            if (qty < 1 || qty > MAX_QTY) {
                throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "购买数量超出范围");
            }
            if (sku.stock() < qty) {
                throw new DomainException(HttpStatus.CONFLICT, "OUT_OF_STOCK", "库存不足");
            }
            BigDecimal price = sku.price();
            if (price == null || price.signum() <= 0) {
                throw new DomainException(HttpStatus.CONFLICT, "SKU_CHANGED", "商品价格异常");
            }
            try { price = price.setScale(2, RoundingMode.UNNECESSARY); }
            catch (ArithmeticException ex) {
                throw new DomainException(HttpStatus.CONFLICT, "SKU_CHANGED", "商品价格精度异常");
            }
            BigDecimal lineAmount = price.multiply(BigDecimal.valueOf(qty));
            total = total.add(lineAmount);
            OrderItemRow item = new OrderItemRow();
            item.setSkuId(skuId);
            item.setProductNameSnapshot(s.productName());
            item.setSkuSpecSnapshot(s.spec());
            item.setImageUrlSnapshot(s.imageUrl());
            item.setUnitPrice(price.setScale(2, RoundingMode.HALF_UP));
            item.setQuantity(qty);
            items.add(item);
        }
        total = total.setScale(2, RoundingMode.HALF_UP);
        if (total.signum() <= 0 || total.compareTo(MAX_TOTAL) > 0) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "TOTAL_INVALID", "订单金额超出范围");
        }

        OrderRow row = new OrderRow();
        row.setOrderNo(newOrderNo());
        row.setUserId(userId);
        row.setIdempotencyKey(key);
        row.setRequestHash(hash);
        row.setStatus("PLACED");
        row.setTotalAmount(total);
        row.setContactName(contactName);
        row.setContactPhone(contactPhone);
        row.setCustomerNote(note);
        row.setPaymentMode("PAY_AT_PICKUP");
        requireOne(mapper.insertOrder(row), "ORDER_INSERT");
        if (row.getId() == null) {
            throw new DomainException(HttpStatus.INTERNAL_SERVER_ERROR, "ORDER_INSERT", "订单主键缺失");
        }
        long orderId = row.getId();
        for (OrderItemRow item : items) {
            item.setOrderId(orderId);
            requireOne(mapper.insertItem(item), "ITEM_INSERT");
        }

        capacity.reserve(slotId);
        for (Long skuId : sortedSkuIds) {
            inventory.deduct(skuId, qtyBySku.get(skuId));
        }

        String code = newPickupCode();
        requireOne(pickup.createReservation(orderId, code, snap), "RESERVATION_CREATE");
        requireOne(mapper.insertEvent(orderId, userId, "CREATE", null, "PLACED", null, slotId, "", now),
                "EVENT_INSERT");
        int removed = cart.removeSelected(userId, cartIds);
        if (removed != cartIds.size()) {
            throw new DomainException(HttpStatus.CONFLICT, "CART_CHANGED", "购物车已变化");
        }
        return new CreateOutcome(toView(row), true);
    }

    // ------------------------------------------------------------------ cancel

    @Override
    public OrderView cancel(long userId, String orderNo, CancelRequest request) {
        SessionUser actor = actors.requireActive(userId);
        if (!"MEMBER".equals(actor.role())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "FORBIDDEN", "仅普通用户可操作本人订单");
        }
        return tx.execute(status -> doCancel(actor, orderNo, request, false));
    }

    @Override
    public OrderView cancelByStaff(long actorId, String orderNo, CancelRequest request) {
        SessionUser actor = actors.requireActive(actorId);
        requireStaffRole(actor);
        return tx.execute(status -> doCancel(actor, orderNo, request, true));
    }

    private OrderView doCancel(SessionUser actor, String orderNo, CancelRequest request, boolean staff) {
        OrderRow order = mapper.lockByNo(orderNo);
        if (order == null) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "订单不存在");
        }
        boolean isMember = "MEMBER".equals(actor.role());
        if (isMember) {
            if (!order.getUserId().equals(actor.id())) {
                throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "订单不存在");
            }
        } else if (!staff) {
            throw new DomainException(HttpStatus.FORBIDDEN, "FORBIDDEN", "无权操作");
        }
        Reservation reservation = pickup.findReservation(order.getId());
        if (reservation == null) {
            throw new DomainException(HttpStatus.CONFLICT, "RESERVATION_MISSING", "预约缺失");
        }
        SlotSnapshot slot = pickup.describeSlot(reservation.slotId());
        if (slot == null || slot.slotId() != reservation.slotId()) {
            throw new DomainException(HttpStatus.CONFLICT, "SLOT_CHANGED", "时段数据异常");
        }
        if (!isMember) {
            requireStaffScope(actor, slot.pointId());
        }
        if ("COMPLETED".equals(order.getStatus())) {
            throw new DomainException(HttpStatus.CONFLICT, "INVALID_ORDER_STATE", "订单已完成");
        }
        if ("CANCELLED".equals(order.getStatus())) return toView(order);
        if (!Set.of("PLACED", "READY").contains(order.getStatus())) {
            throw new DomainException(HttpStatus.CONFLICT, "INVALID_ORDER_STATE", "订单状态不支持取消");
        }
        LocalDateTime now = LocalDateTime.now(clock.withZone(ZONE));
        if (isMember && !now.isBefore(slot.startsAt())) {
            throw new DomainException(HttpStatus.CONFLICT, "CANCEL_TOO_LATE", "已过取消时限");
        }
        String reason = request == null || request.reason() == null ? "" : trimCap(request.reason(), 300);
        if (reason.isEmpty()) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "REASON_REQUIRED", "请填写取消原因");
        }

        capacity.lockPoints(List.of(slot.pointId()));
        List<LockedSlot> lockedSlots = capacity.lockSlots(List.of(slot.slotId()));
        if (lockedSlots == null || lockedSlots.size() != 1 || lockedSlots.get(0).id() != slot.slotId()) {
            throw new DomainException(HttpStatus.CONFLICT, "SLOT_CHANGED", "时段数据异常");
        }

        List<OrderItemRow> items = mapper.items(order.getId());
        if (items == null || items.isEmpty()) {
            throw new DomainException(HttpStatus.CONFLICT, "ORDER_INCOMPLETE", "订单明细缺失");
        }
        items = new ArrayList<>(items);
        items.sort(Comparator.comparing(OrderItemRow::getSkuId));
        TreeSet<Long> skuIds = new TreeSet<>();
        for (OrderItemRow item : items) {
            skuIds.add(item.getSkuId());
        }
        List<Long> sortedSkuIds = new ArrayList<>(skuIds);
        List<LockedSku> lockedSkus = inventory.lockSkus(sortedSkuIds);
        if (lockedSkus == null || lockedSkus.size() != sortedSkuIds.size()) {
            throw new DomainException(HttpStatus.CONFLICT, "SKU_CHANGED", "商品数据异常");
        }
        Set<Long> restoredIds = new HashSet<>();
        for (LockedSku sku : lockedSkus) {
            if (sku == null || !restoredIds.add(sku.id())) {
                throw new DomainException(HttpStatus.CONFLICT, "SKU_CHANGED", "商品数据异常");
            }
        }
        if (!restoredIds.equals(skuIds)) {
            throw new DomainException(HttpStatus.CONFLICT, "SKU_CHANGED", "商品数据异常");
        }

        Reservation fresh = pickup.findReservation(order.getId());
        if (fresh == null || !"BOOKED".equals(fresh.status())) {
            throw new DomainException(HttpStatus.CONFLICT, "RESERVATION_STATE", "预约状态异常");
        }

        for (OrderItemRow item : items) {
            inventory.restore(item.getSkuId(), item.getQuantity());
        }
        capacity.release(slot.slotId());
        requireOne(pickup.cancelReservation(order.getId()), "RESERVATION_CANCEL");
        requireOne(mapper.setCancelled(order.getId(), reason, now), "ORDER_CANCEL");
        requireOne(mapper.insertEvent(order.getId(), actor.id(), "CANCEL", order.getStatus(), "CANCELLED",
                slot.slotId(), null, reason, now), "EVENT_INSERT");
        order.setStatus("CANCELLED");
        order.setCancelledAt(now);
        order.setCancelReason(reason);
        return toView(order);
    }

    // -------------------------------------------------------------- reschedule

    @Override
    public OrderView reschedule(long userId, String orderNo, ReservationRequest request) {
        SessionUser actor = actors.requireActive(userId);
        if (!"MEMBER".equals(actor.role())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "FORBIDDEN", "仅普通用户可改约");
        }
        if (request == null || request.slotId() == null || request.slotId() <= 0) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "请选择取货时段");
        }
        return tx.execute(status -> doReschedule(actor, orderNo, request.slotId()));
    }

    private OrderView doReschedule(SessionUser actor, String orderNo, long newSlotId) {
        OrderRow order = mapper.lockByNo(orderNo);
        if (order == null || !order.getUserId().equals(actor.id())) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "订单不存在");
        }
        if (!"PLACED".equals(order.getStatus()) && !"READY".equals(order.getStatus())) {
            throw new DomainException(HttpStatus.CONFLICT, "ORDER_STATE", "当前状态不可改约");
        }
        Reservation reservation = pickup.findReservation(order.getId());
        if (reservation == null || !"BOOKED".equals(reservation.status())) {
            throw new DomainException(HttpStatus.CONFLICT, "RESERVATION_STATE", "预约状态异常");
        }
        if (reservation.slotId() == newSlotId) {
            return toView(order);
        }

        SlotSnapshot oldHint = pickup.describeSlot(reservation.slotId());
        SlotSnapshot newHint = pickup.describeSlot(newSlotId);
        if (oldHint == null || newHint == null) {
            throw new DomainException(HttpStatus.NOT_FOUND, "SLOT_NOT_FOUND", "时段不存在");
        }
        TreeSet<Long> pointIds = new TreeSet<>();
        pointIds.add(oldHint.pointId());
        pointIds.add(newHint.pointId());
        capacity.lockPoints(new ArrayList<>(pointIds));
        TreeSet<Long> slotIds = new TreeSet<>();
        slotIds.add(reservation.slotId());
        slotIds.add(newSlotId);
        List<LockedSlot> lockedSlots = capacity.lockSlots(new ArrayList<>(slotIds));
        if (lockedSlots == null || lockedSlots.size() != 2) {
            throw new DomainException(HttpStatus.CONFLICT, "SLOT_CHANGED", "时段数据异常");
        }
        Map<Long, LockedSlot> lockedMap = new HashMap<>();
        for (LockedSlot ls : lockedSlots) {
            lockedMap.put(ls.id(), ls);
        }
        LockedSlot oldLocked = lockedMap.get(reservation.slotId());
        LockedSlot newLocked = lockedMap.get(newSlotId);
        if (oldLocked == null || newLocked == null) {
            throw new DomainException(HttpStatus.CONFLICT, "SLOT_CHANGED", "时段数据异常");
        }
        SlotSnapshot oldSnap = pickup.snapshotAfterLocks(reservation.slotId());
        SlotSnapshot newSnap = pickup.snapshotAfterLocks(newSlotId);
        if (oldSnap == null || newSnap == null
                || oldSnap.slotId() != reservation.slotId() || newSnap.slotId() != newSlotId
                || oldSnap.pointId() != oldHint.pointId() || newSnap.pointId() != newHint.pointId()
                || oldSnap.pointId() != oldLocked.pointId() || newSnap.pointId() != newLocked.pointId()
                || !oldSnap.startsAt().equals(oldLocked.startsAt()) || !oldSnap.endsAt().equals(oldLocked.endsAt())
                || !newSnap.startsAt().equals(newLocked.startsAt()) || !newSnap.endsAt().equals(newLocked.endsAt())) {
            throw new DomainException(HttpStatus.CONFLICT, "SLOT_CHANGED", "时段数据不一致");
        }
        LocalDateTime now = LocalDateTime.now(clock.withZone(ZONE));
        if (!oldSnap.startsAt().isAfter(now)) {
            throw new DomainException(HttpStatus.CONFLICT, "RESCHEDULE_TOO_LATE", "已过改约时限");
        }
        if (!"ACTIVE".equals(newSnap.pointStatus())) {
            throw new DomainException(HttpStatus.CONFLICT, "POINT_INACTIVE", "自提点不可用");
        }
        if (!"OPEN".equals(newSnap.slotStatus()) || !newSnap.startsAt().isAfter(now)) {
            throw new DomainException(HttpStatus.CONFLICT, "SLOT_CLOSED", "时段不可预约");
        }

        policy.validateReschedule(actor, toSlotView(oldSnap), toSlotView(newSnap));

        capacity.reserve(newSlotId);
        capacity.release(reservation.slotId());
        requireOne(pickup.rescheduleReservation(order.getId(), newSnap), "RESERVATION_RESCHEDULE");
        requireOne(mapper.insertEvent(order.getId(), actor.id(), "RESCHEDULE", order.getStatus(),
                order.getStatus(), reservation.slotId(), newSlotId, "", now), "EVENT_INSERT");
        return toView(order);
    }

    // --------------------------------------------------------------- markReady

    @Override
    public OrderView markReady(long actorId, String orderNo) {
        SessionUser actor = actors.requireActive(actorId);
        requireStaffRole(actor);
        return tx.execute(status -> doMarkReady(actor, orderNo));
    }

    private OrderView doMarkReady(SessionUser actor, String orderNo) {
        OrderRow order = mapper.lockByNo(orderNo);
        if (order == null) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "订单不存在");
        }
        Reservation reservation = pickup.findReservation(order.getId());
        if (reservation == null) {
            throw new DomainException(HttpStatus.CONFLICT, "RESERVATION_MISSING", "预约缺失");
        }
        SlotSnapshot slot = pickup.describeSlot(reservation.slotId());
        if (slot == null) {
            throw new DomainException(HttpStatus.CONFLICT, "SLOT_CHANGED", "时段数据异常");
        }
        requireStaffScope(actor, slot.pointId());
        if ("READY".equals(order.getStatus())) {
            return toView(order);
        }
        if (!"PLACED".equals(order.getStatus())) {
            throw new DomainException(HttpStatus.CONFLICT, "ORDER_STATE", "当前状态不可备货");
        }
        LocalDateTime now = LocalDateTime.now(clock.withZone(ZONE));
        requireOne(mapper.setReady(order.getId()), "ORDER_READY");
        requireOne(mapper.insertEvent(order.getId(), actor.id(), "READY", "PLACED", "READY",
                slot.slotId(), slot.slotId(), "", now), "EVENT_INSERT");
        order.setStatus("READY");
        return toView(order);
    }

    // ------------------------------------------------------------------ verify

    @Override
    public OrderView verify(long actorId, VerifyPickupRequest request) {
        SessionUser actor = actors.requireActive(actorId);
        requireStaffRole(actor);
        if (request == null || !Boolean.TRUE.equals(request.confirmPaid())) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "PAYMENT_CONFIRM_REQUIRED", "请确认已收款");
        }
        String code = normalizeCode(request.pickupCode());
        Long located = pickup.findOrderIdByPickupCode(code);
        if (located == null) {
            throw new DomainException(HttpStatus.NOT_FOUND, "PICKUP_NOT_FOUND", "提货码无效");
        }
        return tx.execute(status -> doVerify(actor, located, code));
    }

    private OrderView doVerify(SessionUser actor, long orderId, String code) {
        OrderRow order = mapper.lockById(orderId);
        if (order == null) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "订单不存在");
        }
        Reservation reservation = pickup.findReservation(order.getId());
        if (reservation == null || !constantEquals(code, reservation.pickupCode())) {
            throw new DomainException(HttpStatus.NOT_FOUND, "PICKUP_NOT_FOUND", "提货码无效");
        }
        SlotSnapshot slot = pickup.describeSlot(reservation.slotId());
        if (slot == null) {
            throw new DomainException(HttpStatus.CONFLICT, "SLOT_CHANGED", "时段数据异常");
        }
        requireStaffScope(actor, slot.pointId());
        if ("COMPLETED".equals(order.getStatus()) && "COLLECTED".equals(reservation.status())) {
            return toView(order);
        }
        if (!"READY".equals(order.getStatus()) || !"BOOKED".equals(reservation.status())) {
            throw new DomainException(HttpStatus.CONFLICT, "ORDER_STATE", "当前状态不可核销");
        }
        capacity.lockPoints(List.of(slot.pointId()));
        List<LockedSlot> lockedSlots = capacity.lockSlots(List.of(slot.slotId()));
        if (lockedSlots == null || lockedSlots.size() != 1 || lockedSlots.get(0).id() != slot.slotId()) {
            throw new DomainException(HttpStatus.CONFLICT, "SLOT_CHANGED", "时段数据异常");
        }
        SlotSnapshot fresh = pickup.snapshotAfterLocks(slot.slotId());
        if (fresh == null || fresh.slotId() != slot.slotId() || fresh.pointId() != slot.pointId()
                || !fresh.startsAt().equals(slot.startsAt()) || !fresh.endsAt().equals(slot.endsAt())) {
            throw new DomainException(HttpStatus.CONFLICT, "SLOT_CHANGED", "时段数据不一致");
        }
        LocalDateTime now = LocalDateTime.now(clock.withZone(ZONE));
        if (now.isBefore(fresh.startsAt()) || !now.isBefore(fresh.endsAt())) {
            throw new DomainException(HttpStatus.CONFLICT, "VERIFY_WINDOW", "不在核销时间窗口内");
        }
        policy.validateVerification(actor, toView(order), toSlotView(fresh));

        requireOne(pickup.collectReservation(order.getId(), actor.id(), now), "RESERVATION_COLLECT");
        requireOne(mapper.setCompleted(order.getId(), actor.id(), now), "ORDER_COMPLETE");
        requireOne(mapper.insertEvent(order.getId(), actor.id(), "COLLECT", "READY", "COMPLETED",
                fresh.slotId(), fresh.slotId(), "", now), "EVENT_INSERT");
        order.setStatus("COMPLETED");
        order.setPaidAmount(order.getTotalAmount());
        order.setPaidAt(now);
        order.setPaidBy(actor.id());
        order.setCompletedAt(now);
        return toView(order);
    }

    // ----------------------------------------------------------------- helpers

    private CreateOutcome replay(OrderRow existing, String hash) {
        if (!hash.equals(existing.getRequestHash())) {
            throw new DomainException(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT", "幂等键已用于不同请求");
        }
        return new CreateOutcome(toView(existing), false);
    }

    private void requireStaffScope(SessionUser actor, long pointId) {
        if ("ADMIN".equals(actor.role())) {
            return;
        }
        if ("STAFF".equals(actor.role()) && actor.assignedPickupPointId() != null
                && actor.assignedPickupPointId() == pointId) {
            return;
        }
        throw new DomainException(HttpStatus.FORBIDDEN, "FORBIDDEN", "无权操作该自提点订单");
    }

    private static void requireStaffRole(SessionUser actor) {
        if (!"ADMIN".equals(actor.role()) && !"STAFF".equals(actor.role())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "FORBIDDEN", "仅工作人员可执行此操作");
        }
    }

    private static void requireOne(int affected, String code) {
        if (affected != 1) {
            throw new DomainException(HttpStatus.CONFLICT, code, "数据状态已变化，请重试");
        }
    }

    private static String canonicalKey(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_REQUIRED", "缺少幂等键");
        }
        String trimmed = raw.trim();
        UUID parsed;
        try {
            parsed = UUID.fromString(trimmed);
        } catch (IllegalArgumentException ex) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_INVALID", "幂等键格式错误");
        }
        String canonical = parsed.toString();
        if (!canonical.equalsIgnoreCase(trimmed)) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_INVALID", "幂等键格式错误");
        }
        return canonical.toLowerCase(java.util.Locale.ROOT);
    }

    private static List<Long> normalizeCartIds(List<Long> raw) {
        if (raw == null || raw.isEmpty() || raw.size() > MAX_CART_IDS) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "购物车条目数量不合法");
        }
        TreeSet<Long> set = new TreeSet<>();
        for (Long id : raw) {
            if (id == null || id <= 0) {
                throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "购物车条目不合法");
            }
            set.add(id);
        }
        return new ArrayList<>(set);
    }

    private static String trimCap(String value, int max) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "输入长度超出限制");
        }
        return trimmed;
    }

    private static String requestHash(List<Long> cartIds, long slotId, String contactName, String contactPhone,
                                      String note) {
        StringBuilder sb = new StringBuilder();
        sb.append("v1|");
        for (Long id : cartIds) {
            sb.append(id).append(',');
        }
        sb.append('|').append(slotId).append('|');
        appendField(sb, contactName);
        appendField(sb, contactPhone);
        appendField(sb, note);
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static void appendField(StringBuilder sb, String value) {
        sb.append(value.length()).append(':').append(value).append('|');
    }

    private String newOrderNo() {
        String uuid = UUID.randomUUID().toString().replace("-", "");
        return "QH" + uuid;
    }

    private String newPickupCode() {
        StringBuilder sb = new StringBuilder(CODE_LEN);
        for (int i = 0; i < CODE_LEN; i++) {
            sb.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
        }
        return sb.toString();
    }

    private static String normalizeCode(String raw) {
        if (raw == null) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "PICKUP_CODE_INVALID", "提货码格式错误");
        }
        String code = raw.trim().toUpperCase(java.util.Locale.ROOT);
        if (code.length() != CODE_LEN) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "PICKUP_CODE_INVALID", "提货码格式错误");
        }
        for (int i = 0; i < code.length(); i++) {
            char c = code.charAt(i);
            if (!((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9'))) {
                throw new DomainException(HttpStatus.BAD_REQUEST, "PICKUP_CODE_INVALID", "提货码格式错误");
            }
        }
        return code;
    }

    private static boolean constantEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= a.charAt(i) ^ b.charAt(i);
        }
        return diff == 0;
    }

    private static SlotView toSlotView(SlotSnapshot snap) {
        return new SlotView(snap.slotId(), snap.pointId(),
                OffsetDateTime.of(snap.startsAt(), ZONE.getRules().getOffset(snap.startsAt())),
                OffsetDateTime.of(snap.endsAt(), ZONE.getRules().getOffset(snap.endsAt())),
                snap.capacity(), snap.bookedCount(), snap.slotStatus());
    }

    private static OrderView toView(OrderRow row) {
        return new OrderView(row.getOrderNo(), row.getStatus(),
                row.getTotalAmount() == null ? null : row.getTotalAmount().toPlainString(), row.getPaymentMode());
    }
}
