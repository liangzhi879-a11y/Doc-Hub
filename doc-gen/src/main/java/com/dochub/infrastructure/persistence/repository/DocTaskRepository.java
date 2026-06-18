package com.dochub.infrastructure.persistence.repository;

import com.dochub.infrastructure.persistence.entity.DocTaskEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * 文档生成任务仓库。
 * 提供按租户隔离的任务持久化操作。
 */
public interface DocTaskRepository extends JpaRepository<DocTaskEntity, String> {

    /**
     * 按任务标识与租户标识查询（租户隔离）。
     */
    Optional<DocTaskEntity> findByIdAndTenantId(String id, String tenantId);
}
