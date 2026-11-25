package cn.edu.qhucraft.catalog;

import cn.edu.qhucraft.catalog.application.CatalogDtos.LockedSku;
import cn.edu.qhucraft.catalog.application.InventoryPort;
import cn.edu.qhucraft.common.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 库存防超卖并发集成测试。子线程各自事务，条件更新由数据库行锁串行化；
 * 结束后把扣减数量归还到初始库存，不污染种子数据。依赖 seed-wrh.sql：SKU 1031 库存 15、启用、在售。
 */
@SpringBootTest(properties = "spring.profiles.active=mysql")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".+")
class InventoryConcurrencyIT {

    private static final long SKU = 1031L;
    private static final int REQUESTS = 20;

    @Autowired
    private InventoryPort inventoryPort;

    @Test
    void concurrentDeductDoesNotOversell() throws InterruptedException {
        int initial = inventoryPort.lockSkus(List.of(SKU)).get(0).stock();
        assertTrue(initial > 0, "前置条件：SKU 1031 应有库存");

        ExecutorService pool = Executors.newFixedThreadPool(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();

        try {
            List<Runnable> tasks = IntStream.range(0, REQUESTS).mapToObj(i -> (Runnable) () -> {
                try {
                    start.await();
                    inventoryPort.deduct(SKU, 1);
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

            assertEquals(REQUESTS, success.get() + rejected.get(), "每个请求都应得到成功或库存不足结论");
            assertTrue(success.get() <= initial, "成功扣减数不得超过初始库存");
            assertEquals(REQUESTS - success.get(), rejected.get());

            int remaining = inventoryPort.lockSkus(List.of(SKU)).get(0).stock();
            assertEquals(initial - success.get(), remaining, "剩余库存应等于初始库存减去成功扣减数");
            assertTrue(remaining >= 0, "库存不得为负");
        } finally {
            int remaining = inventoryPort.lockSkus(List.of(SKU)).get(0).stock();
            if (remaining < initial) {
                inventoryPort.restore(SKU, initial - remaining);
            }
        }
    }
}
