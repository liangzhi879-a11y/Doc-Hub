package com.dochub.api.controller;

import com.dochub.api.dto.ApiResponse;
import com.dochub.api.dto.GenerateResponse;
import com.dochub.application.scenario.ScenarioGenerateService;
import com.dochub.domain.tenant.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 场景化文档生成控制器。
 * 提供合同、报表等场景化的文档生成接口，供 Dify 插件调用。
 */
@RestController
@RequestMapping("/api/v1/scenarios")
@Tag(name = "场景化生成", description = "合同、报表等场景化文档生成接口")
public class ScenarioController {

    private static final Logger log = LoggerFactory.getLogger(ScenarioController.class);

    private final ScenarioGenerateService scenarioService;

    public ScenarioController(ScenarioGenerateService scenarioService) {
        this.scenarioService = scenarioService;
    }

    @PostMapping("/contract")
    @Operation(summary = "生成合同", description = "使用合同参数生成合同文档")
    public ResponseEntity<ApiResponse<GenerateResponse>> generateContract(
            @RequestBody Map<String, Object> params) {
        String tenantId = TenantContext.getTenantId();
        log.info("场景化生成合同 [tenantId={}]", tenantId);

        String outputFormat = (String) params.getOrDefault("output_format", "docx");
        ScenarioGenerateService.ScenarioResult result =
                scenarioService.generate("contract", params, outputFormat, tenantId);

        GenerateResponse response = new GenerateResponse();
        response.setFileUrl(result.getFileUrl());
        response.setDownloadUrl(result.getDownloadUrl());
        response.setFileSize(result.getFileSize());
        response.setFileBase64(result.getFileBase64());

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/report")
    @Operation(summary = "生成报表", description = "使用报表参数生成报表文档")
    public ResponseEntity<ApiResponse<GenerateResponse>> generateReport(
            @RequestBody Map<String, Object> params) {
        String tenantId = TenantContext.getTenantId();
        log.info("场景化生成报表 [tenantId={}]", tenantId);

        String outputFormat = (String) params.getOrDefault("output_format", "xlsx");
        ScenarioGenerateService.ScenarioResult result =
                scenarioService.generate("report", params, outputFormat, tenantId);

        GenerateResponse response = new GenerateResponse();
        response.setFileUrl(result.getFileUrl());
        response.setDownloadUrl(result.getDownloadUrl());
        response.setFileSize(result.getFileSize());
        response.setFileBase64(result.getFileBase64());

        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
