package cn.edu.qhucraft.order.web;

import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.order.application.OrderDtos.CancelRequest;
import cn.edu.qhucraft.order.application.OrderDtos.CreateOrderRequest;
import cn.edu.qhucraft.order.application.OrderDtos.OrderDetail;
import cn.edu.qhucraft.order.application.OrderDtos.OrderView;
import cn.edu.qhucraft.order.application.OrderDtos.ReservationRequest;
import jakarta.validation.Valid;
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
 * Member order endpoints. All deferred; no OrderCommands/OrderQueries bean is injected.
 * TODO(owner Zhang): resolve userId from session (never trust request), enforce
 * ownership, validate UUID idempotency key, dedupe cart IDs, cap quantities,
 * and run stock/slot transactions.
 */
@RestController
@RequestMapping("/api/v1/orders")
public class OrderApiController {

    @PostMapping
    public ApiResponse<OrderView> create(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request) {
        // TODO(owner Zhang): validate Idempotency-Key is a UUID and persist it.
        throw new NotImplementedFeature("Zhang", "创建订单");
    }

    @GetMapping
    public ApiResponse<PageResult<OrderView>> listMine(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        throw new NotImplementedFeature("Zhang", "我的订单列表");
    }

    @GetMapping("/{orderNo}")
    public ApiResponse<OrderDetail> getMine(@PathVariable String orderNo) {
        throw new NotImplementedFeature("Zhang", "订单详情");
    }

    @PostMapping("/{orderNo}/cancel")
    public ApiResponse<OrderView> cancel(@PathVariable String orderNo, @Valid @RequestBody CancelRequest request) {
        throw new NotImplementedFeature("Zhang", "取消订单");
    }

    @PutMapping("/{orderNo}/reservation")
    public ApiResponse<OrderView> reschedule(@PathVariable String orderNo, @Valid @RequestBody ReservationRequest request) {
        throw new NotImplementedFeature("Zhang", "改约取货时段");
    }
}
