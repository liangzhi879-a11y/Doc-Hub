package com.dochub.infrastructure.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 安全配置属性。
 */
@Component
@ConfigurationProperties(prefix = "dochub.security")
public class SecurityProperties {

    /** 模板大小限制 */
    private TemplateLimit template = new TemplateLimit();
    /** 产物大小限制 */
    private OutputLimit output = new OutputLimit();
    /** 哈希存证配置 */
    private HashIntegrity hashIntegrity = new HashIntegrity();

    public TemplateLimit getTemplate() { return template; }
    public void setTemplate(TemplateLimit template) { this.template = template; }
    public OutputLimit getOutput() { return output; }
    public void setOutput(OutputLimit output) { this.output = output; }
    public HashIntegrity getHashIntegrity() { return hashIntegrity; }
    public void setHashIntegrity(HashIntegrity hashIntegrity) { this.hashIntegrity = hashIntegrity; }

    public static class TemplateLimit {
        private int maxSizeMb = 10;
        public int getMaxSizeMb() { return maxSizeMb; }
        public void setMaxSizeMb(int maxSizeMb) { this.maxSizeMb = maxSizeMb; }
    }

    public static class OutputLimit {
        private int maxSizeMb = 50;
        public int getMaxSizeMb() { return maxSizeMb; }
        public void setMaxSizeMb(int maxSizeMb) { this.maxSizeMb = maxSizeMb; }
    }

    public static class HashIntegrity {
        private boolean enabled = false;
        private String algorithm = "SHA-256";
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getAlgorithm() { return algorithm; }
        public void setAlgorithm(String algorithm) { this.algorithm = algorithm; }
    }
}
