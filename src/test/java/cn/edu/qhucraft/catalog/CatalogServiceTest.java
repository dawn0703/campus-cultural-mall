package cn.edu.qhucraft.catalog;

import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductSummary;
import cn.edu.qhucraft.catalog.application.CatalogService;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.testsupport.WrhMySqlTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 目录只读集成测试；每项测试独立创建商品，不依赖固定 id 或本机种子。 */
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_TESTS", matches = "true")
class CatalogServiceTest extends WrhMySqlTestSupport {

    @Autowired
    private CatalogService catalogService;

    private final List<Long> onSaleIds = new ArrayList<>();
    private long keywordProductId;
    private long offSaleProductId;

    @BeforeEach
    void seedProducts() {
        onSaleIds.clear();
        for (int i = 0; i < 4; i++) {
            ProductFixture fixture = createProduct("ON_SALE", 10 + i, "ACTIVE");
            onSaleIds.add(fixture.productId());
            if (i == 0) {
                keywordProductId = fixture.productId();
                jdbc.update("UPDATE product SET name = ? WHERE id = ?", fixturePrefix + "书签", keywordProductId);
            }
        }
        offSaleProductId = createProduct("OFF_SALE", 10, "ACTIVE").productId();
        createProduct("DRAFT", 10, "ACTIVE");
    }

    @Test
    void onSaleListExcludesDraftAndOffSale() {
        PageResult<ProductSummary> page = catalogService.listProducts(null, null, fixturePrefix, 1, 12, "LATEST");
        Set<Long> ids = page.items().stream().map(ProductSummary::id).collect(Collectors.toSet());
        assertEquals(4, page.total());
        assertEquals(Set.copyOf(onSaleIds), ids);
    }

    @Test
    void keywordSearchMatchesOnSaleProduct() {
        PageResult<ProductSummary> page = catalogService.listProducts(null, null, fixturePrefix + "书签", 1, 12, "LATEST");
        assertEquals(1, page.total());
        assertEquals(keywordProductId, page.items().get(0).id());
    }

    @Test
    void storefrontFormIntersectsWithSelectedRoot() {
        jdbc.update("UPDATE product SET category_id = 11 WHERE id = ?", keywordProductId);
        for (long id : onSaleIds) {
            if (id != keywordProductId) {
                jdbc.update("UPDATE product SET category_id = 12 WHERE id = ?", id);
            }
        }
        assertEquals(12, catalogService.listStorefrontForms().size());
        var results = catalogService.listProducts(1L, null, 11L, fixturePrefix, 1, 12, "LATEST");
        assertEquals(1, results.total());
        assertEquals(keywordProductId, results.items().get(0).id());
        assertEquals(0, catalogService.listProducts(2L, null, 11L, fixturePrefix, 1, 12, "LATEST").total());
        assertThrows(DomainException.class,
                () -> catalogService.listProducts(1L, null, 1L, fixturePrefix, 1, 12, "LATEST"));
    }

    @Test
    void offSaleDetailIsNotFound() {
        DomainException ex = assertThrows(DomainException.class, () -> catalogService.getProduct(offSaleProductId));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }
}
