package cn.edu.qhucraft.pickup.persistence;

import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.pickup.application.PickupDtos.*;
import cn.edu.qhucraft.pickup.application.PickupService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Statement;
import java.time.*;
import java.util.List;

@Service
@Profile("mysql")
public class JdbcPickupService implements PickupService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private final JdbcTemplate db;
    public JdbcPickupService(JdbcTemplate db) { this.db = db; }

    private PointView point(long id) {
        var rows = db.query("SELECT id,name,address,status FROM pickup_point WHERE id=?", (r,n) ->
                new PointView(r.getLong(1),r.getString(2),r.getString(3),r.getString(4)), id);
        if (rows.isEmpty()) throw error(HttpStatus.NOT_FOUND,"NOT_FOUND","自提点不存在");
        return rows.get(0);
    }
    private SlotView slot(long id) {
        return slot(id, false);
    }
    private SlotView slot(long id, boolean lock) {
        var rows = db.query("SELECT id,point_id,starts_at,ends_at,capacity,booked_count,status FROM pickup_slot WHERE id=?" + (lock ? " FOR UPDATE" : ""), (r,n) ->
                new SlotView(r.getLong(1),r.getLong(2),r.getObject(3, java.time.LocalDateTime.class).atZone(ZONE).toOffsetDateTime(),r.getObject(4, java.time.LocalDateTime.class).atZone(ZONE).toOffsetDateTime(),r.getInt(5),r.getInt(6),r.getString(7)), id);
        if (rows.isEmpty()) throw error(HttpStatus.NOT_FOUND,"NOT_FOUND","时段不存在");
        return rows.get(0);
    }
    @Override public List<PointView> listActivePoints() { return points(" WHERE status='ACTIVE'"); }
    @Override public List<PointView> listPointsForAdmin() { return points(""); }
    private List<PointView> points(String where) {
        return db.query("SELECT id,name,address,status FROM pickup_point"+where+" ORDER BY id", (r,n) -> new PointView(r.getLong(1),r.getString(2),r.getString(3),r.getString(4)));
    }
    @Override public List<SlotView> listAvailableSlots(long id, LocalDate date) {
        return db.query("SELECT s.id FROM pickup_slot s JOIN pickup_point p ON p.id=s.point_id WHERE s.point_id=? AND p.status='ACTIVE' AND s.status='OPEN' AND s.starts_at>=? AND s.starts_at<? AND s.starts_at>CONVERT_TZ(UTC_TIMESTAMP(),'+00:00','+08:00') AND s.booked_count<s.capacity ORDER BY s.starts_at,s.id", (r,n)->slot(r.getLong(1)), id,date.atStartOfDay(),date.plusDays(1).atStartOfDay());
    }
    @Override public List<SlotView> listSlotsForAdmin(long id, LocalDate date) {
        point(id);
        return db.query("SELECT id,point_id,starts_at,ends_at,capacity,booked_count,status FROM pickup_slot WHERE point_id=? AND starts_at>=? AND starts_at<? ORDER BY starts_at,id", (r,n) ->
                new SlotView(r.getLong(1),r.getLong(2),r.getObject(3, java.time.LocalDateTime.class).atZone(ZONE).toOffsetDateTime(),r.getObject(4, java.time.LocalDateTime.class).atZone(ZONE).toOffsetDateTime(),r.getInt(5),r.getInt(6),r.getString(7)), id,date.atStartOfDay(),date.plusDays(1).atStartOfDay());
    }
    @Override @Transactional public PointView createPoint(PointWrite w) {
        checkText(w.name(),80); checkText(w.address(),255); checkNote(w.openingNote());
        var key = new GeneratedKeyHolder();
        db.update(c -> { var p=c.prepareStatement("INSERT INTO pickup_point(name,address,opening_note) VALUES(?,?,?)", Statement.RETURN_GENERATED_KEYS); p.setString(1,w.name().trim()); p.setString(2,w.address().trim()); p.setString(3,w.openingNote()==null?"":w.openingNote()); return p; },key);
        return point(key.getKey().longValue());
    }
    @Override @Transactional public PointView updatePoint(long id, PointUpdate w) {
        lockPoint(id); var old=point(id); String name=w.name()==null?old.name():w.name().trim(); String address=w.address()==null?old.address():w.address().trim();
        checkText(name,80); checkText(address,255); checkNote(w.openingNote()); String status=w.status()==null?old.status():w.status();
        if (!List.of("ACTIVE","DISABLED").contains(status)) throw bad();
        db.update("UPDATE pickup_point SET name=?,address=?,opening_note=COALESCE(?,opening_note),status=? WHERE id=?",name,address,w.openingNote(),status,id); return point(id);
    }
    @Override @Transactional public SlotView createSlot(long id, SlotWrite w) {
        lockPoint(id); if(w.startsAt()==null||w.endsAt()==null||w.capacity()<1) throw bad();
        var start=w.startsAt().atZoneSameInstant(ZONE).toLocalDateTime(); var end=w.endsAt().atZoneSameInstant(ZONE).toLocalDateTime();
        if (!end.isAfter(start)) throw bad();
        Integer count=db.queryForObject("SELECT COUNT(*) FROM pickup_slot WHERE point_id=? AND starts_at<? AND ends_at>?",Integer.class,id,end,start);
        if(count!=null && count>0) throw error(HttpStatus.CONFLICT,"SLOT_OVERLAP","时段重叠");
        var key=new GeneratedKeyHolder(); db.update(c->{var p=c.prepareStatement("INSERT INTO pickup_slot(point_id,starts_at,ends_at,capacity) VALUES(?,?,?,?)",Statement.RETURN_GENERATED_KEYS);p.setLong(1,id);p.setObject(2,start);p.setObject(3,end);p.setInt(4,w.capacity());return p;},key); return slot(key.getKey().longValue());
    }
    @Override @Transactional public SlotView updateSlot(long id, SlotUpdate w) {
        var old=slot(id); lockPoint(old.pointId());
        old=slot(id, true);
        if(w.capacity()<1 || w.capacity()<old.bookedCount()) throw bad();
        String status=w.status()==null?old.status():w.status(); if(!List.of("OPEN","CLOSED").contains(status)) throw bad();
        db.update("UPDATE pickup_slot SET capacity=?,status=? WHERE id=?",w.capacity(),status,id);return slot(id);
    }
    private void lockPoint(long id) { if(db.queryForList("SELECT id FROM pickup_point WHERE id=? FOR UPDATE",Long.class,id).isEmpty()) throw error(HttpStatus.NOT_FOUND,"NOT_FOUND","自提点不存在"); }
    private static void checkText(String s,int max) { if(s==null||s.isBlank()||s.length()>max) throw bad(); }
    private static void checkNote(String s) { if(s!=null&&s.length()>255) throw bad(); }
    private static DomainException bad() { return error(HttpStatus.BAD_REQUEST,"INVALID_ARGUMENT","参数无效"); }
    private static DomainException error(HttpStatus status,String code,String msg) { return new DomainException(status,code,msg); }
}
