package com.dochub.api.filter;

import com.dochub.domain.tenant.TenantContext;
import com.dochub.infrastructure.persistence.entity.TenantEntity;
import com.dochub.infrastructure.persistence.repository.TenantRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * API Key 认证过滤器。
 * <p>
 * 从请求头 X-API-Key 提取密钥，查询对应租户，
 * 认证通过后设置 TenantContext，请求结束后自动清理。
 * 白名单路径（Swagger、H2 Console、Actuator）无需认证。
 */
@Component
public class ApiKeyAuthFilter extends OncePerRequestFilter {

    private final TenantRepository tenantRepository;

    public ApiKeyAuthFilter(TenantRepository tenantRepository) {
        this.tenantRepository = tenantRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        // 1. 从请求头获取 X-API-Key，备选从 query 参数 token 获取（用于浏览器 <a> 下载）
        String apiKey = request.getHeader("X-API-Key");
        if (apiKey == null || apiKey.isBlank()) {
            apiKey = request.getParameter("token");
        }

        // 2. 如果没有 API Key，返回 401
        if (apiKey == null || apiKey.isBlank()) {
            response.setStatus(401);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":401,\"message\":\"缺少 X-API-Key 请求头\"}");
            return;
        }

        // 3. 查询 TenantRepository 找到对应租户
        Optional<TenantEntity> tenant = tenantRepository.findByApiKey(apiKey);

        // 4. 如果找不到租户或租户未激活，返回 401
        if (tenant.isEmpty() || !tenant.get().getActive()) {
            response.setStatus(401);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":401,\"message\":\"无效的 API Key\"}");
            return;
        }

        // 5. 设置 TenantContext
        TenantContext.setTenantId(tenant.get().getId());

        // 6. 继续过滤链，请求结束后清理上下文
        try {
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    /**
     * 白名单路径（不需要认证）：Swagger、H2 Console、Actuator（仅 health/info/prometheus）、静态资源、控制台。
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/swagger-ui") || path.startsWith("/v3/api-docs")
                || path.startsWith("/h2-console")
                || path.startsWith("/actuator/health") || path.startsWith("/actuator/info")
                || path.startsWith("/actuator/prometheus")
                || path.startsWith("/static") || path.startsWith("/console.html")
                || path.startsWith("/favicon.ico");
    }
}
