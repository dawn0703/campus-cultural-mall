package cn.edu.qhucraft.catalog;

import cn.edu.qhucraft.catalog.application.AdminCatalogService;
import cn.edu.qhucraft.catalog.application.AdminCatalogViews;
import cn.edu.qhucraft.catalog.application.CatalogDtos.CategoryView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductDetail;
import cn.edu.qhucraft.catalog.application.CatalogDtos.SkuView;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.CategoryWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ProductCreate;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ProductWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.SkuWrite;
import cn.edu.qhucraft.common.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 后台商品/SKU 写侧集成测试：验证 record 主键回写修复后，创建能取到真实自增 id。
 * 依赖本地种子（分类 11、形式 1、商品 101）；事务回滚，不污染种子。
 */
@SpringBootTest
@ActiveProfiles("mysql")
@Transactional
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".+")
class AdminCatalogServiceIT {

    private static final Long CATEGORY_ID = 11L;
    private static final Long FORM_ID = 1L;
    private static final long EXISTING_PRODUCT = 101L;

    @Autowired
    private AdminCatalogService adminCatalogService;

    @Test
    void createProductReturnsRealProductAndSkuIds() {
        ProductWrite product = new ProductWrite("集成测试新建商品", CATEGORY_ID, FORM_ID, "后台写侧主键回写验证");
        SkuWrite sku = new SkuWrite("IT-NEW-001", "V1", "标准款", "红", "均码", null,
                new BigDecimal("19.90"), "ACTIVE");

        ProductDetail detail = adminCatalogService.createProduct(new ProductCreate(product, sku, List.of()));

        assertNotNull(detail.product().id());
        assertTrue(detail.product().id() > 0, "商品主键应回写真实自增 id");
        assertEquals("集成测试新建商品", detail.product().name());
        assertEquals(1, detail.skus().size());
        SkuView createdSku = detail.skus().get(0);
        assertNotNull(createdSku.id());
        assertTrue(createdSku.id() > 0, "初始 SKU 主键应回写真实自增 id");
        assertEquals("IT-NEW-001", createdSku.skuCode());
        assertEquals(0, createdSku.stock());
    }

    @Test
    void getProductReturnsAllSkusIncludingDisabled() {
        AdminCatalogViews.AdminProductDetail detail = adminCatalogService.getProduct(103L);

        assertEquals(103L, detail.id());
        assertEquals("ON_SALE", detail.status());
        assertEquals(3, detail.skus().size(), "后台详情应包含禁用 SKU");
        assertTrue(detail.skus().stream().anyMatch(s -> "DISABLED".equals(s.status())));
        assertTrue(detail.skus().stream().allMatch(s -> s.id() != null && s.id() > 0));
    }

    @Test
    void createSkuOnExistingProductReturnsRealId() {
        SkuWrite sku = new SkuWrite("IT-EXIST-001", "VX", "加款项", null, null, 300,
                new BigDecimal("25.00"), "ACTIVE");

        SkuView view = adminCatalogService.createSku(EXISTING_PRODUCT, sku);

        assertNotNull(view.id());
        assertTrue(view.id() > 0, "SKU 主键应回写真实自增 id");
        assertEquals("IT-EXIST-001", view.skuCode());
        assertEquals("25.00", view.price());
    }

    @Test
    void createCategoryReturnsRealId() {
        CategoryView root = adminCatalogService.createCategory(new CategoryWrite(null, "IT测试根分类", "IT-CAT-R1"));

        assertNotNull(root.id());
        assertTrue(root.id() > 0, "分类主键应回写真实自增 id");
        assertEquals("IT测试根分类", root.name());
        assertEquals("IT-CAT-R1", root.code());
    }

    @Test
    void duplicateCategoryCodeIsRejected() {
        adminCatalogService.createCategory(new CategoryWrite(null, "编码冲突分类", "IT-CAT-DUP"));

        DomainException ex = assertThrows(DomainException.class,
                () -> adminCatalogService.createCategory(new CategoryWrite(null, "同名再建", "IT-CAT-DUP")));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("DUPLICATE_CATEGORY", ex.getCode());
    }

    @Test
    void thirdLevelParentMustBeRoot() {
        CategoryView root = adminCatalogService.createCategory(new CategoryWrite(null, "层级根", "IT-CAT-L1"));
        CategoryView child = adminCatalogService.createCategory(new CategoryWrite(root.id(), "层级子类", "IT-CAT-L2"));

        DomainException ex = assertThrows(DomainException.class,
                () -> adminCatalogService.createCategory(new CategoryWrite(child.id(), "三级非法", "IT-CAT-L3")));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void categoryCycleIsRejected() {
        CategoryView root = adminCatalogService.createCategory(new CategoryWrite(null, "环路根", "IT-CAT-C1"));
        CategoryView child = adminCatalogService.createCategory(new CategoryWrite(root.id(), "环路子类", "IT-CAT-C2"));

        DomainException ex = assertThrows(DomainException.class,
                () -> adminCatalogService.updateCategory(root.id(),
                        new CategoryWrite(child.id(), "环路根改名", "IT-CAT-C1")));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }
}
