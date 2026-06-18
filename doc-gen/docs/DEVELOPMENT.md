# DOC-Hub（文枢）开发规范

## 1. 分层约定

### 1.1 分层架构

```
api/              → 控制器、DTO（接收请求、参数校验、返回响应）
application/      → 用例编排服务（编排领域对象与基础设施适配器）
domain/           → 领域模型、SPI 接口、领域异常（承载核心业务规则）
infrastructure/   → 基础设施适配器（实现 SPI，对接外部系统）
```

### 1.2 依赖方向

```
api → application → domain ← infrastructure
```

- **api** 只能依赖 **application**，禁止直接依赖 domain 或 infrastructure
- **application** 依赖 **domain**（通过 SPI 接口），通过依赖注入获取 infrastructure 实现
- **domain** 不依赖任何其他层，完全独立，不引入 Spring 框架
- **infrastructure** 依赖 **domain**（实现 SPI 接口），禁止反向依赖

### 1.3 各层职责

| 层 | 职责 | 关键约束 |
|---|---|---|
| api | 接收外部请求，参数校验，调用 Application 层用例，返回响应 | 不包含业务逻辑 |
| application | 编排领域对象与基础设施适配器，实现业务用例 | 不包含业务规则，业务规则由 Domain 层承载 |
| domain | 承载核心业务规则与领域概念，定义 SPI | 不依赖任何外部框架，纯 POJO |
| infrastructure | 实现 Domain 层 SPI，对接外部系统 | 可引入具体技术框架 |

---

## 2. SPI 扩展规范

### 2.1 新增 TemplateEngine 实现

1. 在 `domain/template` 包下定义 SPI 接口（如 `TemplateEngine`）
2. 在 `infrastructure/engine/<format>` 包下创建实现类
3. 实现类标注 `@Component`（或 `@Service`），注册为 Spring Bean
4. 通过 `@ConditionalOnProperty` 控制引擎启用/禁用
5. 在 `application.yml` 中增加对应引擎的配置项

### 2.2 示例

```java
// 1. Domain 层定义 SPI
public interface TemplateEngine {
    String supportedFormat();
    byte[] render(TemplateDefinition definition, Map<String, Object> data);
}

// 2. Infrastructure 层实现
@Component
@ConditionalOnProperty(name = "dochub.engine.word.enabled", havingValue = "true")
public class WordTemplateEngine implements TemplateEngine {
    @Override
    public String supportedFormat() { return "docx"; }
    // ...
}
```

---

## 3. 命名规范

### 3.1 类名

| 类型 | 命名规则 | 示例 |
|---|---|---|
| 领域模型 | 名词，无后缀 | `TemplateDefinition`, `RenderContext` |
| SPI 接口 | 名词，无后缀 | `TemplateEngine`, `StorageProvider` |
| 应用服务 | 名词 + `Service` | `DocumentGenService` |
| 控制器 | 名词 + `Controller` | `DocumentController` |
| DTO | 名词 + `Request` / `Response` | `GenDocumentRequest` |
| 异常 | 名词 + `Exception` | `TemplateNotFoundException` |
| 配置属性 | 名词 + `Properties` | `GotenbergProperties` |
| 基础设施实现 | 名词 + 引擎/适配器 | `WordTemplateEngine`, `LocalStorageProvider` |

### 3.2 方法名

- 领域方法：动词 + 名词，如 `loadTemplate()`, `renderDocument()`
- 查询方法：`find` / `get` + 名词，如 `findById()`, `getTemplateContent()`
- 布尔判断：`is` / `has` / `supports` + 名词，如 `supportsFormat()`

### 3.3 常量

- 全大写下划线分隔：`DEFAULT_TIMEOUT_SECONDS`
- 在所属类中声明为 `private static final`

---

## 4. 异常规范

### 4.1 领域异常体系

```
DocHubException (基类，抽象)
├── TemplateNotFoundException    - 模板未找到
├── RenderException             - 渲染失败
├── SchemaValidationException   - 数据 Schema 校验失败
└── PdfConversionException      - PDF 转换失败
```

### 4.2 规范

- 所有自定义异常继承自 `DocHubException`
- 异常必须携带错误码（`errorCode`），便于前端国际化与日志检索
- 异常消息使用中文，面向开发者可读
- 禁止在异常消息中暴露系统内部信息（如堆栈、SQL）
- Infrastructure 层捕获第三方异常后，转换为领域异常抛出

### 4.3 示例

```java
public class DocHubException extends RuntimeException {
    private final String errorCode;

    public DocHubException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public DocHubException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
}
```

---

## 5. 日志规范

### 5.1 框架

- 使用 SLF4J + Logback
- 禁止使用 `System.out.println()`
- Lombok 类使用 `@Slf4j` 注解

### 5.2 结构化日志

日志必须包含业务上下文，便于问题排查：

```java
log.info("模板渲染完成 [templateId={}, tenantId={}, duration={}ms]",
    templateId, tenantId, duration);
```

### 5.3 日志级别

| 级别 | 使用场景 |
|---|---|
| ERROR | 系统异常，需要立即关注（如 PDF 转换服务不可用） |
| WARN | 业务异常，可自动恢复（如模板缓存未命中） |
| INFO | 关键业务节点（如文档生成完成、模板加载） |
| DEBUG | 调试信息，生产环境默认关闭 |

### 5.4 上下文要求

- 关键操作日志必须包含 `templateId` 和 `tenantId`
- 使用 MDC 传递上下文，避免方法参数层层传递

---

## 6. 测试规范

### 6.1 测试分类

| 类型 | 位置 | 标注 | 说明 |
|---|---|---|---|
| 单元测试 | `src/test/java` 对应包下 | 无特殊标注 | 测试 domain / infrastructure 单个类 |
| 集成测试 | `src/test/java` 对应包下 | `@IntegrationTest` | 需要 Spring 上下文的测试 |

### 6.2 测试命名

方法名采用 `shouldXxxWhenYyy` 格式：

```java
@Test
void shouldThrowTemplateNotFoundExceptionWhenTemplateNotExists() {
    // ...
}

@Test
void shouldRenderDocumentWhenValidTemplateAndData() {
    // ...
}
```

### 6.3 测试结构

遵循 Given-When-Then 模式：

```java
@Test
void shouldReturnTemplateWhenTemplateExists() {
    // Given
    String templateId = "tpl-001";
    // When
    TemplateDefinition result = engine.load(templateId);
    // Then
    assertThat(result).isNotNull();
    assertThat(result.getId()).isEqualTo(templateId);
}
```

### 6.4 测试配置

集成测试使用 `application-test.yml` 配置，禁用外部依赖（如 Gotenberg 重试）。

---

## 7. 提交规范

### 7.1 Conventional Commits

```
<type>(<scope>): <description>

[optional body]

[optional footer]
```

### 7.2 Type 列表

| Type | 说明 |
|---|---|
| feat | 新功能 |
| fix | Bug 修复 |
| refactor | 重构（不改变外部行为） |
| docs | 文档变更 |
| test | 测试相关 |
| chore | 构建/工具变更 |
| ci | CI 配置变更 |

### 7.3 Scope

- `template` - 模板引擎相关
- `engine` - 文档渲染引擎
- `pdf` - PDF 转换
- `storage` - 存储适配
- `core` - 核心领域

### 7.4 示例

```
feat(engine): 新增 Word 模板渲染引擎

基于 poi-tl 实现 TemplateEngine SPI，支持文本、图片、表格占位符渲染。

Closes #12
```
