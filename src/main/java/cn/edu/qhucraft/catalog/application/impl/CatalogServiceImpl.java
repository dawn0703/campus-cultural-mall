package cn.edu.qhucraft.catalog.application.impl;

import cn.edu.qhucraft.catalog.application.CatalogDtos.CategoryView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductDetail;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductFormView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductSummary;
import cn.edu.qhucraft.catalog.application.CatalogDtos.SkuView;
import cn.edu.qhucraft.catalog.application.CatalogService;
import cn.edu.qhucraft.catalog.persistence.CategoryMapper;
import cn.edu.qhucraft.catalog.persistence.ProductFormMapper;
import cn.edu.qhucraft.catalog.persistence.ProductImageMapper;
import cn.edu.qhucraft.catalog.persistence.ProductMapper;
import cn.edu.qhucraft.catalog.persistence.ProductSkuMapper;
import cn.edu.qhucraft.catalog.persistence.row.CategoryRow;
import cn.edu.qhucraft.catalog.persistence.row.ImageRow;
import cn.edu.qhucraft.catalog.persistence.row.ProductDetailRow;
import cn.edu.qhucraft.catalog.persistence.row.ProductSummaryRow;
import cn.edu.qhucraft.catalog.persistence.row.SkuRow;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.PageResult;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 公开商品目录读侧实现。仅在 mysql profile 装配；scaffold 模式下不提供该 Bean。
 * 列表与详情只展示 ON_SALE 商品；价格、库存全部取自数据库，不信任客户端。
 */
@Service
@Profile("mysql")
public class CatalogServiceImpl implements CatalogService {

    private static final int MAX_SIZE = 100;
    private static final Set<String> SORTS = Set.of("LATEST", "PRICE_ASC", "PRICE_DESC");

    private final CategoryMapper categoryMapper;
    private final ProductFormMapper formMapper;
    private final ProductMapper productMapper;
    private final ProductSkuMapper skuMapper;
    private final ProductImageMapper imageMapper;

    public CatalogServiceImpl(CategoryMapper categoryMapper,
                              ProductFormMapper formMapper,
                              ProductMapper productMapper,
                              ProductSkuMapper skuMapper,
                              ProductImageMapper imageMapper) {
        this.categoryMapper = categoryMapper;
        this.formMapper = formMapper;
        this.productMapper = productMapper;
        this.skuMapper = skuMapper;
        this.imageMapper = imageMapper;
    }

    @Override
    public List<CategoryView> listCategories(boolean includeEmpty) {
        List<CategoryRow> categories = categoryMapper.listActiveCategories();
        if (includeEmpty) {
            return categories.stream().map(CatalogServiceImpl::toView).collect(Collectors.toList());
        }
        Set<Long> onSale = new HashSet<>(categoryMapper.listOnSaleCategoryIds());
        Map<Long, List<CategoryRow>> byParent = categories.stream()
                .collect(Collectors.groupingBy(c -> c.parentId() == null ? 0L : c.parentId()));
        List<CategoryView> result = new ArrayList<>();
        for (CategoryRow category : categories) {
            boolean hasOnSaleSelf = onSale.contains(category.id());
            boolean hasOnSaleChild = byParent.getOrDefault(category.id(), List.of()).stream()
                    .anyMatch(child -> onSale.contains(child.id()));
            if (hasOnSaleSelf || hasOnSaleChild) {
                result.add(toView(category));
            }
        }
        return result;
    }

    @Override
    public List<ProductFormView> listForms() {
        return formMapper.listAllForms().stream()
                .map(form -> new ProductFormView(form.id(), form.name(), form.code()))
                .collect(Collectors.toList());
    }

    @Override
    public PageResult<ProductSummary> listProducts(Long categoryId, Long formId, Long formCategoryId, String keyword,
                                                   int page, int size, String sort) {
        if (page < 1) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "page must be greater than or equal to 1");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "size must be between 1 and " + MAX_SIZE);
        }
        String sortKey = (sort == null || sort.isBlank()) ? "LATEST" : sort.trim().toUpperCase();
        if (!SORTS.contains(sortKey)) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "sort must be one of LATEST, PRICE_ASC, PRICE_DESC");
        }

        List<Long> categoryIds = resolveCategoryIds(categoryId);
        if (formCategoryId != null) {
            if (listStorefrontForms().stream().noneMatch(form -> form.id().equals(formCategoryId))) {
                throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "无效的商品形式");
            }
            if (categoryIds != null && !categoryIds.contains(formCategoryId)) {
                return new PageResult<>(List.of(), page, size, 0);
            }
            categoryIds = List.of(formCategoryId);
        }
        String normalizedKeyword = normalizeKeyword(keyword);

        long total = productMapper.countOnSaleProducts(categoryIds, formId, normalizedKeyword);
        List<ProductSummary> items;
        if (total == 0) {
            items = List.of();
        } else {
            int offset = (page - 1) * size;
            items = productMapper.searchOnSaleProducts(categoryIds, formId, normalizedKeyword, sortKey, offset, size)
                    .stream()
                    .map(CatalogServiceImpl::toSummary)
                    .collect(Collectors.toList());
        }
        return new PageResult<>(items, page, size, total);
    }

    @Override
    public ProductDetail getProduct(long id) {
        ProductDetailRow product = productMapper.findOnSaleById(id);
        if (product == null) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "商品不存在或已下架");
        }
        List<SkuRow> skus = skuMapper.listActiveByProduct(id);
        String minPrice = skus.stream()
                .map(SkuRow::price)
                .filter(Objects::nonNull)
                .min(BigDecimal::compareTo)
                .map(CatalogServiceImpl::money)
                .orElse(null);
        List<String> images = imageMapper.listByProduct(id).stream()
                .map(ImageRow::imageUrl)
                .collect(Collectors.toList());
        ProductSummary summary = new ProductSummary(product.id(), product.name(), minPrice,
                product.categoryId(), product.formId(), images.isEmpty() ? null : images.get(0), product.favoriteCount());
        List<SkuView> skuViews = skus.stream()
                .map(sku -> new SkuView(sku.id(), sku.skuCode(), sku.specLabel(),
                        money(sku.price()), sku.stock() == null ? 0 : sku.stock()))
                .collect(Collectors.toList());
        return new ProductDetail(summary, skuViews, images, product.description());
    }

    /**
     * 父分类筛选展开到其子类；返回 null 表示不按分类过滤。
     */
    private List<Long> resolveCategoryIds(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        List<Long> ids = new ArrayList<>();
        ids.add(categoryId);
        ids.addAll(categoryMapper.listChildIds(categoryId));
        return ids;
    }

    /**
     * 去首尾空格并转义 LIKE 通配符；空串返回 null 表示不过滤。
     */
    private String normalizeKeyword(String keyword) {
        if (keyword == null) {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static CategoryView toView(CategoryRow row) {
        return new CategoryView(row.id(), row.parentId(), row.name(), row.code());
    }

    private static ProductSummary toSummary(ProductSummaryRow row) {
        String minPrice = row.minPrice() == null ? null : money(row.minPrice());
        return new ProductSummary(row.id(), row.name(), minPrice, row.categoryId(), row.formId(), row.coverUrl(), row.favoriteCount());
    }

    private static String money(BigDecimal price) {
        return price.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
