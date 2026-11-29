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
import java.io.Writer;
import java.util.Arrays;

/**
 * 控制 JSON 输出的格式，并将 JSON 值写入 {@link Writer}。
 * <p>
 * 该类只负责“怎样写”：每个 {@link JsonValue} 实现在自身的 write 方法中调用这里提供的
 * {@code writeXxx} 方法，由本类决定字面量、字符串转义、缩进、换行和分隔符的具体形式。
 * 通过静态工厂方法选择输出模式：
 * </p>
 *
 * <pre>
 * jsonValue.writeTo(writer, JsonWriter.indentWithSpaces(2));
 * // 或：JsonWriter.indentWithTabs(writer, 1) / JsonWriter.singleLine(writer)
 * </pre>
 * <p>
 * 支持三种模式：空格缩进的换行模式、制表符缩进的换行模式，以及不换行但保留分隔空格的
 * 单行模式（{@link JsonValue#toJsonString()} 使用该模式）。字符串会按 JSON 规则转义，
 * 包括控制字符、引号、反斜杠，以及 JavaScript 视为行结束符的 U+2028/U+2029。
 * </p>
 * <p>
 * 本类只向传入的 Writer 追加内容，既不关闭也不 flush 它；同一个实例可连续写入多个值，
 * 缩进状态会在每个值的开/闭括号之间正确配对。实例不是线程安全的。
 * </p>
 *
 * @author ApexSX
 */
public final class JsonPrinter {
    /**
     * 双引号的转义序列：{@code \"}。
     */
    private static final char[] QUOT_CHARS = {'\\', '"'};
    /**
     * 反斜杠的转义序列：{@code \\}。
     */
    private static final char[] BS_CHARS = {'\\', '\\'};
    /**
     * 换行的转义序列：{@code \n}。
     */
    private static final char[] LF_CHARS = {'\\', 'n'};
    /**
     * 回车的转义序列：{@code \r}。
     */
    private static final char[] CR_CHARS = {'\\', 'r'};
    /**
     * 制表符的转义序列：{@code \t}。
     */
    private static final char[] TAB_CHARS = {'\\', 't'};
    // 在 JavaScript 中，U+2028 和 U+2029 被视为行结束符，必须进行转义。
    // http://stackoverflow.com/questions/2965293/javascript-parse-error-on-u2028-unicode-character
    /**
     * U+2028 的转义序列。
     */
    private static final char[] UNICODE_2028_CHARS = {'\\', 'u', '2', '0', '2', '8'};
    /**
     * U+2029 的转义序列。
     */
    private static final char[] UNICODE_2029_CHARS = {'\\', 'u', '2', '0', '2', '9'};
    /**
     * 小写十六进制数字表，用于生成 {@code \\u00XX} 形式的控制字符转义。
     */
    private static final char[] HEX_DIGITS = {'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'};
    /**
     * JSON 要求转义的控制字符最大值；U+0000～U+001F 都必须转义。
     */
    private static final int CONTROL_CHARACTERS_END = 0x001f;
    // 预生成所有控制字符的转义序列，避免每次转义时分配新数组
    private static final char[][] CONTROL_CHAR_REPLACEMENTS;

    static {
        // 按控制字符编码建表：换行/回车/制表符使用短转义，其余使用 \\u00XX
        CONTROL_CHAR_REPLACEMENTS = new char[CONTROL_CHARACTERS_END + 1][];
        for (char ch = 0; ch <= CONTROL_CHARACTERS_END; ch++) {
            if (ch == '\n') {
                CONTROL_CHAR_REPLACEMENTS[ch] = LF_CHARS;
            } else if (ch == '\r') {
                CONTROL_CHAR_REPLACEMENTS[ch] = CR_CHARS;
            } else if (ch == '\t') {
                CONTROL_CHAR_REPLACEMENTS[ch] = TAB_CHARS;
            } else {
                // 高四位和低四位分别查表，得到形如 \\u001f 的六字符序列
                CONTROL_CHAR_REPLACEMENTS[ch] = new char[]{'\\', 'u', '0', '0', HEX_DIGITS[ch >> 4], HEX_DIGITS[ch & 0x000f]};
            }
        }
    }

    /**
     * 是否在分隔符后插入空格，并在支持缩进时换行。
     */
    private final boolean pretty;
    /**
     * 每层缩进重复使用的字符序列；{@code null} 表示不换行。
     */
    private final char[] indentChars;
    /**
     * 目标字符写入器。
     */
    private final Writer writer;
    /**
     * 当前嵌套深度，进入数组/对象时加一，退出时减一。
     */
    private int indent;
    // 复用的缩进缓冲区，避免每层缩进都调用一次 Writer.write
    private char[] indentBuffer;
    /**
     * 缩进缓冲区中已经初始化过的字符数。
     */
    private int indentBufferLength;

    JsonPrinter(Writer writer, char[] indentChars, boolean pretty) {
        this.writer = writer;
        this.indentChars = indentChars;
        this.pretty = pretty;
    }

    /**
     * 原样写入 JSON 字面量（{@code null}/{@code true}/{@code false}）。
     */
    void writeLiteral(String value) throws IOException {
        writer.write(value);
    }

    /**
     * 原样写入数字文本，格式化由构造 JsonValue 时完成。
     */
    void writeNumber(String string) throws IOException {
        writer.write(string);
    }

    /**
     * 写入带引号并正确转义的 JSON 字符串。
     */
    void writeString(String string) throws IOException {
        writer.write('"');
        writeJsonString(string);
        writer.write('"');
    }

    /**
     * 写入数组开始符 '['。换行模式下先增加缩进层级，再输出换行与缩进。
     */
    void writeArrayOpen() throws IOException {
        if (pretty) {
            indent++;
        }
        writer.write('[');
        writeNewLine();
    }

    /**
     * 写入数组结束符 ']'。换行模式下先减少缩进层级并换行，再输出 ']'。
     */
    void writeArrayClose() throws IOException {
        if (pretty) {
            indent--;
            writeNewLine();
        }
        writer.write(']');
    }

    /**
     * 写入数组元素分隔符；单行模式下换行失败时退化为逗号加空格。
     */
    void writeArraySeparator() throws IOException {
        writer.write(',');
        if (pretty && !writeNewLine()) {
            writer.write(' ');
        }
    }

    /**
     * 写入对象开始符 '{'；换行模式下增加缩进层级并换行。
     */
    void writeObjectOpen() throws IOException {
        if (pretty) {
            indent++;
        }
        writer.write('{');
        writeNewLine();
    }

    /**
     * 写入对象结束符 '}'；换行模式下减少缩进层级并换行。
     */
    void writeObjectClose() throws IOException {
        if (pretty) {
            indent--;
            writeNewLine();
        }
        writer.write('}');
    }

    /**
     * 写入对象成员名，使用与字符串值相同的转义规则。
     */
    void writeMemberName(String name) throws IOException {
        writer.write('"');
        writeJsonString(name);
        writer.write('"');
    }

    /**
     * 写入成员名与值之间的冒号；所有模式下冒号后都保留一个空格。
     */
    void writeMemberSeparator() throws IOException {
        writer.write(':');
        if (pretty) {
            writer.write(' ');
        }
    }

    /**
     * 写入对象成员分隔符；单行模式下换行失败时退化为逗号加空格。
     */
    void writeObjectSeparator() throws IOException {
        writer.write(',');
        if (pretty && !writeNewLine()) {
            writer.write(' ');
        }
    }

    /**
     * 写入字符串内容（不含两端引号），按需转义。
     * <p>
     * 为了少调用 Writer，扫描时用 {@code start} 记录上一段普通字符的起点，
     * 只在遇到需要转义的字符时才把累积的普通片段整块写出，再写出预置的转义序列。
     * 转义字符判断做了分层：大于反斜杠的字符只需一次区间比较即可排除，
     * 只有 U+2028/U+2029 例外；小于等于反斜杠的字符再判断引号、反斜杠和控制字符。
     * </p>
     */
    void writeJsonString(String string) throws IOException {
        int length = string.length();
        int start = 0;
        Writer out = writer;
        for (int index = 0; index < length; index++) {
            char ch = string.charAt(index);
            char[] replacement = null;
            if (ch > '\\') {
                // 常见字符（字母、数字等）只需一次区间判断即可排除
                if (ch >= '\u2028' && ch <= '\u2029') {
                    replacement = ch == '\u2028' ? UNICODE_2028_CHARS : UNICODE_2029_CHARS;
                }
            } else if (ch == '\\') {
                replacement = BS_CHARS;
            } else if (ch == '"') {
                replacement = QUOT_CHARS;
            } else if (ch <= CONTROL_CHARACTERS_END) {
                replacement = CONTROL_CHAR_REPLACEMENTS[ch];
            }
            if (replacement != null) {
                if (index > start) {
                    out.write(string, start, index - start);
                }
                out.write(replacement);
                start = index + 1;
            }
        }
        if (length > start) {
            out.write(string, start, length - start);
        }
    }

    /**
     * 写入一个换行符以及当前深度对应的缩进。
     * <p>
     * 仅在换行模式且指定了缩进字符时真正写入；返回是否成功换行，
     * 让分隔符方法在没有换行时退化为“逗号加空格”。缩进缓冲区按需扩容，
     * 并按模式重复 {@link #indentChars}，这样一次 write 调用即可写完整个缩进前缀。
     * 已经初始化过的部分会被复用，避免每层重复arraycopy。
     * </p>
     *
     * @return 已写入换行返回 {@code true}，未写入返回 {@code false}
     */
    private boolean writeNewLine() throws IOException {
        if (!pretty || indentChars == null) {
            return false;
        }
        // +1 用于容纳开头的换行符；indent 为负时按 0 处理
        int levels = Math.max(indent, 0);
        int needed = levels * indentChars.length + 1;
        if (indentChars.length == 0) {
            // 缩进数为 0 时没有可复制的缩进字符，直接写换行，避免取模除零
            writer.write('\n');
            return true;
        }
        char[] buffer = indentBuffer;
        if (buffer == null) {
            buffer = new char[Math.max(needed, 16)];
            indentBuffer = buffer;
        } else if (buffer.length < needed) {
            buffer = Arrays.copyOf(buffer, Math.max(needed, buffer.length * 2));
            indentBuffer = buffer;
        }
        buffer[0] = '\n';
        int initialized = indentBufferLength;
        if (initialized < needed) {
            int patternLength = indentChars.length;
            int pos = Math.max(initialized, 1);
            int offset = (pos - 1) % patternLength;
            while (pos < needed) {
                int chunk = Math.min(patternLength - offset, needed - pos);
                System.arraycopy(indentChars, offset, buffer, pos, chunk);
                pos += chunk;
                offset = 0;
            }
            indentBufferLength = needed;
        }
        writer.write(buffer, 0, needed);
        return true;
    }
}
