-- 插入测试租户种子数据
INSERT INTO tenant (id, name, api_key, active, created_at) VALUES
('tenant_default', '默认租户', 'dk_default_test_key', TRUE, CURRENT_TIMESTAMP);
