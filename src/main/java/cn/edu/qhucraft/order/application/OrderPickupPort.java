package cn.edu.qhucraft.order.application;

import java.time.LocalDateTime;

/**
 * Required MZC integration adapter (contract owned by order).
 * All methods join the caller's transaction; no independent commit / REQUIRES_NEW.
 * Slot point_id and time are immutable. Mutations check old status BOOKED.
 * No direct stock/capacity mutation here.
 * TODO MZC: provide MyBatis-backed implementation honoring this contract.
 */
public interface OrderPickupPort {

    record SlotSnapshot(long slotId, long pointId, String pointName, String pointAddress, String pointStatus,
                        LocalDateTime startsAt, LocalDateTime endsAt, int capacity, int bookedCount,
                        String slotStatus) {
    }

    record Reservation(long orderId, long slotId, String pickupCode, String status) {
    }

    SlotSnapshot describeSlot(long slotId);

    /** Current read after the caller holds the point/slot locks; never a stale RR snapshot. */
    SlotSnapshot snapshotAfterLocks(long slotId);

    Reservation findReservation(long orderId);

    Long findOrderIdByPickupCode(String normalizedCode);

    int createReservation(long orderId, String code, SlotSnapshot slot);

    int cancelReservation(long orderId);

    int rescheduleReservation(long orderId, SlotSnapshot slot);

    int collectReservation(long orderId, long actorId, LocalDateTime now);
}
