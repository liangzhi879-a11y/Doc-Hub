# DocHub Dify 插件安装指南

## 概述

DocHub 文档生成器插件（`document-generator.difypkg`）可将 DocHub 的文档生成能力接入 Dify 1.3.0+ 工作流。安装后，Dify 用户可在工作流中选择模板、填入数据、直接生成 Word/Excel/PDF 文档。

## 前置条件

- Dify 1.3.0+ 实例（自部署或云服务）
- DocHub 服务已部署并可访问（需提供 Base URL）
- DocHub API Key（从管理后台获取）

## 安装步骤

### 1. 打包插件

在项目根目录执行打包脚本：

**Linux/macOS：**
```bash
cd dify-plugin
bash package.sh
```

**Windows：**
```powershell
cd dify-plugin
powershell -File package.ps1
```

打包完成后，在 `dify-plugin/` 目录下生成 `document-generator.difypkg` 文件。

### 2. 导入 Dify

1. 登录 Dify 管理后台
2. 进入「插件」页面
3. 点击「上传插件」
4. 选择 `document-generator.difypkg` 文件上传
5. 等待安装完成

### 3. 配置凭据

安装完成后，需要配置插件凭据：

1. 在插件列表中找到「文档生成器」
2. 点击「配置」
3. 填写以下信息：
   - **API Key**：DocHub 的 API Key（X-API-Key 请求头的值）
   - **Base URL**：DocHub 服务地址（如 `http://localhost:8080`）

## 工具说明

### generate_document（通用文档生成）

选择模板后动态加载数据输入表单，填入数据生成文档。

**参数：**
| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| template_id | 下拉选择 | 是 | 从模板列表选择 |
| data_json | 动态表单 | 是 | 根据模板 Schema 自动生成输入表单 |
| output_format | 下拉选择 | 否 | 输出格式：docx（默认）/ xlsx / pdf |

**动态 Schema 联动：**
- 选择 `template_id` 后，Dify 自动请求 `/api/v1/templates/{id}/schema` 获取 JSON Schema
- 根据返回的 Schema 渲染数据输入表单
- 如果动态 Schema 不可用，回退为手动 JSON 输入模式

### generate_contract（合同生成）

使用显式业务参数生成合同文档。

**参数：**
| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| party_a | 文本 | 是 | 甲方名称 |
| party_b | 文本 | 是 | 乙方名称 |
| amount | 数值 | 是 | 合同金额 |
| sign_date | 文本 | 否 | 签约日期（YYYY-MM-DD） |
| contract_subject | 文本 | 否 | 合同标的 |
| output_format | 下拉选择 | 否 | 输出格式：docx（默认）/ pdf |

### generate_report（报表生成）

使用显式业务参数生成报表文档。

**参数：**
| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| title | 文本 | 是 | 报表标题 |
| period | 文本 | 否 | 报告期（如 2025-Q1） |
| department | 文本 | 否 | 部门名称 |
| output_format | 下拉选择 | 否 | 输出格式：xlsx（默认）/ pdf |

## 在工作流中使用

### 示例：合同生成工作流

1. 添加「文档生成器 > generate_contract」工具节点
2. 配置参数映射：
   - `party_a` → 从上游节点获取甲方名称
   - `party_b` → 从上游节点获取乙方名称
   - `amount` → 从上游节点获取金额
3. 工具执行后返回 `file_url` 和 `file_base64`
4. 后续节点可使用 `file_url` 发送邮件或上传云盘

### 示例：动态模板选择工作流

1. 添加「文档生成器 > generate_document」工具节点
2. 用户选择模板后，表单自动渲染
3. 填入数据后生成文档
4. 返回文件 URL 供后续使用

## API 端点映射

插件调用的 DocHub API 端点：

| 端点 | 方法 | 用途 |
|------|------|------|
| `/api/v1/templates/options` | GET | 获取模板选项列表 |
| `/api/v1/templates/{id}/schema` | GET | 获取模板 JSON Schema |
| `/api/v1/generate` | POST | 通用文档生成 |
| `/api/v1/scenarios/contract` | POST | 合同场景生成 |
| `/api/v1/scenarios/report` | POST | 报表场景生成 |
| `/api/v1/files/download` | GET | 文件下载 |

## 故障排查

### 插件安装失败
- 确认 Dify 版本 ≥ 1.3.0
- 确认 `.difypkg` 文件完整（重新打包）

### 连接失败
- 确认 DocHub 服务可从 Dify 实例访问
- 确认 Base URL 正确（不含末尾斜杠）
- 确认 API Key 有效

### 模板列表为空
- 确认 DocHub 中已上传模板
- 确认 API Key 对应的租户下有模板

### 动态 Schema 不加载
- 确认模板已正确提取 Schema（上传时自动提取）
- 检查 DocHub 日志是否有异常
- 降级为手动 JSON 输入模式

## 文件结构

```
dify-plugin/
├── manifest.yaml                    # 插件清单
├── provider/
│   └── document_generator.yaml      # Provider 配置
├── tools/
│   ├── generate_document.yaml       # 通用文档生成工具
│   ├── generate_contract.yaml       # 合同生成工具
│   └── generate_report.yaml         # 报表生成工具
├── _assets/
│   └── icon.svg                     # 插件图标
├── package.sh                       # Linux/macOS 打包脚本
└── package.ps1                      # Windows 打包脚本
```
