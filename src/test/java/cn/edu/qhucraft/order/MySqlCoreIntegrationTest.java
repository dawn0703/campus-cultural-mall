package cn.edu.qhucraft.order;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Real-MySQL integration tests. Requires RUN_MYSQL_TESTS=true and a dedicated
 * campus_test_* database. Never drops or truncates data.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("mysql")
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_TESTS", matches = "true")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MySqlCoreIntegrationTest {

    private static final String TEST_PASSWORD = "Fixture-Only-Password42!";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private DataSource dataSource;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private cn.edu.qhucraft.order.persistence.OrderMapper orderMapper;

    @BeforeAll
    void guardAndInit() {
        String db = jdbc.queryForObject("SELECT DATABASE()", String.class);
        assertNotNull(db);
        assertTrue(db.matches("^campus_test_[A-Za-z0-9_]+$"), "refusing non-test database: " + db);
        Integer tables = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE()", Integer.class);
        if (tables != null && tables == 0) {
            ResourceDatabasePopulator pop = new ResourceDatabasePopulator();
            pop.addScript(new FileSystemResource("database/001_schema.sql"));
            pop.addScript(new FileSystemResource("database/002_categories.sql"));
            pop.execute(dataSource);
        } else {
            assertEquals(14, tables, "expected 14 tables in test database");
        }
    }

    // ---------------------------------------------------------------- helpers

    private String unique(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private long insert(String sql, Object... args) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            return ps;
        }, kh);
        Number key = kh.getKey();
        assertNotNull(key);
        return key.longValue();
    }

    private MockHttpSession registerAndLogin(String username) throws Exception {
        String body = "{\"username\":\"" + username + "\",\"password\":\"" + TEST_PASSWORD
                + "\",\"displayName\":\"Tester\"}";
        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType("application/json").content(body))
                .andExpect(status().isCreated());
        MockHttpSession session = new MockHttpSession();
        String login = "{\"username\":\"" + username + "\",\"password\":\"" + TEST_PASSWORD + "\"}";
        mvc.perform(post("/api/v1/auth/login").with(csrf()).with(r -> { r.setRemoteAddr("test-" + UUID.randomUUID()); return r; }).session(session).contentType("application/json").content(login))
                .andExpect(status().isOk());
        return session;
    }

    private long userId(String username) {
        return jdbc.queryForObject("SELECT id FROM app_user WHERE username = ?", Long.class, username);
    }

    private long leafCategoryId() {
        Long id = jdbc.queryForObject("SELECT id FROM category WHERE id = 21", Long.class);
        return id == null ? 21L : id;
    }

    private long formId() {
        Long id = jdbc.queryForObject("SELECT id FROM product_form WHERE id = 6", Long.class);
        return id == null ? 6L : id;
    }

    private record Fixture(long userId, long pointId, long slotId, long productId, long skuId, long orderId,
                           String orderNo, String pickupCode) {
    }

    private Fixture seedOrder(String username, String status) {
        long uid = userId(username);
        long pointId = insert("INSERT INTO pickup_point (name, address, status) VALUES (?,?, 'ACTIVE')",
                unique("P"), "Addr");
        LocalDateTime start = LocalDateTime.now(java.time.ZoneId.of("Asia/Shanghai")).plusDays(3).withNano(0);
        LocalDateTime end = start.plusHours(2);
        long slotId = insert("INSERT INTO pickup_slot (point_id, starts_at, ends_at, capacity, booked_count, status) VALUES (?,?,?,?,?, 'OPEN')",
                pointId, start, end, 10, 1);
        long productId = insert("INSERT INTO product (category_id, form_id, name, status) VALUES (?,?,?, 'ON_SALE')",
                leafCategoryId(), formId(), unique("Prod"));
        long skuId = insert("INSERT INTO product_sku (product_id, sku_code, variant_code, price, stock, status) VALUES (?,?,?,?,?, 'ACTIVE')",
                productId, unique("SKU"), unique("V"), 10.00, 100);
        String orderNo = unique("QH");
        String key = UUID.randomUUID().toString();
        String hash = "a".repeat(64);
        long orderId = insert("INSERT INTO mall_order (order_no, user_id, idempotency_key, request_hash, status, total_amount, contact_name, contact_phone) VALUES (?,?,?,?,?,?,?,?)",
                orderNo, uid, key, hash, status, 20.00, "Tester", "13800000000");
        insert("INSERT INTO order_item (order_id, sku_id, product_name_snapshot, sku_spec_snapshot, unit_price, quantity) VALUES (?,?,?,?,?,?)",
                orderId, skuId, "SnapshotName", "Spec", 10.00, 2);
        String code = unique("C").toUpperCase().substring(0, 12);
        insert("INSERT INTO pickup_reservation (order_id, slot_id, pickup_code, status, point_name_snapshot, point_address_snapshot, starts_at_snapshot, ends_at_snapshot) VALUES (?,?,?,?,?,?,?,?)",
                orderId, slotId, code, "BOOKED", "P", "Addr", start, end);
        insert("INSERT INTO order_event (order_id, actor_id, event_type, from_status, to_status, new_slot_id, reason) VALUES (?,?,?,?,?,?,?)",
                orderId, uid, "CREATE", null, "PLACED", slotId, "");
        return new Fixture(uid, pointId, slotId, productId, skuId, orderId, orderNo, code);
    }

    // ---------------------------------------------------------------- tests

    @Test
    void registrationPersistsBcryptAndRejectsDuplicates() throws Exception {
        String username = unique("u");
        String body = "{\"username\":\"" + username + "\",\"password\":\"" + TEST_PASSWORD
                + "\",\"displayName\":\"T\"}";
        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType("application/json").content(body))
                .andExpect(status().isCreated());
        String hash = jdbc.queryForObject("SELECT password_hash FROM app_user WHERE username = ?", String.class, username);
        assertTrue(hash.startsWith("$2"));
        assertTrue(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().matches(TEST_PASSWORD, hash));
        assertEquals("MEMBER", jdbc.queryForObject("SELECT role FROM app_user WHERE username = ?", String.class, username));

        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType("application/json")
                        .content(body.replace(username, username.toUpperCase())))
                .andExpect(status().isConflict());

        String inject = "{\"username\":\"" + unique("u") + "\",\"password\":\"" + TEST_PASSWORD
                + "\",\"displayName\":\"T\",\"role\":\"ADMIN\"}";
        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType("application/json").content(inject))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginWithoutCsrfForbidden() throws Exception {
        String username = unique("u");
        String body = "{\"username\":\"" + username + "\",\"password\":\"" + TEST_PASSWORD
                + "\",\"displayName\":\"T\"}";
        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType("application/json").content(body))
                .andExpect(status().isCreated());
        String login = "{\"username\":\"" + username + "\",\"password\":\"" + TEST_PASSWORD + "\"}";
        mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(login))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginRotatesSessionAndLogoutInvalidates() throws Exception {
        String username = unique("u");
        String body = "{\"username\":\"" + username + "\",\"password\":\"" + TEST_PASSWORD
                + "\",\"displayName\":\"T\"}";
        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType("application/json").content(body))
                .andExpect(status().isCreated());

        MockHttpSession session = new MockHttpSession();
        MvcResult csrf = mvc.perform(get("/api/v1/csrf").session(session)).andExpect(status().isOk()).andReturn();
        JsonNode node = json.readTree(csrf.getResponse().getContentAsString(StandardCharsets.UTF_8));
        String token = node.path("data").path("token").asText();
        String header = node.path("data").path("headerName").asText();
        assertNotNull(session);
        String oldId = session.getId();

        String login = "{\"username\":\"" + username + "\",\"password\":\"" + TEST_PASSWORD + "\"}";
        var loginRequest = post("/api/v1/auth/login").session(session).header(header, token)
                .contentType("application/json").content(login);
        if (csrf.getResponse().getCookies().length > 0) loginRequest.cookie(csrf.getResponse().getCookies());
        mvc.perform(loginRequest).andExpect(status().isOk());
        assertNotEquals(oldId, session.getId());
        mvc.perform(get("/api/v1/auth/me").session(session)).andExpect(status().isOk());

        mvc.perform(post("/api/v1/auth/logout").with(csrf()).session(session))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/auth/me").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void badCredentialsAllReturn401() throws Exception {
        String username = unique("u");
        String body = "{\"username\":\"" + username + "\",\"password\":\"" + TEST_PASSWORD
                + "\",\"displayName\":\"T\"}";
        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType("application/json").content(body))
                .andExpect(status().isCreated());


        MvcResult csrf = mvc.perform(get("/api/v1/csrf")).andReturn();
        JsonNode node = json.readTree(csrf.getResponse().getContentAsString(StandardCharsets.UTF_8));
        String token = node.path("data").path("token").asText();
        String header = node.path("data").path("headerName").asText();
        MockHttpSession session = new MockHttpSession();

        String unknown = "{\"username\":\"" + unique("ghost") + "\",\"password\":\"" + TEST_PASSWORD + "\"}";
        mvc.perform(post("/api/v1/auth/login").with(csrf()).with(r -> { r.setRemoteAddr("test-" + UUID.randomUUID()); return r; }).session(session)
                        .contentType("application/json").content(unknown))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));

        String wrong = "{\"username\":\"" + username + "\",\"password\":\"Wrong-Password-99!\"}";
        mvc.perform(post("/api/v1/auth/login").with(csrf()).with(r -> { r.setRemoteAddr("test-" + UUID.randomUUID()); return r; }).session(session)
                        .contentType("application/json").content(wrong))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
        jdbc.update("UPDATE app_user SET status='DISABLED' WHERE username=?", username);
        mvc.perform(post("/api/v1/auth/login").with(csrf()).with(r -> { r.setRemoteAddr("test-" + UUID.randomUUID()); return r; }).contentType("application/json")
                .content(json.writeValueAsString(java.util.Map.of("username",username,"password",TEST_PASSWORD))))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
    }

    @Test
    void emptyOwnOrdersAndBadPagination() throws Exception {
        String username = unique("u");
        MockHttpSession session = registerAndLogin(username);
        mvc.perform(get("/api/v1/orders").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/orders?page=-1").session(session)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/orders?status=BOGUS").session(session)).andExpect(status().isBadRequest());
    }

    @Test
    void ownerDetailVisibleOthersNotFound() throws Exception {
        String username = unique("u");
        MockHttpSession session = registerAndLogin(username);
        Fixture fx = seedOrder(username, "PLACED");

        jdbc.update("UPDATE product SET name=? WHERE id=?", "Changed current name", fx.productId());
        mvc.perform(get("/api/v1/orders/" + fx.orderNo()).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.order.totalAmount").value("20.00"))
                .andExpect(jsonPath("$.data.items[0].productName").value("SnapshotName"))
                .andExpect(jsonPath("$.data.items[0].unitPrice").value("10.00"))
                .andExpect(jsonPath("$.data.items[0].lineAmount").value("20.00"))
                .andExpect(jsonPath("$.data.reservation.startsAt").value(org.hamcrest.Matchers.endsWith("+08:00")))
                .andExpect(jsonPath("$.data.pickupCode").value(fx.pickupCode()))
                .andExpect(jsonPath("$.data.events[0].eventType").value("CREATE"));
        mvc.perform(get("/api/v1/orders").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].pickupCode").doesNotExist());

        String other = unique("u");
        MockHttpSession otherSession = registerAndLogin(other);
        mvc.perform(get("/api/v1/orders/" + fx.orderNo()).session(otherSession))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/v1/orders/QHUNKNOWN").session(session))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void commandPostWithoutIdempotencyKeyReturns400() throws Exception {
        String username = unique("u");
        MockHttpSession session = registerAndLogin(username);
        String body = "{\"cartItemIds\":[1],\"slotId\":1,\"contactName\":\"A\",\"contactPhone\":\"1\"}";
        mvc.perform(post("/api/v1/orders").with(csrf()).session(session).contentType("application/json").content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REQUIRED"));
    }

    @Test
    void transactionRollbackLeavesNoRows() {
        String username = unique("u");
        registerAndLoginQuiet(username);
        long uid = userId(username);
        long pointId = insert("INSERT INTO pickup_point (name, address, status) VALUES (?,?, 'ACTIVE')", unique("P"), "A");
        long productId = insert("INSERT INTO product (category_id, form_id, name, status) VALUES (?,?,?, 'ON_SALE')",
                leafCategoryId(), formId(), unique("Prod"));
        long skuId = insert("INSERT INTO product_sku (product_id, sku_code, variant_code, price, stock, status) VALUES (?,?,?,?,?, 'ACTIVE')",
                productId, unique("SKU"), unique("V"), 10.00, 100);
        String orderNo = unique("QH");

        assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(s -> {
            var order = new cn.edu.qhucraft.order.persistence.OrderRow();
            order.setOrderNo(orderNo); order.setUserId(uid);
            order.setIdempotencyKey(UUID.randomUUID().toString()); order.setRequestHash("b".repeat(64));
            order.setTotalAmount(new java.math.BigDecimal("20.00"));
            order.setContactName("A"); order.setContactPhone("1"); order.setCustomerNote("");
            assertEquals(1, orderMapper.insertOrder(order));
            var item = new cn.edu.qhucraft.order.persistence.OrderItemRow();
            item.setOrderId(order.getId()); item.setSkuId(skuId); item.setProductNameSnapshot("Before");
            item.setSkuSpecSnapshot("Default"); item.setUnitPrice(new java.math.BigDecimal("10.00")); item.setQuantity(2);
            assertEquals(1, orderMapper.insertItem(item));
            assertEquals(1, orderMapper.insertEvent(order.getId(),uid,"CREATE",null,"PLACED",null,null,"",LocalDateTime.now()));
            throw new IllegalStateException("forced");
        }));
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM mall_order WHERE order_no = ?", Integer.class, orderNo);
        assertEquals(0, count);
    }

    @Test
    void disabledAccountRevokesExistingSession() throws Exception {
        String username=unique("u");
        MockHttpSession session=registerAndLogin(username);
        jdbc.update("UPDATE app_user SET status='DISABLED' WHERE username=?",username);
        mvc.perform(get("/api/v1/auth/me").session(session)).andExpect(status().isUnauthorized());
        assertTrue(session.isInvalid());
    }

    @Test
    void roleChangeTakesEffectOnExistingSession() throws Exception {
        String username=unique("u");
        MockHttpSession session=registerAndLogin(username);
        jdbc.update("UPDATE app_user SET role='ADMIN' WHERE username=?",username);
        mvc.perform(get("/api/v1/orders").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/orders").session(session)).andExpect(status().isOk());
    }

    @Test
    void mapperTransitionsRecordOfflinePaymentAndRejectSecondWrite() throws Exception {
        String username=unique("u"); registerAndLogin(username);
        Fixture fx=seedOrder(username,"PLACED");
        assertEquals(1,orderMapper.setReady(fx.orderId()));
        assertEquals(0,orderMapper.setReady(fx.orderId()));
        assertEquals(1,orderMapper.setCompleted(fx.orderId(),fx.userId(),LocalDateTime.now(java.time.ZoneId.of("Asia/Shanghai"))));
        assertEquals(0,orderMapper.setCompleted(fx.orderId(),fx.userId(),LocalDateTime.now()));
        var saved=orderMapper.findById(fx.orderId());
        assertEquals("COMPLETED",saved.getStatus());
        assertEquals(saved.getTotalAmount(),saved.getPaidAmount());
        assertNotNull(saved.getPaidAt()); assertNotNull(saved.getCompletedAt());
        assertEquals(fx.userId(),saved.getPaidBy());
    }

    private void registerAndLoginQuiet(String username) {
        try {
            registerAndLogin(username);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
    @Test
    void shortPasswordReturnsReadableChineseMessage() throws Exception {
        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType("application/json")
                .content("{\"username\":\"readable_test\",\"password\":\"a\",\"displayName\":\"Test\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("密码须为8～72位")));
    }

    private long[] catalogFixture() {
        long product = insert("INSERT INTO product(category_id,form_id,name,status) VALUES(?,?,?,'ON_SALE')",
                leafCategoryId(), formId(), unique("Integration"));
        long sku = insert("INSERT INTO product_sku(product_id,sku_code,variant_code,spec_label,price,stock) VALUES(?,?,?,?,?,?)",
                product, unique("IT"), "V1", "默认款", new java.math.BigDecimal("18.80"), 10);
        return new long[]{product,sku};
    }

    @Test
    void realProductDetailAndListsRenderWithoutMissingDtoFields() throws Exception {
        long[] ids = catalogFixture();
        mvc.perform(get("/products")).andExpect(status().isOk());
        mvc.perform(get("/products/" + ids[0])).andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("加入购物车")));
        mvc.perform(get("/api/v1/products/" + ids[0])).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.product.id").value(ids[0]));
    }

    @Test
    void authenticatedCartFavoriteAndOwnershipIntegrateWithActualServices() throws Exception {
        long[] ids = catalogFixture();
        MockHttpSession owner = registerAndLogin(unique("buyer"));
        MvcResult added = mvc.perform(post("/api/v1/cart/items").session(owner).with(csrf())
                .contentType("application/json").content("{\"skuId\":"+ids[1]+",\"quantity\":2}"))
                .andExpect(status().isOk()).andReturn();
        long item = json.readTree(added.getResponse().getContentAsString()).path("data").path("id").asLong();
        assertTrue(item>0);
        mvc.perform(get("/cart").session(owner)).andExpect(status().isOk());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/v1/favorites/"+ids[0])
                .session(owner).with(csrf())).andExpect(status().isOk());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/v1/favorites/"+ids[0])
                .session(owner).with(csrf())).andExpect(status().isOk());
        mvc.perform(get("/favorites").session(owner)).andExpect(status().isOk());
        MockHttpSession other = registerAndLogin(unique("other"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/v1/cart/items/"+item)
                .session(other).with(csrf()).contentType("application/json").content("{\"quantity\":3}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/cart").session(owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].quantity").value(2));
    }

    @Test
    void adminCatalogPagesRenderWithRealSessionAndMemberIsDenied() throws Exception {
        long[] ids = catalogFixture();
        String name=unique("admin");
        MockHttpSession session=registerAndLogin(name);
        mvc.perform(get("/admin/categories").session(session)).andExpect(status().isForbidden());
        jdbc.update("UPDATE app_user SET role='ADMIN' WHERE username=?",name);
        mvc.perform(get("/admin/products").session(session)).andExpect(status().isOk());
        mvc.perform(get("/admin/products/new").session(session)).andExpect(status().isOk());
        mvc.perform(get("/admin/products/"+ids[0]+"/edit").session(session)).andExpect(status().isOk());
        mvc.perform(get("/admin/categories").session(session)).andExpect(status().isOk());
    }

    @Test
    void emptyCatalogStillOffersCreationCategories() throws Exception {
        String name=unique("operator");MockHttpSession session=registerAndLogin(name);
        jdbc.update("UPDATE app_user SET role='ADMIN' WHERE username=?",name);
        mvc.perform(get("/admin/products/new").session(session)).andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.model().attribute("categories",org.hamcrest.Matchers.not(org.hamcrest.Matchers.empty())));
    }

    @Test
    void movingRootWithChildrenCannotCreateThirdLevel() throws Exception {
        String name=unique("treeadmin");MockHttpSession session=registerAndLogin(name);
        jdbc.update("UPDATE app_user SET role='ADMIN' WHERE username=?",name);
        long root=insert("INSERT INTO category(code,name) VALUES(?,?)",unique("root"),"Root");
        long other=insert("INSERT INTO category(code,name) VALUES(?,?)",unique("other"),"Other");
        insert("INSERT INTO category(parent_id,code,name) VALUES(?,?,?)",root,unique("child"),"Child");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/v1/admin/categories/"+root)
                .session(session).with(csrf()).contentType("application/json")
                .content("{\"parentId\":"+other+",\"name\":\"Root\",\"code\":\""+unique("edit")+"\"}"))
                .andExpect(status().isBadRequest());
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM category WHERE id=? AND parent_id IS NOT NULL",Integer.class,root));
    }

    @Test
    void forgedImageIsRejectedAndRealImageIsPublic() throws Exception {
        long[] ids=catalogFixture();String name=unique("imageadmin");MockHttpSession session=registerAndLogin(name);
        jdbc.update("UPDATE app_user SET role='ADMIN' WHERE username=?",name);
        var fake=new org.springframework.mock.web.MockMultipartFile("file","fake.png","image/png","<html>fake</html>".getBytes(StandardCharsets.UTF_8));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/v1/admin/products/"+ids[0]+"/images")
                .file(fake).session(session).with(csrf())).andExpect(status().isBadRequest());
        var image=new java.awt.image.BufferedImage(2,2,java.awt.image.BufferedImage.TYPE_INT_RGB);
        var output=new java.io.ByteArrayOutputStream();javax.imageio.ImageIO.write(image,"png",output);
        var actual=new org.springframework.mock.web.MockMultipartFile("file","valid.png","image/png",output.toByteArray());
        MvcResult response=mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/v1/admin/products/"+ids[0]+"/images")
                .file(actual).session(session).with(csrf())).andExpect(status().isOk()).andReturn();
        String url=json.readTree(response.getResponse().getContentAsString()).path("data").path("url").asText();
        if(url.isEmpty())url=json.readTree(response.getResponse().getContentAsString()).path("data").path("imageUrl").asText();
        assertTrue(url.startsWith("/media/products/"));
        try { mvc.perform(get(url)).andExpect(status().isOk()); }
        finally {
            java.nio.file.Path media=java.nio.file.Path.of("runtime/media").toAbsolutePath().normalize();
            java.nio.file.Path target=media.resolve(url.substring("/media/".length())).normalize();
            assertTrue(target.startsWith(media));java.nio.file.Files.deleteIfExists(target);
        }
    }

}
