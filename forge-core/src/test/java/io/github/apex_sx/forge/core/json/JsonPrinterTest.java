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
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringWriter;
import java.io.Writer;
import java.text.ParseException;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * {@link JsonPrinter} 单元测试。覆盖三种输出模式、字符串转义、
 * 格式细节、缓冲区复用和 I/O 异常传递。
 *
 * @author ApexSX
 */
@DisplayName("JsonWriter JSON 输出")
class JsonPrinterTest {
    /**
     * 用给定工厂创建 JsonPrinter，写入一个值后返回输出文本。
     *
     * @param value   待写入的 JSON 值
     * @param factory 创建输出器的工厂
     * @return 写入后的文本
     * @throws IOException 底层写入失败时抛出
     */
    private static String render(JsonValue value, Function<StringWriter, JsonPrinter> factory) throws IOException {
        StringWriter out = new StringWriter();
        value.write(factory.apply(out));
        return out.toString();
    }

    /**
     * 覆盖单行、空格缩进、制表符缩进等输出模式及边界情况。
     */
    @Nested
    @DisplayName("输出模式")
    class FormatTest {
        /**
         * 验证单行模式保留分隔符空格，且 toJsonString 与写出结果一致。
         */
        @Test
        @DisplayName("单行模式保留分隔符空格")
        void singleLineWritesCompactJson() throws IOException {
            JsonObject object = Json.object()
                    .add("name", "Apex")
                    .add("age", 23)
                    .add("tags", Json.array("a", "b"))
                    .add("active", true)
                    .add("extra", Json.value(null));
            String expected = "{\"name\": \"Apex\", \"age\": 23, \"tags\": [\"a\", \"b\"], "
                    + "\"active\": true, \"extra\": null}";
            assertEquals(expected, render(object, Json::singleLine));
            assertEquals(expected, object.toJsonString());
        }

        /**
         * 验证空格缩进模式按层级换行。
         */
        @Test
        @DisplayName("空格缩进模式按层级换行")
        void indentWithSpaces() throws IOException, ParseException {
            JsonValue value = Json.parse("{\"a\":1,\"b\":[1,2]}");
            String expected = "{\n  \"a\": 1,\n  \"b\": [\n    1,\n    2\n  ]\n}";
            assertEquals(expected, render(value, out -> Json.indentWithSpaces(out, 2)));
        }

        /**
         * 验证制表符缩进模式按层级换行。
         */
        @Test
        @DisplayName("制表符缩进模式按层级换行")
        void indentWithTabs() throws IOException, ParseException {
            JsonValue value = Json.parse("{\"a\":1,\"b\":[1,2]}");
            String expected = "{\n\t\"a\": 1,\n\t\"b\": [\n\t\t1,\n\t\t2\n\t]\n}";
            assertEquals(expected, render(value, out -> Json.indentWithTabs(out, 1)));
        }

        /**
         * 验证缩进数为 0 时仍按层级换行，仅不输出缩进字符。
         */
        @Test
        @DisplayName("缩进数为 0 时仍然换行")
        void zeroIndentStillBreaksLines() throws IOException {
            assertEquals("[\n1,\n2\n]", render(Json.array(1, 2), out -> Json.indentWithSpaces(out, 0)));
        }

        /**
         * 验证空数组与空对象在单行和缩进模式下的输出。
         */
        @Test
        @DisplayName("空数组和空对象")
        void emptyContainers() throws IOException {
            assertEquals("[]", Json.array().toJsonString());
            assertEquals("{}", Json.object().toJsonString());
            assertEquals("[\n  \n]", render(Json.array(), out -> Json.indentWithSpaces(out, 2)));
            assertEquals("{\n  \n}", render(Json.object(), out -> Json.indentWithSpaces(out, 2)));
        }

        /**
         * 验证同一 JsonPrinter 连续写入多个值时缩进状态正确重置。
         */
        @Test
        @DisplayName("缩进缓冲区可在连续写入多个值时复用")
        void indentBufferIsReused() throws IOException {
            StringWriter out = new StringWriter();
            JsonPrinter writer = Json.indentWithSpaces(out, 2);
            Json.array(1).write(writer);
            Json.array(2, 3).write(writer);
            assertEquals("[\n  1\n][\n  2,\n  3\n]", out.toString());
        }

        /**
         * 验证负缩进数被拒绝。
         */
        @Test
        @DisplayName("负的缩进数被拒绝")
        void negativeIndentIsRejected() {
            StringWriter out = new StringWriter();
            assertThrows(IllegalArgumentException.class, () -> Json.indentWithSpaces(out, -1));
            assertThrows(IllegalArgumentException.class, () -> Json.indentWithTabs(out, -1));
        }
    }

    /**
     * 验证字符串与成员名的转义规则，以及非 ASCII 字符保持原样。
     */
    @Nested
    @DisplayName("字符串转义")
    class EscapeTest {
        /**
         * 验证引号、反斜杠、控制字符与行分隔符被正确转义，并可回解析。
         */
        @Test
        @DisplayName("引号、反斜杠、控制字符和行分隔符被转义")
        void escapesSpecialCharacters() throws ParseException {
            String input = "a\"b\\c" + "\n\r\t\b\f"
                    + (char) 0x2028 + (char) 0x2029
                    + (char) 0 + (char) 0x1f;
            String expected = "\"a\\\"b\\\\c\\n\\r\\t\\u0008\\u000c\\u2028\\u2029\\u0000\\u001f\"";
            String json = Json.value(input).toJsonString();
            assertEquals(expected, json);
            assertEquals(input, Json.parse(json).asString());
        }

        /**
         * 验证中文与代理对不被转义，并可回解析。
         */
        @Test
        @DisplayName("普通非 ASCII 字符和代理对保持原样")
        void keepsNonAsciiUnescaped() throws ParseException {
            String text = "中文" + new String(Character.toChars(0x1F600));
            String json = Json.value(text).toJsonString();
            assertEquals("\"" + text + "\"", json);
            assertEquals(text, Json.parse(json).asString());
        }

        /**
         * 验证成员名与字符串使用相同的转义规则。
         */
        @Test
        @DisplayName("成员名使用与字符串相同的转义规则")
        void escapesMemberName() throws ParseException {
            JsonObject object = Json.object().add("a\"b\n", 1);
            String json = object.toJsonString();
            assertEquals("{\"a\\\"b\\n\": 1}", json);
            assertEquals(1, Json.parse(json).asObject().get("a\"b\n").asInt());
        }
    }

    /**
     * 验证底层 token 写入、序列化往返及 IOException 传播。
     */
    @Nested
    @DisplayName("底层写入与异常")
    class LowLevelTest {
        /**
         * 验证 writeLiteral/writeNumber/writeString 直接写入底层 Writer。
         */
        @Test
        @DisplayName("直接写入字面量、数字和字符串")
        void writesPrimitiveTokens() throws IOException {
            StringWriter out = new StringWriter();
            JsonPrinter writer = Json.singleLine(out);
            writer.writeLiteral("null");
            writer.writeNumber("-3.5e2");
            writer.writeString("x\ny");
            assertEquals("null-3.5e2\"x\\ny\"", out.toString());
        }

        /**
         * 验证序列化结果可被 Json.parse 重新解析并得到相同输出。
         */
        @Test
        @DisplayName("序列化结果可被再次解析")
        void outputCanBeReparsed() throws ParseException {
            JsonValue value = Json.object()
                    .add("list", Json.array().add(1).add(2.5).add("文本"))
                    .add("flag", false)
                    .add("none", Json.value(null));
            String json = value.toJsonString();
            assertEquals(json, Json.parse(json).toJsonString());
        }

        /**
         * 验证底层 Writer 抛出的 IOException 原样向上传播。
         */
        @Test
        @DisplayName("底层 Writer 的 IOException 向上传递")
        void ioExceptionIsPropagated() {
            Writer failing = new Writer() {
                @Override
                public void write(char[] cbuf, int off, int len) throws IOException {
                    throw new IOException("boom");
                }

                @Override
                public void flush() {
                }

                @Override
                public void close() {
                }
            };
            JsonPrinter writer = Json.singleLine(failing);
            IOException exception = assertThrows(IOException.class, () -> writer.writeLiteral("null"));
            assertEquals("boom", exception.getMessage());
        }
    }
}
