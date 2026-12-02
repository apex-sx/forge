/*
 * Copyright (c) 2026 版权所有。
 *
 * 未经版权所有者事先书面许可，任何人不得以任何方式复制、传播、修改本文件及相关代码。
 * 本代码按"现状"提供，不提供任何明示或暗示的担保，包括但不限于适销性、特定用途适用性的保证。
 * 在法律允许范围内，版权方不对因使用本代码产生的任何损失承担责任。
 *
 * @author ApexSX
 */
package forge.core.json;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.text.ParseException;
import java.util.Arrays;

/**
 * json API 的入口工具类，提供两组能力：把 JSON 文本解析为 {@link JsonValue} 树，
 * 以及用静态工厂方法构造待序列化的 JSON 值。
 * <p>
 * <strong>解析</strong>使用 {@link #parse(String)} 或 {@link #parse(Reader)}：
 * </p>
 * <pre>
 * JsonObject object = Json.parse(string).asObject();
 * JsonValue first = Json.parse(new StringReader(string));
 * </pre>
 * <p>
 * <strong>构造</strong>使用 {@link #value(int)} 等 value 重载、{@link #array()} 和
 * {@link #object()}。生成的容器支持链式调用，下面的片段会得到
 * <em>{"foo":23,"bar":true}</em>：
 * </p>
 * <pre>
 * String string = Json.object().add("foo", 23).add("bar", true).toJsonString();
 * </pre>
 * <p>
 * 要从已有的 Java 数组创建 JSON 数组，可使用带可变参数的 <code>array()</code> 方法：
 * </p>
 * <pre>
 * String[] names = ...
 * JsonArray array = Json.array(names);
 * </pre>
 * <p>
 * 设计要点：标量值（字符串、数字、字面量）的实现不可变，数组和对象容器可变；
 * 数字以原始文本形式保存，因此 {@code 1.50} 不会被改写成 {@code 1.5}；
 * {@code -128}～{@code 127} 之间的 int 值使用缓存实例以减少分配；
 * 每次调用 {@code array()} / {@code object()} 都会新建容器，调用方可自由修改。
 * </p>
 * <p>
 * 本类只有静态成员，私有构造方法禁止实例化。
 * </p>
 *
 * @author ApexSX
 */
public final class Json {
    /**
     * 需要缓存的最小 int 值。
     */
    private static final int INT_CACHE_LOW = -128;
    /**
     * 需要缓存的最大 int 值。
     */
    private static final int INT_CACHE_HIGH = 127;
    /**
     * 小整数共享实例数组，下标等于“数值 - INT_CACHE_LOW”。
     */
    private static final JsonValue[] INT_CACHE = new JsonValue[INT_CACHE_HIGH - INT_CACHE_LOW + 1];

    static {
        // 预生成所有缓存值，避免 value(int) 每次调用时判断和创建
        for (int i = INT_CACHE_LOW; i <= INT_CACHE_HIGH; i++) {
            INT_CACHE[i - INT_CACHE_LOW] = new JsonNumber(Integer.toString(i));
        }
    }

    /**
     * 创建一个新的空 JsonArray，等价于 {@code new JsonArray()}。
     * 每次调用都返回独立实例，可以随后用 {@link JsonArray#add(int)} 等方法追加元素。
     *
     * @return 新的空 JSON 数组
     */
    public static JsonArray array() {
        return new JsonArray();
    }

    /**
     * 创建一个新的 JsonArray，其中包含给定 <code>int</code> 值的 JSON 表示。
     * 例如 {@code Json.array(1, 2, 3).toJsonString()} 得到 {@code [1,2,3]}。
     * 其余基本类型重载的行为与此相同，区别仅在于元素类型。
     *
     * @param values 要加入新 JSON 数组的值；传入 {@code null} 数组会抛异常，
     *               但数组元素为 {@code null} 时（仅 String 重载）会得到 JSON null
     * @return 包含给定值的新 JSON 数组
     * @throws NullPointerException 如果 {@code values} 数组本身为 {@code null}
     */
    public static JsonArray array(int... values) {
        if (values == null) {
            throw new NullPointerException("values is null");
        }
        JsonArray array = new JsonArray();
        for (int value : values) {
            array.add(value);
        }
        return array;
    }

    /**
     * 创建一个新的 JsonArray，其中包含给定 <code>long</code> 值的 JSON 表示。
     *
     * @param values 要加入新 JSON 数组的值
     * @return 包含给定值的新 JSON 数组
     * @throws NullPointerException 如果 {@code values} 数组本身为 {@code null}
     */
    public static JsonArray array(long... values) {
        if (values == null) {
            throw new NullPointerException("values is null");
        }
        JsonArray array = new JsonArray();
        for (long value : values) {
            array.add(value);
        }
        return array;
    }

    /**
     * 创建一个新的 JsonArray，其中包含给定 <code>float</code> 值的 JSON 表示。
     *
     * @param values 要加入新 JSON 数组的值
     * @return 包含给定值的新 JSON 数组
     * @throws NullPointerException 如果 {@code values} 数组本身为 {@code null}
     */
    public static JsonArray array(float... values) {
        if (values == null) {
            throw new NullPointerException("values is null");
        }
        JsonArray array = new JsonArray();
        for (float value : values) {
            array.add(value);
        }
        return array;
    }

    /**
     * 创建一个新的 JsonArray，其中包含给定 <code>double</code> 值的 JSON 表示。
     *
     * @param values 要加入新 JSON 数组的值
     * @return 包含给定值的新 JSON 数组
     * @throws NullPointerException 如果 {@code values} 数组本身为 {@code null}
     */
    public static JsonArray array(double... values) {
        if (values == null) {
            throw new NullPointerException("values is null");
        }
        JsonArray array = new JsonArray();
        for (double value : values) {
            array.add(value);
        }
        return array;
    }

    /**
     * 创建一个新的 JsonArray，其中包含给定 <code>boolean</code> 值的 JSON 表示。
     *
     * @param values 要加入新 JSON 数组的值
     * @return 包含给定值的新 JSON 数组
     * @throws NullPointerException 如果 {@code values} 数组本身为 {@code null}
     */
    public static JsonArray array(boolean... values) {
        if (values == null) {
            throw new NullPointerException("values is null");
        }
        JsonArray array = new JsonArray();
        for (boolean value : values) {
            array.add(value);
        }
        return array;
    }

    /**
     * 创建一个新的 JsonArray，其中包含给定字符串的 JSON 表示。
     * 数组中的 {@code null} 元素会被 {@link #value(String)} 转成 JSON null，
     * 而不是作为 Java {@code null} 存入容器。
     *
     * @param values 要加入新 JSON 数组的字符串
     * @return 包含给定字符串的新 JSON 数组
     * @throws NullPointerException 如果 {@code values} 数组本身为 {@code null}
     */
    public static JsonArray array(String... values) {
        if (values == null) {
            throw new NullPointerException("values is null");
        }
        JsonArray array = new JsonArray();
        for (String value : values) {
            array.add(value);
        }
        return array;
    }

    /**
     * 让每个值独占一行，并使用指定数量的空格进行缩进。
     * 例如缩进数为 2 时，对象成员会写成：
     *
     * <pre>
     * {
     *   "name": "Apex"
     * }
     * </pre>
     *
     * @param writer 要写入的写入器
     * @param number 每层缩进使用的空格数，必须大于或等于 0
     * @return 使用空格缩进的换行模式 JsonWriter 实例
     * @throws IllegalArgumentException 如果 {@code number} 为负数
     */
    public static JsonPrinter indentWithSpaces(Writer writer, int number) {
        if (number < 0) {
            throw new IllegalArgumentException("number is negative");
        }
        // number 为 0 时得到空数组，仍会换行但不产生缩进空格
        char[] chars = new char[number];
        Arrays.fill(chars, ' ');
        return new JsonPrinter(writer, chars, true);
    }

    /**
     * 让每个值独占一行，并使用制表符（<code>\t</code>）进行缩进。
     * 行为与 {@link #indentWithSpaces(Writer, int)} 相同，只是缩进字符换成了制表符。
     *
     * @param writer 要写入的写入器
     * @param number 每层缩进使用的制表符个数，必须大于或等于 0
     * @return 使用制表符缩进的换行模式 JsonWriter 实例
     * @throws IllegalArgumentException 如果 {@code number} 为负数
     */
    public static JsonPrinter indentWithTabs(Writer writer, int number) {
        if (number < 0) {
            throw new IllegalArgumentException("number is negative");
        }
        char[] chars = new char[number];
        Arrays.fill(chars, '\t');
        return new JsonPrinter(writer, chars, true);
    }

    /**
     * 创建一个新的空 JsonObject，等价于 {@code new JsonObject()}。
     * 每次调用都返回独立实例，可用 {@code add(name, value)} 链式填充成员。
     *
     * @return 新的空 JSON 对象
     */
    public static JsonObject object() {
        return new JsonObject();
    }

    /**
     * 将给定的输入字符串解析为 JSON。输入中必须包含一个合法的 JSON 值，两端可以有空白字符。
     * <p>
     * 内部创建一个 {@link DefaultJsonProcessor} 并把解析事件交给它，从而构建出完整的树；
     * 数字保留输入中的原始文本，成员顺序与输入顺序一致。
     * </p>
     *
     * @param string 输入字符串，必须是合法的 JSON，不能为 {@code null}
     * @return 表示解析结果的 JSON 值
     * @throws NullPointerException 如果 {@code string} 为 {@code null}
     * @throws ParseException       如果输入不是合法的 JSON
     */
    public static JsonValue parse(String string) throws ParseException {
        if (string == null) {
            throw new NullPointerException("string is null");
        }
        DefaultJsonProcessor handler = new DefaultJsonProcessor();
        JsonParser.of(handler).parse(string);
        // 解析器保证成功返回时至少触发过一个 end* 事件，因此 value 不为 null
        return handler.getValue();
    }

    /**
     * 从给定读取器中读取全部输入并解析为 JSON。输入中必须包含一个合法的 JSON 值，两端可以有空白字符。
     * <p>
     * 字符以块为单位读入默认大小的输入缓冲区，因此再包裹一层
     * <code>BufferedReader</code> 通常不会提升读取性能。解析器不会关闭读取器，
     * 关闭义务仍在调用方。
     * </p>
     *
     * @param reader 用于读取 JSON 值的读取器，不能为 {@code null}
     * @return 表示解析结果的 JSON 值
     * @throws IOException          如果读取器发生 I/O 错误
     * @throws NullPointerException 如果 {@code reader} 为 {@code null}
     * @throws ParseException       如果输入不是合法的 JSON
     */
    public static JsonValue parse(Reader reader) throws IOException, ParseException {
        if (reader == null) {
            throw new NullPointerException("reader is null");
        }
        DefaultJsonProcessor handler = new DefaultJsonProcessor();
        JsonParser.of(handler).parse(reader);
        return handler.getValue();
    }

    /**
     * 不换行，但仍然在成员和值之间插入空白字符，例如
     * {@code {"name": "Apex", "age": 23}}。
     *
     * @param writer 要写入的写入器
     * @return 单行模式的 JsonWriter 实例
     */
    public static JsonPrinter singleLine(Writer writer) {
        return new JsonPrinter(writer, null, true);
    }

    /**
     * 返回一个表示空 JSON 值的 JsonValue 实例。
     *
     * @return 表示空 JSON 值的 JsonValue 实例
     */
    public static JsonValue empty() {
        return JsonLiteral.NULL;
    }

    /**
     * 返回一个表示给定 <code>int</code> 值的 JsonValue 实例。
     * 位于 {@value #INT_CACHE_LOW}～{@value #INT_CACHE_HIGH} 之间的值直接返回缓存实例，
     * 因此 {@code Json.value(1) == Json.value(1)} 成立；超出范围时才新建实例。
     *
     * @param value 要转换为 JSON 表示的值
     * @return 表示给定值的 JSON 数字值
     */
    public static JsonValue value(int value) {
        if (value >= INT_CACHE_LOW && value <= INT_CACHE_HIGH) {
            return INT_CACHE[value - INT_CACHE_LOW];
        }
        return new JsonNumber(Integer.toString(value, 10));
    }

    /**
     * 返回一个表示给定 <code>long</code> 值的 JsonValue 实例。
     * long 值不进入小整数缓存；数字文本按十进制生成。
     *
     * @param value 要转换为 JSON 表示的值
     * @return 表示给定值的 JSON 数字值
     */
    public static JsonValue value(long value) {
        return new JsonNumber(Long.toString(value, 10));
    }

    /**
     * 返回一个表示给定 <code>float</code> 值的 JsonValue 实例。
     * 无穷大和 NaN 不是合法 JSON 数字，会被拒绝；整数浮点数会去掉末尾的 {@code .0}。
     *
     * @param value 要转换为 JSON 表示的值
     * @return 表示给定值的 JSON 数字值
     * @throws IllegalArgumentException 如果值为 NaN 或无穷大
     */
    public static JsonValue value(float value) {
        if (Float.isInfinite(value) || Float.isNaN(value)) {
            throw new IllegalArgumentException("Infinite and NaN values not permitted in JSON");
        }
        return new JsonNumber(cutOffPointZero(Float.toString(value)));
    }

    /**
     * 返回一个表示给定 <code>double</code> 值的 JsonValue 实例。
     * 行为与 {@link #value(float)} 相同，但使用 double 的十进制表示。
     *
     * @param value 要转换为 JSON 表示的值
     * @return 表示给定值的 JSON 数字值
     * @throws IllegalArgumentException 如果值为 NaN 或无穷大
     */
    public static JsonValue value(double value) {
        if (Double.isInfinite(value) || Double.isNaN(value)) {
            throw new IllegalArgumentException("Infinite and NaN values not permitted in JSON");
        }
        return new JsonNumber(cutOffPointZero(Double.toString(value)));
    }

    /**
     * 返回一个表示给定字符串的 JsonValue 实例。
     * {@code null} 会被转换成共享的 JSON null 字面量，因此可以用它安全地表示可选值。
     *
     * @param value 要转换为 JSON 表示的字符串，可以为 {@code null}
     * @return JSON 字符串值，或表示 null 的 JSON 字面量
     */
    public static JsonValue value(String value) {
        return value == null ? JsonLiteral.NULL : new JsonString(value);
    }

    /**
     * 返回一个表示给定 <code>boolean</code> 值的 JsonValue 实例。
     * 两个布尔字面量都是共享的枚举常量。
     *
     * @param value 要转换为 JSON 表示的值
     * @return {@link JsonLiteral#TRUE} 或 {@link JsonLiteral#FALSE}
     */
    public static JsonValue value(boolean value) {
        return value ? JsonLiteral.TRUE : JsonLiteral.FALSE;
    }

    /**
     * 把 {@code 2.0} 这类文本裁成 {@code 2}，其它文本原样返回。
     */
    private static String cutOffPointZero(String value) {
        if (value.endsWith(".0")) {
            return value.substring(0, value.length() - 2);
        }
        return value;
    }

    /**
     * 工具类不允许实例化。
     */
    private Json() {
        // 不允许实例化
    }

    /**
     * 默认的事件处理器：用 {@link #value} 保存“最近解析完成的那个值”。
     * 标量值的 end 事件直接把结果写入 value；容器的 end 事件把已构建好的容器写入 value。
     * 子元素的 end 事件随后被父容器的 endXxxValue 事件消费，从而逐层向上组装整棵树。
     */
    private static class DefaultJsonProcessor extends JsonProcessor<JsonArray, JsonObject> {
        /**
         * 最近完成解析的值；子节点结束时会被父节点取走。
         */
        protected JsonValue value;

        @Override
        public void endNull() {
            value = JsonLiteral.NULL;
        }

        @Override
        public void endBoolean(boolean bool) {
            value = bool ? JsonLiteral.TRUE : JsonLiteral.FALSE;
        }

        @Override
        public void endString(String string) {
            value = new JsonString(string);
        }

        @Override
        public void endNumber(String string) {
            // 保留数字文本，不做数值转换
            value = new JsonNumber(string);
        }

        @Override
        public JsonArray startArray() {
            // 返回的数组对象会作为参数传给该数组的所有后续事件
            return new JsonArray();
        }

        @Override
        public void endArray(JsonArray array) {
            value = array;
        }

        @Override
        public void endArrayValue(JsonArray array) {
            // 此时 value 是刚结束的元素，把它收入当前数组
            array.add(value);
        }

        @Override
        public JsonObject startObject() {
            return new JsonObject();
        }

        @Override
        public void endObject(JsonObject object) {
            value = object;
        }

        @Override
        public void endObjectValue(JsonObject object, String name) {
            // name 由 endObjectName 事件之前的成员名解析得到，value 是刚结束的成员值
            object.add(name, value);
        }

        /**
         * 返回解析完成后根节点的值。
         */
        JsonValue getValue() {
            return value;
        }
    }

    /**
     * JSON 字符串值。record 自动生成访问器、hashCode 和 toString；
     * 这里显式重写 equals，用 {@code getClass()} 做严格类型判断并按字符串内容比较。
     */
    private record JsonString(String string) implements JsonValue {
        private JsonString {
            if (string == null) {
                throw new NullPointerException("string is null");
            }
        }

        @Override
        public boolean isString() {
            return true;
        }

        @Override
        public String asString() {
            return string;
        }

        @Override
        public void write(JsonPrinter writer) throws IOException {
            writer.writeString(string);
        }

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
            JsonString other = (JsonString) object;
            return string.equals(other.string);
        }
    }

    /**
     * JSON 数字值。内部只保存原始数字文本，按需转换为 Java 数值类型。
     * 这样可以避免 {@code 1.50} 被解析成 {@code 1.5} 后丢失文本信息。
     */
    private record JsonNumber(String string) implements JsonValue {
        JsonNumber {
            if (string == null) {
                throw new NullPointerException("string is null");
            }
        }

        @Override
        public boolean isNumber() {
            return true;
        }

        /**
         * 按十进制把原始文本解析为 int；文本超出范围或含小数时抛出异常。
         */
        @Override
        public int asInt() {
            return Integer.parseInt(string, 10);
        }

        /**
         * 按十进制把原始文本解析为 long。
         */
        @Override
        public long asLong() {
            return Long.parseLong(string, 10);
        }

        /**
         * 按 Java 浮点规则解析原始文本，可能得到近似值。
         */
        @Override
        public float asFloat() {
            return Float.parseFloat(string);
        }

        /**
         * 按 Java 双精度规则解析原始文本，可能得到近似值。
         */
        @Override
        public double asDouble() {
            return Double.parseDouble(string);
        }

        @Override
        public void write(JsonPrinter writer) throws IOException {
            // 直接写出原始文本，不做任何格式化
            writer.writeNumber(string);
        }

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
            JsonNumber other = (JsonNumber) object;
            return string.equals(other.string);
        }

        @Override
        public String toString() {
            return string;
        }
    }

    /**
     * 表示 JSON 字面量 null、true、false 的枚举。
     * 三个常量在整个库中共享，因此 {@link Json#value(boolean)} 和
     * {@link Json#value(String)} 返回的都是同一个实例。
     */
    private enum JsonLiteral implements JsonValue {
        /**
         * JSON null 字面量。
         */
        NULL("null"),
        /**
         * JSON true 字面量。
         */
        TRUE("true"),
        /**
         * JSON false 字面量。
         */
        FALSE("false");
        /**
         * 该字面量的 JSON 文本形式，同时用于 toString 和直接写出。
         */
        private final String value;

        JsonLiteral(String value) {
            this.value = value;
        }

        @Override
        public String toString() {
            return value;
        }

        @Override
        public boolean isBoolean() {
            return this == TRUE || this == FALSE;
        }

        @Override
        public boolean isTrue() {
            return this == TRUE;
        }

        @Override
        public boolean isFalse() {
            return this == FALSE;
        }

        @Override
        public boolean isNull() {
            return this == NULL;
        }

        @Override
        public boolean asBoolean() {
            if (this == NULL) {
                throw new UnsupportedOperationException("Not a boolean: " + this);
            }
            return this == TRUE;
        }

        @Override
        public void write(JsonPrinter writer) throws IOException {
            writer.writeLiteral(value);
        }
    }
}
