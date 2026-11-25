package cn.edu.qhucraft.catalog;

import cn.edu.qhucraft.catalog.application.InventoryPort;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.testsupport.WrhMySqlTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 库存防超卖测试；独立 SKU 初始库存 15，无需恢复共享种子。 */
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_TESTS", matches = "true")
class InventoryConcurrencyTest extends WrhMySqlTestSupport {

    private static final int REQUESTS = 20;

    @Autowired
    private InventoryPort inventoryPort;
    @Autowired
    private TransactionTemplate transactions;

    private long sku;

    @BeforeEach
    void seedSku() {
        sku = createProduct("ON_SALE", 15, "ACTIVE").skuId();
    }

    @Test
    void concurrentDeductDoesNotOversell() throws InterruptedException {
        int initial = transactions.execute(status -> inventoryPort.lockSkus(List.of(sku)).get(0).stock());
        ExecutorService pool = Executors.newFixedThreadPool(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        try {
            List<Runnable> tasks = IntStream.range(0, REQUESTS).mapToObj(i -> (Runnable) () -> {
                try {
                    start.await();
                    transactions.executeWithoutResult(status -> inventoryPort.deduct(sku, 1));
                    success.incrementAndGet();
                } catch (DomainException e) {
                    rejected.incrementAndGet();
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }).toList();
            tasks.forEach(pool::submit);
            start.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS));

            assertEquals(REQUESTS, success.get() + rejected.get());
            assertTrue(success.get() <= initial);
            int remaining = transactions.execute(status -> inventoryPort.lockSkus(List.of(sku)).get(0).stock());
            assertEquals(initial - success.get(), remaining);
            assertTrue(remaining >= 0);
        } finally {
            pool.shutdownNow();
        }
    }
}
