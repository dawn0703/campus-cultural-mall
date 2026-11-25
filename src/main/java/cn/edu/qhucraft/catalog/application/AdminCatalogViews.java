package cn.edu.qhucraft.catalog.application;

/**
 * 后台商品/SKU/图片写操作的响应视图。仅暴露必要字段，不回传库存写入请求原值以外的内部状态。
 */
public final class AdminCatalogViews {
    private AdminCatalogViews() {}

    /** 商品状态更新结果。 */
    public record AdminStatusView(Long id, String status) {}

    /** 库存调整后的当前库存。 */
    public record StockView(Long skuId, int stock) {}

    /** 上传图片的站点相对地址。 */
    public record ImageView(String imageUrl) {}

    /** 后台商品列表项：名称、分类、形式、状态、SKU 数量与最低价。 */
    public record AdminProductView(Long id, String name, String status, String categoryName,
                                   String formName, int skuCount, String minPrice) {}
}
