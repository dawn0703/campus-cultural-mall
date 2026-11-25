package cn.edu.qhucraft.cart;

import cn.edu.qhucraft.cart.application.CartService;
import cn.edu.qhucraft.cart.application.CartDtos.AddItemRequest;
import cn.edu.qhucraft.cart.application.CartDtos.CartItemView;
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
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 购物车同款合并并发集成测试。子线程各自开启事务，不依赖主线程回滚，
 * 结束后手动清理新增行，不污染种子数据。依赖 seed-wrh.sql：member2=1002 初始无 SKU 1011。
 *
 * <p>并发首次插入同一唯一键时 InnoDB 可能仲裁死锁，服务端对并发冲突做有限重试；
 * 断言按守恒模型：成功者全部合并到同一行、数量等于成功请求数、不超过 99，不出现重复行。
 */
@SpringBootTest(properties = "spring.profiles.active=mysql")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".+")
class CartMergeConcurrencyIT {

    private static final long MEMBER2 = 1002L;
    private static final Long SKU = 1011L;
    private static final int THREADS = 8;

    @Autowired
    private CartService cartService;

    @Test
    void concurrentAddSameSkuMergesIntoSingleRow() throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        List<String> failures = new CopyOnWriteArrayList<>();

        try {
            List<Runnable> tasks = IntStream.range(0, THREADS).mapToObj(i -> (Runnable) () -> {
                try {
                    start.await();
                    cartService.add(MEMBER2, new AddItemRequest(SKU, 1));
                    success.incrementAndGet();
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                } catch (Throwable t) {
                    failures.add(t.getClass().getSimpleName() + ": " + t.getMessage());
                }
            }).toList();
            tasks.forEach(pool::submit);
            start.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS));

            failures.forEach(System.out::println);

            List<CartItemView> rows = cartService.list(MEMBER2).stream()
                    .filter(item -> SKU.equals(item.skuId()))
                    .toList();
            assertEquals(1, rows.size(), "同款并发加购应合并为一行，不得出现重复行");
            assertEquals(success.get(), rows.get(0).quantity(), "合并后数量应等于成功加购请求数");
            assertTrue(rows.get(0).quantity() <= 99, "数量不得超过 99");
        } finally {
            cartService.list(MEMBER2).stream()
                    .filter(item -> SKU.equals(item.skuId()))
                    .forEach(item -> cartService.remove(MEMBER2, item.id()));
        }
    }
}
