package cn.edu.qhucraft.cart.application.impl;

import cn.edu.qhucraft.cart.persistence.OrderCartMapper;
import cn.edu.qhucraft.cart.persistence.row.CartLineRow;
import cn.edu.qhucraft.cart.persistence.row.SkuSnapshotRow;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.order.application.OrderCartPort;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 订单购物车端口 MyBatis 实现。所有方法加入调用方事务（MANDATORY），
 * 不开启独立事务、不私自提交。锁序：购物车行按主键升序逐行 SELECT ... FOR UPDATE；
 * 快照读取在锁之后进行，商品/SKU 使用 FOR SHARE 共享锁。
 */
@Component
@Profile("mysql")
public class DatabaseOrderCartPort implements OrderCartPort {

    private static final int SPEC_MAX = 120;

    private final OrderCartMapper cartMapper;

    public DatabaseOrderCartPort(OrderCartMapper cartMapper) {
        this.cartMapper = cartMapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<CheckoutLine> lockSelected(long userId, List<Long> sortedCartIds) {
        List<Long> ids = normalize(sortedCartIds);
        if (ids.isEmpty()) {
            return List.of();
        }
        List<CheckoutLine> lines = new ArrayList<>(ids.size());
        for (Long id : ids) {
            CartLineRow row = cartMapper.lockOwnedCartRow(userId, id);
            if (row == null) {
                throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "购物车项不存在：" + id);
            }
            lines.add(new CheckoutLine(row.getId(), row.getSkuId(), row.getQuantity()));
        }
        return lines;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<SkuSnapshot> snapshots(List<Long> sortedSkuIds) {
        List<Long> ids = normalize(sortedSkuIds);
        if (ids.isEmpty()) {
            return List.of();
        }
        List<SkuSnapshot> result = new ArrayList<>(ids.size());
        for (Long skuId : ids) {
            SkuSnapshotRow row = cartMapper.selectSkuSnapshotForShare(skuId);
            if (row == null) {
                throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "SKU不存在：" + skuId);
            }
            String imageUrl = cartMapper.selectFirstImageForShare(row.getProductId());
            String spec = composeSpec(row.getSpecLabel(), row.getColor(), row.getSizeLabel(), row.getCapacityMl());
            result.add(new SkuSnapshot(row.getSkuId(), row.getProductId(), row.getProductName(), spec, imageUrl));
        }
        return result;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public int removeSelected(long userId, List<Long> sortedCartIds) {
        List<Long> ids = normalize(sortedCartIds);
        if (ids.isEmpty()) {
            return 0;
        }
        return cartMapper.deleteOwnedByIds(userId, ids);
    }

    private static List<Long> normalize(List<Long> input) {
        if (input == null || input.isEmpty()) {
            return List.of();
        }
        return input.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
    }

    private static String composeSpec(String specLabel, String color, String sizeLabel, Integer capacityMl) {
        StringBuilder sb = new StringBuilder();
        appendPart(sb, specLabel);
        appendPart(sb, color);
        appendPart(sb, sizeLabel);
        if (capacityMl != null && capacityMl > 0) {
            appendPart(sb, capacityMl + "ml");
        }
        if (sb.length() == 0) {
            sb.append("默认款");
        }
        if (sb.length() > SPEC_MAX) {
            return sb.substring(0, SPEC_MAX);
        }
        return sb.toString();
    }

    private static void appendPart(StringBuilder sb, String part) {
        if (part == null) {
            return;
        }
        String trimmed = part.trim();
        if (trimmed.isEmpty()) {
            return;
        }
        if (sb.length() > 0) {
            sb.append(' ');
        }
        sb.append(trimmed);
    }
}
