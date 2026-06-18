/**
 * 模板内核 SPI —— 定义模板引擎的抽象接口。
 * <p>
 * 职责：声明模板加载、渲染、校验等核心 SPI，供各文档引擎实现。
 * 新增引擎只需实现此包下的接口并注册为 Spring Bean。
 */
package com.dochub.domain.template;
