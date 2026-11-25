package cn.edu.qhucraft.cart.application.impl;

import cn.edu.qhucraft.cart.application.CartDtos.AddItemRequest;
import cn.edu.qhucraft.cart.application.CartDtos.CartItemView;
import cn.edu.qhucraft.cart.application.CartDtos.UpdateItemRequest;
import cn.edu.qhucraft.cart.persistence.CartItemMapper;
import cn.edu.qhucraft.cart.persistence.row.CartItemRow;
import cn.edu.qhucraft.cart.persistence.row.CartItemViewRow;
import cn.edu.qhucraft.cart.persistence.row.SkuCheckRow;
import cn.edu.qhucraft.common.DomainException;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 购物车事务组件。每个方法在独立事务内执行；并发首次插入同一唯一键可能触发 InnoDB 死锁，
 * 由外层 {@link CartServiceImpl} 负责有限重试，本组件不做重试。
 */
@Component
@Profile("mysql")
public class CartTxService {

    private static final int MAX_QUANTITY = 99;

    private final CartItemMapper cartMapper;

    public CartTxService(CartItemMapper cartMapper) {
        this.cartMapper = cartMapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public List<CartItemView> list(long userId) {
        return cartMapper.listByUser(userId).stream()
                .map(CartTxService::toView)
                .collect(Collectors.toList());
    }

    @Transactional(rollbackFor = Exception.class)
    public CartItemView add(long userId, AddItemRequest request) {
        SkuCheckRow sku = cartMapper.findSkuForAdd(request.skuId());
        if (sku == null || !"ON_SALE".equals(sku.productStatus()) || !"ACTIVE".equals(sku.skuStatus())) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "款式不存在或已下架");
        }

        CartItemRow existing = cartMapper.lockByUserAndSku(userId, request.skuId());
        long itemId;
        if (existing != null) {
            int newQuantity = existing.quantity() + request.quantity();
            if (newQuantity > MAX_QUANTITY) {
                throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "同款购物车数量不能超过99件");
            }
            int rows = cartMapper.increaseQuantity(existing.id(), userId, request.quantity());
            if (rows == 0) {
                throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "同款购物车数量不能超过99件");
            }
            itemId = existing.id();
        } else {
            CartItemRow row = new CartItemRow(null, userId, request.skuId(), request.quantity());
            try {
                cartMapper.insertItem(row);
                CartItemRow created = cartMapper.lockByUserAndSku(userId, request.skuId());
                itemId = created.id();
            } catch (DuplicateKeyException duplicate) {
                CartItemRow dup = cartMapper.lockByUserAndSku(userId, request.skuId());
                if (dup == null) {
                    throw duplicate;
                }
                int newQuantity = dup.quantity() + request.quantity();
                if (newQuantity > MAX_QUANTITY) {
                    throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "同款购物车数量不能超过99件");
                }
                int rows = cartMapper.increaseQuantity(dup.id(), userId, request.quantity());
                if (rows == 0) {
                    throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "同款购物车数量不能超过99件");
                }
                itemId = dup.id();
            }
        }

        CartItemViewRow view = cartMapper.findViewById(userId, itemId);
        if (view == null) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "购物车项不存在");
        }
        return toView(view);
    }

    @Transactional(rollbackFor = Exception.class)
    public CartItemView update(long userId, long itemId, UpdateItemRequest request) {
        int rows = cartMapper.updateQuantity(userId, itemId, request.quantity());
        if (rows == 0) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "购物车项不存在或不属于本人");
        }
        CartItemViewRow view = cartMapper.findViewById(userId, itemId);
        if (view == null) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "购物车项不存在或不属于本人");
        }
        return toView(view);
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(long userId, long itemId) {
        cartMapper.remove(userId, itemId);
    }

    private static CartItemView toView(CartItemViewRow row) {
        boolean available = "ON_SALE".equals(row.productStatus())
                && "ACTIVE".equals(row.skuStatus())
                && row.stock() != null && row.stock() > 0;
        String unitPrice = row.price() == null ? null : money(row.price());
        return new CartItemView(row.id(), row.skuId(), row.productName(), spec(row),
                unitPrice, row.quantity(), available);
    }

    private static String spec(CartItemViewRow row) {
        List<String> parts = new ArrayList<>();
        if (row.specLabel() != null && !row.specLabel().isBlank()) {
            parts.add(row.specLabel());
        }
        if (row.color() != null && !row.color().isBlank()) {
            parts.add(row.color());
        }
        if (row.sizeLabel() != null && !row.sizeLabel().isBlank()) {
            parts.add(row.sizeLabel());
        }
        if (row.capacityMl() != null) {
            parts.add(row.capacityMl() + "ml");
        }
        return String.join(" / ", parts);
    }

    private static String money(BigDecimal price) {
        return price.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
