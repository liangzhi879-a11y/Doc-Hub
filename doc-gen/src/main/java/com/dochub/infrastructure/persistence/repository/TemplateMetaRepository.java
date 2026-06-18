package com.dochub.infrastructure.persistence.repository;

import com.dochub.infrastructure.persistence.entity.TemplateMetaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * 模板元数据仓库。
 * 提供按租户隔离的模板持久化操作。
 */
public interface TemplateMetaRepository extends JpaRepository<TemplateMetaEntity, String> {

    /**
     * 按租户标识查询全部模板。
     */
    List<TemplateMetaEntity> findByTenantId(String tenantId);

    /**
     * 按模板标识与租户标识查询（租户隔离）。
     */
    Optional<TemplateMetaEntity> findByIdAndTenantId(String id, String tenantId);

    /**
     * 按模板标识与租户标识删除（租户隔离）。
     */
    void deleteByIdAndTenantId(String id, String tenantId);

    /**
     * 按租户标识与模板类型查询。
     */
    List<TemplateMetaEntity> findByTenantIdAndType(String tenantId, String type);
}
