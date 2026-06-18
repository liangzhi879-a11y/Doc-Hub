package com.dochub.application.task;

import com.dochub.application.DocumentGenerationService;
import com.dochub.domain.template.RenderRequest;
import com.dochub.domain.template.RenderResult;
import com.dochub.domain.template.TemplateDescriptor;
import com.dochub.domain.tenant.TenantContext;
import com.dochub.infrastructure.persistence.entity.DocTaskEntity;
import com.dochub.infrastructure.persistence.entity.TemplateMetaEntity;
import com.dochub.infrastructure.persistence.repository.DocTaskRepository;
import com.dochub.infrastructure.persistence.repository.TemplateMetaRepository;
import com.dochub.infrastructure.storage.DocumentStorage;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 异步文档生成器。
 * <p>
 * 在线程池中执行文档生成任务，支持失败自动重试一次。
 */
@Component
public class AsyncDocumentGenerator {

    private static final Logger log = LoggerFactory.getLogger(AsyncDocumentGenerator.class);

    private final DocumentGenerationService generationService;
    private final DocTaskRepository docTaskRepository;
    private final DocumentStorage documentStorage;
    private final TemplateMetaRepository templateMetaRepository;
    private final ObjectMapper objectMapper;

    public AsyncDocumentGenerator(DocumentGenerationService generationService,
                                  DocTaskRepository docTaskRepository,
                                  DocumentStorage documentStorage,
                                  TemplateMetaRepository templateMetaRepository,
                                  ObjectMapper objectMapper) {
        this.generationService = generationService;
        this.docTaskRepository = docTaskRepository;
        this.documentStorage = documentStorage;
        this.templateMetaRepository = templateMetaRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * 异步执行文档生成。
     * <p>
     * 流程：
     * 1. 更新任务状态为 PROCESSING
     * 2. 加载模板数据
     * 3. 调用生成服务
     * 4. 成功：存储产物，更新状态为 SUCCESS
     * 5. 失败：重试一次，仍失败则更新状态为 FAILED
     *
     * @param taskId 任务标识
     */
    @Async("docGenTaskExecutor")
    public void generateAsync(String taskId) {
        log.info("开始异步生成 [taskId={}]", taskId);

        // 加载任务记录
        DocTaskEntity task = docTaskRepository.findById(taskId).orElse(null);
        if (task == null) {
            log.error("任务不存在 [taskId={}]", taskId);
            return;
        }

        // 设置租户上下文（异步线程需要手动设置）
        TenantContext.setTenantId(task.getTenantId());

        try {
            doGenerate(task);
        } catch (Exception e) {
            log.warn("异步生成首次失败，准备重试 [taskId={}, error={}]", taskId, e.getMessage());
            // 重试一次
            try {
                doGenerate(task);
            } catch (Exception retryException) {
                // 重试仍失败，更新状态为 FAILED
                markFailed(task, retryException);
            }
        } finally {
            TenantContext.clear();
        }
    }

    /**
     * 执行单次生成逻辑。
     */
    private void doGenerate(DocTaskEntity task) {
        // 1. 更新任务状态为 PROCESSING
        task.setStatus("PROCESSING");
        task.setProgress(10);
        docTaskRepository.save(task);

        // 2. 加载模板元数据
        TemplateMetaEntity templateMeta = templateMetaRepository
                .findByIdAndTenantId(task.getTemplateId(), task.getTenantId())
                .orElseThrow(() -> new RuntimeException(
                        "模板不存在 [templateId=" + task.getTemplateId() + "]"));

        // 3. 加载模板文件数据
        byte[] templateData = documentStorage.load(templateMeta.getFilePath());

        // 4. 反序列化渲染数据
        Map<String, Object> data;
        try {
            data = objectMapper.readValue(task.getDataJson(),
                    new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            throw new RuntimeException("反序列化渲染数据失败", e);
        }

        // 5. 构建渲染请求
        TemplateDescriptor descriptor = toTemplateDescriptor(templateMeta);
        RenderRequest renderRequest = new RenderRequest(
                descriptor, templateData, data, task.getOutputFormat());

        // 6. 执行生成
        task.setProgress(50);
        docTaskRepository.save(task);

        RenderResult result = generationService.generate(renderRequest);

        // 7. 存储产物
        String resultPath = documentStorage.store(
                "generated", result.getFileName(), result.getOutputData());

        // 8. 更新任务状态为 SUCCESS
        task.setStatus("SUCCESS");
        task.setProgress(100);
        task.setResultPath(resultPath);
        task.setCompletedAt(LocalDateTime.now());
        docTaskRepository.save(task);

        log.info("异步生成完成 [taskId={}, resultPath={}, size={}]",
                task.getId(), resultPath, result.getOutputData().length);
    }

    /**
     * 标记任务失败。
     */
    private void markFailed(DocTaskEntity task, Exception e) {
        task.setStatus("FAILED");
        task.setErrorMessage(e.getMessage());
        task.setCompletedAt(LocalDateTime.now());
        docTaskRepository.save(task);

        log.error("异步生成失败 [taskId={}, error={}]", task.getId(), e.getMessage(), e);
    }

    /**
     * 将模板元数据实体转为领域描述符。
     */
    private TemplateDescriptor toTemplateDescriptor(TemplateMetaEntity entity) {
        return new TemplateDescriptor(
                entity.getId(),
                entity.getName(),
                entity.getType(),
                null,
                entity.getSchemaJson(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
