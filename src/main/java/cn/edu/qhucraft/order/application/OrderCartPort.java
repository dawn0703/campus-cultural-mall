package cn.edu.qhucraft.order.application;

import java.util.List;

/**
 * Required WRH integration adapter (contract owned by order).
 * All methods join the caller's transaction; no independent commit / REQUIRES_NEW.
 * TODO WRH: provide MyBatis-backed implementation honoring this contract.
 */
public interface OrderCartPort {

    record CheckoutLine(long cartItemId, long skuId, int quantity) {
    }

    record SkuSnapshot(long skuId, long productId, String productName, String spec, String imageUrl) {
    }

    /**
     * Locks the given cart rows (ascending id) owned by userId and returns them.
     * Caller passes sorted, deduped ids.
     */
    List<CheckoutLine> lockSelected(long userId, List<Long> sortedCartIds);

    /**
     * Returns display snapshots for the given SKUs. Must be called only after
     * InventoryPort.lockSkus has locked the same SKUs.
     */
    List<SkuSnapshot> snapshots(List<Long> sortedSkuIds);

    /**
     * Deletes the given cart rows owned by userId; returns affected row count.
     */
    int removeSelected(long userId, List<Long> sortedCartIds);
}
