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
import java.util.*;

/**
 * 表示 JSON 对象，即名称/值对的集合，其中名称是字符串，值是 JSON 值。
 * <p>
 * 可使用 <code>add(String, ...)</code> 追加成员，这些方法接受 {@link JsonValue}
 * 实例、字符串、基本数字类型和布尔值；要修改已有成员的值，使用 <code>set(String, ...)</code>。
 * <code>add</code> 不查找同名成员，因此比 <code>set</code> 快，但<strong>允许重复名称</strong>；
 * JSON 规范并不禁止重复名称，只是不推荐。出现重复名称时，{@link #get(String)}、
 * {@link #set(String, JsonValue)}、{@link #remove(String)} 都只针对最后一个同名成员。
 * </p>
 * <p>
 * 可通过 {@link #get(String)} 按名称访问成员，通过 {@link #names()} 获取所有名称的列表。
 * 该类还支持按文档顺序遍历成员，既可以使用 {@link #iterator()}，也可以使用增强 for 循环：
 * </p>
 * <pre>
 * for (JsonMember member : jsonObject) {
 *     String name = member.name();
 *     JsonValue value = member.value();
 * }
 * </pre>
 * <p>
 * 尽管 JSON 对象在定义上是无序的，该类仍保留成员的插入顺序，使解析、遍历和输出都有可预测的顺序。
 * 内部用两个平行列表分别保存名称与值，并用一个 {@link HashIndexTable} 缓存名称到索引的映射，
 * 从而让常见情况下的查找接近 O(1)。
 * </p>
 * <p>
 * {@link #unmodifiableObject(JsonObject)} 返回随原对象变化的只读视图；
 * {@link #copyObject(JsonObject)} 则返回拥有独立列表的副本（值对象本身共享）。
 * </p>
 * <p>
 * 注意，该类<strong>不是线程安全的</strong>。如果多个线程并发访问同一个
 * <code>JsonObject</code> 实例，且其中至少有一个线程修改了对象内容，则必须在外部
 * 对该实例的访问进行同步。否则可能导致状态不一致。
 * </p>
 * <p>
 * 该类<strong>不供客户端继承</strong>。
 * </p>
 *
 * @author ApexSX
 */
public final class JsonObject implements JsonValue, Iterable<Map.Entry<String, JsonValue>> {
    /**
     * 返回指定 JsonObject 的独立副本。
     * <p>
     * 副本拥有自己的名称和值列表，后续修改互不影响；但值对象本身是共享引用，
     * 因此如果值是数组或对象，两个对象中的该值仍指向同一个可变容器。
     * </p>
     *
     * @param object 要复制的 JsonObject，不能为 {@code null}
     * @return 指定 JsonObject 的可修改副本
     * @throws NullPointerException 如果 {@code object} 为 {@code null}
     */
    public static JsonObject copyObject(JsonObject object) {
        return new JsonObject(object, false);
    }

    /**
     * 返回指定 JsonObject 的不可修改视图，可用于提供只读访问。
     * <p>
     * 返回的 JsonObject 由给定对象支撑，会反映其后续变化。
     * 任何修改该返回对象的操作都会抛出 <code>UnsupportedOperationException</code>。
     * 若需要不受原对象影响的副本，请使用 {@link #copyObject(JsonObject)}。
     * </p>
     *
     * @param object 要为其返回不可修改视图的 JsonObject，不能为 {@code null}
     * @return 指定 JsonObject 的不可修改视图
     * @throws NullPointerException 如果 {@code object} 为 {@code null}
     */
    public static JsonObject unmodifiableObject(JsonObject object) {
        return new JsonObject(object, true);
    }

    /**
     * 成员名称列表，顺序即文档顺序。
     */
    private final List<String> names;
    /**
     * 与 names 平行的值列表，names.get(i) 对应 values.get(i)。
     */
    private final List<JsonValue> values;
    /**
     * 名称到最新索引的哈希索引缓存，冲突时回退到线性查找。
     */
    private final HashIndexTable table;
    /**
     * 缓存的不可修改名称视图，首次调用 names() 时创建。
     */
    private List<String> unmodifiableNames;

    /**
     * 创建一个新的空 JsonObject。
     */
    public JsonObject() {
        names = new ArrayList<>();
        values = new ArrayList<>();
        table = new HashIndexTable();
    }

    /**
     * 只读视图复用原列表并复制哈希表；独立副本则复制列表并重建哈希表。
     */
    private JsonObject(JsonObject object, boolean unmodifiable) {
        if (object == null) {
            throw new NullPointerException("object is null");
        }
        if (unmodifiable) {
            names = Collections.unmodifiableList(object.names);
            values = Collections.unmodifiableList(object.values);
            unmodifiableNames = names;
            table = new HashIndexTable(object.table);
        } else {
            int size = object.size();
            // 预留少量余量，减少后续 add 时的扩容次数
            int initialCapacity = size + 8;
            names = new ArrayList<>(initialCapacity);
            names.addAll(object.names);
            values = new ArrayList<>(initialCapacity);
            values.addAll(object.values);
            table = new HashIndexTable(initialCapacity);
            for (int i = 0; i < size; i++) {
                table.add(names.get(i), i);
            }
        }
    }

    /**
     * 在对象末尾追加一个新成员，其名称为指定值，值为指定 <code>int</code> 的 JSON 表示。
     * 其它 add 重载行为相同，只是参数类型不同；它们都先把参数包装成
     * {@link JsonValue}，再调用 {@link #add(String, JsonValue)}。
     * <p>
     * 该方法<strong>不会阻止重复名称</strong>。如果传入的名称已存在，则会再追加一个同名成员。
     * 要替换已有成员，请改用 <code>set(name, value)</code>。不过，
     * <strong><em>add</em> 比 <em>set</em> 快得多</strong>（因为它不需要查找已有成员），
     * 因此在构建新对象时应优先使用 <em>add</em>。
     * </p>
     *
     * @param name  要添加的成员名称
     * @param value 要添加的成员值
     * @return 对象本身，以支持链式调用
     */
    public JsonObject add(String name, int value) {
        add(name, Json.value(value));
        return this;
    }

    /**
     * 在对象末尾追加一个新成员，其名称为指定值，值为指定 <code>long</code> 的 JSON 表示。
     * <p>
     * 该方法<strong>不会阻止重复名称</strong>。如果传入的名称已存在，则会再追加一个同名成员。
     * 要替换已有成员，请改用 <code>set(name, value)</code>。不过，
     * <strong><em>add</em> 比 <em>set</em> 快得多</strong>（因为它不需要查找已有成员），
     * 因此在构建新对象时应优先使用 <em>add</em>。
     * </p>
     *
     * @param name  要添加的成员名称
     * @param value 要添加的成员值
     * @return 对象本身，以支持链式调用
     */
    public JsonObject add(String name, long value) {
        add(name, Json.value(value));
        return this;
    }

    /**
     * 在对象末尾追加一个新成员，其名称为指定值，值为指定 <code>float</code> 的 JSON 表示。
     * <p>
     * 该方法<strong>不会阻止重复名称</strong>。如果传入的名称已存在，则会再追加一个同名成员。
     * 要替换已有成员，请改用 <code>set(name, value)</code>。不过，
     * <strong><em>add</em> 比 <em>set</em> 快得多</strong>（因为它不需要查找已有成员），
     * 因此在构建新对象时应优先使用 <em>add</em>。
     * </p>
     *
     * @param name  要添加的成员名称
     * @param value 要添加的成员值
     * @return 对象本身，以支持链式调用
     */
    public JsonObject add(String name, float value) {
        add(name, Json.value(value));
        return this;
    }

    /**
     * 在对象末尾追加一个新成员，其名称为指定值，值为指定 <code>double</code> 的 JSON 表示。
     * <p>
     * 该方法<strong>不会阻止重复名称</strong>。如果传入的名称已存在，则会再追加一个同名成员。
     * 要替换已有成员，请改用 <code>set(name, value)</code>。不过，
     * <strong><em>add</em> 比 <em>set</em> 快得多</strong>（因为它不需要查找已有成员），
     * 因此在构建新对象时应优先使用 <em>add</em>。
     * </p>
     *
     * @param name  要添加的成员名称
     * @param value 要添加的成员值
     * @return 对象本身，以支持链式调用
     */
    public JsonObject add(String name, double value) {
        add(name, Json.value(value));
        return this;
    }

    /**
     * 在对象末尾追加一个新成员，其名称为指定值，值为指定 <code>boolean</code> 的 JSON 表示。
     * <p>
     * 该方法<strong>不会阻止重复名称</strong>。如果传入的名称已存在，则会再追加一个同名成员。
     * 要替换已有成员，请改用 <code>set(name, value)</code>。不过，
     * <strong><em>add</em> 比 <em>set</em> 快得多</strong>（因为它不需要查找已有成员），
     * 因此在构建新对象时应优先使用 <em>add</em>。
     * </p>
     *
     * @param name  要添加的成员名称
     * @param value 要添加的成员值
     * @return 对象本身，以支持链式调用
     */
    public JsonObject add(String name, boolean value) {
        add(name, Json.value(value));
        return this;
    }

    /**
     * 在对象末尾追加一个新成员，其名称为指定值，值为指定字符串的 JSON 表示。
     * <p>
     * 该方法<strong>不会阻止重复名称</strong>。如果传入的名称已存在，则会再追加一个同名成员。
     * 要替换已有成员，请改用 <code>set(name, value)</code>。不过，
     * <strong><em>add</em> 比 <em>set</em> 快得多</strong>（因为它不需要查找已有成员），
     * 因此在构建新对象时应优先使用 <em>add</em>。
     * </p>
     *
     * @param name  要添加的成员名称
     * @param value 要添加的成员值
     * @return 对象本身，以支持链式调用
     */
    public JsonObject add(String name, String value) {
        add(name, Json.value(value));
        return this;
    }

    /**
     * 在对象末尾追加一个新成员，其名称和值均为指定值。
     * <p>
     * 该方法<strong>不会阻止重复名称</strong>。如果传入的名称已存在，则会再追加一个同名成员。
     * 要替换已有成员，请改用 <code>set(name, value)</code>。不过，
     * <strong><em>add</em> 比 <em>set</em> 快得多</strong>（因为它不需要查找已有成员），
     * 因此在构建新对象时应优先使用 <em>add</em>。
     * </p>
     *
     * @param name  要添加的成员名称，不能为 {@code null}
     * @param value 要添加的成员值，不能为 {@code null}
     * @return 对象本身，以支持链式调用
     * @throws NullPointerException 如果 {@code name} 或 {@code value} 为 {@code null}
     */
    public JsonObject add(String name, JsonValue value) {
        if (name == null) {
            throw new NullPointerException("name is null");
        }
        if (value == null) {
            throw new NullPointerException("value is null");
        }
        // 先更新哈希索引，使其指向新成员所在的末尾位置；重复名称会覆盖旧索引
        table.add(name, names.size());
        names.add(name);
        values.add(value);
        return this;
    }

    /**
     * 将指定名称的成员的值设置为给定 <code>int</code> 值的 JSON 表示。
     * 如果对象中不存在该名称的成员，则会在末尾添加新成员。
     * 如果存在多个同名成员，则只修改最后一个。
     * 其它 set 重载行为相同，都会先包装参数再调用 {@link #set(String, JsonValue)}。
     * <p>
     * 该方法应<strong>仅用于修改已有对象</strong>。若要向新对象填充成员，
     * 应优先使用 <code>add(name, value)</code>，它快得多（因为不需要查找已有成员）。
     * </p>
     *
     * @param name  要替换的成员名称
     * @param value 要设置到该成员的值
     * @return 对象本身，以支持链式调用
     */
    public JsonObject set(String name, int value) {
        set(name, Json.value(value));
        return this;
    }

    /**
     * 将指定名称的成员的值设置为给定 <code>long</code> 值的 JSON 表示。
     * 如果对象中不存在该名称的成员，则会在末尾添加新成员。
     * 如果存在多个同名成员，则只修改最后一个。
     * <p>
     * 该方法应<strong>仅用于修改已有对象</strong>。若要向新对象填充成员，
     * 应优先使用 <code>add(name, value)</code>，它快得多（因为不需要查找已有成员）。
     * </p>
     *
     * @param name  要替换的成员名称
     * @param value 要设置到该成员的值
     * @return 对象本身，以支持链式调用
     */
    public JsonObject set(String name, long value) {
        set(name, Json.value(value));
        return this;
    }

    /**
     * 将指定名称的成员的值设置为给定 <code>float</code> 值的 JSON 表示。
     * 如果对象中不存在该名称的成员，则会在末尾添加新成员。
     * 如果存在多个同名成员，则只修改最后一个。
     * <p>
     * 该方法应<strong>仅用于修改已有对象</strong>。若要向新对象填充成员，
     * 应优先使用 <code>add(name, value)</code>，它快得多（因为不需要查找已有成员）。
     * </p>
     *
     * @param name  要添加的成员名称
     * @param value 要添加的成员值
     * @return 对象本身，以支持链式调用
     */
    public JsonObject set(String name, float value) {
        set(name, Json.value(value));
        return this;
    }

    /**
     * 将指定名称的成员的值设置为给定 <code>double</code> 值的 JSON 表示。
     * 如果对象中不存在该名称的成员，则会在末尾添加新成员。
     * 如果存在多个同名成员，则只修改最后一个。
     * <p>
     * 该方法应<strong>仅用于修改已有对象</strong>。若要向新对象填充成员，
     * 应优先使用 <code>add(name, value)</code>，它快得多（因为不需要查找已有成员）。
     * </p>
     *
     * @param name  要添加的成员名称
     * @param value 要添加的成员值
     * @return 对象本身，以支持链式调用
     */
    public JsonObject set(String name, double value) {
        set(name, Json.value(value));
        return this;
    }

    /**
     * 将指定名称的成员的值设置为给定 <code>boolean</code> 值的 JSON 表示。
     * 如果对象中不存在该名称的成员，则会在末尾添加新成员。
     * 如果存在多个同名成员，则只修改最后一个。
     * <p>
     * 该方法应<strong>仅用于修改已有对象</strong>。若要向新对象填充成员，
     * 应优先使用 <code>add(name, value)</code>，它快得多（因为不需要查找已有成员）。
     * </p>
     *
     * @param name  要添加的成员名称
     * @param value 要添加的成员值
     * @return 对象本身，以支持链式调用
     */
    public JsonObject set(String name, boolean value) {
        set(name, Json.value(value));
        return this;
    }

    /**
     * 将指定名称的成员的值设置为给定字符串的 JSON 表示。
     * 如果对象中不存在该名称的成员，则会在末尾添加新成员。
     * 如果存在多个同名成员，则只修改最后一个。
     * <p>
     * 该方法应<strong>仅用于修改已有对象</strong>。若要向新对象填充成员，
     * 应优先使用 <code>add(name, value)</code>，它快得多（因为不需要查找已有成员）。
     * </p>
     *
     * @param name  要添加的成员名称
     * @param value 要添加的成员值
     * @return 对象本身，以支持链式调用
     */
    public JsonObject set(String name, String value) {
        set(name, Json.value(value));
        return this;
    }

    /**
     * 将指定名称的成员的值设置为给定的 JSON 值。
     * 如果对象中不存在该名称的成员，则会在末尾添加新成员。
     * 如果存在多个同名成员，则只修改最后一个。
     * <p>
     * 该方法应<strong>仅用于修改已有对象</strong>。若要向新对象填充成员，
     * 应优先使用 <code>add(name, value)</code>，它快得多（因为不需要查找已有成员）。
     * </p>
     *
     * @param name  要设置的成员名称，不能为 {@code null}
     * @param value 要设置的成员值，不能为 {@code null}
     * @return 对象本身，以支持链式调用
     * @throws NullPointerException 如果 {@code name} 或 {@code value} 为 {@code null}
     */
    public JsonObject set(String name, JsonValue value) {
        if (name == null) {
            throw new NullPointerException("name is null");
        }
        if (value == null) {
            throw new NullPointerException("value is null");
        }
        int index = indexOf(name);
        if (index != -1) {
            // 找到同名成员：只替换值，名称和顺序保持不变
            values.set(index, value);
        } else {
            // 不存在同名成员：退化为追加，并同步更新哈希索引
            table.add(name, names.size());
            names.add(name);
            values.add(value);
        }
        return this;
    }

    /**
     * 从对象中移除指定名称的成员。如果存在多个同名成员，则只移除最后一个。
     * 如果不存在该名称的成员，则对象保持不变。
     *
     * @param name 要移除的成员名称，不能为 {@code null}
     * @return 对象本身，以支持链式调用
     * @throws NullPointerException 如果 {@code name} 为 {@code null}
     */
    public JsonObject remove(String name) {
        if (name == null) {
            throw new NullPointerException("name is null");
        }
        int index = indexOf(name);
        if (index != -1) {
            // 哈希表中大于该索引的项都要前移一位，索引等于该项的要清空
            table.remove(index);
            names.remove(index);
            values.remove(index);
        }
        return this;
    }

    /**
     * 将指定对象中的所有成员复制到本对象中。按来源对象的文档顺序逐个调用 set：
     * 同名的成员会被替换（保留本对象中的位置），新名称则追加到末尾。
     *
     * @param object 要合并的对象，不能为 {@code null}
     * @return 对象本身，以支持链式调用
     * @throws NullPointerException 如果 {@code object} 为 {@code null}
     */
    public JsonObject merge(JsonObject object) {
        if (object == null) {
            throw new NullPointerException("object is null");
        }
        for (Map.Entry<String, JsonValue> member : object) {
            // 复用 set 的查找/追加逻辑，从而保持哈希索引一致
            this.set(member.getKey(), member.getValue());
        }
        return this;
    }

    /**
     * 返回对象中指定名称成员的值。如果存在多个同名成员，则返回最后一个。
     * 其它 {@code getXxx(name, defaultValue)} 方法都先调用该方法，
     * 再对结果做类型转换；成员不存在时返回各自的默认值。
     *
     * @param name 要返回其值的成员名称，不能为 {@code null}
     * @return 指定名称的最后一个成员的值；不存在该名称时返回 {@code null}
     * @throws NullPointerException 如果 {@code name} 为 {@code null}
     */
    public JsonValue get(String name) {
        if (name == null) {
            throw new NullPointerException("name is null");
        }
        int index = indexOf(name);
        // 未找到时返回 null，调用方可用它区分“不存在”和“值为 JSON null”
        return index != -1 ? values.get(index) : null;
    }

    /**
     * 返回对象中指定名称成员的 <code>int</code> 值。如果对象不包含该名称的成员，
     * 则返回给定的默认值。如果存在多个同名成员，则取最后一个。
     * 如果该成员的值不是 JSON 数字，或无法解释为 Java <code>int</code>，则抛出异常。
     * 其余类型化 get 方法与此完全一致，只是调用不同的 asXxx 转换方法。
     *
     * @param name         要返回其值的成员名称
     * @param defaultValue 当请求的成员不存在时返回的默认值
     * @return 指定名称的最后一个成员的值；如果对象不包含该名称的成员，则返回给定的默认值
     */
    public int getInt(String name, int defaultValue) {
        JsonValue value = get(name);
        // 注意：只有“成员不存在”才使用默认值；类型不匹配时由 asInt 抛异常
        return value != null ? value.asInt() : defaultValue;
    }

    /**
     * 返回对象中指定名称成员的 <code>long</code> 值。如果对象不包含该名称的成员，
     * 则返回给定的默认值。如果存在多个同名成员，则取最后一个。
     * 如果该成员的值不是 JSON 数字，或无法解释为 Java <code>long</code>，则抛出异常。
     *
     * @param name         要返回其值的成员名称
     * @param defaultValue 当请求的成员不存在时返回的默认值
     * @return 指定名称的最后一个成员的值；如果对象不包含该名称的成员，则返回给定的默认值
     */
    public long getLong(String name, long defaultValue) {
        JsonValue value = get(name);
        return value != null ? value.asLong() : defaultValue;
    }

    /**
     * 返回对象中指定名称成员的 <code>float</code> 值。如果对象不包含该名称的成员，
     * 则返回给定的默认值。如果存在多个同名成员，则取最后一个。
     * 如果该成员的值不是 JSON 数字，或无法解释为 Java <code>float</code>，则抛出异常。
     *
     * @param name         要返回其值的成员名称
     * @param defaultValue 当请求的成员不存在时返回的默认值
     * @return 指定名称的最后一个成员的值；如果对象不包含该名称的成员，则返回给定的默认值
     */
    public float getFloat(String name, float defaultValue) {
        JsonValue value = get(name);
        return value != null ? value.asFloat() : defaultValue;
    }

    /**
     * 返回对象中指定名称成员的 <code>double</code> 值。如果对象不包含该名称的成员，
     * 则返回给定的默认值。如果存在多个同名成员，则取最后一个。
     * 如果该成员的值不是 JSON 数字，或无法解释为 Java <code>double</code>，则抛出异常。
     *
     * @param name         要返回其值的成员名称
     * @param defaultValue 当请求的成员不存在时返回的默认值
     * @return 指定名称的最后一个成员的值；如果对象不包含该名称的成员，则返回给定的默认值
     */
    public double getDouble(String name, double defaultValue) {
        JsonValue value = get(name);
        return value != null ? value.asDouble() : defaultValue;
    }

    /**
     * 返回对象中指定名称成员的 <code>boolean</code> 值。如果对象不包含该名称的成员，
     * 则返回给定的默认值。如果存在多个同名成员，则取最后一个。
     * 如果该成员的值不是 JSON 的 <code>true</code> 或 <code>false</code>，则抛出异常。
     *
     * @param name         要返回其值的成员名称
     * @param defaultValue 当请求的成员不存在时返回的默认值
     * @return 指定名称的最后一个成员的值；如果对象不包含该名称的成员，则返回给定的默认值
     */
    public boolean getBoolean(String name, boolean defaultValue) {
        JsonValue value = get(name);
        return value != null ? value.asBoolean() : defaultValue;
    }

    /**
     * 返回对象中指定名称成员的 <code>String</code> 值。如果对象不包含该名称的成员，
     * 则返回给定的默认值。如果存在多个同名成员，则取最后一个。
     * 如果该成员的值不是 JSON 字符串，则抛出异常。
     *
     * @param name         要返回其值的成员名称
     * @param defaultValue 当请求的成员不存在时返回的默认值
     * @return 指定名称的最后一个成员的值；如果对象不包含该名称的成员，则返回给定的默认值
     */
    public String getString(String name, String defaultValue) {
        JsonValue value = get(name);
        return value != null ? value.asString() : defaultValue;
    }

    /**
     * 返回对象中的成员个数（名称/值对的数量）。
     */
    public int size() {
        return names.size();
    }

    /**
     * 判断对象是否不包含任何成员。
     */
    public boolean isEmpty() {
        return names.isEmpty();
    }

    /**
     * 按文档顺序返回对象中所有名称的列表。返回的列表由该对象支撑，会反映其后续变化，
     * 但不能用于修改对象。任何修改该列表的操作都会抛出异常。
     *
     * @return 包含对象中所有名称的不可修改列表
     */
    public List<String> names() {
        List<String> view = unmodifiableNames;
        if (view == null) {
            // 不可修改视图只创建一次，之后始终复用
            view = Collections.unmodifiableList(names);
            unmodifiableNames = view;
        }
        return view;
    }

    /**
     * 按文档顺序返回遍历对象中所有成员的迭代器。该迭代器不支持 remove 操作。
     * 每个元素都是一个不可变的 {@code Map.Entry<String, JsonValue>}，成对给出名称和值。
     *
     * @return 遍历对象中所有成员的迭代器
     */
    public Iterator<Map.Entry<String, JsonValue>> iterator() {
        final Iterator<String> namesIterator = names.iterator();
        final Iterator<JsonValue> valuesIterator = values.iterator();
        return new Iterator<>() {
            public boolean hasNext() {
                return namesIterator.hasNext();
            }

            public Map.Entry<String, JsonValue> next() {
                // 两个列表始终平行，因此可以从相同位置各取一个元素配对
                String name = namesIterator.next();
                JsonValue value = valuesIterator.next();
                return Map.entry(name, value);
            }
        };
    }

    /**
     * 该值始终是 JSON 对象。
     */
    @Override
    public boolean isObject() {
        return true;
    }

    /**
     * 返回自身，对象类型无需转换。
     */
    @Override
    public JsonObject asObject() {
        return this;
    }

    @Override
    public void write(JsonPrinter writer) throws IOException {
        writer.writeObjectOpen();
        for (int i = 0, size = names.size(); i < size; i++) {
            if (i > 0) {
                // 第一个成员之前不需要逗号分隔符
                writer.writeObjectSeparator();
            }
            writer.writeMemberName(names.get(i));
            writer.writeMemberSeparator();
            // 递归写出成员值，数组/对象会由各自的 write 方法处理
            values.get(i).write(writer);
        }
        writer.writeObjectClose();
    }

    /**
     * 与 equals 保持一致：同时考虑名称和值列表，且顺序敏感。
     */
    @Override
    public int hashCode() {
        int result = 1;
        result = 31 * result + names.hashCode();
        result = 31 * result + values.hashCode();
        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        JsonObject other = (JsonObject) obj;
        return names.equals(other.names) && values.equals(other.values);
    }

    /**
     * 查找名称对应的最后一个成员索引。
     * 先查哈希缓存；缓存命中后还要用 equals 复核，防止哈希冲突导致误判。
     * 未命中或冲突时退化为从后往前线性查找，以便正确处理重复名称。
     */
    int indexOf(String name) {
        int index = table.get(name);
        if (index != -1 && name.equals(names.get(index))) {
            return index;
        }
        return names.lastIndexOf(name);
    }

    /**
     * 名称到索引的紧凑哈希表。
     * <p>
     * 每个槽位只有一个 {@code byte}：存的是“索引 + 1”，0 表示空槽，
     * 因此最多缓存前 254 个成员（索引 254 及以上会被丢弃，查找时回退到线性扫描）。
     * 删除成员时需要调整所有更大的索引，使缓存保持有效。
     * </p>
     */
    private static class HashIndexTable {
        /**
         * 槽位数组，长度始终是 2 的幂。
         */
        private final byte[] hashTable;

        HashIndexTable() {
            this(32);
        }

        HashIndexTable(int expectedSize) {
            if (expectedSize < 0) {
                throw new IllegalArgumentException("expectedSize must not be negative");
            }
            // 取不小于 expectedSize 的最小 2 的幂，且下限为 4
            int tableSize = Integer.highestOneBit(Math.min(Math.max(4, expectedSize), 1 << 30) - 1) << 1;
            hashTable = new byte[tableSize];
        }

        /**
         * 复制已有哈希表，用于创建只读视图。
         */
        HashIndexTable(HashIndexTable original) {
            if (original == null) {
                throw new NullPointerException("original is null");
            }
            hashTable = new byte[original.hashTable.length];
            System.arraycopy(original.hashTable, 0, hashTable, 0, hashTable.length);
        }

        /**
         * 记录名称当前对应的索引；索引过大时留空，让查找回退到线性扫描。
         */
        void add(String name, int index) {
            int slot = hashSlotFor(name);
            if (index < 0xff) {
                // 索引加 1 存储，0 表示空槽位
                hashTable[slot] = (byte) (index + 1);
            } else {
                hashTable[slot] = 0;
            }
        }

        /**
         * 删除索引后，清空对应槽位并把所有更大的索引前移一位。
         */
        void remove(int index) {
            for (int i = 0; i < hashTable.length; i++) {
                if (hashTable[i] == index + 1) {
                    hashTable[i] = 0;
                } else if (hashTable[i] > index + 1) {
                    hashTable[i]--;
                }
            }
        }

        /**
         * 返回缓存的索引；空槽位返回 -1。调用方需自行复核名称是否匹配。
         */
        int get(String name) {
            int slot = hashSlotFor(name);
            // 取出后减 1，0 表示空槽位
            return (hashTable[slot] & 0xff) - 1;
        }

        /**
         * 用 hashCode 的低位定位槽位；表长为 2 的幂，等价于取模但更快。
         */
        private int hashSlotFor(String element) {
            return element.hashCode() & hashTable.length - 1;
        }
    }
}
