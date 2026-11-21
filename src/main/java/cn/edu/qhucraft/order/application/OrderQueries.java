package cn.edu.qhucraft.order.application;

import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.order.application.OrderDtos.OrderDetail;
import cn.edu.qhucraft.order.application.OrderDtos.OrderView;

/**
 * Read-only order query service. Implemented by {@code DatabaseOrderQueries} under the
 * {@code mysql} profile. All access is ownership-scoped: members see only their own
 * orders, staff see only orders whose reservation slot belongs to their assigned
 * pickup point, and admins see all. Unknown or foreign orders surface as 404.
 */
public interface OrderQueries {
    PageResult<OrderView> listMine(long userId, String status, int page, int size);

    OrderDetail getMine(long userId, String orderNo);

    PageResult<OrderView> listForStaff(long actorId, String status, int page, int size);
}
