package cn.edu.qhucraft.pickup;

import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.security.SessionUser;
import cn.edu.qhucraft.order.application.OrderDtos.OrderView;
import cn.edu.qhucraft.pickup.application.DefaultPickupPolicy;
import cn.edu.qhucraft.pickup.application.PickupDtos.SlotView;
import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class PickupPolicyTest {
    private final OffsetDateTime start=OffsetDateTime.parse("2027-01-01T10:00:00+08:00");
    private final SlotView slot=new SlotView(1L,2L,start,start.plusHours(1),3,1,"OPEN");
    private DefaultPickupPolicy at(OffsetDateTime time) { return new DefaultPickupPolicy(Clock.fixed(time.toInstant(),ZoneOffset.UTC)); }
    @Test void verifyEnforcesPointAndHalfOpenWindow() {
        var order=new OrderView("1","READY","10.00","PAY_AT_PICKUP");
        var staff=new SessionUser(1,"s","STAFF",2L);
        assertDoesNotThrow(()->at(start).validateVerification(staff,order,slot));
        assertThrows(DomainException.class,()->at(start.plusHours(1)).validateVerification(staff,order,slot));
        assertThrows(DomainException.class,()->at(start).validateVerification(new SessionUser(1,"s","STAFF",3L),order,slot));
    }
    @Test void rescheduleRejectsStartedOrFullSlot() {
        var user=new SessionUser(1,"m","MEMBER",null);
        assertThrows(DomainException.class,()->at(start).validateReschedule(user,slot,slot));
        var full=new SlotView(2L,2L,start.plusHours(2),start.plusHours(3),1,1,"OPEN");
        assertThrows(DomainException.class,()->at(start.minusMinutes(1)).validateReschedule(user,slot,full));
    }
}
