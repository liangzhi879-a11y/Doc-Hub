package com.dochub.domain.tenant;

/**
 * 租户上下文。
 * 基于 ThreadLocal 存储当前请求的租户 ID。
 */
public class TenantContext {

    private static final ThreadLocal<String> TENANT_ID = new ThreadLocal<>();

    /**
     * 设置当前租户 ID。
     *
     * @param tenantId 租户标识
     */
    public static void setTenantId(String tenantId) {
        TENANT_ID.set(tenantId);
    }

    /**
     * 获取当前租户 ID。
     *
     * @return 租户标识，未设置时返回 null
     */
    public static String getTenantId() {
        return TENANT_ID.get();
    }

    /**
     * 清除当前租户 ID。
     * 必须在请求处理完成后调用，防止 ThreadLocal 泄漏。
     */
    public static void clear() {
        TENANT_ID.remove();
    }
}
