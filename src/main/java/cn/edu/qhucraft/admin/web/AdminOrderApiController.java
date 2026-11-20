package cn.edu.qhucraft.admin.web;

import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.order.application.OrderDtos;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/orders")
public class AdminOrderApiController {

    @GetMapping
    public ApiResponse<PageResult<OrderDtos.OrderView>> list(@RequestParam(required = false) String status,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        // TODO MZC: staff-scoped query delegated to Zhang OrderQueries.listForStaff(actorId, status, page, size).
        //  Scope by STAFF assignedPickupPointId; do not trust client-supplied scope.
        throw new NotImplementedFeature("MZC", "后台订单列表");
    }

    @PostMapping("/{orderNo}/ready")
    public ApiResponse<OrderDtos.OrderView> markReady(@PathVariable String orderNo) {
        // TODO MZC: delegate to Zhang OrderCommands.markReady(actorId, orderNo). No direct order persistence here.
        throw new NotImplementedFeature("MZC", "订单标记待取");
    }

    @PostMapping("/{orderNo}/cancel")
    public ApiResponse<OrderDtos.OrderView> cancel(@PathVariable String orderNo,
                                      @Valid @RequestBody OrderDtos.CancelRequest request) {
        // TODO MZC: delegate to Zhang OrderCommands.cancelByStaff(actorId, orderNo, request). No direct order persistence here.
        throw new NotImplementedFeature("MZC", "后台取消订单");
    }
}
