package cn.edu.qhucraft.cart.web;

import cn.edu.qhucraft.cart.application.CartDtos.AddItemRequest;
import cn.edu.qhucraft.cart.application.CartDtos.CartItemView;
import cn.edu.qhucraft.cart.application.CartDtos.UpdateItemRequest;
import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.common.NotImplementedFeature;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Member cart API. All endpoints deferred to owner WRH.
 */
@RestController
@RequestMapping("/api/v1/cart")
public class CartApiController {

    private static final String OWNER = "WRH";

    @GetMapping
    public ApiResponse<List<CartItemView>> list() {
        // TODO WRH: resolve current user from session; list own cart only.
        throw new NotImplementedFeature(OWNER, "购物车列表");
    }

    @PostMapping("/items")
    public ApiResponse<CartItemView> add(@Valid @RequestBody AddItemRequest request) {
        // TODO WRH: validate SKU availability; merge quantity; own-user check.
        throw new NotImplementedFeature(OWNER, "加入购物车");
    }

    @PatchMapping("/items/{id}")
    public ApiResponse<CartItemView> update(@PathVariable long id, @Valid @RequestBody UpdateItemRequest request) {
        // TODO WRH: verify cart item belongs to current user before update.
        throw new NotImplementedFeature(OWNER, "更新购物车项");
    }

    @DeleteMapping("/items/{id}")
    public ApiResponse<Void> remove(@PathVariable long id) {
        // TODO WRH: verify cart item belongs to current user before delete.
        throw new NotImplementedFeature(OWNER, "删除购物车项");
    }
}
