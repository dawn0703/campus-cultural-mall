package cn.edu.qhucraft.order.application;

import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.order.application.OrderDtos.OrderDetail;
import cn.edu.qhucraft.order.application.OrderDtos.OrderView;

/**
 * Contract only. No implementation bean is provided in this scaffold.
 * TODO(owner Zhang): implement ownership-scoped queries and staff pickup-point scope.
 */
public interface OrderQueries {
    PageResult<OrderView> listMine(long userId, String status, int page, int size);

    OrderDetail getMine(long userId, String orderNo);

    PageResult<OrderView> listForStaff(long actorId, String status, int page, int size);
}
