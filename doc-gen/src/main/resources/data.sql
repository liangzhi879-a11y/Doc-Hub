-- 种子数据：默认测试租户（JPA ddl-auto=update 模式下使用）
INSERT INTO tenant (id, name, api_key, active, created_at) VALUES
('tenant_default', '默认租户', 'dk_default_test_key', true, CURRENT_TIMESTAMP);
