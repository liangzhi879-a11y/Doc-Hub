# DocHub 性能压测报告

## 测试环境

| 项目 | 配置 |
|------|------|
| 服务器 | [填写：如 4核 8GB] |
| 操作系统 | [填写：如 Ubuntu 22.04] |
| Docker 版本 | [填写] |
| JVM | OpenJDK 17 |
| 数据库 | H2 / PostgreSQL |
| 存储 | Local / MinIO |

## 测试场景

### 场景 1：Word 文档生成

| 参数 | 值 |
|------|-----|
| 并发数 | 100 |
| 总请求数 | 100 |
| 模板 | 10 页 Word 合同模板 |
| 输出格式 | docx |

**测试结果：**

| 指标 | 实测值 | NFR 目标 | 是否达标 |
|------|--------|----------|----------|
| 平均响应时间 | [填写]s | ≤5s | [PASS/FAIL] |
| P90 响应时间 | [填写]s | - | - |
| P99 响应时间 | [填写]s | - | - |
| 吞吐量 | [填写] req/s | - | - |
| 成功率 | [填写]% | ≥99% | [PASS/FAIL] |
| CPU 使用率 | [填写]% | ≤70% | [PASS/FAIL] |

### 场景 2：Excel 文档生成

| 参数 | 值 |
|------|-----|
| 并发数 | 100 |
| 总请求数 | 100 |
| 模板 | 10 行 Excel 报表模板 |
| 输出格式 | xlsx |

**测试结果：**

| 指标 | 实测值 | NFR 目标 | 是否达标 |
|------|--------|----------|----------|
| 平均响应时间 | [填写]s | ≤5s | [PASS/FAIL] |
| 成功率 | [填写]% | ≥99% | [PASS/FAIL] |

### 场景 3：PDF 文档生成

| 参数 | 值 |
|------|-----|
| 并发数 | 50 |
| 总请求数 | 50 |
| 模板 | 10 页 Word 合同模板 |
| 输出格式 | pdf |

**测试结果：**

| 指标 | 实测值 | NFR 目标 | 是否达标 |
|------|--------|----------|----------|
| 平均响应时间 | [填写]s | ≤8s（含 PDF 转换） | [PASS/FAIL] |
| PDF 转换耗时 | [填写]s | ≤3s | [PASS/FAIL] |
| 成功率 | [填写]% | ≥99% | [PASS/FAIL] |

## NFR 达标汇总

| NFR 编号 | 描述 | 目标 | 实测 | 是否达标 |
|----------|------|------|------|----------|
| NFR-01 | 性能 | Word ≤5s | [填写] | [PASS/FAIL] |
| NFR-02 | 并发 | 100 并发错误率 <1% | [填写] | [PASS/FAIL] |
| NFR-03 | 可靠性 | 成功率 ≥99% | [填写] | [PASS/FAIL] |
| NFR-04 | 镜像体积 | ≤500MB | [填写] | [PASS/FAIL] |

## 调优记录

### 调优 1：[填写调优项]

**问题：** [描述问题]
**措施：** [采取措施]
**效果：** [调优前后对比]

## 结论

[填写：是否达到生产可用标准]

## 测试命令

```bash
# Word 压测
python tests/perf_test.py --base-url http://localhost:8080 --api-key YOUR_KEY --template-id TPL_ID --concurrency 100 --output-format docx

# Excel 压测
python tests/perf_test.py --base-url http://localhost:8080 --api-key YOUR_KEY --template-id TPL_ID --concurrency 100 --output-format xlsx

# PDF 压测
python tests/perf_test.py --base-url http://localhost:8080 --api-key YOUR_KEY --template-id TPL_ID --concurrency 50 --output-format pdf
```

## 测试日期

[填写：2026-XX-XX]

## 测试人员

[填写]
