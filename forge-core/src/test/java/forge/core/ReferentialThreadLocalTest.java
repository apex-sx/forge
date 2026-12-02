/*
 * Copyright (c) 2026 版权所有。
 *
 * 未经版权所有者事先书面许可，任何人不得以任何方式复制、传播、修改本文件及相关代码。
 * 本代码按"现状"提供，不提供任何明示或暗示的担保，包括但不限于适销性、特定用途适用性的保证。
 * 在法律允许范围内，版权方不对因使用本代码产生的任何损失承担责任。
 *
 * @author ApexSX
 */
package forge.core;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link ReferentialThreadLocal} 单元测试
 *
 * @author ApexSX
 */
@SuppressWarnings("all")
@DisplayName("ReferentialThreadLocal 引用型线程局部变量")
class ReferentialThreadLocalTest {
    private static void readAndWrite(ReferentialThreadLocal<String> local, String value,
                                     CountDownLatch bothSet, CountDownLatch bothRead,
                                     AtomicReference<String> seen) {
        local.set(value);
        bothSet.countDown();
        try {
            bothSet.await(5, TimeUnit.SECONDS);
            seen.set(local.get());
            local.remove();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            bothRead.countDown();
        }
    }

    /**
     * 在独立方法中创建并存入弱引用，返回后不保留强引用，便于验证 GC 清理
     */
    private static void setFreshValue(ReferentialThreadLocal<Object> local) {
        local.set(new Object());
    }

    /**
     * 记录本用例创建的实例，结束后统一 remove，避免待清理计数泄漏到其他用例
     */
    private final List<ReferentialThreadLocal<?>> instances = new ArrayList<>();

    private <T> ReferentialThreadLocal<T> track(ReferentialThreadLocal<T> local) {
        instances.add(local);
        return local;
    }

    @AfterEach
    void clearThreadLocals() {
        for (ReferentialThreadLocal<?> local : instances) {
            local.remove();
        }
        instances.clear();
    }

    @Nested
    @DisplayName("工厂与默认值")
    class FactoryTest {
        @Test
        @DisplayName("四个工厂方法创建可用实例")
        void factoriesCreateUsableInstances() {
            assertNotNull(ReferentialThreadLocal.soft(Object.class));
            assertNotNull(ReferentialThreadLocal.weak(Object.class));
            assertNotNull(ReferentialThreadLocal.softWithInitial(Object.class, Object::new));
            assertNotNull(ReferentialThreadLocal.weakWithInitial(Object.class, Object::new));
        }

        @Test
        @DisplayName("type 为 null 时抛出 NullPointerException")
        void nullTypeIsRejected() {
            assertThrows(NullPointerException.class, () -> ReferentialThreadLocal.soft(null));
            assertThrows(NullPointerException.class, () -> ReferentialThreadLocal.weak(null));
            assertThrows(NullPointerException.class, () -> ReferentialThreadLocal.softWithInitial(null, Object::new));
            assertThrows(NullPointerException.class, () -> ReferentialThreadLocal.weakWithInitial(null, Object::new));
        }

        @Test
        @DisplayName("默认初始值为 null 且不触发供应商")
        void initialValueIsNull() {
            AtomicInteger calls = new AtomicInteger();
            ReferentialThreadLocal<Object> local = track(ReferentialThreadLocal.weakWithInitial(
                    Object.class, () -> {
                        calls.incrementAndGet();
                        return new Object();
                    }));
            assertNull(local.initialValue());
            assertEquals(0, calls.get());
        }
    }

    @Nested
    @DisplayName("get、set 与 remove")
    class AccessTest {
        @Test
        @DisplayName("set 后读取同一实例，set null 与 remove 均清空值")
        void setGetAndRemove() {
            ReferentialThreadLocal<String> local = track(ReferentialThreadLocal.weak(String.class));
            assertNull(local.get());
            String value = new String("value");
            local.set(value);
            assertSame(value, local.get());
            local.set(null);
            assertNull(local.get());
            local.set("again");
            local.remove();
            assertNull(local.get());
            local.remove();
        }

        @Test
        @DisplayName("值类型不匹配时抛出 ClassCastException")
        void wrongTypeIsRejected() {
            ReferentialThreadLocal<Integer> local = track(ReferentialThreadLocal.soft(Integer.class));
            assertThrows(ClassCastException.class, () -> local.set("not an integer"));
            assertNull(local.get());
        }

        @Test
        @DisplayName("软引用与弱引用均可正常读写")
        void softAndWeakBothWork() {
            ReferentialThreadLocal<Object> soft = track(ReferentialThreadLocal.soft(Object.class));
            ReferentialThreadLocal<Object> weak = track(ReferentialThreadLocal.weak(Object.class));
            Object softValue = new Object();
            Object weakValue = new Object();
            soft.set(softValue);
            weak.set(weakValue);
            assertSame(softValue, soft.get());
            assertSame(weakValue, weak.get());
        }
    }

    @Nested
    @DisplayName("初始值供应商")
    class InitialSupplierTest {
        @Test
        @DisplayName("供应商仅首次 get 调用，remove 后重新调用")
        void supplierCalledOncePerInitialization() {
            AtomicInteger calls = new AtomicInteger();
            ReferentialThreadLocal<String> local = track(ReferentialThreadLocal.weakWithInitial(
                    String.class, () -> {
                        calls.incrementAndGet();
                        return "init";
                    }));
            assertEquals(0, calls.get());
            assertEquals("init", local.get());
            assertEquals("init", local.get());
            assertEquals(1, calls.get());
            local.set("manual");
            assertEquals("manual", local.get());
            assertEquals(1, calls.get());
            local.remove();
            assertEquals("init", local.get());
            assertEquals(2, calls.get());
        }

        @Test
        @DisplayName("供应商返回 null 时使用哨兵避免重复调用")
        void nullInitialValueIsCached() {
            AtomicInteger calls = new AtomicInteger();
            ReferentialThreadLocal<Object> local = track(ReferentialThreadLocal.softWithInitial(
                    Object.class, () -> {
                        calls.incrementAndGet();
                        return null;
                    }));
            assertNull(local.get());
            assertNull(local.get());
            assertEquals(1, calls.get());
        }

        @Test
        @DisplayName("先 set 再 get 不触发供应商")
        void setBeforeGetSkipsSupplier() {
            AtomicInteger calls = new AtomicInteger();
            ReferentialThreadLocal<String> local = track(ReferentialThreadLocal.softWithInitial(
                    String.class, () -> {
                        calls.incrementAndGet();
                        return "init";
                    }));
            local.set("manual");
            assertEquals("manual", local.get());
            assertEquals(0, calls.get());
        }
    }

    @Nested
    @DisplayName("待清理计数")
    class PendingCountTest {
        @Test
        @DisplayName("set 增加计数，替换、清空与 remove 精确回落")
        void pendingCountTracksWrappers() {
            ReferentialThreadLocal<Object> local = track(ReferentialThreadLocal.weak(Object.class));
            int baseline = ReferentialThreadLocal.pendingCleanupCount();
            Object first = new Object();
            Object second = new Object();
            local.set(first);
            assertEquals(baseline + 1, ReferentialThreadLocal.pendingCleanupCount());
            local.set(second);
            assertEquals(baseline + 1, ReferentialThreadLocal.pendingCleanupCount());
            local.set(null);
            assertEquals(baseline, ReferentialThreadLocal.pendingCleanupCount());
            local.set(first);
            local.remove();
            local.remove();
            assertEquals(baseline, ReferentialThreadLocal.pendingCleanupCount());
        }

        @Test
        @DisplayName("弱引用值被回收后计数回落且 get 返回 null")
        void collectedValueIsCleaned() {
            ReferentialThreadLocal<Object> local = track(ReferentialThreadLocal.weak(Object.class));
            int baseline = ReferentialThreadLocal.pendingCleanupCount();
            setFreshValue(local);
            assertEquals(baseline + 1, ReferentialThreadLocal.pendingCleanupCount());
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (ReferentialThreadLocal.pendingCleanupCount() > baseline && System.nanoTime() < deadline) {
                System.gc();
                Thread.yield();
            }
            assertTrue(ReferentialThreadLocal.pendingCleanupCount() <= baseline, "等待弱引用回收超时");
            assertNull(local.get());
        }
    }

    @Nested
    @DisplayName("线程隔离")
    class ThreadIsolationTest {
        @Test
        @DisplayName("各线程读写各自的线程局部变量副本")
        void valuesAreIsolatedBetweenThreads() throws InterruptedException {
            ReferentialThreadLocal<String> local = track(ReferentialThreadLocal.weak(String.class));
            CountDownLatch bothSet = new CountDownLatch(2);
            CountDownLatch bothRead = new CountDownLatch(2);
            AtomicReference<String> firstSeen = new AtomicReference<>();
            AtomicReference<String> secondSeen = new AtomicReference<>();
            Thread first = new Thread(() -> readAndWrite(local, "first", bothSet, bothRead, firstSeen));
            Thread second = new Thread(() -> readAndWrite(local, "second", bothSet, bothRead, secondSeen));
            first.start();
            second.start();
            assertTrue(bothSet.await(5, TimeUnit.SECONDS));
            assertNull(local.get());
            assertTrue(bothRead.await(5, TimeUnit.SECONDS));
            first.join(5000);
            second.join(5000);
            assertEquals("first", firstSeen.get());
            assertEquals("second", secondSeen.get());
        }
    }
}
