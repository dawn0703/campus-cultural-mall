package cn.edu.qhucraft.testsupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * WRH MySQL 测试基类。只允许 campus_test_* 独立数据库；空库自动导入 schema 与字典。
 * 每项测试使用随机用户、商品和 SKU，结束后按 id 清理，不依赖本机种子，也不清空共享数据。
 */
@SpringBootTest(properties = "catalog.media.root=target/test-media")
@ActiveProfiles("mysql")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class WrhMySqlTestSupport {

    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    private DataSource dataSource;

    private final List<Long> userIds = new ArrayList<>();
    private final List<Long> productIds = new ArrayList<>();
    private final List<Long> categoryIds = new ArrayList<>();
    protected String fixturePrefix;

    @BeforeAll
    void guardAndInitializeSchema() {
        String database = jdbc.queryForObject("SELECT DATABASE()", String.class);
        assertNotNull(database);
        assertTrue(database.matches("^campus_test_[A-Za-z0-9_]+$"), "refusing non-test database: " + database);
        Integer tables = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE()", Integer.class);
        if (tables != null && tables == 0) {
            ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
            populator.addScript(new FileSystemResource("database/001_schema.sql"));
            populator.addScript(new FileSystemResource("database/002_categories.sql"));
            populator.execute(dataSource);
        } else {
            assertEquals(14, tables, "expected 14 tables in test database");
        }
    }

    @BeforeEach
    void createFixturePrefix() {
        fixturePrefix = "wrh" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    @AfterEach
    void cleanFixtureRows() {
        for (long userId : userIds) {
            jdbc.update("DELETE FROM cart_item WHERE user_id = ?", userId);
            jdbc.update("DELETE FROM favorite WHERE user_id = ?", userId);
        }
        for (long productId : productIds) {
            jdbc.update("DELETE FROM product_image WHERE product_id = ?", productId);
            jdbc.update("DELETE FROM product_sku WHERE product_id = ?", productId);
        }
        for (long productId : productIds) {
            jdbc.update("DELETE FROM product WHERE id = ?", productId);
        }
        for (long userId : userIds) {
            jdbc.update("DELETE FROM app_user WHERE id = ?", userId);
        }
        for (int i = categoryIds.size() - 1; i >= 0; i--) {
            jdbc.update("DELETE FROM category WHERE id = ?", categoryIds.get(i));
        }
        userIds.clear();
        productIds.clear();
        categoryIds.clear();
    }

    protected String unique(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    protected long insert(String sql, Object... args) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                statement.setObject(i + 1, args[i]);
            }
            return statement;
        }, keys);
        Number key = keys.getKey();
        assertNotNull(key);
        return key.longValue();
    }

    protected long createUser() {
        long id = insert("INSERT INTO app_user (username, password_hash, display_name, role) VALUES (?,?,?, 'MEMBER')",
                unique("u"), "fixture-only", "WRH Test");
        userIds.add(id);
        return id;
    }

    protected ProductFixture createProduct(String status, int stock, String skuStatus) {
        Long categoryId = jdbc.queryForObject(
                "SELECT id FROM category WHERE parent_id IS NOT NULL ORDER BY id LIMIT 1", Long.class);
        Long formId = jdbc.queryForObject("SELECT id FROM product_form ORDER BY id LIMIT 1", Long.class);
        assertNotNull(categoryId);
        assertNotNull(formId);
        long productId = insert("INSERT INTO product (category_id, form_id, name, description, status) VALUES (?,?,?,?,?)",
                categoryId, formId, unique(fixturePrefix), "WRH fixture", status);
        productIds.add(productId);
        long skuId = insert("INSERT INTO product_sku (product_id, sku_code, variant_code, spec_label, price, stock, status) VALUES (?,?,?,?,?,?,?)",
                productId, unique("sku"), unique("v"), "默认款", new BigDecimal("12.50"), stock, skuStatus);
        return new ProductFixture(productId, skuId);
    }

    protected void trackProduct(long productId) {
        productIds.add(productId);
    }

    protected long createCategory(Long parentId) {
        long id = insert("INSERT INTO category (parent_id, code, name, sort_order, status) VALUES (?,?,?,0,'ACTIVE')",
                parentId, unique("cat"), unique("分类"));
        categoryIds.add(id);
        return id;
    }

    protected void trackCategory(long categoryId) {
        categoryIds.add(categoryId);
    }

    protected long leafCategoryId() {
        Long id = jdbc.queryForObject(
                "SELECT id FROM category WHERE parent_id IS NOT NULL ORDER BY id LIMIT 1", Long.class);
        assertNotNull(id);
        return id;
    }

    protected long formId() {
        Long id = jdbc.queryForObject("SELECT id FROM product_form ORDER BY id LIMIT 1", Long.class);
        assertNotNull(id);
        return id;
    }

    protected record ProductFixture(long productId, long skuId) {}
}
