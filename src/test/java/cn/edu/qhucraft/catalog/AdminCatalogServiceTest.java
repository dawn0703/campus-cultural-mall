package cn.edu.qhucraft.catalog;

import cn.edu.qhucraft.catalog.application.AdminCatalogService;
import cn.edu.qhucraft.catalog.application.AdminCatalogViews;
import cn.edu.qhucraft.catalog.application.CatalogDtos.CategoryView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductDetail;
import cn.edu.qhucraft.catalog.application.CatalogDtos.SkuView;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.CategoryWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ImageOrder;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ProductCreate;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ProductWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.SkuWrite;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.testsupport.WrhMySqlTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 后台商品、分类与图片集成测试；全部数据由本类独立创建并清理。 */
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_TESTS", matches = "true")
class AdminCatalogServiceTest extends WrhMySqlTestSupport {

    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=");
    private static final byte[] WEBP = Base64.getDecoder().decode(
            "UklGRhoAAABXRUJQVlA4TA0AAAAvAAAAEAcQERGIiP4HAA==");

    @Autowired
    private AdminCatalogService adminCatalogService;

    private long existingProduct;

    @BeforeEach
    void seedProduct() {
        ProductFixture fixture = createProduct("ON_SALE", 15, "ACTIVE");
        existingProduct = fixture.productId();
        jdbc.update("INSERT INTO product_sku (product_id, sku_code, variant_code, price, stock, status) VALUES (?,?,?,39.00,0,'ACTIVE')",
                existingProduct, unique("sku"), unique("v"));
        jdbc.update("INSERT INTO product_sku (product_id, sku_code, variant_code, price, stock, status) VALUES (?,?,?,88.00,5,'DISABLED')",
                existingProduct, unique("sku"), unique("v"));
    }

    @Test
    void createProductReturnsRealProductAndSkuIds() {
        ProductWrite product = new ProductWrite("集成测试新建商品", leafCategoryId(), formId(), "后台写侧主键回写验证");
        SkuWrite sku = new SkuWrite(unique("IT-NEW"), "V1", "标准款", "红", "均码", null,
                new BigDecimal("19.90"), "ACTIVE");
        ProductDetail detail = adminCatalogService.createProduct(new ProductCreate(product, sku, List.of()));
        trackProduct(detail.product().id());

        assertNotNull(detail.product().id());
        assertTrue(detail.product().id() > 0);
        assertEquals("集成测试新建商品", detail.product().name());
        assertEquals("后台写侧主键回写验证", detail.description());
        var matches = adminCatalogService.listProducts(1, 12, "集成测试新建商品", "DRAFT");
        assertTrue(matches.items().stream().anyMatch(row -> detail.product().id().equals(row.id())));
        assertEquals(1, detail.skus().size());
        assertTrue(detail.skus().get(0).id() > 0);
        assertEquals(0, detail.skus().get(0).stock());
    }

    @Test
    void getProductReturnsAllSkusIncludingDisabled() {
        AdminCatalogViews.AdminProductDetail detail = adminCatalogService.getProduct(existingProduct);
        assertEquals(existingProduct, detail.id());
        assertEquals("ON_SALE", detail.status());
        assertEquals(3, detail.skus().size());
        assertTrue(detail.skus().stream().anyMatch(s -> "DISABLED".equals(s.status())));
    }

    @Test
    void createSkuOnExistingProductReturnsRealId() {
        SkuWrite sku = new SkuWrite(unique("IT-EXIST"), "VX", "加款项", null, null, 300,
                new BigDecimal("25.00"), "ACTIVE");
        SkuView view = adminCatalogService.createSku(existingProduct, sku);
        assertTrue(view.id() > 0);
        assertEquals("25.00", view.price());
    }

    @Test
    void createCategoryReturnsRealId() {
        String code = unique("IT-CAT");
        CategoryView root = adminCatalogService.createCategory(new CategoryWrite(null, "IT测试根分类", code));
        trackCategory(root.id());
        assertTrue(root.id() > 0);
        assertEquals(code, root.code());
    }

    @Test
    void duplicateCategoryCodeIsRejected() {
        String code = unique("IT-DUP");
        CategoryView created = adminCatalogService.createCategory(new CategoryWrite(null, "编码冲突分类", code));
        trackCategory(created.id());
        DomainException ex = assertThrows(DomainException.class,
                () -> adminCatalogService.createCategory(new CategoryWrite(null, "同名再建", code)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("DUPLICATE_CATEGORY", ex.getCode());
    }

    @Test
    void thirdLevelParentMustBeRoot() {
        CategoryView root = adminCatalogService.createCategory(new CategoryWrite(null, "层级根", unique("IT-L1")));
        trackCategory(root.id());
        CategoryView child = adminCatalogService.createCategory(new CategoryWrite(root.id(), "层级子类", unique("IT-L2")));
        trackCategory(child.id());
        DomainException ex = assertThrows(DomainException.class,
                () -> adminCatalogService.createCategory(new CategoryWrite(child.id(), "三级非法", unique("IT-L3"))));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void categoryCycleIsRejected() {
        CategoryView root = adminCatalogService.createCategory(new CategoryWrite(null, "环路根", unique("IT-C1")));
        trackCategory(root.id());
        CategoryView child = adminCatalogService.createCategory(new CategoryWrite(root.id(), "环路子类", unique("IT-C2")));
        trackCategory(child.id());
        DomainException ex = assertThrows(DomainException.class,
                () -> adminCatalogService.updateCategory(root.id(), new CategoryWrite(child.id(), "环路根改名", unique("IT-C1"))));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void webpIsFullyDecodedAndImagesCanBeReorderedReplacedAndDeleted() {
        adminCatalogService.uploadImage(existingProduct,
                new MockMultipartFile("file", "one.png", "image/png", PNG));
        adminCatalogService.uploadImage(existingProduct,
                new MockMultipartFile("file", "two.webp", "image/webp", WEBP));

        List<AdminCatalogViews.AdminImageView> initial = adminCatalogService.getProduct(existingProduct).imageItems();
        assertEquals(2, initial.size());
        assertTrue(initial.get(1).imageUrl().endsWith(".webp"), "WebP 应通过真实解码而非仅文件头校验");

        List<AdminCatalogViews.AdminImageView> reversed = adminCatalogService.reorderImages(existingProduct,
                new ImageOrder(List.of(initial.get(1).id(), initial.get(0).id())));
        assertEquals(initial.get(1).id(), reversed.get(0).id(), "第一项应为封面");
        assertEquals(0, reversed.get(0).sortOrder());

        adminCatalogService.replaceImage(existingProduct, initial.get(0).id(),
                new MockMultipartFile("file", "replacement.webp", "image/webp", WEBP));
        AdminCatalogViews.AdminImageView replaced = adminCatalogService.getProduct(existingProduct).imageItems().get(1);
        assertEquals(initial.get(0).id(), replaced.id());
        assertTrue(replaced.imageUrl().endsWith(".webp"));

        adminCatalogService.deleteImage(existingProduct, initial.get(1).id());
        List<AdminCatalogViews.AdminImageView> remaining = adminCatalogService.getProduct(existingProduct).imageItems();
        assertEquals(1, remaining.size());
        assertEquals(replaced.id(), remaining.get(0).id());
        assertEquals(0, remaining.get(0).sortOrder());
    }

    @Test
    void disguisedWebpIsRejected() {
        DomainException ex = assertThrows(DomainException.class, () -> adminCatalogService.uploadImage(existingProduct,
                new MockMultipartFile("file", "fake.webp", "image/webp", PNG)));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }
}
