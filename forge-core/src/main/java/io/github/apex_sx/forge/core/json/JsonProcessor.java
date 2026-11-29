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

/**
 * 解析器事件的处理器。把该类的实例交给 {@link JsonParser} 后，
 * 解析器在读取输入时会按顺序回调这里的方法。
 * <p>
 * 所有方法的默认实现都是空操作，子类只需重写自己关心的方法。
 * <code>start*</code> 方法在该元素的首字符处触发，<code>end*</code> 方法在该元素
 * 最后一个字符被读取之后触发。例如字符串事件的触发位置：
 * </p>
 *
 * <pre>
 * ["lorem ipsum"]
 *  ^            ^
 *  startString  endString
 * </pre>
 * <p>
 * 数组和对象使用“处理器对象”来承载上下文：{@link #startArray()} 与
 * {@link #startObject()} 的返回值会作为参数传给该容器后续的所有事件，
 * 因此子类可以在其中保存中间结果。例如解析 {@code [1,2]} 的完整事件序列为：
 * </p>
 *
 * <pre>
 * startArray() → A
 * startArrayValue(A) → startNumber() → endNumber("1") → endArrayValue(A)
 * startArrayValue(A) → startNumber() → endNumber("2") → endArrayValue(A)
 * endArray(A)
 * </pre>
 * <p>
 * 对象的事件在值事件之外多出一对名称事件：
 * {@code startObjectName → endObjectName → startObjectValue → ... → endObjectValue}。
 * 若不需要保存上下文，startArray/startObject 可以返回 {@code null}，
 * 该值会原样传回后续事件。
 * </p>
 *
 * @param <A> JSON 数组所使用的处理器对象类型
 * @param <O> JSON 对象所使用的处理器对象类型
 * @author ApexSX
 * @see JsonParser
 */
public abstract class JsonProcessor<A, O> {
    /**
     * 表示遇到 <code>null</code> 字面量的开始，此时解析器正位于首字符 'n'。
     * 与 {@link #endNull()} 成对出现。
     */
    public void startNull() {
    }

    /**
     * 表示 <code>null</code> 字面量读取完毕，此时已经越过最后一个 'l'。
     * 需要构建结果树的处理器可在此把 null 值保存到当前上下文。
     */
    public void endNull() {
    }

    /**
     * 表示遇到布尔字面量的开始，此时 {@code current} 指向 't' 或 'f'。
     * 与 {@link #endBoolean(boolean)} 成对出现。
     */
    public void startBoolean() {
    }

    /**
     * 表示布尔字面量读取完毕。
     *
     * @param value 解析得到的布尔值，分别对应 {@code true} 和 {@code false} 字面量
     */
    public void endBoolean(boolean value) {
    }

    /**
     * 表示遇到字符串的开始引号。
     * 该方法同时用于普通字符串值和对象成员名，二者无法从该方法本身区分。
     */
    public void startString() {
    }

    /**
     * 表示字符串读取完毕（结束引号已读取）。
     * 转义序列在回调前已经解码完毕，例如 {@code \n} 会作为单个换行符传入。
     *
     * @param string 解码后的字符串内容，不含引号
     */
    public void endString(String string) {
    }

    /**
     * 表示遇到数字的首字符（可能是负号）。
     * 与 {@link #endNumber(String)} 成对出现。
     */
    public void startNumber() {
    }

    /**
     * 表示数字读取完毕。
     *
     * @param string 数字在输入中的原始文本，例如 {@code 1.50} 或 {@code -2e+3}，
     *               解析器不会做数值转换或格式化
     */
    public void endNumber(String string) {
    }

    /**
     * 表示遇到数组的开始方括号 <code>'['</code>。
     * <p>
     * 返回值是该数组的处理器对象，会作为参数传给该数组的每一次
     * {@link #startArrayValue(Object) startArrayValue()}、
     * {@link #endArrayValue(Object) endArrayValue()} 和
     * {@link #endArray(Object) endArray()} 调用。子类可以在其中保存已解析的元素；
     * 嵌套数组会得到各自独立的处理器对象。
     * </p>
     *
     * @return 该数组的处理器；不关心数组内容时可返回 {@code null}
     */
    public A startArray() {
        return null;
    }

    /**
     * 表示数组的结束方括号 <code>']'</code> 已读取。
     * 此时所有子元素的 end 事件都已经触发，适合在此完成数组的组装。
     *
     * @param array 由 {@link #startArray()} 返回的数组处理器；未返回时为 {@code null}
     */
    public void endArray(A array) {
    }

    /**
     * 表示即将读取一个数组元素，触发于该元素具体类型的 start 事件之前。
     * 解析器会在逗号之后、空白跳过之后调用该方法。
     *
     * @param array 由 {@link #startArray()} 返回的数组处理器；未返回时为 {@code null}
     */
    public void startArrayValue(A array) {
    }

    /**
     * 表示一个数组元素读取完毕，触发于该元素具体类型的 end 事件之后。
     * 典型用法是把“最近完成的值”加入参数指向的容器。
     *
     * @param array 由 {@link #startArray()} 返回的数组处理器；未返回时为 {@code null}
     */
    public void endArrayValue(A array) {
    }

    /**
     * 表示遇到对象的开始花括号 <code>'{'</code>。
     * <p>
     * 返回值是该对象的处理器对象，会作为参数传给该对象的每一次名称/值事件：
     * {@link #startObjectName(Object) startObjectName()}、
     * {@link #endObjectName(Object, String) endObjectName()}、
     * {@link #startObjectValue(Object, String) startObjectValue()}、
     * {@link #endObjectValue(Object, String) endObjectValue()} 和
     * {@link #endObject(Object) endObject()}。
     * 嵌套对象会得到各自独立的处理器对象。
     * </p>
     *
     * @return 该对象的处理器；不关心对象内容时可返回 {@code null}
     */
    public O startObject() {
        return null;
    }

    /**
     * 表示对象的结束花括号 <code>'}'</code> 已读取。
     * 此时所有成员事件都已触发，适合在此完成对象的组装。
     *
     * @param object 由 {@link #startObject()} 返回的对象处理器；未返回时为 {@code null}
     */
    public void endObject(O object) {
    }

    /**
     * 表示即将读取一个成员名称，此时解析器正位于名称的开始引号处。
     * 名称内部的字符串事件仍会调用 {@link #startString()} / {@link #endString(String)}。
     *
     * @param object 由 {@link #startObject()} 返回的对象处理器；未返回时为 {@code null}
     */
    public void startObjectName(O object) {
    }

    /**
     * 表示成员名称读取完毕，解码后的名称通过参数传入。
     * 处理器通常会记下该名称，供随后的值事件使用。
     *
     * @param object 由 {@link #startObject()} 返回的对象处理器；未返回时为 {@code null}
     * @param name   解析得到的成员名称，转义已解码
     */
    public void endObjectName(O object, String name) {
    }

    /**
     * 表示冒号已读取，即将读取该成员的值。
     * 无论值是字符串、数字、数组还是对象，都会调用该方法。
     *
     * @param object 由 {@link #startObject()} 返回的对象处理器；未返回时为 {@code null}
     * @param name   已经解析完成的成员名称
     */
    public void startObjectValue(O object, String name) {
    }

    /**
     * 表示一个成员值读取完毕，触发于该值具体类型的 <code>end</code> 事件之后。
     * 典型用法是把“最近完成的值”以 {@code name} 为键加入参数指向的对象。
     *
     * @param object 由 {@link #startObject()} 返回的对象处理器；未返回时为 {@code null}
     * @param name   该值所属成员的名称
     */
    public void endObjectValue(O object, String name) {
    }
}
