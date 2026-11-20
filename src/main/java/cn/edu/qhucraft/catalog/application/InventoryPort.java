package cn.edu.qhucraft.catalog.application;

import cn.edu.qhucraft.catalog.application.CatalogDtos.LockedSku;

import java.util.List;

/**
 * Inventory port contract. Caller (owner Zhang) owns the surrounding transaction.
 *
 * <p>Rules for any future implementation:
 * <ul>
 *   <li>Lock products first, then SKUs in ascending id order to avoid deadlocks.</li>
 *   <li>Use parameterized conditional updates (e.g. {@code WHERE stock >= ?}).</li>
 *   <li>Do NOT use {@code REQUIRES_NEW} and do NOT commit independently.</li>
 *   <li>Throw {@link cn.edu.qhucraft.common.DomainException} on insufficient stock.</li>
 * </ul>
 */
public interface InventoryPort {

    List<LockedSku> lockSkus(List<Long> skuIds);

    void deduct(long skuId, int quantity);

    void restore(long skuId, int quantity);
}
