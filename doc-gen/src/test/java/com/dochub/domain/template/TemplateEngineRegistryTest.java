package com.dochub.domain.template;

import com.dochub.domain.exception.TemplateEngineNotFoundException;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 模板引擎注册表单元测试。
 */
class TemplateEngineRegistryTest {

    /** Mock 引擎：支持 "word" 类型 */
    static class MockWordEngine implements TemplateEngine {
        @Override
        public boolean supports(String type) {
            return "word".equals(type);
        }

        @Override
        public JsonSchemaResult extractSchema(byte[] templateData) {
            return new JsonSchemaResult("{}", Collections.emptyList());
        }

        @Override
        public byte[] render(byte[] templateData, Map<String, Object> data) {
            return "word-rendered".getBytes();
        }
    }

    /** Mock 引擎：支持 "excel" 类型 */
    static class MockExcelEngine implements TemplateEngine {
        @Override
        public boolean supports(String type) {
            return "excel".equals(type);
        }

        @Override
        public JsonSchemaResult extractSchema(byte[] templateData) {
            return new JsonSchemaResult("{}", Collections.emptyList());
        }

        @Override
        public byte[] render(byte[] templateData, Map<String, Object> data) {
            return "excel-rendered".getBytes();
        }
    }

    /**
     * 创建一个简单的 ObjectProvider 测试桩。
     */
    private org.springframework.beans.factory.ObjectProvider<TemplateEngine> providerOf(TemplateEngine... engines) {
        return new org.springframework.beans.factory.ObjectProvider<>() {
            @Override
            public TemplateEngine getObject() {
                return engines.length > 0 ? engines[0] : null;
            }

            @Override
            public TemplateEngine getObject(Object... args) {
                return getObject();
            }

            @Override
            public TemplateEngine getIfAvailable() {
                return engines.length > 0 ? engines[0] : null;
            }

            @Override
            public TemplateEngine getIfUnique() {
                return engines.length == 1 ? engines[0] : null;
            }

            @Override
            public Iterator<TemplateEngine> iterator() {
                return List.of(engines).iterator();
            }

            @Override
            public Stream<TemplateEngine> orderedStream() {
                return Stream.of(engines);
            }
        };
    }

    @Test
    void shouldRouteToWordEngineWhenTypeIsWord() {
        // Given: 注册了 word 和 excel 引擎
        TemplateEngineRegistry registry = new TemplateEngineRegistry(
                providerOf(new MockWordEngine(), new MockExcelEngine()));

        // When: 查找 word 类型引擎
        TemplateEngine engine = registry.getEngine("word");

        // Then: 返回 Word 引擎
        assertTrue(engine instanceof MockWordEngine);
    }

    @Test
    void shouldRouteToExcelEngineWhenTypeIsExcel() {
        // Given
        TemplateEngineRegistry registry = createRegistryWithMocks();

        // When
        TemplateEngine engine = registry.getEngine("excel");

        // Then
        assertTrue(engine instanceof MockExcelEngine);
    }

    @Test
    void shouldThrowWhenEngineNotFound() {
        // Given: 只注册了 word 和 excel
        TemplateEngineRegistry registry = createRegistryWithMocks();

        // When & Then: 查找不存在的类型应抛异常
        assertThrows(TemplateEngineNotFoundException.class, () -> registry.getEngine("ppt"));
    }

    @Test
    void shouldReturnAllRegisteredEngines() {
        // Given
        TemplateEngineRegistry registry = createRegistryWithMocks();

        // When
        List<TemplateEngine> all = registry.getAllEngines();

        // Then: 包含 2 个引擎
        assertEquals(2, all.size());
    }

    @Test
    void shouldRouteNewEngineWithoutModifyingCore() {
        // Given: 新增一个 markdown 引擎（模拟零侵入接入）
        TemplateEngine markdownEngine = new TemplateEngine() {
            @Override
            public boolean supports(String type) {
                return "markdown".equals(type);
            }

            @Override
            public JsonSchemaResult extractSchema(byte[] templateData) {
                return new JsonSchemaResult("{}", Collections.emptyList());
            }

            @Override
            public byte[] render(byte[] templateData, Map<String, Object> data) {
                return "markdown-rendered".getBytes();
            }
        };

        TemplateEngineRegistry registry = new TemplateEngineRegistry(
                providerOf(new MockWordEngine(), new MockExcelEngine(), markdownEngine));

        // When: 查找 markdown 引擎
        TemplateEngine engine = registry.getEngine("markdown");

        // Then: 成功路由，无需修改 Registry 代码
        assertNotNull(engine);
        assertEquals("markdown-rendered", new String(engine.render(new byte[0], Map.of())));
    }

    private TemplateEngineRegistry createRegistryWithMocks() {
        return new TemplateEngineRegistry(
                providerOf(new MockWordEngine(), new MockExcelEngine()));
    }
}
