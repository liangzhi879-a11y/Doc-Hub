package com.dochub.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 租户实体。
 * 管理多租户信息与 API Key 认证。
 */
@Entity
@Table(name = "tenant")
public class TenantEntity {

    /** 租户唯一标识 */
    @Id
    private String id;

    /** 租户名称 */
    @Column(nullable = false)
    private String name;

    /** API Key（用于接口认证，唯一） */
    @Column(name = "api_key", nullable = false, unique = true)
    private String apiKey;

    /** 是否启用 */
    @Column(nullable = false)
    private Boolean active;

    /** 创建时间 */
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
