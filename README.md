<div style="text-align: center">

# ⚒️ forge

> 面向 JDK 21 的轻量化 Java 通用工具集，依赖精简、接口统一，让开发少写样板代码，多聚焦业务本身。

[![JDK 21+](https://img.shields.io/badge/JDK-21%2B-orange?logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/21/)
[![Version 0.1.0](https://img.shields.io/badge/version-0.1.0-blue?logo=apache-maven&logoColor=white)](pom.xml)
[![Servlet 6.1](https://img.shields.io/badge/Servlet-6.1-8cab3a?logo=jakartaee&logoColor=white)](https://jakarta.ee/specifications/servlet/6.1/)
[![License MIT](https://img.shields.io/badge/license-MIT-green.svg)](LICENSE)

</div>

---

## 📑 目录

- [🌟 项目亮点](#-项目亮点)
- [📦 模块一览](#-模块一览)
- [🚀 快速开始](#-快速开始)
- [🧩 核心能力](#-核心能力)
- [🗂️ 项目结构](#-项目结构)
- [🛠️ 构建与测试](#-构建与测试)
- [⚠️ 使用须知](#-使用须知)
- [📄 许可证](#-许可证)

## 🌟 项目亮点

| 图标  | 亮点            | 说明                                |
|:---:|---------------|-----------------------------------|
|  ☕  | **JDK 21 原生** | 使用 `StackWalker`、现代并发工具与模块化组织方式   |
| 🪶  | **零负担依赖**     | `forge-core` 不引入第三方运行时依赖          |
| 🧩  | **按需组合**      | 核心、Web、组件、全量聚合四类模块自由选择            |
| 🔌  | **可扩展**       | 基于 JDK `ServiceLoader` 的 SPI 注册中心 |
| 🛡️ | **防御式工具**     | 统一的判空、兜底与校验三层 API                 |
| 🧪  | **测试完备**      | 每个基础能力均配套单元测试                     |

## 📦 模块一览

| 图标 | 模块                                     | 定位                                         | 状态             |
|:--:|----------------------------------------|--------------------------------------------|----------------|
| 🧰 | [`forge-core`](forge-core)             | 核心基础模块：扩展、日志、预检查、基本类型、引用体系                 | ✅ 可用           |
| 🌐 | [`forge-servlet`](forge-servlet)       | 面向 Jakarta EE 10+ / Servlet 6.x 的 Web 工具集  | 🚧 骨架就绪，能力持续补充 |
| 🧱 | [`forge-components`](forge-components) | 基于 `forge-core` 的通用组件聚合                    | 🚧 待扩展         |
| 📦 | [`forge-all`](forge-all)               | 全量聚合模块，统一引入 `forge-core` 与 `forge-servlet` | ✅ 可用           |

### ➕ Maven 依赖按需选择其一

- 📦 全量聚合

```xml
<dependency>
    <groupId>io.github.apex-sx</groupId>
    <artifactId>forge-all</artifactId>
    <version>0.1.0</version>
</dependency>
```

- 🧰 核心能力

```xml
<dependency>
    <groupId>io.github.apex-sx</groupId>
    <artifactId>forge-core</artifactId>
    <version>0.1.0</version>
</dependency>
```

- 🌐 核心 + Servlet 工具

```xml
<dependency>
    <groupId>io.github.apex-sx</groupId>
    <artifactId>forge-servlet</artifactId>
    <version>0.1.0</version>
</dependency>
```

- 🧱 组件聚合

```xml
<dependency>
    <groupId>io.github.apex-sx</groupId>
    <artifactId>forge-components</artifactId>
    <version>0.1.0</version>
</dependency>
```

## 🚀 快速开始

### ✅ 环境要求

- ☕ **JDK 21 及以上**
- 📝 **UTF-8** 编码
- 📦 **Maven 3.9+**

### 🧪 第一个示例

```java
import forge.core.Logger;
import forge.core.Preflight;
import forge.core.PrimitiveType;

public class Demo {
    public static void main(String[] args) {
        // 📝 日志：%s 占位，最后一个 Throwable 自动输出异常
        Logger.info("forge 启动成功，参数：%s", "JDK 21");

        // 🛡️ 校验：判空 → 兜底 → 必填
        String name = Preflight.defaultIfEmpty(args.length > 0 ? args[0] : null, "forge");
        Preflight.requireNotEmpty(name, () -> "name 不能为空");

        // 🔢 类型：JLS 5.1.2 拓宽转换
        boolean ok = PrimitiveType.canAutoConvert(byte.class, int.class); // true
    }
}
```

## 🧩 核心能力

`forge-core` 的 `forge.core` 包提供以下基础能力，后续新增功能将持续追加到本节。

### 🔌 SPI 扩展注册中心 `Extension`

基于 JDK `ServiceLoader` 的扩展注册中心：扫描 SPI 实现的 `Extension.Tag` 元数据，按 `order` 升序排序（同序保持 SPI 声明顺序），全局缓存避免重复扫描，支持按 id、实现类、分类查询。

```java
Extension<MyService> registry = Extension.of(MyService.class);
List<MyService> all = registry.loadAll();
Optional<MyService> byId = registry.loadById("demo");
List<MyService> group = registry.loadByClassify("cache");
```

实现类需在 `META-INF/services` 下以 SPI 接口全限定名命名的文件中登记，并通过 `@Extension.Tag` 声明元数据：

```java
@Extension.Tag(id = "demo", classify = "cache", order = 10, singleton = true)
public class DemoService implements MyService { /* ... */ }
```

> ⚠️ 实现类需提供 `public` 无参构造；`id` 不得为空白或重复。重复实现类会在加载时抛出 `IllegalStateException`。`clearCache()` 可用于测试或热重载（需在无并发访问时调用）。

### 📝 统一日志门面 `Logger`

零依赖日志门面，内置 `console`（默认）、`jul`、`log4j`、`log4j2`、`slf4j` 五种工厂，也可通过 `addFactory` 注册自定义工厂。

- 🎯 使用 `StackWalker` 定位真实调用者，日志格式形如 `[时间] [级别] 调用类: 消息`
- 🧵 消息按 `String.format` 语义（`%s` 占位，非 `{}`），最后一个 `Throwable` 参数自动作为异常输出
- 🏷️ 支持线程级日志前缀、全局最低级别 `minimumLevel(Level)`、总开关 `openLogger()` / `closeLogger()` 与 `isEnabledXxx()` 级别探测
- 🚨 提供 `throwIfError` 等条件抛异常的 `throwIf` 族方法；`ERROR` 输出到 `System.err`

```java
Logger.global("slf4j");                                  // 切换全局日志器
Logger.info("用户 %s 登录成功", username);
if (Logger.isEnabledDebug()) {
    Logger.debug("请求参数：%s", params);
}
```

### 🛡️ 通用预检查 `Preflight`

无状态静态工具类，提供三层能力：

| 层级     | 方法前缀           | 行为                                |
|--------|----------------|-----------------------------------|
| 🔍 判断层 | `isXxx`        | 只返回判断结果                           |
| 🧯 兜底层 | `defaultIfXxx` | 不满足时返回默认值，不抛异常                    |
| 🚨 校验层 | `requireXxx`   | 不满足时抛出 `IllegalArgumentException` |

判空统一支持 `CharSequence`（空白视为空）、`Collection`、`Map`、`Optional` 与数组，其他类型仅判断 `null`；另提供集合包含关系、字符区间比较、自然数/正整数判断，以及支持 `?` 单字符、`*` 任意长度与 `\` 转义的通配符匹配。错误信息通过 `Supplier` 惰性构建，正常路径无字符串拼接开销。

```java
Preflight.isEmpty("   ");                               // true
Preflight.defaultIfEmpty(null, "default");              // "default"
Preflight.requireNotEmpty(name, () -> "name ");         // IllegalArgumentException
Preflight.isWildcardMatch("forge-core", "forge-*");     // true
```

### 🔢 基本类型枚举 `PrimitiveType`

描述八种原生类型及其包装类型，回答两类问题：

- 🧭 **类型归属**：`isBasicType`、`isPrimitive`、`isWrapper`、`of(Class)`
- 🔄 **自动转换**：`canAutoConvert(Class, Class)` 仅认可 JLS 5.1.2 拓宽转换（`byte → short → int → long → float → double`、`char → int → …`）

枚举还提供 `primitiveType()`、`wrapperType()`、`compatiblePrimitiveTypes()`、`rank()`、`byteSize()` 与 `canConvertTo` / `canAcceptFrom`。包装类型不参与自动转换，装箱/拆箱与窄化均不在支持范围内。

### 🔗 引用体系

| 图标 | 类型                          | 职责                                                                      |
|:--:|-----------------------------|-------------------------------------------------------------------------|
| 📌 | `Referential<T>`            | 定义引用的获取、设置、清除与身份判等约定                                                    |
| 🏭 | `ReferentialType`           | `STRONG` / `SOFT` / `WEAK` 三种引用包装的工厂，支持默认哈希码或身份哈希码，可注册 `ReferenceQueue` |
| 🔎 | `ReferentialSearchable`     | 可按缓存哈希码检索的强引用                                                           |
| 🧵 | `ReferentialThreadLocal<T>` | 以弱/软引用包装线程局部变量，避免线程池等长生命周期线程中的值滞留                                       |

全局守护线程负责消费回收队列，`pendingCleanupCount()` 可用于观测待清理数量。

```java
ReferentialThreadLocal<String> local = ReferentialThreadLocal.weak(String.class);
local.set("value");
try {
    // 业务处理；弱/软引用可能在任意时刻被回收，get() 后需判空
    String value = local.get();
} finally {
    local.remove(); // 建议显式清理
}
```

## 🗂️ 项目结构

```text
forge/
├── 📄 pom.xml                 # 父 POM：版本、依赖管理、插件与 Profile
├── 🧰 forge-core/             # 核心基础能力
│   └── forge.core             # Extension / Logger / Preflight / PrimitiveType / Referential*
├── 🌐 forge-servlet/          # Jakarta Servlet 工具集（规划中）
├── 🧱 forge-components/       # 通用组件聚合（规划中）
├── 📦 forge-all/              # 全量聚合模块
└── 📄 LICENSE
```

## 🛠️ 构建与测试

```bash
mvn clean install          # 🔨 构建全部模块
mvn -pl forge-core test    # 🧪 仅运行 forge-core 测试
```

## ⚠️ 使用须知

- 🧵 `ReferentialThreadLocal#set(null)` 等价于 `remove()`；弱/软引用`get()` 可能返回 `null`，调用方需自行判空并按需重建
- 🔥 `Extension.clearCache()` 与 `Extension.of()` 并发调用时不具备原子性，热重载应在无并发访问时进行
- 🌐 `forge-servlet` 中 `jakarta.servlet-api` 以 `provided` 作用域引入，运行时需由 Servlet 容器提供

## 📄 许可证

本项目采用 [MIT License](LICENSE)。
