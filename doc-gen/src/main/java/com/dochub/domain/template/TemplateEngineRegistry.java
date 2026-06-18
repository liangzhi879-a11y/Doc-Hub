package com.dochub.domain.template;

import com.dochub.domain.exception.TemplateEngineNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 模板引擎注册表。
 * 基于 Spring ObjectProvider 自动发现所有 TemplateEngine 实现，
 * 按模板类型路由到对应引擎。
 */
@Component
public class TemplateEngineRegistry {

    private static final Logger log = LoggerFactory.getLogger(TemplateEngineRegistry.class);

    private final List<TemplateEngine> engines;

    /**
     * 构造注册表，自动发现并注册所有引擎实现。
     * 使用 ObjectProvider 按优先级排序收集所有 TemplateEngine Bean。
     *
     * @param engineProvider 所有 TemplateEngine 实现（由 Spring 自动注入）
     */
    public TemplateEngineRegistry(ObjectProvider<TemplateEngine> engineProvider) {
        this.engines = engineProvider.orderedStream().toList();
        for (TemplateEngine engine : engines) {
            log.info("注册模板引擎: {}", engine.getClass().getSimpleName());
        }
        log.info("共注册 {} 个模板引擎", engines.size());
    }

    /**
     * 根据模板类型获取对应引擎。
     *
     * @param type 模板类型，如 "word"、"excel"
     * @return 对应的引擎实现
     * @throws TemplateEngineNotFoundException 找不到支持该类型的引擎
     */
    public TemplateEngine getEngine(String type) {
        for (TemplateEngine engine : engines) {
            if (engine.supports(type)) {
                return engine;
            }
        }
        throw new TemplateEngineNotFoundException("未找到支持类型 '" + type + "' 的模板引擎");
    }

    /**
     * 获取所有已注册引擎列表。
     */
    public List<TemplateEngine> getAllEngines() {
        return List.copyOf(engines);
    }
}
