package com.dochub.infrastructure.persistence.repository;

import com.dochub.infrastructure.persistence.entity.TenantEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * 租户仓库。
 * 提供租户信息持久化与 API Key 查询。
 */
public interface TenantRepository extends JpaRepository<TenantEntity, String> {

    /**
     * 按 API Key 查询租户（用于接口认证）。
     */
    Optional<TenantEntity> findByApiKey(String apiKey);
}
