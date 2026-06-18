/**
 * Domain 层 —— 领域模型、SPI 接口、领域异常。
 * <p>
 * 职责：承载核心业务规则与领域概念，定义 SPI（Service Provider Interface）
 * 供 Infrastructure 层实现。不依赖任何外部框架。
 * <p>
 * 依赖方向：domain 不依赖任何其他层，完全独立。
 */
package com.dochub.domain;
