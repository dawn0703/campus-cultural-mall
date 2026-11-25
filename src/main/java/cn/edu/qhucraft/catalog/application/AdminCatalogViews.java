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

    /** 后台编辑用 SKU 完整字段；价格为格式化字符串，库存只读。 */
    public record AdminSkuView(Long id, String skuCode, String variantCode, String specLabel,
                               String color, String sizeLabel, Integer capacityMl,
                               String price, int stock, String status) {}

    /** 后台图片管理项；sortOrder 最小者为封面。 */
    public record AdminImageView(Long id, String imageUrl, int sortOrder) {}

    /** 后台编辑用商品详情：含元数据、全部 SKU（含禁用）与图片地址。 */
    public record AdminProductDetail(Long id, String name, String description, String status,
                                     Long categoryId, Long formId,
                                     java.util.List<AdminSkuView> skus,
                                     java.util.List<String> images,
                                     java.util.List<AdminImageView> imageItems) {}
}
