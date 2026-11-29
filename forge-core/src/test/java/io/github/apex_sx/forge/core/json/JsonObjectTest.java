/*
 * Copyright (c) 2026 版权所有。
 *
 * 未经版权所有者事先书面许可，任何人不得以任何方式复制、传播、修改本文件及相关代码。
 * 本代码按"现状"提供，不提供任何明示或暗示的担保，包括但不限于适销性、特定用途适用性的保证。
 * 在法律允许范围内，版权方不对因使用本代码产生的任何损失承担责任。
 *
 * @author ApexSX
 */
package io.github.apex_sx.forge.core.json;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.text.ParseException;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link JsonObject} 单元测试。
 *
 * @author ApexSX
 */
@DisplayName("JsonObject 对象")
class JsonObjectTest {
    /**
     * 验证各类型 add 重载返回当前实例、允许重复名称，且 null 名称或 null {@link JsonValue} 被拒绝。
     */
    @Test
    @DisplayName("add 重载支持所有基本类型并允许重复名称")
    void addOverloadsAndDuplicates() {
        JsonObject object = new JsonObject();
        assertSame(object, object.add("i", 1).add("l", 2L).add("f", 3.5f).add("d", 4.5d)
                .add("b", true).add("s", "x").add("j", Json.value(false)));
        assertEquals("{\"i\": 1, \"l\": 2, \"f\": 3.5, \"d\": 4.5, \"b\": true, \"s\": \"x\", \"j\": false}",
                object.toJsonString());
        object.add("i", 9);
        assertEquals(8, object.size());
        assertEquals(9, object.getInt("i", 0));
        assertThrows(NullPointerException.class, () -> object.add(null, 1));
        assertThrows(NullPointerException.class, () -> object.add("x", (JsonValue) null));
    }

    /**
     * 验证 set/remove 只作用于最后一个同名成员；merge 覆盖同名成员并追加新成员；并校验 null 参数。
     */
    @Test
    @DisplayName("set 修改最后一个同名成员，remove 也只移除最后一个")
    void setAndRemove() {
        JsonObject object = Json.object().add("a", 1).add("a", 2).add("b", 3);
        object.set("a", 5);
        assertEquals(3, object.size());
        assertEquals(5, object.getInt("a", 0));
        assertEquals(List.of("a", "a", "b"), object.names());
        object.remove("a");
        assertEquals(2, object.size());
        assertEquals(1, object.getInt("a", 0));
        object.remove("missing");
        assertEquals(2, object.size());
        object.set("new", 7);
        assertEquals(3, object.size());
        object.merge(Json.object().add("b", 9).add("c", 10));
        assertEquals(9, object.getInt("b", 0));
        assertEquals(10, object.getInt("c", 0));
        assertEquals(4, object.size());
        assertThrows(NullPointerException.class, () -> object.set(null, 1));
        assertThrows(NullPointerException.class, () -> object.set("x", (JsonValue) null));
        assertThrows(NullPointerException.class, () -> object.remove(null));
        assertThrows(NullPointerException.class, () -> object.merge(null));
    }

    /**
     * 验证类型化 getter 在成员缺失时返回默认值、类型不匹配时抛异常，以及 null 名称被拒绝。
     */
    @Test
    @DisplayName("类型化 get 使用默认值，类型不匹配时抛异常")
    void typedGetters() throws ParseException {
        JsonObject object = Json.parse("{\"i\":7,\"l\":8,\"f\":1.5,\"d\":2.5,\"b\":true,\"s\":\"x\"}")
                .asObject();
        assertEquals(7, object.getInt("i", -1));
        assertEquals(8L, object.getLong("l", -1L));
        assertEquals(1.5f, object.getFloat("f", 0f));
        assertEquals(2.5, object.getDouble("d", 0));
        assertTrue(object.getBoolean("b", false));
        assertEquals("x", object.getString("s", "fallback"));
        assertEquals(-1, object.getInt("missing", -1));
        assertNull(object.get("missing"));
        assertThrows(UnsupportedOperationException.class, () -> object.getInt("s", 0));
        assertThrows(NullPointerException.class, () -> object.get(null));
    }

    /**
     * 验证 copyObject 生成独立对象；unmodifiableObject 反映底层变化但拒绝写操作；并校验 null 参数。
     */
    @Test
    @DisplayName("拷贝对象与只读视图")
    void copiesAndViews() {
        JsonObject original = Json.object().add("a", 1);
        JsonObject copy = JsonObject.copyObject(original);
        copy.add("b", 2);
        assertEquals(1, original.size());
        JsonObject view = JsonObject.unmodifiableObject(original);
        original.add("c", 3);
        assertEquals(2, view.size());
        assertThrows(UnsupportedOperationException.class, () -> view.add("d", 4));
        assertThrows(UnsupportedOperationException.class, () -> view.set("a", 5));
        assertThrows(UnsupportedOperationException.class, () -> view.remove("a"));
        assertThrows(NullPointerException.class, () -> JsonObject.copyObject(null));
        assertThrows(NullPointerException.class, () -> JsonObject.unmodifiableObject(null));
    }

    /**
     * 验证 names() 与迭代器保持文档顺序且只读，并断言序列化结果保留成员顺序。
     */
    @Test
    @DisplayName("名称列表、成员迭代器与序列化保持文档顺序")
    void namesIteratorAndWrite() throws ParseException {
        JsonObject object = Json.parse("{\"b\":1,\"a\":2}").asObject();
        assertEquals(List.of("b", "a"), object.names());
        assertThrows(UnsupportedOperationException.class, () -> object.names().add("x"));
        Iterator<Map.Entry<String, JsonValue>> iterator = object.iterator();
        Map.Entry<String, JsonValue> first = iterator.next();
        assertEquals("b", first.getKey());
        assertEquals(1, first.getValue().asInt());
        assertThrows(UnsupportedOperationException.class, iterator::remove);
        assertTrue(object.isObject());
        assertSame(object, object.asObject());
        assertEquals("{\"b\": 1, \"a\": 2}", object.toJsonString());
    }

    /**
     * 验证对象相等性与哈希值依赖成员名称与值的顺序。
     */
    @Test
    @DisplayName("相等性考虑名称与值的顺序")
    void equalityIsOrderSensitive() throws ParseException {
        JsonObject object = Json.parse("{\"a\":1,\"b\":2}").asObject();
        assertEquals(Json.parse("{\"a\":1,\"b\":2}"), object);
        assertEquals(Json.parse("{\"a\":1,\"b\":2}").hashCode(), object.hashCode());
        assertNotEquals(Json.parse("{\"b\":2,\"a\":1}"), object);
        assertNotEquals(Json.array(), object);
    }

    /**
     * 覆盖哈希冲突（Aa/BB）及索引超过 0xff 后回退线性扫描的查找、修改与删除路径。
     */
    @Test
    @DisplayName("哈希索引处理哈希冲突与超过 254 的索引")
    void hashIndexEdgeCases() {
        JsonObject object = Json.object();
        // "Aa" 与 "BB" 的 hashCode 相同，必然落在同一个槽位
        object.add("Aa", 1).add("BB", 2);
        assertEquals(1, object.getInt("Aa", 0));
        assertEquals(2, object.getInt("BB", 0));
        object.set("Aa", 3);
        assertEquals(3, object.getInt("Aa", 0));
        object.remove("Aa");
        assertNull(object.get("Aa"));
        assertEquals(2, object.getInt("BB", 0));
        // 索引超过 0xff 后哈希表放弃缓存，查找回退到线性扫描
        for (int i = 0; i < 300; i++) {
            object.add("k" + i, i);
        }
        for (int i = 0; i < 300; i++) {
            assertEquals(i, object.getInt("k" + i, -1));
        }
        for (int i = 0; i < 300; i += 50) {
            object.remove("k" + i);
            assertNull(object.get("k" + i));
        }
    }
}
