package cn.edu.qhucraft.cart.application.impl;

import cn.edu.qhucraft.cart.application.CartDtos.AddItemRequest;
import cn.edu.qhucraft.cart.application.CartDtos.CartItemView;
import cn.edu.qhucraft.cart.application.CartDtos.UpdateItemRequest;
import cn.edu.qhucraft.cart.application.CartService;
import cn.edu.qhucraft.common.DomainException;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 购物车服务。仅在 mysql profile 装配；scaffold 模式下不提供该 Bean。
 * 同款合并、1-99 数量边界、本人所有权校验；价格、商品名、库存全部取自数据库。
 * 加入购物车不扣减库存；结算勾选与库存占用由订单侧（Zhang）处理。
 *
 * <p>并发首次插入同一唯一键时，InnoDB 可能仲裁死锁；加购在事务边界外做有限重试，
 * 业务校验类异常（库存、数量、所有权）不重试，直接抛出。
 */
@Service
@Profile("mysql")
public class CartServiceImpl implements CartService {

    private static final int MAX_RETRY = 3;
    private static final long RETRY_BACKOFF_MS = 20L;

    private final CartTxService txService;

    public CartServiceImpl(CartTxService txService) {
        this.txService = txService;
    }

    @Override
    public List<CartItemView> list(long userId) {
        return txService.list(userId);
    }

    @Override
    public CartItemView add(long userId, AddItemRequest request) {
        for (int attempt = 1; attempt <= MAX_RETRY; attempt++) {
            try {
                return txService.add(userId, request);
            } catch (ConcurrencyFailureException lockFailure) {
                if (attempt < MAX_RETRY) {
                    sleepBackoff();
                }
            }
        }
        throw new DomainException(HttpStatus.CONFLICT, "CART_BUSY", "购物车繁忙，请稍后重试");
    }

    @Override
    public CartItemView update(long userId, long itemId, UpdateItemRequest request) {
        return txService.update(userId, itemId, request);
    }

    @Override
    public void remove(long userId, long itemId) {
        txService.remove(userId, itemId);
    }

    private static void sleepBackoff() {
        try {
            Thread.sleep(RETRY_BACKOFF_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DomainException(HttpStatus.CONFLICT, "CART_BUSY", "购物车繁忙，请稍后重试");
        }
    }
}
