package cn.edu.qhucraft.pickup.application;

import cn.edu.qhucraft.common.security.SessionUser;
import cn.edu.qhucraft.order.application.OrderDtos;

/**
 * Read-only policy contract. Does not write order state.
 * <p>
 * TODO MZC: implementation later must check:
 * - current time via injected Clock (not System.currentTimeMillis)
 * - STAFF assigned pickup point matches slot point
 * - slot interval is [start, end)
 * - order status and ownership
 */
public interface PickupPolicy {

    void validateVerification(SessionUser actor, OrderDtos.OrderView order, PickupDtos.SlotView slot);

    void validateReschedule(SessionUser actor, PickupDtos.SlotView oldSlot, PickupDtos.SlotView newSlot);
}
