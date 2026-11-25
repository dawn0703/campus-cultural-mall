package cn.edu.qhucraft.catalog;

import cn.edu.qhucraft.catalog.application.AdminCatalogService;
import cn.edu.qhucraft.catalog.application.AdminCatalogViews;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductDetail;
import cn.edu.qhucraft.catalog.application.CatalogDtos.SkuView;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ProductCreate;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ProductWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.SkuWrite;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
}
