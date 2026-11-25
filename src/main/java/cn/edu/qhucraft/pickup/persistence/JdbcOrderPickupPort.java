package cn.edu.qhucraft.pickup.persistence;

import cn.edu.qhucraft.order.application.OrderPickupPort;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

@Repository
@Profile("mysql")
@Transactional(propagation=Propagation.MANDATORY)
public class JdbcOrderPickupPort implements OrderPickupPort {
    private final JdbcTemplate db;
    public JdbcOrderPickupPort(JdbcTemplate db) { this.db=db; }
    private SlotSnapshot slot(long id, boolean lock) {
        var rows=db.query("SELECT s.id,s.point_id,p.name,p.address,p.status,s.starts_at,s.ends_at,s.capacity,s.booked_count,s.status FROM pickup_slot s JOIN pickup_point p ON p.id=s.point_id WHERE s.id=?"+(lock?" FOR SHARE":""),
                (r,n)->new SlotSnapshot(r.getLong(1),r.getLong(2),r.getString(3),r.getString(4),r.getString(5),r.getObject(6, java.time.LocalDateTime.class),r.getObject(7, java.time.LocalDateTime.class),r.getInt(8),r.getInt(9),r.getString(10)),id);
        return rows.isEmpty()?null:rows.get(0);
    }
    public SlotSnapshot describeSlot(long id) { return slot(id,false); }
    public SlotSnapshot snapshotAfterLocks(long id) { return slot(id,true); }
    public Reservation findReservation(long orderId) {
        var rows=db.query("SELECT order_id,slot_id,pickup_code,status FROM pickup_reservation WHERE order_id=? FOR SHARE",(r,n)->new Reservation(r.getLong(1),r.getLong(2),r.getString(3),r.getString(4)),orderId);
        return rows.isEmpty()?null:rows.get(0);
    }
    @Transactional(propagation=Propagation.SUPPORTS, readOnly=true)
    public Long findOrderIdByPickupCode(String code) {
        var rows=db.queryForList("SELECT order_id FROM pickup_reservation WHERE pickup_code=?",Long.class,code);
        return rows.isEmpty()?null:rows.get(0);
    }
    public int createReservation(long orderId,String code,SlotSnapshot s) {
        return db.update("INSERT INTO pickup_reservation(order_id,slot_id,pickup_code,point_name_snapshot,point_address_snapshot,starts_at_snapshot,ends_at_snapshot) VALUES(?,?,?,?,?,?,?)",orderId,s.slotId(),code,s.pointName(),s.pointAddress(),s.startsAt(),s.endsAt());
    }
    public int cancelReservation(long orderId) { return db.update("UPDATE pickup_reservation SET status='CANCELLED' WHERE order_id=? AND status='BOOKED'",orderId); }
    public int rescheduleReservation(long orderId,SlotSnapshot s) { return db.update("UPDATE pickup_reservation SET slot_id=?,point_name_snapshot=?,point_address_snapshot=?,starts_at_snapshot=?,ends_at_snapshot=? WHERE order_id=? AND status='BOOKED'",s.slotId(),s.pointName(),s.pointAddress(),s.startsAt(),s.endsAt(),orderId); }
    public int collectReservation(long orderId,long actorId,LocalDateTime now) { return db.update("UPDATE pickup_reservation SET status='COLLECTED',verified_by=?,verified_at=? WHERE order_id=? AND status='BOOKED'",actorId,now,orderId); }
}
