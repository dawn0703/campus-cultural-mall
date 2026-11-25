package cn.edu.qhucraft.cart.web;

import cn.edu.qhucraft.cart.application.CartDtos.AddItemRequest;
import cn.edu.qhucraft.cart.application.CartDtos.CartItemView;
import cn.edu.qhucraft.cart.application.CartDtos.UpdateItemRequest;
import cn.edu.qhucraft.cart.application.CartService;
import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.common.security.CurrentSession;
import jakarta.validation.Valid;
import org.springframework.beans.factory.ObjectProvider;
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
 * Member cart API。mysql profile 下由 CartService 提供真实能力；
 * scaffold 模式无 Service Bean，兜底返回 501 占位。身份取自服务端会话，不信任请求体 userId。
 */
@RestController
@RequestMapping("/api/v1/cart")
public class CartApiController {

    private static final String OWNER = "WRH";

    private final ObjectProvider<CartService> serviceProvider;

    public CartApiController(ObjectProvider<CartService> serviceProvider) {
        this.serviceProvider = serviceProvider;
    }

    private CartService service() {
        CartService service = serviceProvider.getIfAvailable();
        if (service == null) {
            throw new NotImplementedFeature(OWNER, "购物车");
        }
        return service;
    }

    @GetMapping
    public ApiResponse<List<CartItemView>> list() {
        CartService service = service();
        long userId = CurrentSession.require().id();
        return ApiResponse.ok(service.list(userId));
    }

    @PostMapping("/items")
    public ApiResponse<CartItemView> add(@Valid @RequestBody AddItemRequest request) {
        CartService service = service();
        long userId = CurrentSession.require().id();
        return ApiResponse.ok(service.add(userId, request));
    }

    @PatchMapping("/items/{id}")
    public ApiResponse<CartItemView> update(@PathVariable long id, @Valid @RequestBody UpdateItemRequest request) {
        CartService service = service();
        long userId = CurrentSession.require().id();
        return ApiResponse.ok(service.update(userId, id, request));
    }

    @DeleteMapping("/items/{id}")
    public ApiResponse<Void> remove(@PathVariable long id) {
        CartService service = service();
        long userId = CurrentSession.require().id();
        service.remove(userId, id);
        return ApiResponse.ok(null);
    }
}
