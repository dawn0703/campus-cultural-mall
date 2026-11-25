package cn.edu.qhucraft.catalog.application.impl;

import cn.edu.qhucraft.catalog.application.CatalogDtos.LockedSku;
import cn.edu.qhucraft.catalog.application.InventoryPort;
import cn.edu.qhucraft.catalog.persistence.ProductSkuMapper;
import cn.edu.qhucraft.catalog.persistence.row.LockedSkuRow;
import cn.edu.qhucraft.common.DomainException;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 库存端口 MyBatis 实现。调用方（Zhang 的订单命令）持有外层事务，本端口：
 * <ul>
 *   <li>不开启独立事务，不使用 REQUIRES_NEW，不私自提交；</li>
 *   <li>先按商品 id 升序锁商品，再按 SKU id 升序锁 SKU，避免死锁；</li>
 *   <li>扣减/归还全部走参数化条件更新，库存不足时影响行数为 0 并抛业务异常整体回滚。</li>
 * </ul>
 */
@Component
@Profile("mysql")
public class InventoryPortImpl implements InventoryPort {

    private final ProductSkuMapper skuMapper;

    public InventoryPortImpl(ProductSkuMapper skuMapper) {
        this.skuMapper = skuMapper;
    }

    @Override
    public List<LockedSku> lockSkus(List<Long> skuIds) {
        if (skuIds == null || skuIds.isEmpty()) {
            return List.of();
        }
        List<Long> ids = skuIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        // 固定锁序：先商品升序，后 SKU 升序。
        skuMapper.lockProductsBySkuIds(ids);
        List<LockedSkuRow> rows = skuMapper.lockBySkuIds(ids);
        if (rows.size() != ids.size()) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "部分SKU不存在");
        }
        List<LockedSku> locked = new ArrayList<>();
        for (LockedSkuRow row : rows) {
            if (!"ON_SALE".equals(row.productStatus())) {
                throw new DomainException(HttpStatus.CONFLICT, "INVALID_ORDER_STATE", "商品已下架：" + row.id());
            }
            if (!"ACTIVE".equals(row.skuStatus())) {
                throw new DomainException(HttpStatus.CONFLICT, "OUT_OF_STOCK", "款式不可售：" + row.id());
            }
            locked.add(new LockedSku(row.id(), row.productId(), row.price(),
                    row.stock() == null ? 0 : row.stock(), row.productStatus(), row.skuStatus()));
        }
        return locked;
    }

    @Override
    public void deduct(long skuId, int quantity) {
        if (quantity <= 0) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "扣减数量必须大于0");
        }
        int rows = skuMapper.deductStock(skuId, quantity);
        if (rows == 0) {
            throw new DomainException(HttpStatus.CONFLICT, "OUT_OF_STOCK", "库存不足或款式不可售：" + skuId);
        }
    }

    @Override
    public void restore(long skuId, int quantity) {
        if (quantity <= 0) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "归还数量必须大于0");
        }
        int rows = skuMapper.restoreStock(skuId, quantity);
        if (rows == 0) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "SKU不存在：" + skuId);
        }
    }
}
