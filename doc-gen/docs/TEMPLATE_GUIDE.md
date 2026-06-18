# DocHub 模板制作指南

## 概述

DocHub 使用 Apache POI 和 EasyExcel 作为模板引擎，支持在 Word（.docx）和 Excel（.xlsx）文档中定义占位符，运行时用业务数据替换占位符生成最终文档。

## Word 模板制作

### 占位符语法

Word 模板使用 `{{占位符名称}}` 语法，支持以下格式：

| 语法 | 说明 | 示例 |
|------|------|------|
| `{{name}}` | 文本替换 | `{{party_a}}` → 甲方公司 |
| `{{name | fn}}` | 管道函数 | `{{amount | moneyUpper}}` → 壹万元整 |
| `{{#name}}...{{/name}}` | 列表循环 | 表格行循环 |
| `{{?name}}...{{/name}}` | 条件渲染 | 满足条件才显示 |

### 支持的管道函数

| 函数 | 说明 | 示例 |
|------|------|------|
| `moneyUpper` | 金额转大写 | 1234.56 → 壹仟贰佰叁拾肆元伍角陆分 |
| `dateFormat` | 日期格式化 | 2026-06-17 → 2026年06月17日 |
| `default` | 默认值 | 空值时显示默认值 |

### 创建 Word 模板步骤

1. **打开 Microsoft Word**，创建新文档
2. **编写文档内容**，在需要动态替换的位置插入占位符
3. **保存为 .docx 格式**

### 示例：合同模板

```
合同编号：{{contract_no}}

甲方：{{party_a}}
乙方：{{party_b}}

根据《中华人民共和国合同法》，甲乙双方就{{contract_subject}}事宜，达成如下协议：

第一条 合同金额
本合同总金额为人民币 {{amount}} 元（大写：{{amount | moneyUpper}}）。

第二条 签约日期
本合同于 {{sign_date | dateFormat}} 签署。

甲方（盖章）：{{party_a}}
乙方（盖章）：{{party_b}}
日期：{{sign_date}}
```

### 表格循环

在表格中使用 `{{#items}}` 和 `{{/items}}` 实现行循环：

| 序号 | 名称 | 数量 | 单价 |
|------|------|------|------|
| {{#items}} | | | |
| {{index}} | {{name}} | {{qty}} | {{price}} |
| {{/items}} | | | |

### 上传模板

1. 访问 DocHub API 或控制台
2. 使用 `POST /api/v1/templates` 上传 .docx 文件
3. 系统自动提取占位符并生成 JSON Schema
4. 后续生成文档时，按 Schema 输入数据即可

## Excel 模板制作

### 占位符语法

Excel 模板使用 `{.字段名}` 语法：

| 语法 | 说明 | 示例 |
|------|------|------|
| `{.name}` | 单值替换 | `{.title}` → 报表标题 |
| `{.list.字段}` | 列表填充 | `{.items.name}` → 列表中的 name 字段 |

### 创建 Excel 模板步骤

1. **打开 Microsoft Excel**，创建新工作簿
2. **设计报表布局**，在单元格中插入占位符
3. **保存为 .xlsx 格式**

### 示例：报表模板

```
A1: {.title}
A2: 报告期：{.period}
A3: 部门：{.department}

A5: 序号    B5: 名称    C5: 数量    D5: 金额
A6: {.items.index}    B6: {.items.name}    C6: {.items.qty}    D6: {.items.amount}
```

## 占位符命名规范

1. **使用英文小写 + 下划线**：`party_a`、`sign_date`、`contract_amount`
2. **语义清晰**：避免 `a`、`b`、`x` 等无意义名称
3. **避免特殊字符**：仅使用字母、数字、下划线
4. **长度适中**：建议 3-30 个字符

## 常见问题

### Q: 上传后 Schema 为空（properties: {}）？
**A:** 模板中没有 `{{xxx}}` 占位符。请在 Word 中手动添加占位符后重新上传。

### Q: 生成文档时占位符未被替换？
**A:** 检查以下几点：
1. 占位符名称与输入数据的 key 完全一致（区分大小写）
2. 占位符语法正确：`{{name}}`（双花括号）
3. 输入数据类型与 Schema 匹配

### Q: 表格循环不生效？
**A:** 确保使用 `{{#items}}` 开始标记和 `{{/items}}` 结束标记，且数据为数组类型。

### Q: PDF 转换中文乱码？
**A:** Gotenberg 容器需要安装中文字体。使用项目提供的 `gotenberg-custom` 镜像。

## 模板管理 API

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/v1/templates` | POST | 上传模板 |
| `/api/v1/templates` | GET | 列表查询 |
| `/api/v1/templates/{id}` | GET | 获取详情 |
| `/api/v1/templates/{id}` | DELETE | 删除模板 |
| `/api/v1/templates/{id}/schema` | GET | 获取 Schema |
| `/api/v1/templates/{id}/copy` | POST | 复制模板 |
