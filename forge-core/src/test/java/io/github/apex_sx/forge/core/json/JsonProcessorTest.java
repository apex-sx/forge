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
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link JsonProcessor} 事件处理器单元测试。
 *
 * @author ApexSX
 */
@DisplayName("JsonHandler 事件处理器")
class JsonProcessorTest {
    /**
     * 验证默认处理器不修改状态，startArray/startObject 返回 null，且空实现可安全完成解析。
     */
    @Test
    @DisplayName("默认实现不做任何事，startArray/startObject 返回 null")
    void defaultMethodsAreNoOps() throws ParseException {
        JsonProcessor<JsonArray, JsonObject> handler = new JsonProcessor<>() {
        };
        assertNull(handler.startArray());
        assertNull(handler.startObject());
        assertDoesNotThrow(() -> JsonParser.of(handler).parse("{\"a\":[1,null,true]}"));
    }

    /**
     * 验证只重写部分结束事件即可构建完整 JSON 树。
     */
    @Test
    @DisplayName("重写子集事件即可构建完整的 JSON 树")
    void customHandlerBuildsTree() throws ParseException {
        BuildingProcessor handler = new BuildingProcessor();
        JsonParser.of(handler).parse("[1,{\"k\":\"v\",\"b\":true}]");
        assertEquals(Json.parse("[1,{\"k\":\"v\",\"b\":true}]"), handler.getValue());
        assertEquals("b", handler.getLastName());
    }

    /**
     * 验证每个数组/对象都获得独立的上下文对象，嵌套容器互不复用。
     */
    @Test
    @DisplayName("每个数组/对象都获得独立的处理器对象")
    void nestedContainersGetIndependentContexts() throws ParseException {
        List<JsonArray> arrays = new ArrayList<>();
        JsonProcessor<JsonArray, JsonObject> handler = new JsonProcessor<>() {
            @Override
            public JsonArray startArray() {
                JsonArray array = new JsonArray();
                arrays.add(array);
                return array;
            }
        };
        JsonParser.of(handler).parse("[[],[]]");
        assertEquals(3, arrays.size());
        assertNotSame(arrays.get(0), arrays.get(1));
        assertNotSame(arrays.get(0), arrays.get(2));
    }

    /**
     * 验证名称事件提供已解码的成员名，转义字符不会破坏名称与值的配对。
     */
    @Test
    @DisplayName("名称事件的值已解码，成员名中的转义不会影响配对")
    void objectNamesAreDecoded() throws ParseException {
        BuildingProcessor handler = new BuildingProcessor();
        JsonParser.of(handler).parse("{\"a\\nb\":1}");
        JsonObject object = handler.getValue().asObject();
        assertEquals(1, object.getInt("a\nb", -1));
        assertEquals("a\nb", handler.getLastName());
    }

    /**
     * 只重写部分事件，验证默认实现与上下文对象传递。
     */
    private static final class BuildingProcessor extends JsonProcessor<JsonArray, JsonObject> {
        private JsonValue value;
        private String name;

        @Override
        public void endNull() {
            value = Json.value(null);
        }

        @Override
        public void endBoolean(boolean bool) {
            value = Json.value(bool);
        }

        @Override
        public void endString(String string) {
            value = Json.value(string);
        }

        @Override
        public void endNumber(String string) {
            // 测试输入均为简单数字，用 double 解析后格式化即可还原
            value = Json.value(Double.parseDouble(string));
        }

        @Override
        public JsonArray startArray() {
            return new JsonArray();
        }

        @Override
        public void endArray(JsonArray array) {
            value = array;
        }

        @Override
        public void endArrayValue(JsonArray array) {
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
        public void endObjectName(JsonObject object, String memberName) {
            name = memberName;
        }

        @Override
        public void endObjectValue(JsonObject object, String memberName) {
            object.add(memberName, value);
        }

        /**
         * 返回最近一次完成的 JSON 值。
         *
         * @return 最近构建的 JsonValue
         */
        JsonValue getValue() {
            return value;
        }

        /**
         * 返回最近一次解析到的对象成员名。
         *
         * @return 最近的成员名
         */
        String getLastName() {
            return name;
        }
    }
}
