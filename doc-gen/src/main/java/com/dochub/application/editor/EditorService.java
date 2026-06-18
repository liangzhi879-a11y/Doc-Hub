package com.dochub.application.editor;

import com.dochub.application.DocumentGenerationService;
import com.dochub.application.TemplateCacheService;
import com.dochub.domain.editor.EditableRegion;
import com.dochub.domain.editor.EditorConfig;
import com.dochub.domain.exception.TemplateNotFoundException;
import com.dochub.domain.template.RenderRequest;
import com.dochub.domain.template.RenderResult;
import com.dochub.domain.template.TemplateDescriptor;
import com.dochub.infrastructure.engine.excel.ExcelStructureParser;
import com.dochub.infrastructure.engine.excel.ExcelStyleWriter;
import com.dochub.infrastructure.engine.word.WordStructureParser;
import com.dochub.infrastructure.engine.word.WordStyleWriter;
import com.dochub.infrastructure.persistence.entity.TemplateMetaEntity;
import com.dochub.infrastructure.persistence.repository.TemplateMetaRepository;
import com.dochub.infrastructure.storage.DocumentStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 编辑器服务。
 * 提供模板编辑配置加载、样式回写保存、预览生成等能力。
 */
@Service
public class EditorService {

    private static final Logger log = LoggerFactory.getLogger(EditorService.class);

    private final TemplateMetaRepository templateMetaRepository;
    private final DocumentStorage documentStorage;
    private final TemplateCacheService templateCacheService;
    private final DocumentGenerationService generationService;

    public EditorService(TemplateMetaRepository templateMetaRepository,
                         DocumentStorage documentStorage,
                         TemplateCacheService templateCacheService,
                         DocumentGenerationService generationService) {
        this.templateMetaRepository = templateMetaRepository;
        this.documentStorage = documentStorage;
        this.templateCacheService = templateCacheService;
        this.generationService = generationService;
    }

    /**
     * 获取模板编辑配置。
     */
    public EditorConfig getConfig(String templateId, String tenantId) {
        TemplateMetaEntity entity = templateMetaRepository.findByIdAndTenantId(templateId, tenantId)
                .orElseThrow(() -> new TemplateNotFoundException("模板不存在: " + templateId));

        byte[] templateData = documentStorage.load(entity.getFilePath());
        List<EditableRegion> regions = parseRegions(entity.getType(), templateData);

        return new EditorConfig(
                entity.getId(), entity.getName(), entity.getType(),
                regions, entity.getVersion()
        );
    }

    /**
     * 保存编辑结果。
     */
    public TemplateMetaEntity save(String templateId, String tenantId,
                                    Map<String, Map<String, Object>> edits,
                                    String saveStrategy) {
        TemplateMetaEntity entity = templateMetaRepository.findByIdAndTenantId(templateId, tenantId)
                .orElseThrow(() -> new TemplateNotFoundException("模板不存在: " + templateId));

        byte[] templateData = documentStorage.load(entity.getFilePath());

        // 根据模板类型选择回写器
        byte[] updatedData = writeStyles(entity.getType(), templateData, edits);

        if ("new_version".equals(saveStrategy)) {
            // 新版本：创建新模板
            String newId = UUID.randomUUID().toString();
            String extension = getExtension(entity.getType());
            String directory = "templates/" + tenantId + "/" + entity.getType();
            String fileName = newId + "." + extension;
            String newFilePath = documentStorage.store(directory, fileName, updatedData);

            TemplateMetaEntity newEntity = new TemplateMetaEntity();
            newEntity.setId(newId);
            newEntity.setTenantId(tenantId);
            newEntity.setName(entity.getName() + "（编辑版）");
            newEntity.setType(entity.getType());
            newEntity.setVersion(entity.getVersion() + 1);
            newEntity.setFilePath(newFilePath);
            newEntity.setSchemaJson(entity.getSchemaJson());
            templateMetaRepository.save(newEntity);

            log.info("编辑器保存为新版本: newId={}, version={}", newId, newEntity.getVersion());
            return newEntity;
        } else {
            // 覆盖：更新现有模板文件
            documentStorage.store(
                    extractDirectory(entity.getFilePath()),
                    extractFileName(entity.getFilePath()),
                    updatedData);

            // 刷新缓存
            templateCacheService.evictTemplateData(templateId);

            log.info("编辑器覆盖保存: templateId={}", templateId);
            return entity;
        }
    }

    /**
     * 预览生成效果。
     * 使用演示数据渲染模板并转 PDF，返回预览 URL。
     */
    public String preview(String templateId, String tenantId,
                           Map<String, Map<String, Object>> edits) {
        TemplateMetaEntity entity = templateMetaRepository.findByIdAndTenantId(templateId, tenantId)
                .orElseThrow(() -> new TemplateNotFoundException("模板不存在: " + templateId));

        byte[] templateData = documentStorage.load(entity.getFilePath());

        // 如果有编辑，先回写样式
        byte[] effectiveData = edits != null && !edits.isEmpty()
                ? writeStyles(entity.getType(), templateData, edits)
                : templateData;

        // 使用演示数据生成
        Map<String, Object> demoData = generateDemoData(entity.getSchemaJson());
        TemplateDescriptor descriptor = new TemplateDescriptor(
                entity.getId(), entity.getName(), entity.getType(),
                null, entity.getSchemaJson(), entity.getCreatedAt(), entity.getUpdatedAt()
        );
        RenderRequest renderRequest = new RenderRequest(descriptor, effectiveData, demoData, "pdf");

        RenderResult result = generationService.generate(renderRequest);

        // 存储预览文件
        String resultPath = documentStorage.store(
                "generated/" + tenantId, result.getFileName(), result.getOutputData());

        String downloadUrl = "/api/v1/files/download?path=" +
                Base64.getUrlEncoder().encodeToString(resultPath.getBytes());

        log.info("编辑器预览生成: templateId={}, downloadUrl={}", templateId, downloadUrl);
        return downloadUrl;
    }

    // --- 私有方法 ---

    private List<EditableRegion> parseRegions(String type, byte[] templateData) {
        return switch (type) {
            case "word" -> new WordStructureParser().parse(templateData);
            case "excel" -> new ExcelStructureParser().parse(templateData);
            default -> List.of();
        };
    }

    private byte[] writeStyles(String type, byte[] templateData, Map<String, Map<String, Object>> edits) {
        return switch (type) {
            case "word" -> new WordStyleWriter().write(templateData, edits);
            case "excel" -> new ExcelStyleWriter().write(templateData, edits);
            default -> templateData;
        };
    }

    /**
     * 根据 Schema 生成演示数据。
     * 为每个字段生成占位文本，使预览效果可辨识。
     */
    private Map<String, Object> generateDemoData(String schemaJson) {
        Map<String, Object> demoData = new java.util.LinkedHashMap<>();
        if (schemaJson == null || schemaJson.isBlank()) {
            demoData.put("demo", "预览数据");
            return demoData;
        }

        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.databind.JsonNode schema = mapper.readTree(schemaJson);
            com.fasterxml.jackson.databind.JsonNode properties = schema.get("properties");

            if (properties != null) {
                properties.fieldNames().forEachRemaining(name -> {
                    com.fasterxml.jackson.databind.JsonNode prop = properties.get(name);
                    String type = prop.has("type") ? prop.get("type").asText() : "string";
                    demoData.put(name, generateDemoValue(name, type));
                });
            }
        } catch (Exception e) {
            log.warn("解析 Schema 生成演示数据失败，使用默认值", e);
            demoData.put("demo", "预览数据");
        }

        return demoData;
    }

    private Object generateDemoValue(String name, String type) {
        return switch (type) {
            case "number" -> 100;
            case "integer" -> 10;
            case "boolean" -> true;
            case "array" -> List.of(Map.of("item", "示例数据"));
            default -> "示例" + name;
        };
    }

    private String getExtension(String type) {
        return switch (type) {
            case "word" -> "docx";
            case "excel" -> "xlsx";
            default -> "bin";
        };
    }

    private String extractDirectory(String filePath) {
        int lastSlash = filePath.lastIndexOf('/');
        return lastSlash > 0 ? filePath.substring(0, lastSlash) : "";
    }

    private String extractFileName(String filePath) {
        int lastSlash = filePath.lastIndexOf('/');
        return lastSlash > 0 ? filePath.substring(lastSlash + 1) : filePath;
    }
}
