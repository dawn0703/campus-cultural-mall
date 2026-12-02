package cn.edu.qhucraft.catalog.application;

import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.catalog.application.CatalogDtos.CategoryView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductDetail;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductFormView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductSummary;

import java.util.List;
import java.util.Set;

/**
 * Catalog read contract. Implementation is deferred (owner WRH).
 */
public interface CatalogService {

    List<CategoryView> listCategories(boolean includeEmpty);

    List<ProductFormView> listForms();

    default PageResult<ProductSummary> listProducts(Long categoryId, Long formId, String keyword,
                                                   int page, int size, String sort) {
        return listProducts(categoryId, formId, null, keyword, page, size, sort);
    }

    PageResult<ProductSummary> listProducts(Long categoryId, Long formId, Long formCategoryId,
                                           String keyword, int page, int size, String sort);

    default List<CategoryView> listStorefrontForms() {
        var formCodes = Set.of("CAMPUS_STATIONERY", "CAMPUS_ACCESSORY", "CAMPUS_DAILY",
                "CAMPUS_COLLECTIBLE", "CAMPUS_CLOTHING", "CAMPUS_GIFT", "QH_ANIMAL", "QH_PLANT",
                "QH_LANDSCAPE", "QH_HERITAGE", "QH_FOOD_CRAFT", "QH_GREEN_COMPUTING");
        return listCategories(true).stream().filter(category -> formCodes.contains(category.code())).toList();
    }

    ProductDetail getProduct(long id);
}
