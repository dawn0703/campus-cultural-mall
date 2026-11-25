package cn.edu.qhucraft.pickup.application;

import java.time.LocalDate;
import java.util.List;

/**
 * Contract only. No business implementation bean is provided in this scaffold.
 * TODO MZC: implement point/slot CRUD with persistence, validation and transactions.
 */
public interface PickupService {

    List<PickupDtos.PointView> listActivePoints();

    List<PickupDtos.PointView> listPointsForAdmin();

    List<PickupDtos.SlotView> listAvailableSlots(long pointId, LocalDate date);

    List<PickupDtos.SlotView> listSlotsForAdmin(long pointId, LocalDate date);

    PickupDtos.PointView createPoint(PickupDtos.PointWrite write);

    PickupDtos.PointView updatePoint(long pointId, PickupDtos.PointUpdate update);

    PickupDtos.SlotView createSlot(long pointId, PickupDtos.SlotWrite write);

    PickupDtos.SlotView updateSlot(long slotId, PickupDtos.SlotUpdate update);
}
