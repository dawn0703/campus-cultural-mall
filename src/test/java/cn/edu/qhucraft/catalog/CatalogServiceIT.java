package cn.edu.qhucraft.catalog;

import cn.edu.qhucraft.catalog.application.CatalogService;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductSummary;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.PageResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 目录只读 Service 集成测试。仅在提供 DB_URL 环境变量的本地 mysql 环境启用；
 * CI 与默认 scaffold 构建下整类跳过，不依赖真实数据库。依赖 runtime/seed-wrh.sql 的固定 id。
 */
@SpringBootTest(properties = "spring.profiles.active=mysql")
@Transactional
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".+")
class CatalogServiceIT {

    @Autowired
    private CatalogService catalogService;

    @Test
    void onSaleListExcludesDraftAndOffSale() {
        PageResult<ProductSummary> page = catalogService.listProducts(null, null, null, 1, 12, "LATEST");
        Set<Long> ids = page.items().stream().map(ProductSummary::id).collect(Collectors.toSet());
        assertEquals(4, page.total());
        assertEquals(Set.of(101L, 102L, 103L, 104L), ids);
    }

    @Test
    void keywordSearchMatchesOnSaleProduct() {
        PageResult<ProductSummary> page = catalogService.listProducts(null, null, "书签", 1, 12, "LATEST");
        assertEquals(1, page.total());
        assertEquals(101L, page.items().get(0).id());
    }

    @Test
    void offSaleDetailIsNotFound() {
        DomainException ex = assertThrows(DomainException.class, () -> catalogService.getProduct(105L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }
}
