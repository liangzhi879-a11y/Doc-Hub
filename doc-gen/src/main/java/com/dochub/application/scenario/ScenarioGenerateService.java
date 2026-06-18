package com.dochub.application.scenario;

import com.dochub.domain.template.DataTransformer;
import com.dochub.domain.template.RenderRequest;
import com.dochub.domain.template.RenderResult;
import com.dochub.domain.template.TemplateDescriptor;
import com.dochub.application.DocumentGenerationService;
import com.dochub.infrastructure.persistence.entity.TemplateMetaEntity;
import com.dochub.infrastructure.persistence.repository.TemplateMetaRepository;
import com.dochub.infrastructure.storage.DocumentStorage;
import com.dochub.domain.exception.TemplateNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 场景化文档生成服务。
 * 将业务参数通过 DataTransformer 转换后调用通用生成服务。
 */
@Service
public class ScenarioGenerateService {

    private static final Logger log = LoggerFactory.getLogger(ScenarioGenerateService.class);

    private final DocumentGenerationService generationService;
    private final TemplateMetaRepository templateMetaRepository;
    private final DocumentStorage documentStorage;
    private final List<DataTransformer> transformers;

    public ScenarioGenerateService(DocumentGenerationService generationService,
                                    TemplateMetaRepository templateMetaRepository,
                                    DocumentStorage documentStorage,
                                    List<DataTransformer> transformers) {
        this.generationService = generationService;
        this.templateMetaRepository = templateMetaRepository;
        this.documentStorage = documentStorage;
        this.transformers = transformers;
    }

    /**
     * 场景化生成文档。
     *
     * @param categoryCode 场景编码（如 "contract", "report"）
     * @param businessData 业务参数
     * @param outputFormat 输出格式
     * @param tenantId     租户标识
     * @return 生成结果（含 fileUrl、downloadUrl、fileBase64）
     */
    public ScenarioResult generate(String categoryCode, Map<String, Object> businessData,
                                    String outputFormat, String tenantId) {
        // 1. 查找 DataTransformer
        DataTransformer transformer = transformers.stream()
                .filter(t -> t.getCategoryCode().equals(categoryCode))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("不支持的场景类型: " + categoryCode));

        // 2. 转换业务数据
        Map<String, Object> renderData = transformer.transform(businessData);

        // 3. 查找该场景对应的模板（按类别编码匹配模板名称或使用默认模板）
        TemplateMetaEntity templateMeta = findTemplateForCategory(categoryCode, tenantId);

        // 4. 加载模板文件
        byte[] templateData = documentStorage.load(templateMeta.getFilePath());

        // 5. 构建渲染请求
        TemplateDescriptor descriptor = new TemplateDescriptor(
                templateMeta.getId(), templateMeta.getName(), templateMeta.getType(),
                null, templateMeta.getSchemaJson(),
                templateMeta.getCreatedAt(), templateMeta.getUpdatedAt()
        );
        RenderRequest renderRequest = new RenderRequest(descriptor, templateData, renderData, outputFormat);

        // 6. 执行生成
        RenderResult result = generationService.generate(renderRequest);

        // 7. 存储产物
        String resultPath = documentStorage.store(
                "generated/" + tenantId, result.getFileName(), result.getOutputData());

        // 8. 构建结果
        String presignedUrl = documentStorage.getPresignedUrl(resultPath);
        String downloadUrl = "/api/v1/files/download?path=" +
                Base64.getUrlEncoder().encodeToString(resultPath.getBytes());
        String fileBase64 = Base64.getEncoder().encodeToString(result.getOutputData());

        log.info("场景化生成完成 [category={}, templateId={}, size={}, tenantId={}]",
                categoryCode, templateMeta.getId(), result.getOutputData().length, tenantId);

        return new ScenarioResult(presignedUrl, downloadUrl, (long) result.getOutputData().length, fileBase64);
    }

    /**
     * 查找场景对应的模板。
     * 优先按类别编码匹配，否则返回租户下第一个匹配类型的模板。
     */
    private TemplateMetaEntity findTemplateForCategory(String categoryCode, String tenantId) {
        // 按名称关键词匹配
        List<TemplateMetaEntity> templates = templateMetaRepository.findByTenantId(tenantId);
        String keyword = switch (categoryCode) {
            case "contract" -> "合同";
            case "report" -> "报表";
            default -> categoryCode;
        };

        Optional<TemplateMetaEntity> matched = templates.stream()
                .filter(t -> t.getName().contains(keyword))
                .findFirst();

        if (matched.isPresent()) {
            return matched.get();
        }

        // 没有匹配的模板，取第一个
        if (!templates.isEmpty()) {
            return templates.get(0);
        }

        throw new TemplateNotFoundException("未找到场景 [" + categoryCode + "] 对应的模板");
    }

    /**
     * 场景化生成结果。
     */
    public static class ScenarioResult {
        private final String fileUrl;
        private final String downloadUrl;
        private final Long fileSize;
        private final String fileBase64;

        public ScenarioResult(String fileUrl, String downloadUrl, Long fileSize, String fileBase64) {
            this.fileUrl = fileUrl;
            this.downloadUrl = downloadUrl;
            this.fileSize = fileSize;
            this.fileBase64 = fileBase64;
        }

        public String getFileUrl() { return fileUrl; }
        public String getDownloadUrl() { return downloadUrl; }
        public Long getFileSize() { return fileSize; }
        public String getFileBase64() { return fileBase64; }
    }
}
