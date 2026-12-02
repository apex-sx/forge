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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link ReferentialType} 枚举及其引用包装单元测试
 *
 * @author ApexSX
 */
@SuppressWarnings("all")
@DisplayName("ReferentialType 引用类型枚举")
class ReferentialTypeTest {
    @Nested
    @DisplayName("工厂方法")
    class FactoryTest {
        @Test
        @DisplayName("三个枚举常量创建对应包装实现")
        void createReturnsMatchingImplementation() {
            Object value = new Object();
            assertEquals(3, ReferentialType.values().length);
            for (ReferentialType type : ReferentialType.values()) {
                Referential<Object> ref = type.create(value, 42);
                assertEquals(type, ref.referentialType());
                assertSame(value, ref.get());
                assertEquals(42, ref.hashCodeReference());
            }
            assertInstanceOf(ReferentialType.StrongReference.class, ReferentialType.STRONG.create(value, 42));
            assertInstanceOf(ReferentialType.SoftReference.class, ReferentialType.SOFT.create(value, 42));
            assertInstanceOf(ReferentialType.WeakReference.class, ReferentialType.WEAK.create(value, 42));
        }

        @Test
        @DisplayName("默认哈希码取自 Objects.hashCode")
        void defaultHashCodeFactory() {
            Object value = new Object() {
                @Override
                public int hashCode() {
                    return 2026;
                }
            };
            for (ReferentialType type : ReferentialType.values()) {
                Referential<Object> ref = type.createWithDefaultHashCode(value);
                assertSame(value, ref.get());
                assertEquals(2026, ref.hashCodeReference());
            }
            assertEquals(0, ReferentialType.WEAK.createWithDefaultHashCode(null).hashCodeReference());
        }

        @Test
        @DisplayName("身份哈希码取自 System.identityHashCode")
        void identityHashCodeFactory() {
            Object value = new Object() {
                @Override
                public int hashCode() {
                    return 2026;
                }
            };
            for (ReferentialType type : ReferentialType.values()) {
                Referential<Object> ref = type.createWithIdentityHashCode(value);
                assertSame(value, ref.get());
                assertEquals(System.identityHashCode(value), ref.hashCodeReference());
            }
            assertEquals(0, ReferentialType.SOFT.createWithIdentityHashCode(null).hashCodeReference());
        }

        @Test
        @DisplayName("允许 null 引用值与 null 引用队列")
        void nullArgumentsAreAllowed() {
            for (ReferentialType type : ReferentialType.values()) {
                Referential<Object> ref = type.create(null, 0, null);
                assertNull(ref.get());
                assertEquals(0, ref.hashCodeReference());
            }
        }
    }

    @Nested
    @DisplayName("包装实现行为")
    class WrapperTest {
        @Test
        @DisplayName("强引用的 get、clear 与缓存哈希码")
        void strongReferenceBehavior() {
            Object value = new Object();
            ReferentialType.StrongReference<Object> ref = new ReferentialType.StrongReference<>(value, 88);
            assertEquals(ReferentialType.STRONG, ref.referentialType());
            assertSame(value, ref.get());
            assertEquals(88, ref.hashCode());
            assertEquals(88, ref.hashCodeReference());
            assertFalse(ref.markCleaned());
            assertFalse(ref.markCleaned());
            ref.clear();
            assertNull(ref.get());
            assertEquals(0, ref.hashCodeReference());
            assertEquals("null", ref.toString());
        }

        @Test
        @DisplayName("软引用与弱引用的 markCleaned 仅首次生效")
        void markCleanedOnlyOnce() {
            ReferentialType.SoftReference<Object> soft = new ReferentialType.SoftReference<>(new Object(), 1, null);
            ReferentialType.WeakReference<Object> weak = new ReferentialType.WeakReference<>(new Object(), 2, null);
            assertTrue(soft.markCleaned());
            assertFalse(soft.markCleaned());
            assertTrue(weak.markCleaned());
            assertFalse(weak.markCleaned());
            assertEquals(ReferentialType.SOFT, soft.referentialType());
            assertEquals(ReferentialType.WEAK, weak.referentialType());
            soft.clear();
            weak.clear();
            assertNull(soft.get());
            assertNull(weak.get());
            assertEquals(0, soft.hashCodeReference());
            assertEquals(0, weak.hashCodeReference());
        }

        @Test
        @DisplayName("不同实现的 equals 均按引用值身份判等")
        void equalityIsIdentityBasedAcrossImplementations() {
            Object value = new Object();
            Referential<Object> strong = ReferentialType.STRONG.create(value, 1);
            Referential<Object> soft = ReferentialType.SOFT.create(value, 2);
            Referential<Object> weak = ReferentialType.WEAK.create(value, 3);
            assertEquals(strong, soft);
            assertEquals(soft, weak);
            assertEquals(strong, new WeakReference<>(value));
            assertNotEquals(strong, ReferentialType.STRONG.create(new Object(), 1));
            assertFalse(strong.equals("not a reference"));
        }

        @Test
        @DisplayName("toString 输出被引用值的字符串表示")
        void toStringDelegatesToReferent() {
            Object value = new Object() {
                @Override
                public String toString() {
                    return "value";
                }
            };
            assertEquals("value", ReferentialType.STRONG.create(value, 1).toString());
            assertEquals("value", ReferentialType.WEAK.create(value, 2).toString());
            assertEquals("null", ReferentialType.SOFT.create(null, 0).toString());
        }
    }

    @Nested
    @DisplayName("引用队列")
    class ReferenceQueueTest {
        @Test
        @DisplayName("强引用忽略引用队列")
        void strongIgnoresQueue() {
            ReferenceQueue<Object> queue = new ReferenceQueue<>();
            Referential<Object> ref = ReferentialType.STRONG.create(new Object(), 1, queue);
            assertFalse(ref instanceof Reference);
            assertNull(queue.poll());
        }

        @Test
        @DisplayName("软引用与弱引用注册到引用队列")
        void softAndWeakRegisterQueue() {
            ReferenceQueue<Object> softQueue = new ReferenceQueue<>();
            ReferenceQueue<Object> weakQueue = new ReferenceQueue<>();
            Referential<Object> soft = ReferentialType.SOFT.create(new Object(), 1, softQueue);
            Referential<Object> weak = ReferentialType.WEAK.create(new Object(), 2, weakQueue);
            assertTrue(((Reference<Object>) soft).enqueue());
            assertTrue(((Reference<Object>) weak).enqueue());
            assertSame(soft, softQueue.poll());
            assertSame(weak, weakQueue.poll());
            assertNull(softQueue.poll());
            assertNull(weakQueue.poll());
        }
    }
}
