/*
 * Copyright (c) 2026 版权所有。
 *
 * 未经版权所有者事先书面许可，任何人不得以任何方式复制、传播、修改本文件及相关代码。
 * 本代码按"现状"提供，不提供任何明示或暗示的担保，包括但不限于适销性、特定用途适用性的保证。
 * 在法律允许范围内，版权方不对因使用本代码产生的任何损失承担责任。
 *
 * @author ApexSX
 */
package forge.core;

import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * 提供线程局部引用变量的类，支持弱引用和软引用。
 *
 * <p>本类继承 {@link ThreadLocal}{@code <Object>}，但对外仍以 {@code T} 暴露：
 * 对弱/软引用而言，{@code ThreadLocalMap} 中存放的并不是业务值本身，而是一层
 * {@link Referential} 引用包装；这样即使线程长期存活（线程池、事件循环等），
 * 业务值仍可在垃圾回收器认为合适时被回收，避免强引用滞留造成的内存泄漏。
 *
 * <p>整体由三部分协作完成：
 * <ol>
 *   <li>{@link #GLOBAL_QUEUE}——所有实例、所有线程共享的 {@link ReferenceQueue}，
 *       弱/软引用被垃圾回收后会自动入队；</li>
 *   <li>{@link #PENDING}——全局待清理计数，配合引用包装内部的 {@code cleaned} 标志
 *       保证每个包装只被计数/清理一次，既是 {@link #pendingCleanupCount()} 的数据来源，
 *       也取代了原先按值判等的追踪表，避免哈希退化导致的条目无法移除；</li>
 *   <li>单线程守护清理器——阻塞等待队列（最长 500 毫秒），有引用入队时立即批量出队清理，
 *       使"线程设置值后不再调用 get()"的场景同样能被及时清理。</li>
 * </ol>
 *
 * <p>实例通过 {@link #weakWithInitial(Class, Supplier)}、{@link #weak(Class)}、
 * {@link #softWithInitial(Class, Supplier)}、{@link #soft(Class)} 创建。
 *
 * <p><b>使用注意：</b>
 * <ul>
 *   <li>弱/软引用可能在任意时刻被回收，{@link #get()} 在回收后返回 {@code null}，
 *       调用方需自行判断并按需重建；</li>
 *   <li>{@link #set(Object)} 传入 {@code null} 等价于 {@link #remove()}；</li>
 *   <li>线程结束或业务上不再需要该值时应显式调用 {@link #remove()} 以确定性释放；
 *       弱/软引用即使未调用 {@code remove()}，在引用值被回收后也会由清理线程自动扣减计数，
 *       但 {@code ThreadLocalMap} 条目只会在下次 {@code get()}/{@code set()}/{@code remove()}
 *       或线程结束时被清理。</li>
 * </ul>
 *
 * @param <T> 线程局部变量中存储的值的类型
 * @author ApexSX
 * @see Referential
 * @see ReferentialType
 */
@SuppressWarnings("unchecked")
public final class ReferentialThreadLocal<T> extends ThreadLocal<Object> {
    /**
     * 全局回收队列：所有实例、所有线程创建的弱/软引用共享同一个队列。
     * 引用被垃圾回收后会自动进入此队列，由守护清理线程统一出队处理。
     * 使用全局队列而非实例级队列，可避免每个 {@code ReferentialThreadLocal} 实例
     * 各自维护清理线程而导致的线程数量膨胀。
     */
    private static final ReferenceQueue<?> GLOBAL_QUEUE = new ReferenceQueue<>();
    /**
     * 当前已创建但尚未清理（显式清理或垃圾回收入队）的引用包装数量。
     * 仅用于监控与诊断，不作为业务逻辑判断依据。
     */
    private static final AtomicInteger PENDING = new AtomicInteger();
    /**
     * 供应商返回 null 时写入 ThreadLocalMap 的哨兵，避免每次 get 重复调用供应商
     */
    private static final Object NULL_VALUE = new Object();

    /*
     * 静态初始化：启动全局守护清理线程 "ReferentialThreadLocal-Cleaner"。
     * 采用阻塞式 remove(500) 而非固定频率轮询：队列为空时线程休眠不占 CPU，
     * 引用入队后立即返回并通过 poll() 批量排空队列；500 毫秒超时仅作为兜底唤醒。
     * 线程被中断时立即退出；其余异常被吞掉，避免清理循环因单次失败永久停止。
     */
    static {
        Thread cleaner = new Thread(() -> {
            while (true) {
                try {
                    Reference<?> ref = GLOBAL_QUEUE.remove(500L);
                    while (ref != null) {
                        if (ref instanceof Referential<?> referential) {
                            cleanup(referential);
                        }
                        ref = GLOBAL_QUEUE.poll();
                    }
                } catch (InterruptedException e) {
                    // 正常情况下无人中断该守护线程；若被中断则结束清理
                    Thread.currentThread().interrupt();
                    return;
                } catch (Throwable ignored) {
                    // 单线程清理器必须吞掉异常，避免意外错误导致后续清理永久停止
                }
            }
        }, "ReferentialThreadLocal-Cleaner");
        cleaner.setDaemon(true);
        // 避免守护线程持有创建方的 ClassLoader，防止容器热部署时类无法卸载
        cleaner.setContextClassLoader(null);
        // 阻塞等待几乎不消耗 CPU，保持普通优先级即可，避免与业务线程争抢
        cleaner.setPriority(Thread.NORM_PRIORITY);
        cleaner.start();
    }

    /**
     * 获取当前已创建、尚未清理的弱/软引用包装数量。
     *
     * <p>该值取自 {@link #PENDING} 的瞬时快照，仅用于监控与诊断
     * （例如观察清理线程是否正常工作、是否存在引用长期滞留），
     * 不应作为业务逻辑的判断依据。
     *
     * @return 待清理引用数量；在清理线程正常运行时，该值应随垃圾回收而逐步回落
     */
    public static int pendingCleanupCount() {
        return PENDING.get();
    }

    /**
     * 创建一个不带初始值的软引用线程局部变量。
     * 初始值将为null，直到显式设置值为止。
     *
     * @param <S>       线程局部变量的值类型
     * @param valueType 值的运行时类型
     * @return 新的软引用线程局部变量
     */
    public static <S> ReferentialThreadLocal<S> soft(Class<S> valueType) {
        return new ReferentialThreadLocal<>(valueType, ReferentialType.SOFT, null);
    }

    /**
     * 创建一个带有初始值的软引用线程局部变量。
     * 使用软引用允许对象在内存不足时被垃圾回收，但在正常情况下保持存活，
     * 适合承载可重建、体积较大的缓存类数据。
     *
     * <p>供应商在首次 {@link #get()} 时执行，每个线程最多执行一次；其返回值会被包装为软引用
     * 并纳入全局回收队列管理。
     *
     * @param <S>       线程局部变量的值类型
     * @param valueType 值的运行时类型
     * @param supplier  用于产生初始值的供应商函数；可为 {@code null}，表示不提供初始值，
     *                  此时在未显式设置值的情况下 {@link #get()} 返回 {@code null}
     * @return 新的软引用线程局部变量
     */
    public static <S> ReferentialThreadLocal<S> softWithInitial(Class<S> valueType, Supplier<? extends S> supplier) {
        return new ReferentialThreadLocal<>(valueType, ReferentialType.SOFT, supplier);
    }

    /**
     * 创建一个不带初始值的弱引用线程局部变量。
     * 初始值将为null，直到显式设置值为止。
     *
     * @param <S>       线程局部变量的值类型
     * @param valueType 值的运行时类型
     * @return 新的弱引用线程局部变量
     */
    public static <S> ReferentialThreadLocal<S> weak(Class<S> valueType) {
        return new ReferentialThreadLocal<>(valueType, ReferentialType.WEAK, null);
    }

    /**
     * 创建一个带有初始值的弱引用线程局部变量。
     * 使用弱引用可以确保当没有其他强引用指向对象时，该对象可以在下一次垃圾回收时被回收。
     *
     * <p>供应商在首次 {@link #get()} 时执行，每个线程最多执行一次；其返回值会被包装为弱引用
     * 并纳入全局回收队列管理。
     *
     * @param <S>       线程局部变量的值类型
     * @param valueType 值的运行时类型
     * @param supplier  用于产生初始值的供应商函数；可为 {@code null}，表示不提供初始值，
     *                  此时在未显式设置值的情况下 {@link #get()} 返回 {@code null}
     * @return 新的弱引用线程局部变量
     */
    public static <S> ReferentialThreadLocal<S> weakWithInitial(Class<S> valueType, Supplier<? extends S> supplier) {
        return new ReferentialThreadLocal<>(valueType, ReferentialType.WEAK, supplier);
    }

    /**
     * 清理单个引用包装，可被 GC 清理线程与 {@code get()/set()/remove()} 并发调用。
     *
     * <p>执行顺序：先调用 {@link Referential#markCleaned()}，只有首次标记成功才扣减
     * {@link #PENDING}，从而保证同一包装不会因"GC 入队"与"业务侧显式清理"双重路径被重复扣减；
     * 随后无条件调用 {@link Referential#clear()} 断开引用并重置缓存哈希码。
     *
     * @param ref 待清理的引用包装
     */
    private static void cleanup(Referential<?> ref) {
        if (ref.markCleaned()) {
            PENDING.decrementAndGet();
        }
        ref.clear();
    }

    /**
     * 值的运行时类型，由静态工厂方法固定，创建后不可变。
     */
    private final Class<T> valueType;
    /**
     * 创建引用包装时使用的引用类型，由静态工厂方法固定，创建后不可变。
     * 为 {@link ReferentialType#STRONG} 时仍会创建 {@link ReferentialType.StrongReference} 包装，
     * 但不注册引用队列、不参与 {@link #PENDING} 计数。
     */
    private final ReferentialType referentialType;
    /**
     * 初始值供应商。
     * 为 {@code null} 表示不提供初始值，此时 {@link #initialValue()} 返回 {@code null}。
     */
    private final Supplier<? extends T> initialValue;

    /**
     * 私有构造函数，用于创建ReferentialThreadLocal实例
     *
     * @param valueType       值的运行时类型
     * @param referentialType 引用类型（强引用、弱引用或软引用）
     * @param initialValue    初始值供应商
     */
    private ReferentialThreadLocal(Class<T> valueType, ReferentialType referentialType, Supplier<? extends T> initialValue) {
        this.valueType = Objects.requireNonNull(valueType, "valueType");
        this.referentialType = referentialType;
        this.initialValue = initialValue;
    }

    /**
     * 不在 ThreadLocal 默认初始化钩子中调用供应商：{@link #set(Object)} 与 {@link #remove()}
     * 内部都会读取底层值，若在此处初始化会带来无意义的供应商调用与包装分配。
     * 真正的初始化推迟到 {@link #get()} 中按需完成。
     */
    @Override
    protected Object initialValue() {
        return null;
    }

    /**
     * 获取当前线程在此线程局部变量中的值。
     * 如果变量对当前线程没有值且配置了供应商，则首次调用时由供应商生成并包装该值。
     * 如果引用中的值已被垃圾回收，则返回null。
     *
     * <p>处理流程：
     * <ol>
     *   <li>从底层 {@link ThreadLocal} 取出 {@link Referential} 包装；尚未设置且配置了供应商时，
     *       在此处一次性初始化（供应商返回 null 时缓存哨兵，避免重复调用）；</li>
     *   <li>包装存在且引用值仍存活时，直接返回该值；</li>
     *   <li>包装存在但引用值已被垃圾回收（或被清除）时，幂等清理该包装、
     *       调用 {@code super.remove()} 移除底层条目，然后返回 {@code null}。</li>
     * </ol>
     *
     * @return 当前线程的此线程局部变量的值；引用不存在或引用值已被回收时返回 {@code null}
     */
    @Override
    public T get() {
        Object object = super.get();
        if (object == null && initialValue != null) {
            T value = initialValue.get();
            object = value == null ? NULL_VALUE : create(value);
            super.set(object);
        }
        if (object instanceof Referential<?> referential) {
            T value = (T) referential.get();
            if (value != null) {
                return value;
            }
            cleanup(referential);
            super.remove();
        }
        return null;
    }

    /**
     * 将当前线程的此线程局部变量副本设置为指定值。
     * 大多数子类不需要重写此方法，而是完全依赖{@link #initialValue}方法来设置线程局部变量的值。
     *
     * <p>实现说明：
     * <ul>
     *   <li>传入 {@code null} 等价于 {@link #remove()}，即清理并移除当前线程的值；</li>
     *   <li>传入非 {@code null} 时，会先幂等清理此前的引用包装，避免旧包装继续被追踪；</li>
     *   <li>强引用类型会创建 {@link ReferentialType.StrongReference} 包装，但不注册
     *       {@link #GLOBAL_QUEUE}、不产生全局追踪开销；弱/软引用类型则创建新包装、
     *       注册到 {@link #GLOBAL_QUEUE} 并计入 {@link #PENDING}。</li>
     * </ul>
     *
     * @param value 要存储在当前线程副本中的值；类型必须与创建时传入的 {@code Class<T>} 匹配；
     *              为 {@code null} 时移除当前线程的值
     * @throws ClassCastException 当 {@code value} 与声明的值类型不匹配时抛出
     */
    @Override
    public void set(Object value) {
        if (value == null) {
            remove();
            return;
        }
        T typed = valueType.cast(value);
        Object old = super.get();
        if (old instanceof Referential<?> referential) {
            cleanup(referential);
        }
        super.set(create(typed));
    }

    /**
     * 移除当前线程在此线程局部变量中的值，并释放相关引用。
     *
     * <p>执行步骤：
     * <ol>
     *   <li>取出当前线程持有的 {@link Referential} 包装；</li>
     *   <li>若包装非空，则幂等扣减待清理计数并清空引用值与缓存的哈希码；</li>
     *   <li>最后调用父类 {@link ThreadLocal#remove()} 移除 {@code ThreadLocalMap} 中的条目，
     *       避免线程池场景下条目随线程长期存活。</li>
     * </ol>
     *
     * <p>当追踪计数已在 {@link #get()} 或清理线程中完成时，此方法对这些包装是幂等的。
     */
    @Override
    public void remove() {
        Object old = super.get();
        if (old instanceof Referential<?> referential) {
            cleanup(referential);
        }
        super.remove();
    }

    /**
     * 创建与当前引用类型匹配的包装：弱/软引用会注册到全局队列并计入待清理数，
     * 强引用直接创建包装而不参与追踪。哈希码采用身份哈希，避免调用业务对象的
     * {@code hashCode()}。
     */
    private Referential<T> create(T value) {
        if (referentialType == ReferentialType.STRONG) {
            return referentialType.createWithIdentityHashCode(value);
        }
        Referential<T> referential = referentialType.createWithIdentityHashCode(value, (ReferenceQueue<? super T>) GLOBAL_QUEUE);
        PENDING.incrementAndGet();
        return referential;
    }
}
