/**
 * Application 层 —— 用例编排服务。
 * <p>
 * 职责：编排领域对象与基础设施适配器，实现业务用例。
 * 不包含业务规则，业务规则由 Domain 层承载。
 * <p>
 * 依赖方向：application → domain（SPI），application → infrastructure（通过依赖注入）。
 */
package com.dochub.application;
