package com.dochub.infrastructure.persistence;

import com.dochub.domain.tenant.TenantContext;
import jakarta.persistence.EntityManager;
import org.hibernate.Session;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 租户查询拦截器。
 * 通过 Hibernate Filter 机制为实体查询自动附加租户过滤条件，
 * 确保数据隔离的安全性。
 *
 * <p>使用方式：在需要租户过滤的 Repository 查询方法上，
 * 先调用本拦截器启用过滤器，再执行查询。</p>
 *
 * <p>当前项目同时采用两种租户隔离策略：</p>
 * <ul>
 *   <li>Repository 方法签名强制带 tenantId 参数（主要方式）</li>
 *   <li>Hibernate Filter 自动过滤（辅助方式，防止遗漏）</li>
 * </ul>
 */
@Component
public class TenantQueryInterceptor {

    private final EntityManager entityManager;

    public TenantQueryInterceptor(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /**
     * 启用指定租户的 Hibernate Filter。
     * 调用后，所有带 @Filter 注解的实体查询将自动附加 tenantId 条件。
     *
     * @param tenantId 租户标识
     */
    @Transactional
    public void enableTenantFilter(String tenantId) {
        Session session = entityManager.unwrap(Session.class);
        session.enableFilter("tenantFilter").setParameter("tenantId", tenantId);
    }

    /**
     * 启用当前租户的 Hibernate Filter。
     * 从 TenantContext 获取当前请求的租户 ID，
     * 如果未设置则不启用过滤器。
     */
    @Transactional
    public void enableTenantFilter() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId != null) {
            enableTenantFilter(tenantId);
        }
    }

    /**
     * 禁用租户 Hibernate Filter。
     * 用于需要跨租户查询的管理场景。
     */
    @Transactional
    public void disableTenantFilter() {
        Session session = entityManager.unwrap(Session.class);
        session.disableFilter("tenantFilter");
    }
}
