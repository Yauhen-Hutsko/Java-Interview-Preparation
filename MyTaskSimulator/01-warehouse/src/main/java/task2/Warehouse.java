package task2;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/*
 * ЗАДАЧА 1 — Склад интернет-магазина
 *
 *  - Product:   sku (уникальный артикул), name, priceCents (цена в центах)
 *  - Warehouse: принимает поставки товаров, отдаёт остатки, принимает заказы
 *
 * Часть 1 — ✅ сделана (equals/hashCode). Код ниже переписан на мапы по sku.
 *
 * Часть 2 — заказы со списанием остатков. Реализуй два метода:
 *
 *  2-1) placeOrder(orderId, items)
 *       items: sku -> сколько штук заказали.
 *       Заказ либо принимается ЦЕЛИКОМ, либо не принимается вообще:
 *        - (ready) если хоть одного товара нет на складе или его не хватает,
 *          ни один остаток не должен измениться, метод вернёт false;
 *        - (ready) если заказ с таким orderId уже есть, вернуть false (повтор запроса);
 *        - (ready) если items пустой или там qty <= 0, бросить IllegalArgumentException;
 *        - (ready) при успехе остатки уменьшаются, заказ запоминается, вернуть true.
 *
 *  2-2) cancelOrder(orderId)
 *       Отменяет заказ и возвращает товары на склад.
 *        - неизвестный orderId: вернуть false;
 *        - повторная отмена того же заказа: вернуть false, остатки
 *          не должны вырасти второй раз;
 *        - при успехе вернуть true.
 *
 * Тесты: OrderTest. Пока считаем, что всё однопоточно, многопоточность будет дальше.
 * Можно добавлять свои поля и классы (например, Order). Тесты не меняй.
 *
 * Часть 3 — Сделай Warehouse потокобезопасным:
 *
 * 3-1) Условие: без synchronized на целых методах и без одного глобального лока. Не забудь про addStock, его тоже вызывают из разных потоков.
 *      Тесты добавлены в ConcurrencyTest.java
 */

record Product(String sku, String name, long priceCents) {
}

public class Warehouse {
    private final Map<String, ReentrantLock> locksForSKUs = new ConcurrentHashMap<>();
    /**
     * Registered Orders: orderId -> sku, quantity
     */
    private final Map<String, Map<String, Integer>> orders = new ConcurrentHashMap<>();
    /**
     * Каталог: sku -> товар (последняя версия карточки товара).
     */
    private final Map<String, Product> products = new ConcurrentHashMap<>();
    /**
     * Остатки: sku -> количество на складе.
     */
    private final Map<String, Integer> stock = new ConcurrentHashMap<>();

    /**
     * Поставка: увеличивает остаток товара на qty.
     */
    public void addStock(final Product product, final int qty) {
        if (qty <= 0) {
            throw new IllegalArgumentException("qty must be positive: " + qty);
        }
        ReentrantLock lock = lockFor(product.sku());
        lock.lock();
        try {
            products.put(product.sku(), product);
            stock.merge(product.sku(), qty, Integer::sum);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Сколько единиц товара с этим sku сейчас на складе (0, если товара нет).
     */
    public int getAvailable(final String sku) {
        return stock.getOrDefault(sku, 0);
    }

    /**
     * Количество различных товаров (артикулов) на складе.
     */
    public int getProductCount() {
        return products.size();
    }

    /**
     * Общая стоимость всех остатков в центах.
     */
    public long getInventoryValueCents() {
        long total = 0;
        for (Map.Entry<String, Integer> e : stock.entrySet()) {
            total += products.get(e.getKey()).priceCents() * e.getValue();
        }
        return total;
    }

    // ---------------- Часть 2 ----------------
    public boolean placeOrder(final String orderId, final Map<String, Integer> items) {
        // my implementation below
        Map<String, Integer> cachedStock = new HashMap<>();

        validateItems(items);
        if (orders.putIfAbsent(orderId, Map.copyOf(items)) != null) {
            return false;
        }
        // map of Locks for every SKU from order
        List<String> skus = new ArrayList<>(items.keySet());
        Collections.sort(skus);
        List<ReentrantLock> takenLocks = new ArrayList<>();

        try {
        for (String sku : skus) {
            ReentrantLock lock = lockFor(sku);
            lock.lock();
            takenLocks.add(lock);
        }
            for (Map.Entry<String, Integer> item : orders.get(orderId).entrySet()) {
                String sku = item.getKey();
                int qty = item.getValue();

                if (!products.containsKey(sku) || stock.get(sku) < qty) {
                    orders.remove(orderId);
                    return false;
                }
                cachedStock.put(sku, stock.get(sku) - qty);
            }
            stock.putAll(cachedStock);

            return true;

        } finally {
            for (ReentrantLock lock : takenLocks) {
                lock.unlock();
            }
        }
    }

    public boolean cancelOrder(String orderId) {
        // my implementation below
        //not optimal, iterates over the whole map. orders.remove() instantly returns deleted object. After that I can iterate just over that very order.
        //        if (!orders.containsKey(orderId)) {
        //            return false;
        //        }
        //        for (Map.Entry<String, Map<String, Integer>> orderItem : orders.entrySet()) {
        //            if (orderItem.getKey().equals(orderId)) {
        //                Collection<String> skus = orderItem.getValue().keySet();
        //                for (String sku : skus) {
        //                    stock.merge(sku, orderItem.getValue().get(sku), Integer::sum);
        //                }
        //            }
        //        }
        //        orders.remove(orderId);
        List<ReentrantLock> takenLocks = new ArrayList<>();
        try {
        Map<String, Integer> items = orders.remove(orderId);
        if (items == null) return false;
        List<String> skuList = items.keySet().stream().sorted().toList();
        for (String s : skuList) {
            ReentrantLock lock = lockFor(s);
            lock.lock();
            takenLocks.add(lock);
        }
            for (String sku : items.keySet()) {
                stock.merge(sku, items.get(sku), Integer::sum);
            }
            return true;
        } finally {
            for (ReentrantLock lock : takenLocks) {
                lock.unlock();
            }
        }
    }

    private void validateItems(Map<String, Integer> items) {
        if (items == null || items.isEmpty() || items.values().stream().anyMatch((i) -> i == null || i <= 0)) {
            throw new IllegalArgumentException("List of ordered items didn't pass validation.");
        }
    }

    private ReentrantLock lockFor(String sku) {
        return locksForSKUs.computeIfAbsent(sku, x -> new ReentrantLock());
    }
}
