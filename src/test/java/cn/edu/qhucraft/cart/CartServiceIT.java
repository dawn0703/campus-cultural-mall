package cn.edu.qhucraft.cart;

import cn.edu.qhucraft.cart.application.CartService;
import cn.edu.qhucraft.cart.application.CartDtos.AddItemRequest;
import cn.edu.qhucraft.cart.application.CartDtos.CartItemView;
import cn.edu.qhucraft.cart.application.CartDtos.UpdateItemRequest;
import cn.edu.qhucraft.common.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 购物车 Service 集成测试。仅在提供 DB_URL 的本地 mysql 环境启用；事务结束回滚，不污染种子数据。
 * 依赖 runtime/seed-wrh.sql：member1=1001（1011 有库存、1041 零库存），member2=1002（1021）。
 */
@SpringBootTest(properties = "spring.profiles.active=mysql")
@Transactional
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".+")
class CartServiceIT {

    private static final long MEMBER1 = 1001L;
    private static final long MEMBER2 = 1002L;
    private static final Long SKU_IN_STOCK = 1011L;
    private static final Long SKU_ZERO_STOCK = 1041L;
    private static final Long SKU_MEMBER2 = 1021L;

    @Autowired
    private CartService cartService;

    @Test
    void addMergesSameSkuIntoOneRow() {
        CartItemView first = cartService.add(MEMBER2, new AddItemRequest(SKU_IN_STOCK, 1));
        CartItemView second = cartService.add(MEMBER2, new AddItemRequest(SKU_IN_STOCK, 1));
        assertEquals(first.id(), second.id());
        assertEquals(2, second.quantity());
    }

    @Test
    void updateRejectsOtherUsersItem() {
        CartItemView owned = cartService.list(MEMBER2).stream()
                .filter(item -> SKU_MEMBER2.equals(item.skuId()))
                .findFirst()
                .orElseThrow();
        DomainException ex = assertThrows(DomainException.class,
                () -> cartService.update(MEMBER1, owned.id(), new UpdateItemRequest(5)));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void zeroStockItemIsMarkedUnavailable() {
        List<CartItemView> items = cartService.list(MEMBER1);
        CartItemView zeroStock = items.stream()
                .filter(item -> SKU_ZERO_STOCK.equals(item.skuId()))
                .findFirst().orElseThrow();
        CartItemView inStock = items.stream()
                .filter(item -> SKU_IN_STOCK.equals(item.skuId()))
                .findFirst().orElseThrow();
        assertFalse(zeroStock.available());
        assertTrue(inStock.available());
    }

    @Test
    void removeIsIdempotentForMissingItem() {
        cartService.remove(MEMBER1, 999_999L);
    }
}
