package cn.edu.qhucraft.pickup.application;

import java.util.List;

/**
 * Capacity locking port. Caller (Zhang) owns the transaction.
 * <p>
 * Contract rules:
 * - Caller owns the surrounding transaction; this port must not commit independently
 *   and must not use REQUIRES_NEW.
 * - Caller fixes point/slot lock order before calling.
 * - All conditional update counts must be checked by the caller.
 * - Completed collections retain booked_count (no decrement on completion).
 * <p>
 * TODO MZC: provide MyBatis-backed implementation honoring the above contract.
 */
public interface SlotCapacityPort {

    void lockPoints(List<Long> pointIds);

    List<PickupDtos.LockedSlot> lockSlots(List<Long> slotIds);

    void reserve(long slotId);

    void release(long slotId);
}
