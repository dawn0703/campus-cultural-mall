package cn.edu.qhucraft.admin.web;

import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.order.application.OrderDtos;
import cn.edu.qhucraft.order.application.OrderCommands;
import cn.edu.qhucraft.order.application.OrderQueries;
import cn.edu.qhucraft.common.security.CurrentSession;
import org.springframework.beans.factory.ObjectProvider;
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
    private final ObjectProvider<OrderCommands> commands;
    private final ObjectProvider<OrderQueries> queries;
    public AdminOrderApiController(ObjectProvider<OrderCommands> commands, ObjectProvider<OrderQueries> queries) { this.commands=commands; this.queries=queries; }
    private OrderCommands commands() { var c=commands.getIfAvailable(); if(c==null) throw new NotImplementedFeature("Zhang","订单命令"); return c; }

    @GetMapping
    public ApiResponse<PageResult<OrderDtos.OrderView>> list(@RequestParam(required = false) String status,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        // TODO MZC: staff-scoped query delegated to Zhang OrderQueries.listForStaff(actorId, status, page, size).
        //  Scope by STAFF assignedPickupPointId; do not trust client-supplied scope.
        var q=queries.getIfAvailable(); if(q==null) throw new NotImplementedFeature("Zhang","订单查询");
        return ApiResponse.ok(q.listForStaff(CurrentSession.require().id(),status,page,size));
    }

    @PostMapping("/{orderNo}/ready")
    public ApiResponse<OrderDtos.OrderView> markReady(@PathVariable String orderNo) {
        // TODO MZC: delegate to Zhang OrderCommands.markReady(actorId, orderNo). No direct order persistence here.
        return ApiResponse.ok(commands().markReady(CurrentSession.require().id(),orderNo));
    }

    @PostMapping("/{orderNo}/cancel")
    public ApiResponse<OrderDtos.OrderView> cancel(@PathVariable String orderNo,
                                      @Valid @RequestBody OrderDtos.CancelRequest request) {
        // TODO MZC: delegate to Zhang OrderCommands.cancelByStaff(actorId, orderNo, request). No direct order persistence here.
        return ApiResponse.ok(commands().cancelByStaff(CurrentSession.require().id(),orderNo,request));
    }
}
