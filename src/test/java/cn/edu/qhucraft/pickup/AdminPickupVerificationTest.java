package cn.edu.qhucraft.pickup;

import cn.edu.qhucraft.admin.web.AdminPickupApiController;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.security.SessionUser;
import cn.edu.qhucraft.order.application.OrderCommands;
import cn.edu.qhucraft.order.application.OrderDtos;
import cn.edu.qhucraft.pickup.application.PickupService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminPickupVerificationTest {
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    @Test void limitsAttemptsPerAuthenticatedActor() {
        @SuppressWarnings("unchecked") ObjectProvider<PickupService> services=mock(ObjectProvider.class);
        @SuppressWarnings("unchecked") ObjectProvider<OrderCommands> commands=mock(ObjectProvider.class);
        OrderCommands command=mock(OrderCommands.class);
        when(commands.getIfAvailable()).thenReturn(command);
        var user=new SessionUser(17,"staff","STAFF",2L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user,null,List.of()));
        var controller=new AdminPickupApiController(services,commands);
        var request=new OrderDtos.VerifyPickupRequest("ABC123DEF456",true);
        for(int i=0;i<10;i++) controller.verify(request);
        var error=assertThrows(DomainException.class,()->controller.verify(request));
        assertEquals("TOO_MANY_REQUESTS",error.getCode());
        verify(command,times(10)).verify(17,request);
    }
}
