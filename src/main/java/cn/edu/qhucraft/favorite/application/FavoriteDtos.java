package cn.edu.qhucraft.favorite.application;

/**
 * 收藏模块 DTO。收藏列表需保留下架商品提示，因此在 favorite 模块内自带状态字段，
 * 不复用 catalog 的 ProductSummary（公开列表只表达在售商品）。
 */
public final class FavoriteDtos {
    private FavoriteDtos() {}

    public record FavoriteProductView(Long id, String name, String minPrice,
                                      Long categoryId, Long formId, String status, boolean onSale) {
    }
}
