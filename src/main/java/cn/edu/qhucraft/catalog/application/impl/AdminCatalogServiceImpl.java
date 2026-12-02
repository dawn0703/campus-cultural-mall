package cn.edu.qhucraft.catalog.application.impl;

import cn.edu.qhucraft.catalog.application.AdminCatalogService;
import cn.edu.qhucraft.catalog.application.AdminCatalogViews;
import cn.edu.qhucraft.catalog.application.AdminCatalogViews.AdminImageView;
import cn.edu.qhucraft.catalog.application.AdminCatalogViews.AdminProductView;
import cn.edu.qhucraft.catalog.application.AdminCatalogViews.AdminStatusView;
import cn.edu.qhucraft.catalog.application.AdminCatalogViews.ImageView;
import cn.edu.qhucraft.catalog.application.AdminCatalogViews.StockView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.CategoryView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductDetail;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductSummary;
import cn.edu.qhucraft.catalog.application.CatalogDtos.SkuView;
import cn.edu.qhucraft.catalog.persistence.CategoryMapper;
import cn.edu.qhucraft.catalog.persistence.ProductImageMapper;
import cn.edu.qhucraft.catalog.persistence.ProductMapper;
import cn.edu.qhucraft.catalog.persistence.ProductSkuMapper;
import cn.edu.qhucraft.catalog.persistence.row.AdminProductRow;
import cn.edu.qhucraft.catalog.persistence.row.CategoryRow;
import cn.edu.qhucraft.catalog.persistence.row.ImageRow;
import cn.edu.qhucraft.catalog.persistence.row.ProductDetailRow;
import cn.edu.qhucraft.catalog.persistence.row.ProductRow;
import cn.edu.qhucraft.catalog.persistence.row.SkuRow;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.CategoryWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ImageOrder;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ProductCreate;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ProductWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.SkuWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.StatusUpdate;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.StockAdjustment;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.PageResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * 后台商品/SKU/图片写服务实现。仅在 mysql profile 装配；本地写操作由本服务开启事务，
 * 与 InventoryPort 不同（库存端口复用订单调用方事务，不开独立提交）。
 */
@Service
@Profile("mysql")
@Transactional(rollbackFor = Exception.class)
public class AdminCatalogServiceImpl implements AdminCatalogService {

    private static final Logger log = LoggerFactory.getLogger(AdminCatalogServiceImpl.class);

    private static final long MAX_IMAGE_SIZE = 2L * 1024 * 1024;
    private static final int MAX_SIZE = 100;
    private static final Set<String> PRODUCT_STATUS = Set.of("DRAFT", "ON_SALE", "OFF_SALE");
    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "gif");
    private static final Set<String> IMAGE_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif");

    private final ProductMapper productMapper;
    private final ProductSkuMapper skuMapper;
    private final ProductImageMapper imageMapper;
    private final CategoryMapper categoryMapper;
    private final Path mediaRoot;

    public AdminCatalogServiceImpl(ProductMapper productMapper,
                                   ProductSkuMapper skuMapper,
                                   ProductImageMapper imageMapper,
                                   CategoryMapper categoryMapper,
                                   @Value("${catalog.media.root:runtime/media}") String mediaRoot) {
        this.productMapper = productMapper;
        this.skuMapper = skuMapper;
        this.imageMapper = imageMapper;
        this.categoryMapper = categoryMapper;
        this.mediaRoot = Path.of(mediaRoot).normalize();
    }

    @Override
    public PageResult<AdminProductView> listProducts(int page, int size, String keyword, String status) {
        if (page < 1) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "page must be greater than or equal to 1");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "size must be between 1 and " + MAX_SIZE);
        }
        String normalizedStatus = (status == null || status.isBlank()) ? null : status.trim().toUpperCase();
        if (normalizedStatus != null && !PRODUCT_STATUS.contains(normalizedStatus)) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "status must be one of DRAFT, ON_SALE, OFF_SALE");
        }
        String normalizedKeyword = normalizeKeyword(keyword);

        long total = productMapper.countAdminProducts(normalizedKeyword, normalizedStatus);
        List<AdminProductView> items;
        if (total == 0) {
            items = List.of();
        } else {
            int offset = (page - 1) * size;
            items = productMapper.searchAdminProducts(normalizedKeyword, normalizedStatus, offset, size).stream()
                    .map(AdminCatalogServiceImpl::toAdminView)
                    .toList();
        }
        return new PageResult<>(items, page, size, total);
    }

    @Override
    public ProductDetail createProduct(ProductCreate request) {
        ProductWrite product = request.product();
        if (!productMapper.categoryExists(product.categoryId())) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "分类不存在或未启用");
        }
        if (!productMapper.formExists(product.formId())) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "商品形式不存在");
        }
        ProductRow row = new ProductRow(null, product.categoryId(), product.formId(),
                product.name(), product.description(), "DRAFT");
        productMapper.insertProduct(row);
        long productId = productMapper.lastInsertId();

        SkuWrite initialSku = request.initialSku();
        checkSkuUnique(null, productId, initialSku.skuCode(), initialSku.variantCode());
        SkuRow skuRow = new SkuRow(null, productId, initialSku.skuCode(), initialSku.variantCode(),
                initialSku.specLabel(), initialSku.color(), initialSku.sizeLabel(),
                initialSku.capacityMl(), initialSku.price(), 0, initialSku.status());
        skuMapper.insertSku(skuRow);

        List<String> imageUrls = request.imageUrls() == null ? List.of() : request.imageUrls();
        int sortOrder = 0;
        for (String url : imageUrls) {
            checkRelativeImageUrl(url);
            imageMapper.insertImage(productId, url, "", sortOrder++);
        }
        return buildDetail(productId);
    }

    @Override
    public ProductDetail updateProduct(long id, ProductWrite request) {
        lockProduct(id);
        requireProduct(id);
        if (!productMapper.categoryExists(request.categoryId())) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "分类不存在或未启用");
        }
        if (!productMapper.formExists(request.formId())) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "商品形式不存在");
        }
        productMapper.updateProductMetadata(id, request.name(), request.categoryId(),
                request.formId(), request.description());
        return buildDetail(id);
    }

    @Override
    public AdminStatusView updateStatus(long id, StatusUpdate request) {
        lockProduct(id);
        requireProduct(id);
        String target = request.status();
        if ("ON_SALE".equals(target) && skuMapper.countActiveByProduct(id) == 0) {
            throw new DomainException(HttpStatus.CONFLICT, "INVALID_ORDER_STATE", "上架前至少需要一个有效款式");
        }
        productMapper.updateProductStatus(id, target);
        return new AdminStatusView(id, target);
    }

    @Override
    public SkuView createSku(long productId, SkuWrite request) {
        lockProduct(productId);
        requireProduct(productId);
        checkSkuUnique(null, productId, request.skuCode(), request.variantCode());
        SkuRow row = new SkuRow(null, productId, request.skuCode(), request.variantCode(),
                request.specLabel(), request.color(), request.sizeLabel(), request.capacityMl(),
                request.price(), 0, request.status());
        skuMapper.insertSku(row);
        return toSkuView(skuMapper.findById(skuMapper.lastInsertId()));
    }

    @Override
    public SkuView updateSku(long skuId, SkuWrite request) {
        SkuRow existing = requireSku(skuId);
        lockProduct(existing.productId());
        if (skuMapper.lockSkuById(skuId) == null) throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "款式不存在");
        checkSkuUnique(skuId, existing.productId(), request.skuCode(), request.variantCode());
        skuMapper.updateSkuMetadata(skuId, request.skuCode(), request.variantCode(), request.specLabel(),
                request.color(), request.sizeLabel(), request.capacityMl(), request.price(), request.status());
        return toSkuView(skuMapper.findById(skuId));
    }

    @Override
    public StockView adjustStock(long skuId, StockAdjustment request) {
        SkuRow existing = requireSku(skuId);
        lockProduct(existing.productId());
        if (skuMapper.lockSkuById(skuId) == null) throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "款式不存在");
        int delta = request.delta();
        if (delta != 0) {
            int rows = skuMapper.adjustStock(skuId, delta);
            if (rows == 0) {
                throw new DomainException(HttpStatus.CONFLICT, "OUT_OF_STOCK", "库存调整后不能为负");
            }
        }
        log.info("STOCK_ADJUST sku={} delta={} reason={}", skuId, delta, request.reason());
        SkuRow updated = skuMapper.findById(skuId);
        return new StockView(skuId, updated.stock() == null ? 0 : updated.stock());
    }

    @Override
    public ImageView uploadImage(long productId, MultipartFile file) {
        lockProduct(productId);
        requireProduct(productId);
        if (imageMapper.countByProduct(productId) >= 8) {
            throw new DomainException(HttpStatus.CONFLICT, "IMAGE_LIMIT", "每个商品最多8张图片");
        }
        String url = storeImage(productId, file);
        Integer currentMax = imageMapper.maxSortOrder(productId);
        int sortOrder = currentMax == null ? 0 : currentMax + 1;
        imageMapper.insertImage(productId, url, "", sortOrder);
        return new ImageView(url);
    }

    @Override
    public ImageView replaceImage(long productId, long imageId, MultipartFile file) {
        lockProduct(productId);
        requireProduct(productId);
        ImageRow existing = requireImage(productId, imageId);
        String newUrl = storeImage(productId, file);
        imageMapper.updateImageUrl(imageId, newUrl);
        deleteUnreferencedFileAfterCommit(existing.imageUrl());
        return new ImageView(newUrl);
    }

    @Override
    public void deleteImage(long productId, long imageId) {
        lockProduct(productId);
        requireProduct(productId);
        ImageRow existing = requireImage(productId, imageId);
        imageMapper.deleteImage(productId, imageId);
        normalizeImageOrder(productId, imageMapper.listByProduct(productId).stream().map(ImageRow::id).toList());
        deleteUnreferencedFileAfterCommit(existing.imageUrl());
    }

    @Override
    public List<AdminImageView> reorderImages(long productId, ImageOrder request) {
        lockProduct(productId);
        requireProduct(productId);
        List<ImageRow> existing = imageMapper.listByProduct(productId);
        List<Long> requested = request.imageIds();
        if (requested.size() != existing.size()
                || requested.size() != new HashSet<>(requested).size()
                || !new HashSet<>(requested).equals(existing.stream().map(ImageRow::id).collect(java.util.stream.Collectors.toSet()))) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "图片排序必须包含该商品全部图片且不能重复");
        }
        normalizeImageOrder(productId, requested);
        return imageMapper.listByProduct(productId).stream()
                .map(row -> new AdminImageView(row.id(), row.imageUrl(), row.sortOrder()))
                .toList();
    }

    @Override
    public CategoryView updateCategory(long id, CategoryWrite request) {
        categoryMapper.lockAllCategoryIds();
        CategoryRow existing = categoryMapper.findById(id);
        if (existing == null) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "分类不存在");
        }
        validateCategoryParent(id, request.parentId());
        if (categoryMapper.codeExists(request.code(), id)) {
            throw new DomainException(HttpStatus.CONFLICT, "DUPLICATE_CATEGORY", "分类编码已存在");
        }
        categoryMapper.updateCategory(id, request.parentId(), request.name(), request.code());
        return new CategoryView(id, request.parentId(), request.name(), request.code());
    }

    @Override
    public List<CategoryView> listCategoriesAdmin() {
        return categoryMapper.listAllCategories().stream()
                .map(row -> new CategoryView(row.id(), row.parentId(), row.name(), row.code()))
                .toList();
    }

    @Override
    public CategoryView createCategory(CategoryWrite request) {
        categoryMapper.lockAllCategoryIds();
        validateCategoryParent(null, request.parentId());
        if (categoryMapper.codeExists(request.code(), null)) {
            throw new DomainException(HttpStatus.CONFLICT, "DUPLICATE_CATEGORY", "分类编码已存在");
        }
        categoryMapper.insertCategory(request.parentId(), request.code(), request.name());
        long id = categoryMapper.lastInsertId();
        return new CategoryView(id, request.parentId(), request.name(), request.code());
    }

    private void validateCategoryParent(Long categoryId, Long parentId) {
        if (parentId == null) {
            return;
        }
        if (categoryId != null && parentId.equals(categoryId)) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "不能将自身设为父级");
        }
        if (categoryId != null && !categoryMapper.listChildIds(categoryId).isEmpty()) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "含子类的根分类不能移为二级分类");
        }
        CategoryRow parent = categoryMapper.findById(parentId);
        if (parent == null) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "父级分类不存在");
        }
        if (categoryId != null && categoryMapper.listChildIds(categoryId).contains(parentId)) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "不能设置为自身子类（环路）");
        }
        if (parent.parentId() != null) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "两级分类下父级必须为根分类");
        }
    }

    @Override
    public AdminCatalogViews.AdminProductDetail getProduct(long id) {
        ProductDetailRow product = requireProduct(id);
        List<AdminCatalogViews.AdminSkuView> skus = skuMapper.listByProduct(id).stream()
                .map(AdminCatalogServiceImpl::toAdminSkuView)
                .toList();
        List<ImageRow> imageRows = imageMapper.listByProduct(id);
        List<String> images = imageRows.stream().map(ImageRow::imageUrl).toList();
        List<AdminImageView> imageItems = imageRows.stream()
                .map(row -> new AdminImageView(row.id(), row.imageUrl(), row.sortOrder()))
                .toList();
        return new AdminCatalogViews.AdminProductDetail(product.id(), product.name(), product.description(),
                product.status(), product.categoryId(), product.formId(), skus, images, imageItems);
    }

    private static AdminCatalogViews.AdminSkuView toAdminSkuView(SkuRow sku) {
        return new AdminCatalogViews.AdminSkuView(sku.id(), sku.skuCode(), sku.variantCode(),
                sku.specLabel(), sku.color(), sku.sizeLabel(), sku.capacityMl(),
                sku.price() == null ? null : money(sku.price()),
                sku.stock() == null ? 0 : sku.stock(), sku.status());
    }

    private ProductDetail buildDetail(long productId) {
        ProductDetailRow product = requireProduct(productId);
        List<SkuRow> skus = skuMapper.listByProduct(productId);
        String minPrice = skus.stream()
                .map(SkuRow::price)
                .filter(Objects::nonNull)
                .min(BigDecimal::compareTo)
                .map(AdminCatalogServiceImpl::money)
                .orElse(null);
        List<String> images = imageMapper.listByProduct(productId).stream()
                .map(ImageRow::imageUrl)
                .toList();
        ProductSummary summary = new ProductSummary(product.id(), product.name(), minPrice,
                product.categoryId(), product.formId());
        List<SkuView> skuViews = skus.stream().map(this::toSkuView).toList();
        return new ProductDetail(summary, skuViews, images, product.description());
    }

    private ProductDetailRow requireProduct(long id) {
        ProductDetailRow product = productMapper.findById(id);
        if (product == null) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "商品不存在");
        }
        return product;
    }

    private SkuRow requireSku(long skuId) {
        SkuRow sku = skuMapper.findById(skuId);
        if (sku == null) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "SKU不存在");
        }
        return sku;
    }

    private void checkSkuUnique(Long excludeId, long productId, String skuCode, String variantCode) {
        if (skuMapper.skuCodeExists(skuCode, excludeId)) {
            throw new DomainException(HttpStatus.CONFLICT, "DUPLICATE_SKU", "SKU编码已存在");
        }
        if (skuMapper.variantExists(productId, variantCode, excludeId)) {
            throw new DomainException(HttpStatus.CONFLICT, "DUPLICATE_SKU", "同款规格编码已存在");
        }
    }

    private void checkRelativeImageUrl(String url) {
        if (url == null || url.isBlank()
                || !url.startsWith("/media/")
                || url.contains("..")
                || url.contains("\\")
                || url.startsWith("http")) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "图片地址必须为站点相对路径");
        }
    }

    private SkuView toSkuView(SkuRow sku) {
        return new SkuView(sku.id(), sku.skuCode(), sku.specLabel(),
                money(sku.price()), sku.stock() == null ? 0 : sku.stock());
    }

    private static String money(BigDecimal price) {
        return price.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static AdminProductView toAdminView(AdminProductRow row) {
        String minPrice = row.minPrice() == null ? null : money(row.minPrice());
        return new AdminProductView(row.id(), row.name(), row.status(), row.categoryName(), row.formName(),
                row.skuCount() == null ? 0 : row.skuCount(), minPrice);
    }

    private static String normalizeKeyword(String keyword) {
        if (keyword == null) {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private void lockProduct(long id) {
        if (skuMapper.lockProductById(id) == null) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "商品不存在");
        }
    }

    private ImageRow requireImage(long productId, long imageId) {
        ImageRow image = imageMapper.findByIdForProduct(productId, imageId);
        if (image == null) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "商品图片不存在");
        }
        return image;
    }

    private void normalizeImageOrder(long productId, List<Long> orderedIds) {
        if (orderedIds.isEmpty()) {
            return;
        }
        imageMapper.shiftSortOrders(productId, 1_000_000);
        for (int i = 0; i < orderedIds.size(); i++) {
            imageMapper.updateSortOrder(orderedIds.get(i), i);
        }
    }

    private String storeImage(long productId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "上传文件为空");
        }
        if (file.getSize() > MAX_IMAGE_SIZE) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "图片大小不能超过2MB");
        }
        String extension = extensionOf(file.getOriginalFilename());
        if (!IMAGE_EXTENSIONS.contains(extension)) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "仅支持 jpg/jpeg/png/webp/gif 图片");
        }
        String contentType = file.getContentType();
        if (contentType == null || !IMAGE_CONTENT_TYPES.contains(contentType.toLowerCase(java.util.Locale.ROOT))) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "图片类型不支持");
        }

        byte[] imageBytes = validateImageBytes(file, extension, contentType);
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        Path dir = mediaRoot.resolve("products").resolve(String.valueOf(productId)).normalize();
        Path target = dir.resolve(filename).normalize();
        if (!target.startsWith(dir)) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "非法文件路径");
        }
        try {
            Files.createDirectories(dir);
            Files.write(target, imageBytes);
            return "/media/products/" + productId + "/" + filename;
        } catch (Exception e) {
            throw new DomainException(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "图片保存失败");
        }
    }

    private void deleteUnreferencedFileAfterCommit(String imageUrl) {
        if (imageMapper.countByImageUrl(imageUrl) > 0) {
            return;
        }
        Runnable deletion = () -> {
            try {
                if (imageUrl == null || !imageUrl.startsWith("/media/") || imageUrl.contains("..")) {
                    return;
                }
                Path target = mediaRoot.resolve(imageUrl.substring("/media/".length())).normalize();
                if (target.startsWith(mediaRoot)) {
                    Files.deleteIfExists(target);
                }
            } catch (Exception e) {
                log.warn("图片文件清理失败 path={}", imageUrl, e);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    deletion.run();
                }
            });
        } else {
            deletion.run();
        }
    }

    private byte[] validateImageBytes(MultipartFile file, String extension, String type) {
        try {
            byte[] data = file.getBytes();
            if (data.length == 0 || data.length > MAX_IMAGE_SIZE) throw new IllegalArgumentException();
            String expected = switch (extension) {
                case "jpg", "jpeg" -> "image/jpeg";
                case "png" -> "image/png";
                case "gif" -> "image/gif";
                case "webp" -> "image/webp";
                default -> "";
            };
            if (!expected.equalsIgnoreCase(type)) throw new IllegalArgumentException();
            try (var stream = javax.imageio.ImageIO.createImageInputStream(new java.io.ByteArrayInputStream(data))) {
                var readers = javax.imageio.ImageIO.getImageReaders(stream);
                if (!readers.hasNext()) throw new IllegalArgumentException();
                var reader = readers.next();
                try {
                    String detected = reader.getFormatName().toLowerCase(java.util.Locale.ROOT);
                    boolean matching = expected.equals("image/jpeg")
                            ? detected.equals("jpeg") || detected.equals("jpg")
                            : expected.substring("image/".length()).equals(detected);
                    if (!matching) throw new IllegalArgumentException();
                    reader.setInput(stream);
                    int width = reader.getWidth(0);
                    int height = reader.getHeight(0);
                    if (width <= 0 || height <= 0 || (long) width * height > 40_000_000L
                            || reader.read(0) == null) {
                        throw new IllegalArgumentException();
                    }
                } finally {
                    reader.dispose();
                }
            }
            return data;
        } catch (Exception ex) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "图片内容无效或与扩展名不一致");
        }
    }

    private static String extensionOf(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase();
    }
}
