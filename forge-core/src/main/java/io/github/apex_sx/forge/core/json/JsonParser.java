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
import java.io.Reader;
import java.text.ParseException;
import java.util.Objects;

/**
 * JSON 文本的流式解析器。解析器自身不构建任何数据结构，而是把解析过程中发生的
 * 所有事件（如 {@link JsonProcessor#startObject()}、{@link JsonProcessor#endString(String)}）
 * 按顺序报告给创建解析器时传入的 {@link JsonProcessor}。
 * <p>
 * 字符输入由两个独立的输入源提供：{@link StringInput} 直接读取原始字符串，
 * {@link ReaderInput} 按块读取 {@link Reader} 并维护缓冲区与捕获缓存。
 * 解析状态机只依赖 {@link Input} 定义的操作，不再判断当前输入来自哪种数据源。
 * 这样既避免了对字符串输入的无谓拷贝，也支持对可能很大的流输入做分块读取。
 * </p>
 * <p>
 * 典型用法（构建 {@link JsonValue} 树的形式见 {@link Json#parse(String)}）：
 * </p>
 *
 * <pre>
 * JsonParser&lt;?, ?&gt; parser = JsonParser.of(myHandler);
 * parser.parse("{\"name\":\"Apex\"}");
 * </pre>
 * <p>
 * 输入中必须恰好包含一个 JSON 值，值两端允许出现空白字符（空格、制表符、换行和回车）。
 * 遇到非法语法时抛出 {@link ParseException}，异常消息中带有出错位置的行号和列号，
 * 同时可通过 {@link ParseException#getErrorOffset()} 取得字符偏移量。
 * 数组和对象的嵌套深度上限为 {@value #MAX_NESTING_LEVEL} 层。
 * </p>
 * <p>
 * 解析器实例不是线程安全的：{@link #input} 和 {@link #nestingLevel} 都是可变状态，
 * 每次调用 parse 方法都会重置输入源，因此同一实例可在同一线程中重复使用，
 * 但不能被多个线程并发使用。
 * </p>
 *
 * @param <A> 传给处理器、表示 JSON 数组的处理器对象类型
 * @param <O> 传给处理器、表示 JSON 对象的处理器对象类型
 * @author ApexSX
 */
public final class JsonParser<A, O> {
    /**
     * 数组/对象允许的最大嵌套层数，用于避免深层递归造成栈溢出。
     */
    private static final int MAX_NESTING_LEVEL = 1000;

    /**
     * 使用给定处理器创建解析器。
     *
     * @param handler 接收解析事件的处理器，不能为 {@code null}
     * @param <A>     表示 JSON 数组的处理器对象类型
     * @param <O>     表示 JSON 对象的处理器对象类型
     * @return 新的解析器实例
     * @throws NullPointerException 如果 {@code handler} 为 {@code null}
     */
    public static <A, O> JsonParser<A, O> of(JsonProcessor<A, O> handler) {
        return new JsonParser<>(Objects.requireNonNull(handler, "handler is null"));
    }

    /**
     * 把十六进制字符转换为 0～15 的值，非十六进制字符返回 -1。
     */
    private static int hexDigitValue(int ch) {
        if (ch >= '0' && ch <= '9') {
            return ch - '0';
        }
        if (ch >= 'a' && ch <= 'f') {
            return ch - 'a' + 10;
        }
        if (ch >= 'A' && ch <= 'F') {
            return ch - 'A' + 10;
        }
        return -1;
    }

    /**
     * 接收解析事件的处理器，创建后不可更改。
     */
    private final JsonProcessor<A, O> handler;
    /**
     * 当前解析使用的输入源；仅在一次 parse 调用期间非空。
     */
    private Input input;
    /**
     * 当前已经进入但尚未退出的数组/对象层数。
     */
    private int nestingLevel;

    /**
     * 使用给定处理器创建一个新的 JsonParser。解析器会把所有解析事件报告给该处理器。
     *
     * @param handler 处理解析事件的处理器
     */
    private JsonParser(JsonProcessor<A, O> handler) {
        this.handler = handler;
    }

    /**
     * 解析给定的输入字符串。输入中必须包含一个合法的 JSON 值，两端可以有空白字符。
     * <p>
     * 字符串输入直接按索引读取字符，无需拷贝到字符数组，也无需经过 {@link Reader}。
     * 由于 {@link StringInput} 的操作不会抛出 {@code IOException}，这里若捕获到该异常
     * 只可能是实现错误，因此被包装为 {@link AssertionError}。
     * </p>
     * <p>
     * 无论解析成功还是失败，方法返回前都会清空当前输入源；失败时已经报告给处理器的
     * 事件不会被回滚。
     * </p>
     *
     * @param string 输入字符串，必须是合法的 JSON，不能为 {@code null}
     * @throws NullPointerException 如果 {@code string} 为 {@code null}
     * @throws ParseException       如果输入不是合法的 JSON
     */
    public void parse(String string) throws ParseException {
        Objects.requireNonNull(string, "string is null");
        input = new StringInput(string);
        try {
            parseInput();
        } catch (IOException exception) {
            // 字符串输入不会产生 IOException
            throw new AssertionError(exception);
        } finally {
            input = null;
        }
    }

    /**
     * 从给定读取器中读取全部输入并解析为 JSON。输入中必须包含一个合法的 JSON 值，
     * 两端可以有空白字符。
     * <p>
     * 字符以块为单位读入默认大小（8096 个字符）的输入缓冲区，
     * 因此再包裹一层 <code>BufferedReader</code> 通常不会提升读取性能。
     * 解析器只读取字符，不负责关闭或重置给定的读取器，关闭义务仍在调用方。
     * </p>
     *
     * @param reader 用于读取输入的读取器，不能为 {@code null}
     * @throws IOException          如果读取器发生 I/O 错误
     * @throws NullPointerException 如果 {@code reader} 为 {@code null}
     * @throws ParseException       如果输入不是合法的 JSON
     */
    public void parse(Reader reader) throws IOException, ParseException {
        parse(reader, 8096);
    }

    /**
     * 从给定读取器中读取全部输入并解析为 JSON。输入中必须包含一个合法的 JSON 值，
     * 两端可以有空白字符。
     * <p>
     * 字符以块为单位读入指定大小的输入缓冲区，因此再包裹一层
     * <code>BufferedReader</code> 通常不会提升读取性能。缓冲区可以小到 1 个字符，
     * 此时字符串、数字和转义序列会跨越多次读取，解析器通过捕获缓存保证结果不变。
     * </p>
     *
     * @param reader     用于读取输入的读取器，不能为 {@code null}
     * @param buffersize 输入缓冲区的字符数，必须大于 0
     * @throws IOException              如果读取器发生 I/O 错误
     * @throws IllegalArgumentException 如果 {@code buffersize} 小于或等于 0
     * @throws NullPointerException     如果 {@code reader} 为 {@code null}
     * @throws ParseException           如果输入不是合法的 JSON
     */
    public void parse(Reader reader, int buffersize) throws IOException, ParseException {
        Objects.requireNonNull(reader, "reader is null");
        if (buffersize <= 0) {
            throw new IllegalArgumentException("buffersize is zero or negative");
        }
        input = new ReaderInput(reader, buffersize);
        try {
            parseInput();
        } finally {
            input = null;
        }
    }

    /**
     * 解析入口的公共流程：预读第一个字符、跳过前导空白、读取唯一的一个 JSON 值，
     * 再跳过尾部空白并确认已经到达输入末尾，从而拒绝 {@code 1 2} 这类多余内容。
     */
    private void parseInput() throws IOException, ParseException {
        // 预读一次，让 input.current 始终表示“当前正在处理的字符”
        input.readChar();
        input.skipWhiteSpace();
        readValue();
        input.skipWhiteSpace();
        if (!input.isEndOfText()) {
            throw input.error("Unexpected character");
        }
    }

    /**
     * 根据当前字符分发到具体的值解析逻辑：n→null、t/f→布尔、引号→字符串、
     * [→数组、{→对象、- 或数字→数字；其它字符视为语法错误。
     * 每个分支都成对调用 startXxx/endXxx 事件，便于处理器在事件之间维护状态。
     */
    private void readValue() throws IOException, ParseException {
        switch (input.current) {
            case 'n':
                handler.startNull();
                input.readChar();
                readRequiredChar('u');
                readRequiredChar('l');
                readRequiredChar('l');
                handler.endNull();
                break;
            case 't':
                handler.startBoolean();
                input.readChar();
                readRequiredChar('r');
                readRequiredChar('u');
                readRequiredChar('e');
                handler.endBoolean(true);
                break;
            case 'f':
                handler.startBoolean();
                input.readChar();
                readRequiredChar('a');
                readRequiredChar('l');
                readRequiredChar('s');
                readRequiredChar('e');
                handler.endBoolean(false);
                break;
            case '"':
                handler.startString();
                handler.endString(readStringValue());
                break;
            case '[':
                readArray();
                break;
            case '{':
                readObject();
                break;
            case '-':
            case '0':
            case '1':
            case '2':
            case '3':
            case '4':
            case '5':
            case '6':
            case '7':
            case '8':
            case '9':
                readNumber();
                break;
            default:
                throw input.expected("value");
        }
    }

    /**
     * 解析数组：先取得处理器为该数组创建的对象，然后按顺序读取元素。
     * 事件顺序为 startArray → (startArrayValue → readValue → endArrayValue)* → endArray。
     * 每进入一层数组就把 {@link #nestingLevel} 加一，离开时减一，超过上限立即报错。
     */
    private void readArray() throws IOException, ParseException {
        A array = handler.startArray();
        input.readChar(); // 跳过 '['
        if (++nestingLevel > MAX_NESTING_LEVEL) {
            throw input.error("Nesting too deep");
        }
        input.skipWhiteSpace();
        // 空数组是唯一的“没有元素”情形，直接收尾
        if (readChar(']')) {
            nestingLevel--;
            handler.endArray(array);
            return;
        }
        do {
            input.skipWhiteSpace();
            handler.startArrayValue(array);
            readValue();
            handler.endArrayValue(array);
            input.skipWhiteSpace();
            // 逗号之后继续循环；若下一个字符是 ']'，循环结束，由下面的 readChar(']') 收尾
        } while (readChar(','));
        if (!readChar(']')) {
            throw input.expected("',' or ']'");
        }
        nestingLevel--;
        handler.endArray(array);
    }

    /**
     * 解析对象：成员名必须是字符串，之后紧跟冒号和值。
     * 事件顺序为 startObject → (startObjectName → endObjectName → startObjectValue →
     * readValue → endObjectValue)* → endObject；空对象直接收尾。
     * 与数组一样，进入/离开对象时维护 {@link #nestingLevel}。
     */
    private void readObject() throws IOException, ParseException {
        O object = handler.startObject();
        input.readChar(); // 跳过 '{'
        if (++nestingLevel > MAX_NESTING_LEVEL) {
            throw input.error("Nesting too deep");
        }
        input.skipWhiteSpace();
        // 空对象是唯一的“没有成员”情形，直接收尾
        if (readChar('}')) {
            nestingLevel--;
            handler.endObject(object);
            return;
        }
        do {
            input.skipWhiteSpace();
            handler.startObjectName(object);
            if (input.current != '"') {
                throw input.expected("name");
            }
            String name = readStringValue();
            handler.endObjectName(object, name);
            input.skipWhiteSpace();
            if (!readChar(':')) {
                throw input.expected("':'");
            }
            input.skipWhiteSpace();
            handler.startObjectValue(object, name);
            readValue();
            handler.endObjectValue(object, name);
            input.skipWhiteSpace();
        } while (readChar(','));
        if (!readChar('}')) {
            throw input.expected("',' or '}'");
        }
        nestingLevel--;
        handler.endObject(object);
    }

    /**
     * 读取字面量中必须出现的下一个字符；若当前字符不匹配，则抛出带有预期字符的解析异常。
     * 用于校验 {@code null}、{@code true}、{@code false} 的剩余部分。
     */
    private void readRequiredChar(char ch) throws IOException, ParseException {
        if (!readChar(ch)) {
            throw input.expected("'" + ch + "'");
        }
    }

    /**
     * 读取一个 JSON 字符串（或对象成员名）并返回解码后的值。
     * <p>
     * 实现策略：普通字符不做拷贝，只由输入源记录切片起点；遇到转义或代理对时，
     * 先通过 {@link Input#pauseCapture()} 把之前累积的普通片段写入捕获缓存，
     * 再把解码结果追加进去，随后 {@link Input#startCapture()} 开启下一段普通片段。
     * 最后 {@link Input#endCapture()} 合并所有片段，因此字符串输入和 Reader 输入
     * 都能得到相同结果。
     * </p>
     * <p>
     * 校验规则：U+0000～U+001F 的控制字符必须转义；单独的低代理项非法；
     * 高代理项必须紧跟低代理项，低代理项可以是原始字符，也可以是 {@code \\uXXXX} 转义。
     * </p>
     *
     * @return 解码后的字符串内容，不包含两端引号
     */
    private String readStringValue() throws IOException, ParseException {
        input.readChar(); // 跳过开始引号
        input.startCapture();
        while (input.current != '"') {
            if (input.current == '\\') {
                // 转义序列：普通片段先落盘，再把解码后的字符写入捕获缓存
                input.pauseCapture();
                input.readEscape();
                input.startCapture();
            } else if (input.current < 0x20) {
                throw input.expected("valid string character");
            } else if (input.current >= 0xdc00 && input.current <= 0xdfff) {
                // 低代理项单独出现时没有配对的高代理项
                throw input.expected("high surrogate");
            } else if (input.current >= 0xd800 && input.current <= 0xdbff) {
                // 高代理项：检查紧随其后的低代理项，二者共同表示一个补充字符
                input.readChar();
                if (input.current == '\\') {
                    // 高代理项为原始字符、低代理项为 Unicode 转义的混合形式
                    input.pauseCapture();
                    input.readChar();
                    if (input.current != 'u') {
                        throw input.expected("low surrogate");
                    }
                    int low = input.readUnicodeEscape();
                    if (low < 0xdc00 || low > 0xdfff) {
                        throw input.expected("low surrogate");
                    }
                    input.captureBuffer.append((char) low);
                    input.readChar();
                    input.startCapture();
                } else {
                    if (input.current < 0xdc00 || input.current > 0xdfff) {
                        throw input.expected("low surrogate");
                    }
                    input.readChar();
                }
            } else {
                input.readChar();
            }
        }
        String value = input.endCapture();
        input.readChar();
        return value;
    }

    /**
     * 按 JSON 数字语法 {@code -?(0|[1-9][0-9]*)(\.[0-9]+)?([eE][+-]?[0-9]+)?} 读取数字。
     * 解析过程中不把数字转换成 Java 数值类型，而是把原始文本交给
     * {@link JsonProcessor#endNumber(String)}，由处理器自行决定如何表示。
     * <p>
     * 前导零只允许单独出现，因此 {@code 01} 会在解析 {@code 0} 后留下 {@code 1}，
     * 最终由 {@link #parseInput()} 作为多余内容报错。
     * </p>
     */
    private void readNumber() throws IOException, ParseException {
        handler.startNumber();
        input.startCapture();
        readChar('-'); // 可选负号
        int firstDigit = input.current;
        if (firstDigit < '0' || firstDigit > '9') {
            throw input.expected("digit");
        }
        input.readChar();
        if (firstDigit != '0') {
            // 非零开头才继续读取后续数字，从而禁止前导零
            while (input.current >= '0' && input.current <= '9') {
                input.readChar();
            }
        }
        // 可选小数部分：'.' 后至少要有一位数字
        if (readChar('.')) {
            if (input.current < '0' || input.current > '9') {
                throw input.expected("digit");
            }
            do {
                input.readChar();
            } while (input.current >= '0' && input.current <= '9');
        }
        // 可选指数部分：e/E 后可跟可选符号，再跟至少一位数字
        if (readChar('e') || readChar('E')) {
            if (!readChar('+')) {
                readChar('-'); // 没有 '+' 时尝试 '-'；若二者都没有则下面的数字校验会失败
            }
            if (input.current < '0' || input.current > '9') {
                throw input.expected("digit");
            }
            do {
                input.readChar();
            } while (input.current >= '0' && input.current <= '9');
        }
        handler.endNumber(input.endCapture());
    }

    /**
     * 若当前字符等于 {@code ch} 则消费它并返回 {@code true}；否则不移动输入位置并返回
     * {@code false}。适用于分隔符合法性检查以及可选符号/小数点的探测。
     */
    private boolean readChar(char ch) throws IOException, ParseException {
        if (input.current != ch) {
            return false;
        }
        input.readChar();
        return true;
    }

    /**
     * 字符输入源。所有与数据源相关的读取、跳过空白、捕获和错误定位都收拢在这里，
     * 上层解析状态机只通过这些抽象操作访问字符流。
     * <p>
     * 约定：{@link #current} 表示当前字符，{@code -1} 表示输入结束；
     * {@link #index} 表示下一个待读取字符的位置，所以当前字符通常位于 {@code index - 1}。
     * 字符串捕获通过 {@link #captureStart} 记录起点，必要时把片段写入
     * {@link #captureBuffer}，从而支持转义字符跨缓冲区边界的情况。
     * </p>
     */
    private abstract static class Input {
        /**
         * 当前字符，{@code -1} 表示已到输入末尾。
         */
        int current;
        /**
         * 下一个待读取字符的位置。
         */
        int index;
        /**
         * 正在捕获的普通片段起点；{@code -1} 表示当前没有捕获。
         */
        int captureStart = -1;
        /**
         * 是否已经读到输入末尾。
         */
        boolean eof;
        /**
         * 转义/代理项解码结果的累积缓存，按需创建。
         */
        StringBuilder captureBuffer;

        /**
         * 前进一步并更新 {@link #current}。
         */
        abstract void readChar() throws IOException, ParseException;

        /**
         * 跳过当前位置开始的连续空白字符。
         */
        abstract void skipWhiteSpace() throws IOException, ParseException;

        /**
         * 结束当前普通片段，把已读部分写入捕获缓存。
         */
        abstract void pauseCapture();

        /**
         * 结束捕获并返回普通片段与捕获缓存合并后的完整内容。
         */
        abstract String endCapture();

        /**
         * 构造带有当前位置信息的解析异常。
         */
        abstract ParseException error(String message);

        /**
         * 当前字符是否为输入末尾标记。
         */
        final boolean isEndOfText() {
            return current == -1;
        }

        /**
         * 当前字符是否为 JSON 允许的四种空白字符。
         */
        final boolean isWhiteSpace() {
            return current == ' ' || current == '\t' || current == '\n' || current == '\r';
        }

        /**
         * 构造“预期某内容”的异常；输入结束时给出更明确的“Unexpected end of input”。
         */
        final ParseException expected(String expected) {
            if (isEndOfText()) {
                return error("Unexpected end of input");
            }
            return error("Expected " + expected);
        }

        /**
         * 开启一段新的普通字符捕获，起点为当前字符所在位置。
         */
        final void startCapture() {
            if (captureBuffer == null) {
                captureBuffer = new StringBuilder();
            }
            captureStart = index - 1;
        }

        /**
         * 逐字符读取 Unicode 转义的四个十六进制位，供无法一次定位四位的输入源使用。
         */
        int readUnicodeEscape() throws IOException, ParseException {
            int code = 0;
            for (int i = 0; i < 4; i++) {
                readChar();
                int digit = hexDigitValue(current);
                if (digit == -1) {
                    throw expected("hexadecimal digit");
                }
                code = (code << 4) | digit;
            }
            return code;
        }

        /**
         * 解码一个转义序列并把结果追加到 {@link #captureBuffer}。调用前 {@code current}
         * 必须指向反斜杠；方法返回时 {@code current} 指向转义序列最后一个字符。
         * 支持的转义包括 {@code \"}、{@code \\}、{@code \/}、{@code \b}、{@code \f}、
         * {@code \n}、{@code \r}、{@code \t} 和 {@code \\uXXXX}。
         */
        final void readEscape() throws IOException, ParseException {
            readChar(); // 跳过反斜杠，读取转义标识
            switch (current) {
                case '"':
                case '/':
                case '\\':
                    captureBuffer.append((char) current);
                    break;
                case 'b':
                    captureBuffer.append('\b');
                    break;
                case 'f':
                    captureBuffer.append('\f');
                    break;
                case 'n':
                    captureBuffer.append('\n');
                    break;
                case 'r':
                    captureBuffer.append('\r');
                    break;
                case 't':
                    captureBuffer.append('\t');
                    break;
                case 'u': {
                    int code = readUnicodeEscape();
                    if (code >= 0xd800 && code <= 0xdbff) {
                        readChar();
                        int low = readLowSurrogateAfterHigh();
                        captureBuffer.appendCodePoint(Character.toCodePoint((char) code, (char) low));
                    } else if (code >= 0xdc00 && code <= 0xdfff) {
                        throw expected("high surrogate");
                    } else {
                        captureBuffer.append((char) code);
                    }
                    break;
                }
                default:
                    throw expected("valid escape sequence");
            }
            readChar();
        }

        /**
         * 当前字符紧跟在高代理项之后，读取配对的低代理项。
         * 低代理项可以是原始 UTF-16 字符，也可以是 {@code \\uXXXX} 转义；
         * 两种情况都要落在 U+DC00～U+DFFF 范围内。
         * 返回时 {@code current} 指向低代理项的最后一个字符（若来自转义则是最后一个十六进制位）。
         */
        final int readLowSurrogateAfterHigh() throws IOException, ParseException {
            // 原始低代理项：直接返回，由调用方决定是否继续前进一步
            if (current >= 0xdc00 && current <= 0xdfff) {
                return current;
            }
            if (current == '\\') {
                readChar();
                if (current != 'u') {
                    throw expected("low surrogate");
                }
                int low = readUnicodeEscape();
                if (low < 0xdc00 || low > 0xdfff) {
                    throw expected("low surrogate");
                }
                return low;
            }
            throw expected("low surrogate");
        }
    }

    /**
     * 直接操作原始字符串的输入源：普通字符按索引切片，只有转义时才写入捕获缓存。
     * <p>
     * 相比把字符串拷贝成字符数组，这里直接使用 {@link String#charAt(int)}，
     * 既减少内存分配，也允许对四位十六进制转义做一次性的区间读取。
     * </p>
     */
    private static final class StringInput extends Input {
        /**
         * 被解析的原始字符串。
         */
        private final String string;
        /**
         * 原始字符串长度，缓存后避免重复调用 length()。
         */
        private final int length;

        StringInput(String string) {
            this.string = string;
            this.length = string.length();
        }

        @Override
        void readChar() {
            if (eof) {
                return;
            }
            if (index == length) {
                // 到达末尾后用 -1 作为哨兵，并保持 index 递增以配合错误位置计算
                eof = true;
                current = -1;
                index++;
                return;
            }
            current = string.charAt(index++);
        }

        @Override
        void skipWhiteSpace() {
            if (eof || !isWhiteSpace()) {
                return;
            }
            // current 位于 index - 1，因此从 index 开始扫描后续空白
            int position = index;
            while (position < length) {
                char ch = string.charAt(position);
                if (ch != ' ' && ch != '\t' && ch != '\n' && ch != '\r') {
                    break;
                }
                position++;
            }
            if (position == length) {
                eof = true;
                current = -1;
                index = position + 1;
            } else {
                current = string.charAt(position);
                index = position + 1;
            }
        }

        @Override
        void pauseCapture() {
            // 结束位置不含 current；到达末尾时 index 已经被额外加过一，需要特殊处理
            int end = current == -1 ? index : index - 1;
            captureBuffer.append(string, captureStart, end);
            captureStart = -1;
        }

        @Override
        String endCapture() {
            int start = captureStart;
            int end = index - 1;
            captureStart = -1;
            if (!captureBuffer.isEmpty()) {
                // 有转义内容：把最后一段普通字符拼进去，并清空缓存供下次复用
                captureBuffer.append(string, start, end);
                String captured = captureBuffer.toString();
                captureBuffer.setLength(0);
                return captured;
            }
            // 没有转义：直接返回切片的子串，不产生中间对象
            return string.substring(start, end);
        }

        @Override
        ParseException error(String message) {
            // 出错位置为当前字符所在索引，行/列通过从头扫描换行符计算
            int offset = index - 1;
            int errorLine = 1;
            int errorLineOffset = 0;
            int limit = Math.min(offset, length - 1);
            for (int i = 0; i <= limit; i++) {
                if (string.charAt(i) == '\n') {
                    errorLine++;
                    errorLineOffset = i + 1;
                }
            }
            int column = offset - errorLineOffset + 1;
            return new ParseException(message + " at " + errorLine + ":" + column, offset);
        }

        @Override
        int readUnicodeEscape() throws IOException, ParseException {
            if (index + 4 <= length) {
                // 字符串输入直接定位四位十六进制位，省去四次 readChar() 调用
                int code = 0;
                for (int i = 0; i < 4; i++) {
                    char ch = string.charAt(index + i);
                    int digit = hexDigitValue(ch);
                    if (digit == -1) {
                        index += i + 1;
                        current = ch;
                        throw expected("hexadecimal digit");
                    }
                    code = (code << 4) | digit;
                }
                index += 4;
                current = string.charAt(index - 1);
                return code;
            }
            return super.readUnicodeEscape();
        }
    }

    /**
     * 从 Reader 按块读取的输入源，并在缓冲区边界合并捕获缓存。
     *
     * <pre>
     * |                      bufferOffset
     * |                        v
     * [a|b|c|d|e|f|g|h|i|j|k|l|m|n|o|p|q|r|s|t]        &lt; 输入
     *                       [l|m|n|o|p|q|r|s|t|?|?]    &lt; 缓冲区
     *                          ^               ^
     *                       |  index           fill
     * </pre>
     */
    private static final class ReaderInput extends Input {
        /**
         * 底层字符读取器，由调用方负责关闭。
         */
        private final Reader reader;
        /**
         * 复用的定长输入缓冲区。
         */
        private final char[] buffer;
        /**
         * 当前缓冲区首字符在整个输入中的绝对偏移。
         */
        private int bufferOffset;
        /**
         * 当前缓冲区中有效字符数；{@code -1} 表示读取器已耗尽。
         */
        private int fill;
        /**
         * 当前行号，从 1 开始。
         */
        private int line = 1;
        /**
         * 当前行首字符的绝对偏移，用于计算列号。
         */
        private int lineOffset;

        ReaderInput(Reader reader, int buffersize) {
            this.reader = reader;
            this.buffer = new char[buffersize];
        }

        @Override
        void readChar() throws IOException {
            if (eof) {
                return;
            }
            // 离开换行符的瞬间更新行号与行首偏移，保证后续错误位置准确
            if (current == '\n') {
                line++;
                lineOffset = bufferOffset + index;
            }
            if (index == fill) {
                // 缓冲区耗尽但可能仍处在字符串捕获中：先把尾部片段落盘，
                // 再从新缓冲区起始位置继续捕获，避免跨块字符串被截断
                if (captureStart != -1) {
                    captureBuffer.append(buffer, captureStart, fill - captureStart);
                    captureStart = 0;
                }
                bufferOffset += fill;
                fill = reader.read(buffer, 0, buffer.length);
                index = 0;
                if (fill == -1) {
                    eof = true;
                    current = -1;
                    index++;
                    return;
                }
            }
            current = buffer[index++];
        }

        @Override
        void skipWhiteSpace() throws IOException {
            while (isWhiteSpace()) {
                readChar();
            }
        }

        @Override
        void pauseCapture() {
            int end = current == -1 ? index : index - 1;
            captureBuffer.append(buffer, captureStart, end - captureStart);
            captureStart = -1;
        }

        @Override
        String endCapture() {
            int start = captureStart;
            int end = index - 1;
            captureStart = -1;
            if (!captureBuffer.isEmpty()) {
                // 跨缓冲区或含转义：把最后一段普通字符拼入缓存并复用该缓存
                captureBuffer.append(buffer, start, end - start);
                String captured = captureBuffer.toString();
                captureBuffer.setLength(0);
                return captured;
            }
            // 普通情形仍需从缓冲区复制，因为缓冲区会被下一次读取覆盖
            return new String(buffer, start, end - start);
        }

        @Override
        ParseException error(String message) {
            // 绝对偏移 = 已消费的缓冲区总量 + 当前缓冲区内偏移
            int offset = bufferOffset + index - 1;
            int column = offset - lineOffset + 1;
            return new ParseException(message + " at " + line + ":" + column, offset);
        }
    }
}
