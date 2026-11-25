package cn.edu.qhucraft.order.persistence;

import java.time.LocalDateTime;

public class OrderEventRow {
    private String eventType;
    private String fromStatus;
    private String toStatus;
    private Long oldSlotId;
    private Long newSlotId;
    private String reason;
    private LocalDateTime createdAt;

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public String getFromStatus() { return fromStatus; }
    public void setFromStatus(String fromStatus) { this.fromStatus = fromStatus; }
    public String getToStatus() { return toStatus; }
    public void setToStatus(String toStatus) { this.toStatus = toStatus; }
    public Long getOldSlotId() { return oldSlotId; }
    public void setOldSlotId(Long oldSlotId) { this.oldSlotId = oldSlotId; }
    public Long getNewSlotId() { return newSlotId; }
    public void setNewSlotId(Long newSlotId) { this.newSlotId = newSlotId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
