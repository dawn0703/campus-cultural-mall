package cn.edu.qhucraft.cart.application;

import cn.edu.qhucraft.cart.application.CartDtos.AddItemRequest;
import cn.edu.qhucraft.cart.application.CartDtos.CartItemView;
import cn.edu.qhucraft.cart.application.CartDtos.UpdateItemRequest;

import java.util.List;

/**
 * Cart contract. Implementation deferred (owner WRH).
 * Ownership of cart items must be enforced in the future service, never trusting request userId.
 */
public interface CartService {

    List<CartItemView> list(long userId);

    CartItemView add(long userId, AddItemRequest request);

    CartItemView update(long userId, long itemId, UpdateItemRequest request);

    void remove(long userId, long itemId);
}
