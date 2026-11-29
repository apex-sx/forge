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

import java.io.Reader;
import java.io.StringReader;
import java.text.ParseException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link Json} 入口工具类单元测试。
 *
 * @author ApexSX
 */
@DisplayName("Json 入口工具类")
class JsonTest {
    /**
     * 验证 array() 每次返回独立的空数组。
     */
    @Test
    @DisplayName("array() 每次返回独立的空数组")
    void arrayFactories() {
        JsonArray first = Json.array();
        JsonArray second = Json.array();
        assertNotSame(first, second);
        assertTrue(first.isEmpty());
        assertTrue(second.isEmpty());
    }

    /**
     * 验证各基本类型的可变参数重载生成正确数组。
     */
    @Test
    @DisplayName("各基本类型的可变参数重载")
    void typedArrays() {
        assertEquals("[1, 2]", Json.array(1, 2).toJsonString());
        assertEquals("[1, 2]", Json.array(1L, 2L).toJsonString());
        assertEquals("[1.5, 2.5]", Json.array(1.5f, 2.5f).toJsonString());
        assertEquals("[1.5, 2.5]", Json.array(1.5, 2.5).toJsonString());
        assertEquals("[true, false]", Json.array(true, false).toJsonString());
        assertEquals("[\"a\", \"b\"]", Json.array("a", "b").toJsonString());
    }

    /**
     * 验证传入 null 数组参数时抛出 NullPointerException。
     */
    @Test
    @DisplayName("传入 null 数组参数时被拒绝")
    void nullArraysRejected() {
        assertThrows(NullPointerException.class, () -> Json.array((int[]) null));
        assertThrows(NullPointerException.class, () -> Json.array((long[]) null));
        assertThrows(NullPointerException.class, () -> Json.array((float[]) null));
        assertThrows(NullPointerException.class, () -> Json.array((double[]) null));
        assertThrows(NullPointerException.class, () -> Json.array((boolean[]) null));
        assertThrows(NullPointerException.class, () -> Json.array((String[]) null));
    }

    /**
     * 验证 object() 每次返回独立的空对象。
     */
    @Test
    @DisplayName("object() 每次返回独立的空对象")
    void objectFactory() {
        JsonObject first = Json.object();
        JsonObject second = Json.object();
        assertNotSame(first, second);
        assertTrue(first.isEmpty());
        assertTrue(second.isEmpty());
    }

    /**
     * 验证 parse 支持字符串与 Reader 输入，并拒绝 null 输入。
     */
    @Test
    @DisplayName("parse 入口支持字符串与 Reader")
    void parseEntryPoints() throws Exception {
        assertTrue(Json.parse("null").isNull());
        assertTrue(Json.parse(new StringReader("[1]")).isArray());
        assertThrows(NullPointerException.class, () -> Json.parse((String) null));
        assertThrows(NullPointerException.class, () -> Json.parse((Reader) null));
    }

    /**
     * 验证 value 工厂的类型、格式化与 -128~127 整数缓存行为。
     */
    @Test
    @DisplayName("value 工厂的类型、格式化与缓存")
    void valueFactories() {
        assertSame(Json.value(1), Json.value(1));
        assertSame(Json.value(-128), Json.value(-128));
        assertSame(Json.value(127), Json.value(127));
        assertNotSame(Json.value(128), Json.value(128));
        assertEquals("23", Json.value(23).toJsonString());
        assertEquals("23", Json.value(23L).toJsonString());
        assertEquals("2", Json.value(2.0).toJsonString());
        assertEquals("2", Json.value(2.0f).toJsonString());
        assertEquals("1.5", Json.value(1.5).toJsonString());
        assertTrue(Json.value(null).isNull());
        assertEquals("\"x\"", Json.value("x").toJsonString());
        assertTrue(Json.value(true).isTrue());
        assertTrue(Json.value(false).isFalse());
    }

    /**
     * 验证 NaN 与无穷大浮点数被拒绝。
     */
    @Test
    @DisplayName("非有限浮点数被拒绝")
    void nonFiniteFloatsRejected() {
        assertThrows(IllegalArgumentException.class, () -> Json.value(Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> Json.value(Float.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> Json.value(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> Json.value(Double.NEGATIVE_INFINITY));
    }

    /**
     * 验证 JsonValue 类型转换及非法转换抛出的异常。
     */
    @Test
    @DisplayName("JsonValue 类型转换与非法转换")
    void valueConversions() throws ParseException {
        JsonValue number = Json.parse("-2.5e2");
        assertTrue(number.isNumber());
        assertEquals(-250.0, number.asDouble());
        assertEquals(-250.0f, number.asFloat(), 0.001f);
        assertThrows(NumberFormatException.class, number::asInt);
        JsonValue string = Json.value("text");
        assertTrue(string.isString());
        assertEquals("text", string.asString());
        assertThrows(UnsupportedOperationException.class, string::asInt);
        assertTrue(Json.value(true).isBoolean());
        assertTrue(Json.value(true).asBoolean());
        assertThrows(UnsupportedOperationException.class, () -> Json.value(null).asBoolean());
    }

    /**
     * 验证标量值按类型与内容判断相等性。
     */
    @Test
    @DisplayName("标量值的相等性按类型和内容")
    void scalarEquality() throws ParseException {
        assertEquals(Json.parse("\"a\""), Json.value("a"));
        assertEquals(Json.value(1), Json.value(1));
        assertEquals(Json.value(1).hashCode(), Json.value(1).hashCode());
        assertNotEquals(Json.value(1), Json.value("1"));
    }
}
