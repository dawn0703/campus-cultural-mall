package cn.edu.qhucraft.cart;

import cn.edu.qhucraft.cart.application.CartDtos.AddItemRequest;
import cn.edu.qhucraft.cart.application.CartDtos.CartItemView;
import cn.edu.qhucraft.cart.application.CartService;
import cn.edu.qhucraft.testsupport.WrhMySqlTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 并发加购合并测试；使用独立用户和 SKU，子线程事务结束后统一清理夹具。 */
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_TESTS", matches = "true")
class CartMergeConcurrencyTest extends WrhMySqlTestSupport {

    private static final int THREADS = 8;

    @Autowired
    private CartService cartService;

    private long member;
    private long sku;

    @BeforeEach
    void seedSku() {
        member = createUser();
        sku = createProduct("ON_SALE", 30, "ACTIVE").skuId();
    }

    @Test
    void concurrentAddSameSkuMergesIntoSingleRow() throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        try {
            List<Runnable> tasks = IntStream.range(0, THREADS).mapToObj(i -> (Runnable) () -> {
                try {
                    start.await();
                    cartService.add(member, new AddItemRequest(sku, 1));
                    success.incrementAndGet();
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }).toList();
            tasks.forEach(pool::submit);
            start.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS));

            List<CartItemView> rows = cartService.list(member).stream()
                    .filter(item -> item.skuId() == sku).toList();
            assertEquals(1, rows.size(), "同款并发加购应合并为一行");
            assertEquals(success.get(), rows.get(0).quantity());
            assertTrue(rows.get(0).quantity() <= 99);
        } finally {
            pool.shutdownNow();
        }
    }
}
