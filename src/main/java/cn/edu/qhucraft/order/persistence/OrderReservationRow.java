package cn.edu.qhucraft.order.persistence;

import java.time.LocalDateTime;

public class OrderReservationRow {
    private Long slotId;
    private String pickupCode;
    private String status;
    private Long pointId;
    private String pointName;
    private String pointAddress;
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;

    public Long getSlotId() { return slotId; }
    public void setSlotId(Long slotId) { this.slotId = slotId; }
    public String getPickupCode() { return pickupCode; }
    public void setPickupCode(String pickupCode) { this.pickupCode = pickupCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getPointId() { return pointId; }
    public void setPointId(Long pointId) { this.pointId = pointId; }
    public String getPointName() { return pointName; }
    public void setPointName(String pointName) { this.pointName = pointName; }
    public String getPointAddress() { return pointAddress; }
    public void setPointAddress(String pointAddress) { this.pointAddress = pointAddress; }
    public LocalDateTime getStartsAt() { return startsAt; }
    public void setStartsAt(LocalDateTime startsAt) { this.startsAt = startsAt; }
    public LocalDateTime getEndsAt() { return endsAt; }
    public void setEndsAt(LocalDateTime endsAt) { this.endsAt = endsAt; }
}
