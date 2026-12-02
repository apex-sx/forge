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

import java.lang.ref.WeakReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link Referential} 默认方法单元测试
 *
 * @author ApexSX
 */
@SuppressWarnings("all")
@DisplayName("Referential 引用扩展接口")
class ReferentialTest {
    @Nested
    @DisplayName("设置与清理默认实现")
    class DefaultMutationTest {
        @Test
        @DisplayName("set 默认抛出 UnsupportedOperationException")
        void defaultSetThrows() {
            Referential<Object> ref = new ReadOnlyReferential(new Object());
            assertThrows(UnsupportedOperationException.class, () -> ref.set(new Object(), 1));
        }

        @Test
        @DisplayName("clear 默认不修改引用值")
        void defaultClearIsNoOp() {
            Object value = new Object();
            Referential<Object> ref = new ReadOnlyReferential(value);
            ref.clear();
            assertSame(value, ref.get());
        }

        @Test
        @DisplayName("markCleaned 默认返回 false")
        void defaultMarkCleanedReturnsFalse() {
            assertFalse(new ReadOnlyReferential(new Object()).markCleaned());
        }

        @Test
        @DisplayName("setWithDefaultHashCode 使用 Objects.hashCode")
        void setWithDefaultHashCode() {
            MutableReferential<Object> ref = new MutableReferential<>(null);
            Object value = new Object() {
                @Override
                public int hashCode() {
                    return 4242;
                }
            };
            ref.setWithDefaultHashCode(value);
            assertSame(value, ref.get());
            assertEquals(4242, ref.hashCode);
            ref.setWithDefaultHashCode(null);
            assertNull(ref.get());
            assertEquals(0, ref.hashCode);
        }

        @Test
        @DisplayName("setWithIdentityHashCode 使用身份哈希码")
        void setWithIdentityHashCode() {
            MutableReferential<Object> ref = new MutableReferential<>(null);
            Object value = new Object() {
                @Override
                public int hashCode() {
                    return 4242;
                }
            };
            ref.setWithIdentityHashCode(value);
            assertSame(value, ref.get());
            assertEquals(System.identityHashCode(value), ref.hashCode);
            ref.setWithIdentityHashCode(null);
            assertNull(ref.get());
            assertEquals(0, ref.hashCode);
        }
    }

    @Nested
    @DisplayName("身份判等与哈希")
    class IdentitySemanticsTest {
        @Test
        @DisplayName("equalsReference 支持 Referential、Reference 与自身")
        void equalsReferenceAcceptsSupportedTypes() {
            Object value = new Object();
            MutableReferential<Object> ref = new MutableReferential<>(value);
            assertTrue(ref.equalsReference(ref));
            assertTrue(ref.equalsReference(new MutableReferential<>(value)));
            assertTrue(ref.equalsReference(new WeakReference<>(value)));
            assertFalse(ref.equalsReference(new MutableReferential<>(new Object())));
            assertFalse(ref.equalsReference(new WeakReference<>(new Object())));
            assertFalse(ref.equalsReference(null));
            assertFalse(ref.equalsReference("not a reference"));
        }

        @Test
        @DisplayName("引用值为 null 时相互判等")
        void nullReferentsAreEqual() {
            MutableReferential<Object> ref = new MutableReferential<>(null);
            assertTrue(ref.equalsReference(new MutableReferential<>(null)));
            assertTrue(ref.equalsReference(new WeakReference<>(null)));
        }

        @Test
        @DisplayName("判等按身份而非业务 equals")
        void equalityUsesIdentityNotBusinessEquals() {
            Object first = new EqualByValue();
            Object second = new EqualByValue();
            assertEquals(first, second);
            MutableReferential<Object> ref = new MutableReferential<>(first);
            assertFalse(ref.equalsReference(new MutableReferential<>(second)));
        }

        @Test
        @DisplayName("hashCodeReference 返回身份哈希且不调用业务 hashCode")
        void hashCodeReferenceUsesIdentityHash() {
            Object value = new Object() {
                @Override
                public int hashCode() {
                    throw new AssertionError("不应调用业务 hashCode");
                }
            };
            MutableReferential<Object> ref = new MutableReferential<>(value);
            assertEquals(System.identityHashCode(value), ref.hashCodeReference());
            assertEquals(0, new MutableReferential<>(null).hashCodeReference());
        }

        @Test
        @DisplayName("toStringReference 委托 String.valueOf")
        void toStringReferenceDelegatesToString() {
            assertEquals("value", new MutableReferential<>("value").toStringReference());
            assertEquals("null", new MutableReferential<>(null).toStringReference());
        }
    }

    /**
     * 支持设置的可变引用实现，用于观察默认方法传递的哈希码
     */
    private static class MutableReferential<T> implements Referential<T> {
        private T referent;
        private int hashCode;

        private MutableReferential(T referent) {
            this.referent = referent;
        }

        @Override
        public ReferentialType referentialType() {
            return ReferentialType.STRONG;
        }

        @Override
        public T get() {
            return referent;
        }

        @Override
        public void set(T referent, int hashCode) {
            this.referent = referent;
            this.hashCode = hashCode;
        }
    }

    /**
     * 只读引用实现，用于触发接口的默认方法
     */
    private static class ReadOnlyReferential implements Referential<Object> {
        private final Object referent;

        private ReadOnlyReferential(Object referent) {
            this.referent = referent;
        }

        @Override
        public ReferentialType referentialType() {
            return ReferentialType.STRONG;
        }

        @Override
        public Object get() {
            return referent;
        }
    }

    /**
     * 业务 equals 判定相等但身份不同的对象
     */
    private static class EqualByValue {
        @Override
        public int hashCode() {
            return 7;
        }

        @Override
        public boolean equals(Object obj) {
            return obj instanceof EqualByValue;
        }
    }
}
