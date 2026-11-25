package cn.edu.qhucraft.pickup.persistence;

import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.pickup.application.PickupDtos;
import cn.edu.qhucraft.pickup.application.SlotCapacityPort;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
@Profile("mysql")
@Transactional(propagation = Propagation.MANDATORY)
public class JdbcSlotCapacityPort implements SlotCapacityPort {
    private final JdbcTemplate jdbc;

    public JdbcSlotCapacityPort(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void lockPoints(List<Long> pointIds) {
        for (Long id : ordered(pointIds)) {
            if (jdbc.queryForList("SELECT id FROM pickup_point WHERE id = ? FOR UPDATE", Long.class, id).isEmpty()) {
                throw missing();
            }
        }
    }

    @Override
    public List<PickupDtos.LockedSlot> lockSlots(List<Long> slotIds) {
        return ordered(slotIds).stream().map(id -> {
            var rows = jdbc.query("SELECT id, point_id, starts_at, ends_at, capacity, booked_count, status FROM pickup_slot WHERE id = ? FOR UPDATE",
                    (rs, row) -> new PickupDtos.LockedSlot(rs.getLong("id"), rs.getLong("point_id"),
                            rs.getObject("starts_at", java.time.LocalDateTime.class), rs.getObject("ends_at", java.time.LocalDateTime.class),
                            rs.getInt("capacity"), rs.getInt("booked_count"), rs.getString("status")), id);
            if (rows.isEmpty()) throw missing();
            return rows.get(0);
        }).toList();
    }

    @Override
    public void reserve(long slotId) {
        int updated = jdbc.update("UPDATE pickup_slot s JOIN pickup_point p ON p.id=s.point_id " +
                        "SET s.booked_count=s.booked_count+1 WHERE s.id=? AND s.status='OPEN' " +
                        "AND p.status='ACTIVE' AND s.starts_at > CONVERT_TZ(UTC_TIMESTAMP(), '+00:00', '+08:00') " +
                        "AND s.booked_count < s.capacity", slotId);
        if (updated != 1) throw new DomainException(HttpStatus.CONFLICT, "SLOT_FULL", "Slot unavailable");
    }

    @Override
    public void release(long slotId) {
        if (jdbc.update("UPDATE pickup_slot SET booked_count=booked_count-1 WHERE id=? AND booked_count>0", slotId) != 1) {
            throw new DomainException(HttpStatus.CONFLICT, "INVALID_ORDER_STATE", "Slot has no reservation to release");
        }
    }

    private static List<Long> ordered(List<Long> ids) {
        if (ids == null || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new IllegalArgumentException("Invalid IDs");
        }
        return ids.stream().distinct().sorted().toList();
    }

    private static DomainException missing() {
        return new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Pickup point or slot not found");
    }
}
