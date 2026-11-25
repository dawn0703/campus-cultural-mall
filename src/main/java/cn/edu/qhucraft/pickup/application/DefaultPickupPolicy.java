package cn.edu.qhucraft.pickup.application;

import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.security.SessionUser;
import cn.edu.qhucraft.order.application.OrderDtos.OrderView;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import java.time.Clock;
import java.time.Instant;

@Component
@Profile("mysql")
public class DefaultPickupPolicy implements PickupPolicy {
    private final Clock clock;
    @Autowired
    public DefaultPickupPolicy(ObjectProvider<Clock> clocks) { this(clocks.getIfAvailable(Clock::systemUTC)); }
    public DefaultPickupPolicy(Clock clock) { this.clock=clock; }
    @Override public void validateVerification(SessionUser actor, OrderView order, PickupDtos.SlotView slot) {
        if (actor == null || !("ADMIN".equals(actor.role()) || ("STAFF".equals(actor.role()) && actor.assignedPickupPointId()!=null && actor.assignedPickupPointId().equals(slot.pointId()))))
            throw new DomainException(HttpStatus.FORBIDDEN,"FORBIDDEN","无权核销此自提点订单");
        if (!"READY".equals(order.status())) throw conflict("INVALID_ORDER_STATE","订单不在待自提状态");
        Instant now=clock.instant();
        if (now.isBefore(slot.startsAt().toInstant()) || !now.isBefore(slot.endsAt().toInstant())) throw conflict("VERIFY_WINDOW","不在核销时间窗口内");
    }
    @Override public void validateReschedule(SessionUser actor, PickupDtos.SlotView oldSlot, PickupDtos.SlotView newSlot) {
        if (actor==null || !"MEMBER".equals(actor.role())) throw new DomainException(HttpStatus.FORBIDDEN,"FORBIDDEN","无权改约");
        Instant now=clock.instant();
        if (!now.isBefore(oldSlot.startsAt().toInstant()) || !now.isBefore(newSlot.startsAt().toInstant())) throw conflict("INVALID_ORDER_STATE","时段已经开始");
        if (!"OPEN".equals(newSlot.status()) || newSlot.bookedCount()>=newSlot.capacity()) throw conflict("SLOT_FULL","新时段不可预约");
    }
    private static DomainException conflict(String code,String message) { return new DomainException(HttpStatus.CONFLICT,code,message); }
}
