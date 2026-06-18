/**
 * Infrastructure 层 —— 基础设施适配器。
 * <p>
 * 职责：实现 Domain 层定义的 SPI 接口，对接外部系统（文档引擎、PDF 转换、存储等）。
 * 包含具体技术框架的集成代码。
 * <p>
 * 依赖方向：infrastructure → domain（实现 SPI），禁止反向依赖。
 */
package com.dochub.infrastructure;
