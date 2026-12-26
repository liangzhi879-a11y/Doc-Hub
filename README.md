# Doc-Hub (文枢)

企业级智能文档生成平台，支持 Word、Excel、PDF 格式。通过 API 接收结构化数据与模板，按模板渲染生成标准文档，并以 **Dify 工具插件** 形式无缝接入 AI 工作流。

## 特性

- **多格式生成**：支持 Word (.docx)、Excel (.xlsx)、PDF 格式文档生成
- **模板引擎**：基于 poi-tl（Word）和 EasyExcel（Excel），支持文本、图片、动态表格、条件块、列表等渲染
- **PDF 转换**：通过 Gotenberg（LibreOffice 引擎）将生成文档转换为 PDF
- **在线编辑器**：Vue3 + Vite 前端，可视化编辑模板样式（logo、页眉页脚、字体、表格）
- **Dify 插件**：封装为 .difypkg 插件，支持动态 Schema 联动，输出文件 URL 或 Base64
- **多租户隔离**：API Key 认证 + 租户级模板库与文件空间隔离
- **可观测性**：Prometheus 指标 + 健康检查端点 + 结构化 JSON 日志
- **安全加固**：防路径遍历、HTML 转义、文件大小限制、SHA-256 哈希存证（可选）
- **Docker 部署**：一条 docker compose up -d 启动全部服务

## 技术栈

| 组件 | 技术 |
|------|------|
| 后端框架 | Spring Boot 3.3 + Java 17 |
| Word 引擎 | poi-tl 1.12.2 |
| Excel 引擎 | EasyExcel 4.0.3 |
| PDF 转换 | Gotenberg 8 (LibreOffice) |
| 前端编辑器 | Vue 3 + Vite |
| 数据库 | H2（本地）/ PostgreSQL（生产） |
| 对象存储 | 本地文件系统 / MinIO |
| 缓存 | Caffeine |
| 可观测性 | Micrometer + Prometheus + Logstash |
| 容器化 | Docker + Docker Compose |

## 快速开始

### 前置要求

- Docker & Docker Compose
- Java 17+（本地开发）
- Maven 3.9+（本地开发）

### Docker 一键部署

`ash
# 克隆仓库
git clone https://github.com/liangzhi879-a11y/Doc-Hub.git
cd Doc-Hub

# 启动所有服务
docker compose up -d
` 

启动后访问：

| 服务 | 地址 |
|------|------|
| API 服务 | http://localhost:8080 |
| 在线编辑器 | http://localhost:3001 |
| Gotenberg | http://localhost:3000 |
| MinIO 控制台 | http://localhost:9001 |
| Prometheus 指标 | http://localhost:8080/actuator/prometheus |
| 健康检查 | http://localhost:8080/actuator/health |

### 本地开发

`ash
# 后端
cd doc-gen
./mvnw spring-boot:run

# 前端
cd doc-editor
npm install
npm run dev
` 

## 项目结构

` 
doc-gen/           # Java 后端（Spring Boot）
  src/
    main/java/com/dochub/
      api/          # REST 控制器、DTO、过滤器
      application/  # 业务服务层
      domain/       # 领域模型、引擎接口
      infrastructure/ # 引擎实现、PDF、存储、安全、可观测性
    resources/      # 配置、SQL 迁移
  pom.xml
doc-editor/        # Vue3 前端编辑器
  src/
    App.vue
    main.js
dify-plugin/       # Dify 工具插件
gotenberg-custom/  # Gotenberg 自定义镜像（中文字体）
tests/             # 性能测试脚本
docker-compose.yml # 多服务编排
` 

## API 示例

### 上传模板

`ash
curl -X POST http://localhost:8080/api/v1/templates \
  -H "X-API-Key: your_api_key" \
  -F "file=@template.docx" \
  -F "name=我的模板"
` 

### 生成文档

`ash
curl -X POST http://localhost:8080/api/v1/generate \
  -H "Content-Type: application/json" \
  -H "X-API-Key: your_api_key" \
  -d '{"templateId":"xxx","outputFormat":"docx","dataJson":{"name":"张三","date":"2026-06-18","amount":9999.99}}'
` 

## 模板语法

### Word 模板（poi-tl）

- {{name}}  文本占位符
- {{#table}}  动态表格
- {{@img}}  图片占位符
- 支持管道函数：{{date | format:yyyy-MM-dd}}`n
### Excel 模板（EasyExcel）

- {.name}  文本占位符
- {.list.name}  列表填充

详细语法见 [doc-gen/docs/TEMPLATE_GUIDE.md](doc-gen/docs/TEMPLATE_GUIDE.md)

## 文档

- [部署指南](doc-gen/docs/DEPLOY.md)
- [开发规范](doc-gen/docs/DEVELOPMENT.md)
- [模板制作指南](doc-gen/docs/TEMPLATE_GUIDE.md)
- [编辑器使用手册](doc-gen/docs/EDITOR_GUIDE.md)
- [Dify 插件说明](doc-gen/docs/DIFY_PLUGIN.md)
- [性能测试报告](doc-gen/docs/PERFORMANCE_REPORT.md)

## AI 开发辅助声明

本项目在开发过程中使用了 AI 编程助手（Trae IDE）进行代码生成、代码审查、调试辅助和文档撰写。所有 AI 生成的代码均已通过人工审查和测试验证。

## 开源协议

本项目基于 [MITNC-1.0（MIT + NO CLAUDE）](LICENSE) 开源。