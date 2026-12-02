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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link JsonParser} 单元测试。既验证公开 API 的解析结果，
 * 也通过自定义处理器验证事件序列、输入源一致性和错误定位。
 *
 * @author ApexSX
 */
@DisplayName("JsonParser 流式解析器")
class JsonParserTest {
    /**
     * 验证工厂方法与 parse 的参数校验，包括 null 处理器、null 输入和非法缓冲区大小。
     */
    @Nested
    @DisplayName("工厂方法与参数校验")
    class FactoryTest {
        /**
         * 确认工厂方法拒绝 null 事件处理器。
         */
        @Test
        @DisplayName("of 拒绝 null 处理器")
        void ofRejectsNullHandler() {
            assertThrows(NullPointerException.class, () -> JsonParser.of(null));
        }

        /**
         * 确认 parse 拒绝 null 字符串/Reader 以及非正数缓冲区大小。
         */
        @Test
        @DisplayName("parse 拒绝 null 输入和非法缓冲区大小")
        void parseRejectsInvalidArguments() {
            JsonParser<JsonArray, JsonObject> parser = JsonParser.of(new RecordingProcessor());
            assertThrows(NullPointerException.class, () -> parser.parse((String) null));
            assertThrows(NullPointerException.class, () -> parser.parse((Reader) null));
            assertThrows(IllegalArgumentException.class, () -> parser.parse(new StringReader("1"), 0));
            assertThrows(IllegalArgumentException.class, () -> parser.parse(new StringReader("1"), -1));
        }
    }

    /**
     * 覆盖合法 JSON 的字面量、数字、字符串转义、代理对、嵌套容器及事件顺序。
     */
    @Nested
    @DisplayName("合法 JSON 解析")
    class ValidJsonTest {
        /**
         * 验证 null/true/false/空字符串及首尾空白处理。
         */
        @Test
        @DisplayName("字面量与两端空白")
        void parsesLiteralsAndWhitespace() throws ParseException {
            assertTrue(Json.parse(" \t\r\n null \n").isNull());
            JsonValue bool = Json.parse("true");
            assertTrue(bool.isBoolean());
            assertTrue(bool.isTrue());
            assertTrue(bool.asBoolean());
            JsonValue boolFalse = Json.parse("false");
            assertTrue(boolFalse.isFalse());
            assertFalse(boolFalse.asBoolean());
            assertEquals("", Json.parse("\"\"").asString());
        }

        /**
         * 验证整数、负数与指数形式的解析，并确认数字原始文本在序列化时被保留。
         */
        @Test
        @DisplayName("数字语法合法且保留原始文本")
        void parsesNumbers() throws ParseException {
            assertEquals(0, Json.parse("0").asInt());
            assertEquals(-42, Json.parse("-42").asInt());
            assertEquals(1000.0, Json.parse("1e3").asDouble());
            assertEquals(-0.0025, Json.parse("-2.5E-3").asDouble(), 1e-12);
            assertEquals("-0", Json.parse("-0").toJsonString());
            assertEquals("1.50", Json.parse("1.50").toJsonString());
            assertEquals("1e+10", Json.parse("1e+10").toJsonString());
            assertEquals("-3.5e-2", Json.parse("-3.5e-2").toJsonString());
        }

        /**
         * 验证 JSON 字符串转义（引号、反斜杠、控制字符、Unicode 转义序列）正确解码。
         */
        @Test
        @DisplayName("字符串转义按 JSON 规则解码")
        void parsesEscapes() throws ParseException {
            String json = "\"a\\\"b\\\\c\\/d\\b\\f\\n\\r\\tx\"";
            assertEquals("a\"b\\c/d\b\f\n\r\tx", Json.parse(json).asString());
            String controls = String.valueOf((char) 0) + (char) 0x1f;
            assertEquals(controls, Json.parse("\"\\u0000\\u001f\"").asString());
        }

        /**
         * 验证代理对在原始、全转义和混合形式下均解码为同一字符。
         */
        @Test
        @DisplayName("代理对支持原始、转义和混合形式")
        void parsesSurrogatePairs() throws ParseException {
            String emoji = new String(Character.toChars(0x1F600));
            String high = String.valueOf((char) 0xD83D);
            String low = String.valueOf((char) 0xDE00);
            assertEquals(emoji, Json.parse("\"\\uD83D\\uDE00\"").asString());
            assertEquals(emoji, Json.parse("\"" + emoji + "\"").asString());
            assertEquals(emoji, Json.parse("\"" + high + "\\uDE00\"").asString());
            assertEquals(emoji, Json.parse("\"\\uD83D" + low + "\"").asString());
        }

        /**
         * 验证嵌套数组与对象正确构建，且空对象保持为空。
         */
        @Test
        @DisplayName("嵌套数组和对象")
        void parsesNestedContainers() throws ParseException {
            JsonValue value = Json.parse(" { \"a\" : [1, {\"b\": \"c\"}], \"d\": {} } ");
            assertTrue(value.isObject());
            JsonObject object = value.asObject();
            assertEquals(2, object.size());
            JsonArray array = object.get("a").asArray();
            assertEquals(2, array.size());
            assertEquals("c", array.get(1).asObject().get("b").asString());
            assertTrue(object.get("d").asObject().isEmpty());
        }

        /**
         * 使用 RecordingProcessor 断言解析事件按规范顺序触发。
         */
        @Test
        @DisplayName("按规范顺序报告解析事件")
        void reportsEventsInOrder() throws ParseException {
            RecordingProcessor handler = new RecordingProcessor();
            JsonParser.of(handler).parse("[1,{\"k\":true}]");
            assertEquals("startArray,startArrayValue,startNumber,endNumber:1,endArrayValue,startArrayValue,"
                            + "startObject,startObjectName,endObjectName:k,startObjectValue:k,startBoolean,"
                            + "endBoolean:true,endObjectValue:k,endObject:0,endArrayValue,endArray:0",
                    handler.events());
        }
    }

    /**
     * 验证不同输入源（字符串、Reader、极小缓冲区）行为一致，且异常与生命周期符合预期。
     */
    @Nested
    @DisplayName("输入源行为")
    class InputTest {
        /**
         * 对比字符串输入与缓冲区大小为 1 的 Reader，确认事件序列完全一致。
         */
        @Test
        @DisplayName("缓冲区大小为 1 的 Reader 与字符串输入结果一致")
        void tinyBufferMatchesStringInput() throws Exception {
            String json = "{\"text\":\"a\\nb\\uD83D\\uDE00\",\"n\":-12.5e+2,\"arr\":[true,null,\"x\"]}";
            RecordingProcessor expected = new RecordingProcessor();
            JsonParser.of(expected).parse(json);
            RecordingProcessor actual = new RecordingProcessor();
            JsonParser.of(actual).parse(new StringReader(json), 1);
            assertEquals(expected.events(), actual.events());
        }

        /**
         * 验证默认缓冲区大小的 Reader 重载可解析完整 JSON。
         */
        @Test
        @DisplayName("默认 Reader 重载可解析完整 JSON")
        void defaultReaderBufferParses() throws Exception {
            JsonValue value = Json.parse(new StringReader("[1, 2, 3]"));
            assertEquals(3, value.asArray().size());
        }

        /**
         * 确认解析器不会关闭调用方提供的 Reader。
         */
        @Test
        @DisplayName("解析器不会关闭读取器")
        void readerIsNotClosed() throws Exception {
            AtomicBoolean closed = new AtomicBoolean(false);
            StringReader reader = new StringReader("1") {
                @Override
                public void close() {
                    closed.set(true);
                    super.close();
                }
            };
            Json.parse(reader);
            assertFalse(closed.get());
        }

        /**
         * 确认底层 Reader 抛出的 IOException 原样向上传播。
         */
        @Test
        @DisplayName("读取异常向上传递")
        void ioExceptionIsPropagated() throws Exception {
            try (Reader failing = new Reader() {
                @Override
                public int read(char[] cbuf, int off, int len) throws IOException {
                    throw new IOException("boom");
                }

                @Override
                public void close() {
                }
            }) {
                IOException exception = assertThrows(IOException.class,
                        () -> JsonParser.of(new RecordingProcessor()).parse(failing));
                assertEquals("boom", exception.getMessage());
            }
        }

        /**
         * 验证同一解析器实例可连续解析多个输入，处理器状态正确累积。
         */
        @Test
        @DisplayName("同一解析器实例可重复使用")
        void parserCanBeReused() throws Exception {
            RecordingProcessor handler = new RecordingProcessor();
            JsonParser<JsonArray, JsonObject> parser = JsonParser.of(handler);
            parser.parse("1");
            parser.parse("[2]");
            assertEquals("startNumber,endNumber:1,startArray,startArrayValue,startNumber,endNumber:2,"
                    + "endArrayValue,endArray:0", handler.events());
        }
    }

    /**
     * 验证非法 JSON 被拒绝，错误消息包含行列信息，并限制嵌套深度。
     */
    @Nested
    @DisplayName("错误处理")
    class ErrorTest {
        /**
         * 参数化覆盖各类语法错误，断言均抛出 ParseException。
         *
         * @param json 非法 JSON 文本
         */
        @ParameterizedTest(name = "非法输入 {index}: {0}")
        @ValueSource(strings = {
                "", "   ", "nul", "tru", "falsy", "01", "-", "1.", "1e", "1e+",
                "\"unterminated", "\"\\q\"", "\"line\nbreak\"",
                "[1,]", "[1 2]", "[1",
                "{\"a\":}", "{\"a\" 1}", "{\"a\":1,}", "{\"a\":1",
                "{\"a\":1} trailing",
                "\"\\uD800\"", "\"\\uDC00\"", "\"\\u12\"", "\"\\uZZZZ\""
        })
        @DisplayName("非法 JSON 抛出 ParseException")
        void invalidJsonIsRejected(String json) {
            assertThrows(ParseException.class, () -> Json.parse(json), json);
        }

        /**
         * 验证字符串与 Reader 输入的错误消息均包含行列号，且错误偏移指向出错字符。
         */
        @Test
        @DisplayName("错误消息包含行列号，偏移指向出错字符")
        void errorContainsLineAndColumn() throws Exception {
            String json = "{\n  \"a\": 1,\n  \"b\": @\n}";
            ParseException stringError = assertThrows(ParseException.class, () -> Json.parse(json));
            assertTrue(stringError.getMessage().contains("3:8"), stringError.getMessage());
            assertEquals(19, stringError.getErrorOffset());
            ParseException readerError = assertThrows(ParseException.class,
                    () -> JsonParser.of(new RecordingProcessor()).parse(new StringReader(json), 1));
            assertTrue(readerError.getMessage().contains("3:8"), readerError.getMessage());
            assertEquals(19, readerError.getErrorOffset());
        }

        /**
         * 验证超过 1000 层嵌套被拒绝，防止栈溢出。
         */
        @Test
        @DisplayName("超过 1000 层嵌套被拒绝")
        void nestingIsLimited() {
            String json = "[".repeat(1001) + "]".repeat(1001);
            assertThrows(ParseException.class, () -> Json.parse(json));
        }
    }

    /**
     * 把解析器事件按顺序记录为字符串，便于直接断言事件流。
     */
    private static final class RecordingProcessor extends JsonProcessor<JsonArray, JsonObject> {
        private final List<String> events = new ArrayList<>();

        @Override
        public void startNull() {
            events.add("startNull");
        }

        @Override
        public void endNull() {
            events.add("endNull");
        }

        @Override
        public void startBoolean() {
            events.add("startBoolean");
        }

        @Override
        public void endBoolean(boolean value) {
            events.add("endBoolean:" + value);
        }

        @Override
        public void startString() {
            events.add("startString");
        }

        @Override
        public void endString(String string) {
            events.add("endString:" + string);
        }

        @Override
        public void startNumber() {
            events.add("startNumber");
        }

        @Override
        public void endNumber(String string) {
            events.add("endNumber:" + string);
        }

        @Override
        public JsonArray startArray() {
            events.add("startArray");
            return new JsonArray();
        }

        @Override
        public void endArray(JsonArray array) {
            events.add("endArray:" + array.size());
        }

        @Override
        public void startArrayValue(JsonArray array) {
            events.add("startArrayValue");
        }

        @Override
        public void endArrayValue(JsonArray array) {
            events.add("endArrayValue");
        }

        @Override
        public JsonObject startObject() {
            events.add("startObject");
            return new JsonObject();
        }

        @Override
        public void endObject(JsonObject object) {
            events.add("endObject:" + object.size());
        }

        @Override
        public void startObjectName(JsonObject object) {
            events.add("startObjectName");
        }

        @Override
        public void endObjectName(JsonObject object, String name) {
            events.add("endObjectName:" + name);
        }

        @Override
        public void startObjectValue(JsonObject object, String name) {
            events.add("startObjectValue:" + name);
        }

        @Override
        public void endObjectValue(JsonObject object, String name) {
            events.add("endObjectValue:" + name);
        }

        /**
         * 将已记录的事件用逗号连接为单个字符串，便于直接断言事件序列。
         *
         * @return 逗号分隔的事件字符串
         */
        String events() {
            return String.join(",", events);
        }
    }
}
