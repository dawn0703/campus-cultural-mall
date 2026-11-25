package cn.edu.qhucraft.pickup;

import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.pickup.application.PickupDtos.*;
import cn.edu.qhucraft.pickup.persistence.JdbcPickupService;
import cn.edu.qhucraft.pickup.persistence.JdbcSlotCapacityPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.OffsetDateTime;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="MZC_MYSQL_TEST", matches="true")
class PickupMySqlTest {
    @Test void slotOverlapAndCapacityUseRealDatabaseAndRollback() {
        String url=System.getenv("MZC_DB_URL");
        if (url==null || !url.matches("jdbc:mysql://(127\\.0\\.0\\.1|localhost):3307/campus_test_mzc(?:\\?.*)?")) throw new IllegalStateException("Dedicated local test database required");
        var ds=new DriverManagerDataSource(url,"root",System.getenv("MZC_DB_PASSWORD"));
        var db=new JdbcTemplate(ds); var service=new JdbcPickupService(db); var capacity=new JdbcSlotCapacityPort(db);
        var tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
        tx.executeWithoutResult(status -> {
            var point=service.createPoint(new PointWrite("测试自提点","测试地址",null));
            var start=OffsetDateTime.now(ZoneOffsetHolder.ZONE).plusDays(2).withNano(0);
            var slot=service.createSlot(point.id(),new SlotWrite(start,start.plusHours(1),2));
            assertThrows(DomainException.class,()->service.createSlot(point.id(),new SlotWrite(start.plusMinutes(30),start.plusHours(2),1)));
            capacity.reserve(slot.id());
            capacity.reserve(slot.id());
            assertThrows(DomainException.class,()->capacity.reserve(slot.id()));
            assertThrows(DomainException.class,()->service.updateSlot(slot.id(),new SlotUpdate(1,"OPEN")));
            capacity.release(slot.id());
            capacity.release(slot.id());
            assertThrows(DomainException.class,()->capacity.release(slot.id()));
            assertEquals(1, service.listSlotsForAdmin(point.id(),start.toLocalDate()).size());
            capacity.reserve(slot.id());
            assertThrows(DomainException.class,()->service.updateSlot(slot.id(),new SlotUpdate(0,"OPEN")));
            service.updateSlot(slot.id(),new SlotUpdate(1,"CLOSED"));
            assertEquals("CLOSED",service.listSlotsForAdmin(point.id(),start.toLocalDate()).get(0).status());
            assertTrue(service.listAvailableSlots(point.id(),start.toLocalDate()).isEmpty());
            status.setRollbackOnly();
        });
    }
    @Test void overlappingConcurrentCreationAllowsOnlyOne() throws Exception {
        String url=System.getenv("MZC_DB_URL");
        if (url==null || !url.matches("jdbc:mysql://(127\\.0\\.0\\.1|localhost):3307/campus_test_mzc(?:\\?.*)?")) throw new IllegalStateException("Dedicated local test database required");
        var ds=new DriverManagerDataSource(url,"root",System.getenv("MZC_DB_PASSWORD"));
        var db=new JdbcTemplate(ds); var service=new JdbcPickupService(db);
        var tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
        long point=tx.execute(status->service.createPoint(new PointWrite("并发测试点","测试地址",null)).id());
        var pool=Executors.newFixedThreadPool(2); var gate=new CountDownLatch(1);
        try {
            var start=OffsetDateTime.now(ZoneOffsetHolder.ZONE).plusDays(10).withNano(0);
            Callable<Boolean> create=()->{gate.await();try{return tx.execute(status->{service.createSlot(point,new SlotWrite(start,start.plusHours(1),3));return true;});}catch(DomainException ex){if(!"SLOT_OVERLAP".equals(ex.getCode()))throw ex;return false;}};
            var first=pool.submit(create);var second=pool.submit(create);gate.countDown();
            assertNotEquals(first.get(10,TimeUnit.SECONDS),second.get(10,TimeUnit.SECONDS));
            assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM pickup_slot WHERE point_id=?",Integer.class,point));
        } finally {
            pool.shutdownNow();
            db.update("DELETE FROM pickup_slot WHERE point_id=?",point);
            db.update("DELETE FROM pickup_point WHERE id=?",point);
        }
    }
    private static final class ZoneOffsetHolder { static final java.time.ZoneOffset ZONE=java.time.ZoneOffset.ofHours(8); }
}
