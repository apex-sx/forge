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
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link ReferentialSearchable} 单元测试
 *
 * @author ApexSX
 */
@SuppressWarnings("all")
@DisplayName("ReferentialSearchable 可搜索强引用")
class ReferentialSearchableTest {
    @Nested
    @DisplayName("构造与状态")
    class ConstructionTest {
        @Test
        @DisplayName("默认构造函数创建空引用")
        void defaultConstructorCreatesEmptyReference() {
            ReferentialSearchable<Object> ref = new ReferentialSearchable<>();
            assertNull(ref.get());
            assertEquals(0, ref.hashCodeReference());
            assertEquals(ReferentialType.STRONG, ref.referentialType());
            assertEquals("null", ref.toString());
        }

        @Test
        @DisplayName("带参构造函数原样缓存哈希码")
        void parameterizedConstructorCachesHashCode() {
            Object value = new Object();
            ReferentialSearchable<Object> ref = new ReferentialSearchable<>(value, 12345);
            assertSame(value, ref.get());
            assertEquals(12345, ref.hashCodeReference());
            assertEquals(12345, ref.hashCode());
        }
    }

    @Nested
    @DisplayName("状态更新")
    class MutationTest {
        @Test
        @DisplayName("set 同时更新引用值与缓存哈希码，clear 重置为默认值")
        void setAndClear() {
            Object first = new Object();
            Object second = new Object();
            ReferentialSearchable<Object> ref = new ReferentialSearchable<>(first, 1);
            ref.set(second, 999);
            assertSame(second, ref.get());
            assertEquals(999, ref.hashCodeReference());
            assertEquals(999, ref.hashCode());
            ref.clear();
            assertNull(ref.get());
            assertEquals(0, ref.hashCodeReference());
            assertEquals("null", ref.toString());
        }

        @Test
        @DisplayName("接口的默认设置方法经 set 生效")
        void defaultSetMethodsTakeEffect() {
            Object value = new Object() {
                @Override
                public int hashCode() {
                    return 77;
                }
            };
            ReferentialSearchable<Object> ref = new ReferentialSearchable<>();
            ref.setWithDefaultHashCode(value);
            assertSame(value, ref.get());
            assertEquals(77, ref.hashCodeReference());
            ref.setWithIdentityHashCode(value);
            assertEquals(System.identityHashCode(value), ref.hashCodeReference());
        }
    }

    @Nested
    @DisplayName("判等与容器语义")
    class EqualityTest {
        @Test
        @DisplayName("同一引用值身份的包装相互判等")
        void sameReferentIsEqual() {
            Object value = new Object();
            ReferentialSearchable<Object> ref = new ReferentialSearchable<>(value, 1);
            assertTrue(ref.equals(new ReferentialSearchable<>(value, 2)));
            assertTrue(ref.equals(new WeakReference<>(value)));
            assertFalse(ref.equals(new ReferentialSearchable<>(new Object(), 1)));
            assertFalse(ref.equals(null));
        }

        @Test
        @DisplayName("未修改时可安全作为 HashMap 键")
        void usableAsHashMapKey() {
            Object key = new Object();
            Map<Referential<?>, String> map = new HashMap<>();
            map.put(new ReferentialSearchable<>(key, 100), "value");
            assertEquals("value", map.get(new ReferentialSearchable<>(key, 100)));
            assertNull(map.get(new ReferentialSearchable<>(new Object(), 100)));
        }

        @Test
        @DisplayName("强引用不参与一次性清理标记")
        void doesNotParticipateInCleanupCounting() {
            assertFalse(new ReferentialSearchable<>(new Object(), 1).markCleaned());
        }
    }
}
