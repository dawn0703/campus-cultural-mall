package cn.edu.qhucraft.catalog.application.impl;

import cn.edu.qhucraft.catalog.application.CatalogDtos.LockedSku;
import cn.edu.qhucraft.catalog.application.InventoryPort;
import cn.edu.qhucraft.catalog.persistence.ProductSkuMapper;
import cn.edu.qhucraft.catalog.persistence.row.LockedSkuRow;
import cn.edu.qhucraft.common.DomainException;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 库存端口 MyBatis 实现。调用方（订单命令）持有外层事务，本端口：
 * <ul>
 *   <li>不开启独立事务，不使用 REQUIRES_NEW，不私自提交；</li>
 *   <li>先按商品 id 升序锁商品，再按 SKU id 升序锁 SKU，避免死锁；</li>
 *   <li>lockSkus 返回全部快照（含 OFF_SALE/DISABLED），供取消时归还库存；</li>
 *   <li>deduct 走参数化条件更新，原子校验商品 ON_SALE 与 SKU ACTIVE/库存充足。</li>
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
    @Transactional(propagation = Propagation.MANDATORY)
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
        List<Long> productIds = skuMapper.resolveProductIdsBySkuIds(ids);
        for (long productId : productIds.stream().distinct().sorted().toList()) {
            if (skuMapper.lockProductById(productId) == null) {
                throw new DomainException(HttpStatus.CONFLICT, "SKU_CHANGED", "商品已变化");
            }
        }
        List<LockedSku> locked = new ArrayList<>(ids.size());
        for (long id : ids) {
            var row = skuMapper.lockSkuById(id);
            if (row == null || !productIds.contains(row.productId())) {
                throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "款式不存在或已变化");
            }
            locked.add(new LockedSku(row.id(), row.productId(), row.price(),
                    row.stock() == null ? 0 : row.stock(), skuMapper.currentProductStatus(row.productId()), row.status()));
        }
        return locked;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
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
    @Transactional(propagation = Propagation.MANDATORY)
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
