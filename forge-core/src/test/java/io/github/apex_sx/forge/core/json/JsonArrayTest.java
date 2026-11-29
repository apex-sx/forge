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

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link JsonArray} 单元测试。
 *
 * @author ApexSX
 */
@DisplayName("JsonArray 数组")
class JsonArrayTest {
    /**
     * 验证各基本类型、字符串与 {@link JsonValue} 的 add 重载均返回当前实例，并按插入顺序序列化。
     * 同时断言 size 与 isEmpty 正确反映元素数量。
     */
    @Test
    @DisplayName("add 重载支持所有基本类型并返回自身")
    void addOverloads() {
        JsonArray array = new JsonArray();
        assertSame(array, array.add(1).add(2L).add(3.5f).add(4.5d)
                .add(true).add("x").add(Json.value(false)));
        assertEquals("[1, 2, 3.5, 4.5, true, \"x\", false]", array.toJsonString());
        assertEquals(7, array.size());
        assertFalse(array.isEmpty());
    }

    /**
     * 确认 String 的 null 元素被转换为 JSON null 节点，而传入 null 的 {@link JsonValue} 引用会被拒绝。
     */
    @Test
    @DisplayName("String 的 null 元素变为 JSON null，JsonValue 的 null 被拒绝")
    void addNullSemantics() {
        JsonArray array = Json.array().add((String) null);
        assertTrue(array.get(0).isNull());
        assertThrows(NullPointerException.class, () -> new JsonArray().add((JsonValue) null));
    }

    /**
     * 覆盖按索引替换与删除元素，并校验越界索引和 null {@link JsonValue} 的异常行为。
     */
    @Test
    @DisplayName("set 与 remove 按索引操作")
    void setAndRemove() {
        JsonArray array = Json.array(1, 2, 3);
        array.set(0, 10).set(1, "x").set(2, Json.value(null));
        assertEquals("[10, \"x\", null]", array.toJsonString());
        assertThrows(IndexOutOfBoundsException.class, () -> array.set(3, 1));
        assertThrows(NullPointerException.class, () -> array.set(0, (JsonValue) null));
        array.remove(0);
        assertEquals("[\"x\", null]", array.toJsonString());
        assertThrows(IndexOutOfBoundsException.class, () -> array.remove(5));
    }

    /**
     * 验证拷贝构造生成独立数组；不可修改视图反映底层变化但拒绝写操作；并校验 null 参数。
     */
    @Test
    @DisplayName("拷贝构造与不可修改视图")
    void copyAndUnmodifiableView() {
        JsonArray original = Json.array(1, 2);
        JsonArray copy = new JsonArray(original);
        copy.add(3);
        assertEquals(2, original.size());
        JsonArray view = JsonArray.unmodifiableArray(original);
        assertEquals(2, view.size());
        original.add(3);
        assertEquals(3, view.size());
        assertThrows(UnsupportedOperationException.class, () -> view.add(4));
        assertThrows(UnsupportedOperationException.class, () -> view.set(0, 1));
        assertThrows(UnsupportedOperationException.class, () -> view.remove(0));
        assertThrows(NullPointerException.class, () -> JsonArray.unmodifiableArray(null));
        assertThrows(NullPointerException.class, () -> new JsonArray(null));
    }

    /**
     * 断言 values() 返回稳定的只读列表视图，迭代器不支持 remove，且遍历顺序与文档顺序一致。
     */
    @Test
    @DisplayName("values 与迭代器是只读视图且保持文档顺序")
    void valuesAndIterator() {
        JsonArray array = Json.array(1, 2, 3);
        List<JsonValue> values = array.values();
        assertSame(values, array.values());
        assertThrows(UnsupportedOperationException.class, () -> values.add(Json.value(4)));
        Iterator<JsonValue> iterator = array.iterator();
        iterator.next();
        assertThrows(UnsupportedOperationException.class, iterator::remove);
        assertEquals(List.of("1", "2", "3"),
                array.values().stream().map(JsonValue::toJsonString).toList());
    }

    /**
     * 验证类型判断、asArray 返回自身，以及相等性与哈希值基于元素顺序。
     */
    @Test
    @DisplayName("类型判断与相等性")
    void typeAndEquality() throws ParseException {
        JsonArray array = Json.array(1, 2);
        assertTrue(array.isArray());
        assertSame(array, array.asArray());
        assertEquals(Json.parse("[1,2]"), array);
        assertEquals(Json.parse("[1,2]").hashCode(), array.hashCode());
        assertNotEquals(Json.array(2, 1), array);
        assertNotEquals(Json.object(), array);
    }
}
