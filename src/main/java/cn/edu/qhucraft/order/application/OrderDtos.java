package cn.edu.qhucraft.order.application;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

public final class OrderDtos {
    private OrderDtos() {
    }

    public record CreateOrderRequest(
            @NotEmpty @Size(max = 50) List<@NotNull @Positive Long> cartItemIds,
            @NotNull @Positive Long slotId,
            @NotBlank @Size(max = 60) String contactName,
            @NotBlank @Size(max = 30) String contactPhone,
            @Size(max = 300) String note) {
    }

    public record CancelRequest(@NotBlank @Size(max = 300) String reason) {
    }

    public record ReservationRequest(@NotNull @Positive Long slotId) {
    }

    public record VerifyPickupRequest(@NotBlank @Size(min = 12, max = 12) String pickupCode,
                                     @NotNull @AssertTrue Boolean confirmPaid) {
    }

    public record OrderView(String orderNo, String status, String totalAmount, String paymentMode) {
    }

    public record OrderItemView(Long skuId, String productName, String spec, String unitPrice, int quantity,
                                String imageUrl, String lineAmount) {
        public OrderItemView(Long skuId, String productName, String spec, String unitPrice, int quantity) {
            this(skuId, productName, spec, unitPrice, quantity, null, null);
        }
    }

    public record ReservationView(long slotId, long pointId, String pointName, String pointAddress,
                                  OffsetDateTime startsAt, OffsetDateTime endsAt, String status) {
    }

    public record OrderEventView(String eventType, String fromStatus, String toStatus, Long oldSlotId,
                                 Long newSlotId, String reason, OffsetDateTime createdAt) {
    }

    public record OrderDetail(OrderView order, List<OrderItemView> items, String pickupCode, Long slotId,
                              List<String> allowedActions, ReservationView reservation, String contactName,
                              String contactPhone, String note, OffsetDateTime createdAt,
                              List<OrderEventView> events) {
        public OrderDetail(OrderView order, List<OrderItemView> items, String pickupCode, Long slotId,
                           List<String> allowedActions) {
            this(order, items, pickupCode, slotId, allowedActions, null, null, null, null, null, List.of());
        }
    }

    public record CreateOutcome(OrderView order, boolean created) {
    }
}
