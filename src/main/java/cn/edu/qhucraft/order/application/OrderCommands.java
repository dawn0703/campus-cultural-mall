package cn.edu.qhucraft.order.application;

import cn.edu.qhucraft.order.application.OrderDtos.CancelRequest;
import cn.edu.qhucraft.order.application.OrderDtos.CreateOrderRequest;
import cn.edu.qhucraft.order.application.OrderDtos.OrderView;
import cn.edu.qhucraft.order.application.OrderDtos.ReservationRequest;
import cn.edu.qhucraft.order.application.OrderDtos.VerifyPickupRequest;

/**
 * Contract only. No implementation bean is provided in this scaffold.
 * TODO(owner Zhang): implement transactional order lifecycle, stock deduction,
 * idempotency storage, ownership checks and pickup verification.
 */
public interface OrderCommands {
    OrderView create(long userId, String idempotencyKey, CreateOrderRequest request);

    OrderView cancel(long userId, String orderNo, CancelRequest request);

    OrderView reschedule(long userId, String orderNo, ReservationRequest request);

    OrderView markReady(long actorId, String orderNo);

    OrderView cancelByStaff(long actorId, String orderNo, CancelRequest request);

    OrderView verify(long actorId, VerifyPickupRequest request);
}
