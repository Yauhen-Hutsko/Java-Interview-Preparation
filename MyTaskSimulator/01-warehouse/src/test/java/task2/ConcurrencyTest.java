package task2;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntPredicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Часть 3 — многопоточность.
 * Гонки проявляются не каждый запуск, поэтому тесты повторяются (@RepeatedTest).
 * Ограничение: без synchronized на целых методах и без одного глобального лока.
 */
class ConcurrencyTest {

    private static final int THREADS = 32;

    /** Запускает task(i) для i = 0..n-1 одновременно и возвращает, сколько вызовов вернуло true. */
    private static int runConcurrently(int n, IntPredicate task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        try {
            Future<?>[] futures = new Future<?>[n];
            for (int i = 0; i < n; i++) {
                int id = i;
                futures[i] = pool.submit(() -> {
                    start.await();
                    if (task.test(id)) successes.incrementAndGet();
                    return null;
                });
            }
            start.countDown();
            for (Future<?> f : futures) f.get(10, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        return successes.get();
    }

    @RepeatedTest(20)
    void neverSellsMoreThanInStock() throws Exception {
        Warehouse w = new Warehouse();
        w.addStock(new Product("KBD", "Keyboard", 7_000), 100);

        int sold = runConcurrently(300, i -> w.placeOrder("o-" + i, Map.of("KBD", 1)));

        assertEquals(100, sold, "продано должно быть ровно столько, сколько было на складе");
        assertEquals(0, w.getAvailable("KBD"));
    }

    @RepeatedTest(20)
    void sameOrderIdIsAcceptedOnlyOnce() throws Exception {
        Warehouse w = new Warehouse();
        w.addStock(new Product("MOUSE", "Mouse", 2_500), 100);

        int accepted = runConcurrently(50, i -> w.placeOrder("o-1", Map.of("MOUSE", 1)));

        assertEquals(1, accepted, "один и тот же orderId должен пройти ровно один раз");
        assertEquals(99, w.getAvailable("MOUSE"));
    }

    @RepeatedTest(20)
    void concurrentCancelReturnsStockOnlyOnce() throws Exception {
        Warehouse w = new Warehouse();
        w.addStock(new Product("MOUSE", "Mouse", 2_500), 10);
        assertTrue(w.placeOrder("o-1", Map.of("MOUSE", 4)));

        int cancelled = runConcurrently(50, i -> w.cancelOrder("o-1"));

        assertEquals(1, cancelled, "отмена должна сработать ровно один раз");
        assertEquals(10, w.getAvailable("MOUSE"));
    }

    @RepeatedTest(10)
    void restockDuringOrdersKeepsCountsConsistent() throws Exception {
        Warehouse w = new Warehouse();
        w.addStock(new Product("MOUSE", "Mouse", 2_500), 1);

        // чётные задачи привозят 1 мышь, нечётные заказывают 1 мышь
        int sold = runConcurrently(2_000, i -> {
            if (i % 2 == 0) {
                w.addStock(new Product("MOUSE", "Mouse", 2_500), 1);
                return false;
            }
            return w.placeOrder("o-" + i, Map.of("MOUSE", 1));
        });

        assertEquals(1 + 1_000 - sold, w.getAvailable("MOUSE"), "остаток = было + привезли - продали");
    }

    @Test
    void ordersWithSameProductsInDifferentOrderDoNotDeadlock() {
        Warehouse w = new Warehouse();
        w.addStock(new Product("MOUSE", "Mouse", 2_500), 1_000);
        w.addStock(new Product("KBD", "Keyboard", 7_000), 1_000);

        Map<String, Integer> mouseFirst = new LinkedHashMap<>();
        mouseFirst.put("MOUSE", 1);
        mouseFirst.put("KBD", 1);
        Map<String, Integer> kbdFirst = new LinkedHashMap<>();
        kbdFirst.put("KBD", 1);
        kbdFirst.put("MOUSE", 1);

        assertTimeoutPreemptively(Duration.ofSeconds(10), () ->
                runConcurrently(20_000, i -> {
                    String id = "o-" + i;
                    boolean placed = w.placeOrder(id, i % 2 == 0 ? mouseFirst : kbdFirst);
                    if (placed) w.cancelOrder(id);
                    return placed;
                }), "похоже на deadlock: локи берутся в разном порядке?");

        assertEquals(1_000, w.getAvailable("MOUSE"));
        assertEquals(1_000, w.getAvailable("KBD"));
    }

    @RepeatedTest(10)
    void concurrentRestockOfDifferentProductsKeepsCatalogIntact() throws Exception {
        Warehouse w = new Warehouse();

        runConcurrently(5_000, i -> {
            w.addStock(new Product("SKU-" + i, "Item " + i, 100), 1);
            return true;
        });

        assertEquals(5_000, w.getProductCount(), "каталог потерял товары при параллельных поставках");
        assertEquals(5_000L * 100, w.getInventoryValueCents());
    }
}
