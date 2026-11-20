package cn.edu.qhucraft.catalog.application;

import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.catalog.application.CatalogDtos.CategoryView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductDetail;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductFormView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductSummary;

import java.util.List;

/**
 * Catalog read contract. Implementation is deferred (owner WRH).
 */
public interface CatalogService {

    List<CategoryView> listCategories(boolean includeEmpty);

    List<ProductFormView> listForms();

    PageResult<ProductSummary> listProducts(Long categoryId, Long formId, String keyword, int page, int size, String sort);

    ProductDetail getProduct(long id);
}
