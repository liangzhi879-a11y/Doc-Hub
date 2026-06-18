package com.dochub.infrastructure.pdf;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Gotenberg PDF 转换服务配置属性。
 */
@ConfigurationProperties(prefix = "dochub.gotenberg")
public class GotenbergProperties {

    /** 是否启用 Gotenberg PDF 转换 */
    private boolean enabled = true;

    /** Gotenberg 服务端点地址 */
    private String endpoint = "http://localhost:3000";

    /** 请求超时时间 */
    private Duration timeout = Duration.ofSeconds(30);

    /** 是否启用失败重试 */
    private boolean retryEnabled = true;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public Duration getTimeout() {
        return timeout;
    }

    public void setTimeout(Duration timeout) {
        this.timeout = timeout;
    }

    public boolean isRetryEnabled() {
        return retryEnabled;
    }

    public void setRetryEnabled(boolean retryEnabled) {
        this.retryEnabled = retryEnabled;
    }
}
