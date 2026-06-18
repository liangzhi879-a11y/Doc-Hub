package com.dochub.api.filter;

import com.dochub.domain.tenant.TenantContext;
import com.dochub.infrastructure.persistence.entity.TenantEntity;
import com.dochub.infrastructure.persistence.repository.TenantRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * ApiKeyAuthFilter 单元测试。
 * 使用 Mock 对象测试过滤器逻辑，无需启动 Spring 容器。
 */
class ApiKeyAuthFilterTest {

    private TenantRepository tenantRepository;
    private ApiKeyAuthFilter filter;
    private FilterChain filterChain;

    @BeforeEach
    void setUp() {
        tenantRepository = mock(TenantRepository.class);
        filter = new ApiKeyAuthFilter(tenantRepository);
        filterChain = mock(FilterChain.class);
        // 确保每个测试前 TenantContext 是干净的
        TenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void shouldReturn401WhenNoApiKey() throws ServletException, IOException {
        // 不设置 X-API-Key 头
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("缺少 X-API-Key 请求头");
        // 验证过滤链未被调用
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    void shouldReturn401WhenInvalidApiKey() throws ServletException, IOException {
        // 设置无效的 API Key
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-API-Key", "invalid-key");
        MockHttpServletResponse response = new MockHttpServletResponse();

        // Mock：找不到对应租户
        when(tenantRepository.findByApiKey("invalid-key")).thenReturn(Optional.empty());

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("无效的 API Key");
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    void shouldReturn401WhenInactiveTenant() throws ServletException, IOException {
        // 设置有效的 API Key，但租户未激活
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-API-Key", "inactive-key");
        MockHttpServletResponse response = new MockHttpServletResponse();

        TenantEntity inactiveTenant = new TenantEntity();
        inactiveTenant.setId("tenant-inactive");
        inactiveTenant.setActive(false);

        when(tenantRepository.findByApiKey("inactive-key")).thenReturn(Optional.of(inactiveTenant));

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("无效的 API Key");
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    void shouldSetTenantContextWhenValidApiKey() throws ServletException, IOException {
        // 设置有效的 API Key
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-API-Key", "valid-key");
        MockHttpServletResponse response = new MockHttpServletResponse();

        TenantEntity activeTenant = new TenantEntity();
        activeTenant.setId("tenant-001");
        activeTenant.setActive(true);

        when(tenantRepository.findByApiKey("valid-key")).thenReturn(Optional.of(activeTenant));

        // 在过滤链中验证 TenantContext 已设置
        doAnswer(invocation -> {
            // 过滤链执行时，TenantContext 应该已设置
            assertThat(TenantContext.getTenantId()).isEqualTo("tenant-001");
            return null;
        }).when(filterChain).doFilter(any(), any());

        filter.doFilterInternal(request, response, filterChain);

        // 验证过滤链被调用
        verify(filterChain).doFilter(any(), any());
    }

    @Test
    void shouldClearTenantContextAfterRequest() throws ServletException, IOException {
        // 设置有效的 API Key
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-API-Key", "valid-key");
        MockHttpServletResponse response = new MockHttpServletResponse();

        TenantEntity activeTenant = new TenantEntity();
        activeTenant.setId("tenant-001");
        activeTenant.setActive(true);

        when(tenantRepository.findByApiKey("valid-key")).thenReturn(Optional.of(activeTenant));

        filter.doFilterInternal(request, response, filterChain);

        // 请求结束后 TenantContext 应该已清理
        assertThat(TenantContext.getTenantId()).isNull();
    }

    @Test
    void shouldClearTenantContextEvenWhenFilterChainThrows() throws ServletException, IOException {
        // 设置有效的 API Key
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-API-Key", "valid-key");
        MockHttpServletResponse response = new MockHttpServletResponse();

        TenantEntity activeTenant = new TenantEntity();
        activeTenant.setId("tenant-001");
        activeTenant.setActive(true);

        when(tenantRepository.findByApiKey("valid-key")).thenReturn(Optional.of(activeTenant));

        // 过滤链抛出异常
        doThrow(new RuntimeException("模拟异常")).when(filterChain).doFilter(any(), any());

        try {
            filter.doFilterInternal(request, response, filterChain);
        } catch (RuntimeException e) {
            // 预期异常
        }

        // 即使过滤链抛出异常，TenantContext 也应该已清理
        assertThat(TenantContext.getTenantId()).isNull();
    }

    @Test
    void shouldNotFilterSwaggerPaths() {
        // Swagger UI 路径
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/swagger-ui/index.html");
        assertThat(filter.shouldNotFilter(request)).isTrue();

        // OpenAPI 文档路径
        request.setRequestURI("/v3/api-docs");
        assertThat(filter.shouldNotFilter(request)).isTrue();

        // H2 Console 路径
        request.setRequestURI("/h2-console");
        assertThat(filter.shouldNotFilter(request)).isTrue();

        // Actuator 路径
        request.setRequestURI("/actuator/health");
        assertThat(filter.shouldNotFilter(request)).isTrue();
    }

    @Test
    void shouldFilterNonWhitelistedPaths() {
        // 非白名单路径需要认证
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/documents");
        assertThat(filter.shouldNotFilter(request)).isFalse();

        request.setRequestURI("/templates");
        assertThat(filter.shouldNotFilter(request)).isFalse();
    }
}
