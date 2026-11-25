package cn.edu.qhucraft.cart;

import cn.edu.qhucraft.cart.application.CartDtos.AddItemRequest;
import cn.edu.qhucraft.cart.application.CartDtos.CartItemView;
import cn.edu.qhucraft.cart.application.CartDtos.UpdateItemRequest;
import cn.edu.qhucraft.cart.application.CartService;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.testsupport.WrhMySqlTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.http.HttpStatus;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 购物车集成测试；用户、SKU 与初始购物车均由本类独立创建。 */
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_TESTS", matches = "true")
class CartServiceTest extends WrhMySqlTestSupport {

    @Autowired
    private CartService cartService;

    private long member1;
    private long member2;
    private long inStockSku;
    private long zeroStockSku;
    private long member2Sku;

    @BeforeEach
    void seedCart() {
        member1 = createUser();
        member2 = createUser();
        inStockSku = createProduct("ON_SALE", 30, "ACTIVE").skuId();
        zeroStockSku = createProduct("ON_SALE", 0, "ACTIVE").skuId();
        member2Sku = createProduct("ON_SALE", 50, "ACTIVE").skuId();
        jdbc.update("INSERT INTO cart_item (user_id, sku_id, quantity) VALUES (?,?,1)", member1, zeroStockSku);
        jdbc.update("INSERT INTO cart_item (user_id, sku_id, quantity) VALUES (?,?,1)", member2, member2Sku);
    }

    @Test
    void addMergesSameSkuIntoOneRow() {
        CartItemView first = cartService.add(member2, new AddItemRequest(inStockSku, 1));
        CartItemView second = cartService.add(member2, new AddItemRequest(inStockSku, 1));
        assertEquals(first.id(), second.id());
        assertEquals(2, second.quantity());
    }

    @Test
    void updateRejectsOtherUsersItem() {
        CartItemView owned = cartService.list(member2).stream()
                .filter(item -> item.skuId() == member2Sku)
                .findFirst().orElseThrow();
        DomainException ex = assertThrows(DomainException.class,
                () -> cartService.update(member1, owned.id(), new UpdateItemRequest(5)));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void zeroStockItemIsMarkedUnavailable() {
        jdbc.update("INSERT INTO cart_item (user_id, sku_id, quantity) VALUES (?,?,1)", member1, inStockSku);
        List<CartItemView> items = cartService.list(member1);
        assertFalse(items.stream().filter(item -> item.skuId() == zeroStockSku).findFirst().orElseThrow().available());
        assertTrue(items.stream().filter(item -> item.skuId() == inStockSku).findFirst().orElseThrow().available());
    }

    @Test
    void removeIsIdempotentForMissingItem() {
        cartService.remove(member1, 999_999L);
    }
}
