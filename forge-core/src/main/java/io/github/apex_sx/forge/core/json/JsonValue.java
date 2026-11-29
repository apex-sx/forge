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

import java.io.IOException;
import java.io.Serializable;
import java.io.StringWriter;

/**
 * 表示一个 JSON 值。它可以是 JSON <strong>对象</strong>、<strong>数组</strong>、
 * <strong>数字</strong>、<strong>字符串</strong>，或者是字面量
 * <strong>true</strong>、<strong>false</strong> 和 <strong>null</strong> 中的一个。
 * <p>
 * 字面量 <strong>true</strong>、<strong>false</strong> 和 <strong>null</strong>
 * </p>
 * <p>
 * JSON <strong>对象</strong>和<strong>数组</strong>分别由子类型 {@link JsonObject} 和
 * {@link JsonArray} 表示，可通过这两个类的公开构造方法创建实例。
 * </p>
 * <p>
 * 表示 JSON <strong>数字</strong>、<strong>字符串</strong>和<strong>布尔</strong>值的实例，
 * 可通过静态工厂方法 {@link Json#value(String)}、{@link Json#value(long)}、
 * {@link Json#value(double)} 等创建。
 * </p>
 * <p>
 * 要判断某个实例的具体类型，可使用 {@link #isObject()}、{@link #isArray()}、
 * {@link #isString()}、{@link #isNumber()} 等方法。
 * </p>
 * <p>
 * 如果已知 JSON 值的类型，可使用 {@link #asObject()}、{@link #asArray()}、
 * {@link #asString()}、{@link #asInt()} 等方法直接取得相应目标类型的值。
 * </p>
 * <p>
 * 该接口<strong>不供客户端实现</strong>。
 * </p>
 *
 * @author ApexSX
 */
public interface JsonValue extends Serializable {
    /**
     * 判断该值是否表示 JSON 对象。若是，则该值是 {@link JsonObject} 的实例。
     *
     * @return 如果该值是 JsonObject 的实例则返回 <code>true</code>
     */
    default boolean isObject() {
        return false;
    }

    /**
     * 判断该值是否表示 JSON 数组。若是，则该值是 {@link JsonArray} 的实例。
     *
     * @return 如果该值是 JsonArray 的实例则返回 <code>true</code>
     */
    default boolean isArray() {
        return false;
    }

    /**
     * 判断该值是否表示 JSON 数字。
     *
     * @return 如果该值是 JsonNumber 的实例则返回 <code>true</code>
     */
    default boolean isNumber() {
        return false;
    }

    /**
     * 判断该值是否表示 JSON 字符串。
     *
     * @return 如果该值是 JsonString 的实例则返回 <code>true</code>
     */
    default boolean isString() {
        return false;
    }

    /**
     * 判断该值是否表示布尔值。
     *
     * @return 如果该值表示 JSON 字面量 <code>true</code> 或 <code>false</code> 则返回 <code>true</code>
     */
    default boolean isBoolean() {
        return false;
    }

    /**
     * 判断该值是否表示 JSON 字面量 <code>true</code>。
     *
     * @return 如果该值表示 JSON 字面量 <code>true</code> 则返回 <code>true</code>
     */
    default boolean isTrue() {
        return false;
    }

    /**
     * 判断该值是否表示 JSON 字面量 <code>false</code>。
     *
     * @return 如果该值表示 JSON 字面量 <code>false</code> 则返回 <code>true</code>
     */
    default boolean isFalse() {
        return false;
    }

    /**
     * 判断该值是否表示 JSON 字面量 <code>null</code>。
     *
     * @return 如果该值表示 JSON 字面量 <code>null</code> 则返回 <code>true</code>
     */
    default boolean isNull() {
        return false;
    }

    /**
     * 假设该值表示 JSON 对象，将其作为 {@link JsonObject} 返回。若非如此，则抛出异常。
     *
     * @return 该值对应的 JSONObject
     * @throws UnsupportedOperationException 如果该值不是 JSON 对象
     */
    default JsonObject asObject() {
        throw new UnsupportedOperationException("Not an object: " + this);
    }

    /**
     * 假设该值表示 JSON 数组，将其作为 {@link JsonArray} 返回。若非如此，则抛出异常。
     *
     * @return 该值对应的 JSONArray
     * @throws UnsupportedOperationException 如果该值不是 JSON 数组
     */
    default JsonArray asArray() {
        throw new UnsupportedOperationException("Not an array: " + this);
    }

    /**
     * 假设该值表示可解释为 Java <code>int</code> 的 JSON 数字，将其作为 <code>int</code> 返回。
     * 若非如此，则抛出异常。
     * <p>
     * 要被解释为 Java <code>int</code>，该 JSON 数字既不能包含指数部分，也不能包含小数部分，
     * 并且必须在 <code>Integer</code> 的范围内。
     * </p>
     *
     * @return 该值对应的 <code>int</code>
     * @throws UnsupportedOperationException 如果该值不是 JSON 数字
     * @throws NumberFormatException         如果该 JSON 数字无法解释为 <code>int</code> 值
     */
    default int asInt() {
        throw new UnsupportedOperationException("Not a number: " + this);
    }

    /**
     * 假设该值表示可解释为 Java <code>long</code> 的 JSON 数字，将其作为 <code>long</code> 返回。
     * 若非如此，则抛出异常。
     * <p>
     * 要被解释为 Java <code>long</code>，该 JSON 数字既不能包含指数部分，也不能包含小数部分，
     * 并且必须在 <code>Long</code> 的范围内。
     * </p>
     *
     * @return 该值对应的 <code>long</code>
     * @throws UnsupportedOperationException 如果该值不是 JSON 数字
     * @throws NumberFormatException         如果该 JSON 数字无法解释为 <code>long</code> 值
     */
    default long asLong() {
        throw new UnsupportedOperationException("Not a number: " + this);
    }

    /**
     * 假设该值表示 JSON 数字，将其作为 <code>float</code> 返回。若非如此，则抛出异常。
     * <p>
     * 如果该 JSON 数字超出 <code>Float</code> 的范围，则返回 {@link Float#POSITIVE_INFINITY}
     * 或 {@link Float#NEGATIVE_INFINITY}。
     * </p>
     *
     * @return 该值对应的 <code>float</code>
     * @throws UnsupportedOperationException 如果该值不是 JSON 数字
     */
    default float asFloat() {
        throw new UnsupportedOperationException("Not a number: " + this);
    }

    /**
     * 假设该值表示 JSON 数字，将其作为 <code>double</code> 返回。若非如此，则抛出异常。
     * <p>
     * 如果该 JSON 数字超出 <code>Double</code> 的范围，则返回 {@link Double#POSITIVE_INFINITY}
     * 或 {@link Double#NEGATIVE_INFINITY}。
     * </p>
     *
     * @return 该值对应的 <code>double</code>
     * @throws UnsupportedOperationException 如果该值不是 JSON 数字
     */
    default double asDouble() {
        throw new UnsupportedOperationException("Not a number: " + this);
    }

    /**
     * 假设该值表示 JSON 字符串，以 String 形式返回该值。若非如此，则抛出异常。
     *
     * @return 该值所表示的字符串
     * @throws UnsupportedOperationException 如果该值不是 JSON 字符串
     */
    default String asString() {
        throw new UnsupportedOperationException("Not a string: " + this);
    }

    /**
     * 假设该值为 <code>true</code> 或 <code>false</code>，将其作为 <code>boolean</code> 返回。
     * 若非如此，则抛出异常。
     *
     * @return 该值对应的 <code>boolean</code>
     * @throws UnsupportedOperationException 如果该值既不是 <code>true</code> 也不是 <code>false</code>
     */
    default boolean asBoolean() {
        throw new UnsupportedOperationException("Not a boolean: " + this);
    }

    /**
     * 以最简形式返回该值的 JSON 字符串，不添加任何多余空白。
     * 结果保证可以作为 {@link Json#parse(String)} 的合法输入，
     * 并解析出与该对象<em>相等</em>的值。
     *
     * @return 表示该值的 JSON 字符串
     */
    default String toJsonString() {
        StringWriter writer = new StringWriter();
        JsonPrinter jsonPrinter = Json.singleLine(writer);
        try {
            write(jsonPrinter);
        } catch (IOException exception) {
            throw new RuntimeException(exception);
        }
        return writer.toString();
    }

    /**
     * 将该值写入给定的写入器。
     *
     * @param writer 要写入的写入器
     * @throws IOException 如果发生 I/O 错误
     */
    void write(JsonPrinter writer) throws IOException;
}
