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
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * 表示 JSON 数组，即 JSON 值的有序集合。
 * <p>
 * 内部用 {@link ArrayList} 保存元素，顺序与输入文档顺序一致，因此输出也是可预测的。
 * 可使用 <code>add(...)</code> 追加元素，这些方法接受 {@link JsonValue} 实例、
 * 字符串、基本数字类型和布尔值；<code>set(int, ...)</code> 按索引替换元素。
 * 所有修改方法都返回 {@code this}，支持链式调用：
 * </p>
 * <pre>
 * JsonArray array = Json.array().add(1).add("two").add(true);
 * </pre>
 * <p>
 * 可通过 {@link #get(int)} 按索引访问元素。该类还支持按文档顺序遍历元素，
 * 既可以使用 {@link #iterator()}，也可以使用增强 for 循环：
 * </p>
 * <pre>
 * for (JsonValue value : jsonArray) {
 *   ...
 * }
 * </pre>
 * <p>
 * {@link #values()} 返回不可修改的列表视图，迭代器也不允许删除元素。
 * {@link #unmodifiableArray(JsonArray)} 可以创建只读的数组视图；视图会反映原数组的后续变化。
 * 拷贝构造方法则创建一个独立的、元素共享的副本。
 * </p>
 * <p>
 * 注意，该类<strong>不是线程安全的</strong>。如果多个线程并发访问同一个
 * <code>JsonArray</code> 实例，且其中至少有一个线程修改了数组内容，则必须在外部
 * 对该实例的访问进行同步。否则可能导致状态不一致。
 * </p>
 * <p>
 * 该类<strong>不供客户端继承</strong>。
 * </p>
 *
 * @author ApexSX
 */
public final class JsonArray implements JsonValue, Iterable<JsonValue> {
    /**
     * 返回指定 JsonArray 的不可修改视图，可用于提供只读访问。
     * <p>
     * 返回的 JsonArray 由给定数组支撑，会反映其后续变化。
     * 任何修改该返回对象的操作都会抛出 <code>UnsupportedOperationException</code>。
     * 若需要不受原数组影响的副本，请使用 {@link #JsonArray(JsonArray)}。
     * </p>
     *
     * @param array 要为其返回不可修改视图的 JsonArray，不能为 {@code null}
     * @return 指定 JsonArray 的不可修改视图
     * @throws NullPointerException 如果 {@code array} 为 {@code null}
     */
    public static JsonArray unmodifiableArray(JsonArray array) {
        return new JsonArray(array, true);
    }

    /**
     * 保存元素的 backing list，顺序即文档顺序。
     */
    private final List<JsonValue> values;
    /**
     * 缓存的不可修改列表视图，首次调用 values() 时创建。
     */
    private List<JsonValue> unmodifiableValues;

    /**
     * 创建一个新的空 JsonArray。
     */
    public JsonArray() {
        values = new ArrayList<>();
    }

    /**
     * 创建一个包含指定 JSON 数组内容的新 JsonArray。
     * 新数组拥有独立的元素列表，但元素对象本身是共享的。
     *
     * @param array 用于初始化内容的 JsonArray，不能为 <code>null</code>
     * @throws NullPointerException 如果 {@code array} 为 {@code null}
     */
    public JsonArray(JsonArray array) {
        this(array, false);
    }

    /**
     * 不可修改视图直接包装原列表；可修改副本则复制一份元素引用。
     */
    private JsonArray(JsonArray array, boolean unmodifiable) {
        if (array == null) {
            throw new NullPointerException("array is null");
        }
        if (unmodifiable) {
            values = Collections.unmodifiableList(array.values);
        } else {
            values = new ArrayList<>(array.values);
        }
    }

    /**
     * 将指定 <code>int</code> 值的 JSON 表示追加到数组末尾。
     * 其它 add 重载（long/float/double/boolean/String/JsonValue）行为相同，
     * 只是先通过 {@link Json#value(int)} 等工厂把参数包装成 JsonValue。
     *
     * @param value 要添加到数组的值
     * @return 数组本身，以支持链式调用
     */
    public JsonArray add(int value) {
        values.add(Json.value(value));
        return this;
    }

    /**
     * 将指定 <code>long</code> 值的 JSON 表示追加到数组末尾。
     *
     * @param value 要添加到数组的值
     * @return 数组本身，以支持链式调用
     */
    public JsonArray add(long value) {
        values.add(Json.value(value));
        return this;
    }

    /**
     * 将指定 <code>float</code> 值的 JSON 表示追加到数组末尾。
     *
     * @param value 要添加到数组的值
     * @return 数组本身，以支持链式调用
     */
    public JsonArray add(float value) {
        values.add(Json.value(value));
        return this;
    }

    /**
     * 将指定 <code>double</code> 值的 JSON 表示追加到数组末尾。
     *
     * @param value 要添加到数组的值
     * @return 数组本身，以支持链式调用
     */
    public JsonArray add(double value) {
        values.add(Json.value(value));
        return this;
    }

    /**
     * 将指定 <code>boolean</code> 值的 JSON 表示追加到数组末尾。
     *
     * @param value 要添加到数组的值
     * @return 数组本身，以支持链式调用
     */
    public JsonArray add(boolean value) {
        values.add(Json.value(value));
        return this;
    }

    /**
     * 将指定字符串的 JSON 表示追加到数组末尾。
     *
     * @param value 要添加到数组的字符串
     * @return 数组本身，以支持链式调用
     */
    public JsonArray add(String value) {
        values.add(Json.value(value));
        return this;
    }

    /**
     * 将指定的 JSON 值追加到数组末尾。
     * 与其它 add 重载不同，这里直接保存传入的对象，不做包装；
     * 因此需要 JSON null 时应显式传入 {@code Json.value((String) null)}。
     *
     * @param value 要添加到数组的 JsonValue，不能为 {@code null}
     * @return 数组本身，以支持链式调用
     * @throws NullPointerException 如果 {@code value} 为 {@code null}
     */
    public JsonArray add(JsonValue value) {
        if (value == null) {
            throw new NullPointerException("value is null");
        }
        values.add(value);
        return this;
    }

    /**
     * 用指定 <code>int</code> 值的 JSON 表示替换数组中指定位置的元素。
     * 其它 set 重载行为相同，都会先把参数包装成 JsonValue 再调用
     * {@link #set(int, JsonValue)}；只有该核心方法会检查 null。
     *
     * @param index 要替换的数组元素的位置
     * @param value 要存入该位置的值
     * @return 数组本身，以支持链式调用
     * @throws IndexOutOfBoundsException 如果索引越界，即 <code>index &lt; 0</code> 或
     *                                   <code>index &gt;= size</code>
     */
    public JsonArray set(int index, int value) {
        values.set(index, Json.value(value));
        return this;
    }

    /**
     * 用指定 <code>long</code> 值的 JSON 表示替换数组中指定位置的元素。
     *
     * @param index 要替换的数组元素的位置
     * @param value 要存入该位置的值
     * @return 数组本身，以支持链式调用
     * @throws IndexOutOfBoundsException 如果索引越界，即 <code>index &lt; 0</code> 或
     *                                   <code>index &gt;= size</code>
     */
    public JsonArray set(int index, long value) {
        values.set(index, Json.value(value));
        return this;
    }

    /**
     * 用指定 <code>float</code> 值的 JSON 表示替换数组中指定位置的元素。
     *
     * @param index 要替换的数组元素的位置
     * @param value 要存入该位置的值
     * @return 数组本身，以支持链式调用
     * @throws IndexOutOfBoundsException 如果索引越界，即 <code>index &lt; 0</code> 或
     *                                   <code>index &gt;= size</code>
     */
    public JsonArray set(int index, float value) {
        values.set(index, Json.value(value));
        return this;
    }

    /**
     * 用指定 <code>double</code> 值的 JSON 表示替换数组中指定位置的元素。
     *
     * @param index 要替换的数组元素的位置
     * @param value 要存入该位置的值
     * @return 数组本身，以支持链式调用
     * @throws IndexOutOfBoundsException 如果索引越界，即 <code>index &lt; 0</code> 或
     *                                   <code>index &gt;= size</code>
     */
    public JsonArray set(int index, double value) {
        values.set(index, Json.value(value));
        return this;
    }

    /**
     * 用指定 <code>boolean</code> 值的 JSON 表示替换数组中指定位置的元素。
     *
     * @param index 要替换的数组元素的位置
     * @param value 要存入该位置的值
     * @return 数组本身，以支持链式调用
     * @throws IndexOutOfBoundsException 如果索引越界，即 <code>index &lt; 0</code> 或
     *                                   <code>index &gt;= size</code>
     */
    public JsonArray set(int index, boolean value) {
        values.set(index, Json.value(value));
        return this;
    }

    /**
     * 用指定字符串的 JSON 表示替换数组中指定位置的元素。
     *
     * @param index 要替换的数组元素的位置
     * @param value 要存入该位置的字符串
     * @return 数组本身，以支持链式调用
     * @throws IndexOutOfBoundsException 如果索引越界，即 <code>index &lt; 0</code> 或
     *                                   <code>index &gt;= size</code>
     */
    public JsonArray set(int index, String value) {
        values.set(index, Json.value(value));
        return this;
    }

    /**
     * 用指定的 JSON 值替换数组中指定位置的元素。
     *
     * @param index 要替换的数组元素的位置
     * @param value 要存入该位置的值，不能为 <code>null</code>
     * @return 数组本身，以支持链式调用
     * @throws IndexOutOfBoundsException 如果索引越界，即 <code>index &lt; 0</code> 或
     *                                   <code>index &gt;= size</code>
     * @throws NullPointerException      如果 {@code value} 为 {@code null}
     */
    public JsonArray set(int index, JsonValue value) {
        if (value == null) {
            throw new NullPointerException("value is null");
        }
        values.set(index, value);
        return this;
    }

    /**
     * 移除数组中指定索引处的元素，后面的元素依次前移。
     *
     * @param index 要移除元素的索引
     * @return 数组本身，以支持链式调用
     * @throws IndexOutOfBoundsException 如果索引越界，即 <code>index &lt; 0</code> 或
     *                                   <code>index &gt;= size</code>
     */
    public JsonArray remove(int index) {
        values.remove(index);
        return this;
    }

    /**
     * 返回数组中的元素个数，直接委托给底层列表。
     */
    public int size() {
        return values.size();
    }

    /**
     * 判断数组是否不包含任何元素。
     */
    public boolean isEmpty() {
        return values.isEmpty();
    }

    /**
     * 返回数组中指定位置元素的值，不做类型转换。
     *
     * @param index 要返回的数组元素的索引
     * @return 指定位置元素的值
     * @throws IndexOutOfBoundsException 如果索引越界，即 <code>index &lt; 0</code> 或
     *                                   <code>index &gt;= size</code>
     */
    public JsonValue get(int index) {
        return values.get(index);
    }

    /**
     * 按文档顺序返回数组中所有值的列表。返回的列表由该数组支撑，会反映其后续变化，
     * 但不能用于修改数组。任何修改该列表的操作都会抛出异常。
     *
     * @return 包含数组中各值的列表
     */
    public List<JsonValue> values() {
        List<JsonValue> view = unmodifiableValues;
        if (view == null) {
            // 视图只创建一次，后续始终返回同一个包装对象
            view = Collections.unmodifiableList(values);
            unmodifiableValues = view;
        }
        return view;
    }

    /**
     * 按文档顺序返回遍历数组中各值的迭代器。该迭代器不能用于修改数组。
     *
     * @return 遍历数组中各值的迭代器
     */
    public Iterator<JsonValue> iterator() {
        // 复用 values() 的不可修改视图，因此迭代器的 remove 会抛异常
        return values().iterator();
    }

    /**
     * 该值始终是 JSON 数组。
     */
    @Override
    public boolean isArray() {
        return true;
    }

    /**
     * 返回自身，数组类型无需转换。
     */
    @Override
    public JsonArray asArray() {
        return this;
    }

    @Override
    public void write(JsonPrinter writer) throws IOException {
        writer.writeArrayOpen();
        Iterator<JsonValue> iterator = iterator();
        if (iterator.hasNext()) {
            // 第一个元素之前不需要分隔符，之后每个元素前都写入分隔符
            iterator.next().write(writer);
            while (iterator.hasNext()) {
                writer.writeArraySeparator();
                iterator.next().write(writer);
            }
        }
        writer.writeArrayClose();
    }

    /**
     * 与 equals 保持一致：基于元素列表计算哈希。
     */
    @Override
    public int hashCode() {
        return values.hashCode();
    }

    /**
     * 判断给定对象是否与该 JsonArray "相等"。当对象同为 <code>JsonArray</code>，
     * 且两个数组包含相同的值列表时，视为相等。
     * <p>
     * 若两个 JsonArray 相等，它们将生成相同的 JSON 输出。
     * </p>
     *
     * @param object 要与该数组比较的对象
     * @return 如果指定对象与该数组相等则返回 <tt>true</tt>，否则返回 <code>false</code>
     */
    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (object == null) {
            return false;
        }
        if (getClass() != object.getClass()) {
            return false;
        }
        JsonArray other = (JsonArray) object;
        return values.equals(other.values);
    }
}
