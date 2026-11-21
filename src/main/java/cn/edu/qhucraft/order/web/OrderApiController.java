package cn.edu.qhucraft.order.web;

import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.common.security.CurrentSession;
import cn.edu.qhucraft.order.application.OrderCommands;
import cn.edu.qhucraft.order.application.OrderDtos.CancelRequest;
import cn.edu.qhucraft.order.application.OrderDtos.CreateOrderRequest;
import cn.edu.qhucraft.order.application.OrderDtos.CreateOutcome;
import cn.edu.qhucraft.order.application.OrderDtos.OrderDetail;
import cn.edu.qhucraft.order.application.OrderDtos.OrderView;
import cn.edu.qhucraft.order.application.OrderDtos.ReservationRequest;
import cn.edu.qhucraft.order.application.OrderQueries;
import jakarta.validation.Valid;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Member order endpoints. Reads use {@link OrderQueries}; commands use {@link OrderCommands}.
 * Missing providers surface as 501 before touching the session.
 */
@RestController
@RequestMapping("/api/v1/orders")
public class OrderApiController {

    private final ObjectProvider<OrderQueries> queries;
    private final ObjectProvider<OrderCommands> commands;

    public OrderApiController(ObjectProvider<OrderQueries> queries, ObjectProvider<OrderCommands> commands) {
        this.queries = queries;
        this.commands = commands;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<OrderView>> create(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request) {
        OrderCommands service = commands.getIfAvailable();
        if (service == null) {
            throw new NotImplementedFeature("Zhang", "创建订单");
        }
        long userId = CurrentSession.require().id();
        CreateOutcome outcome = service.createWithOutcome(userId, idempotencyKey, request);
        HttpStatus status = outcome.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(ApiResponse.ok(outcome.order()));
    }

    @GetMapping
    public ApiResponse<PageResult<OrderView>> listMine(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {
        OrderQueries service = queries.getIfAvailable();
        if (service == null) {
            throw new NotImplementedFeature("Zhang", "我的订单列表");
        }
        long userId = CurrentSession.require().id();
        return ApiResponse.ok(service.listMine(userId, status, page, size));
    }

    @GetMapping("/{orderNo}")
    public ApiResponse<OrderDetail> getMine(@PathVariable String orderNo) {
        OrderQueries service = queries.getIfAvailable();
        if (service == null) {
            throw new NotImplementedFeature("Zhang", "订单详情");
        }
        long userId = CurrentSession.require().id();
        return ApiResponse.ok(service.getMine(userId, orderNo));
    }

    @PostMapping("/{orderNo}/cancel")
    public ApiResponse<OrderView> cancel(@PathVariable String orderNo, @Valid @RequestBody CancelRequest request) {
        OrderCommands service = commands.getIfAvailable();
        if (service == null) {
            throw new NotImplementedFeature("Zhang", "取消订单");
        }
        long userId = CurrentSession.require().id();
        return ApiResponse.ok(service.cancel(userId, orderNo, request));
    }

    @PutMapping("/{orderNo}/reservation")
    public ApiResponse<OrderView> reschedule(@PathVariable String orderNo, @Valid @RequestBody ReservationRequest request) {
        OrderCommands service = commands.getIfAvailable();
        if (service == null) {
            throw new NotImplementedFeature("Zhang", "改约取货时段");
        }
        long userId = CurrentSession.require().id();
        return ApiResponse.ok(service.reschedule(userId, orderNo, request));
    }
}
