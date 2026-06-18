-- 初始化数据库表结构
-- 模板元数据表
CREATE TABLE IF NOT EXISTS template_meta (
    id              VARCHAR(36)  NOT NULL,
    tenant_id       VARCHAR(36)  NOT NULL,
    name            VARCHAR(255) NOT NULL,
    type            VARCHAR(20)  NOT NULL,
    version         INTEGER,
    file_path       VARCHAR(512),
    schema_json     TEXT,
    created_at      TIMESTAMP    NOT NULL,
    updated_at      TIMESTAMP    NOT NULL,
    created_by      VARCHAR(64),
    CONSTRAINT pk_template_meta PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_template_tenant ON template_meta (tenant_id);

-- 文档生成任务表
CREATE TABLE IF NOT EXISTS doc_task (
    id              VARCHAR(36)  NOT NULL,
    tenant_id       VARCHAR(36)  NOT NULL,
    template_id     VARCHAR(36)  NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    progress        INTEGER,
    result_path     VARCHAR(512),
    output_format   VARCHAR(10),
    error_message   TEXT,
    created_at      TIMESTAMP    NOT NULL,
    completed_at    TIMESTAMP,
    CONSTRAINT pk_doc_task PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_task_tenant ON doc_task (tenant_id);

-- 租户表
CREATE TABLE IF NOT EXISTS tenant (
    id              VARCHAR(36)  NOT NULL,
    name            VARCHAR(255) NOT NULL,
    api_key         VARCHAR(128) NOT NULL,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP    NOT NULL,
    CONSTRAINT pk_tenant PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_tenant_api_key ON tenant (api_key);
