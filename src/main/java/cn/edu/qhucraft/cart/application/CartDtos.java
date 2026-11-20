package cn.edu.qhucraft.cart.application;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public final class CartDtos {
    private CartDtos() {}

    public record AddItemRequest(@NotNull Long skuId, @Min(1) @Max(99) int quantity) {}

    public record UpdateItemRequest(@Min(1) @Max(99) int quantity) {}

    public record CartItemView(Long id, Long skuId, String productName, String spec, String unitPrice, int quantity, boolean available) {}
}
