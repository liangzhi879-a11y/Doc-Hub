/**
 * JPA 实体包。
 * 在包级别定义共享的 Hibernate Filter，避免多个实体重复定义同名 FilterDef。
 */
@org.hibernate.annotations.FilterDef(
        name = "tenantFilter",
        parameters = @org.hibernate.annotations.ParamDef(name = "tenantId", type = String.class)
)
package com.dochub.infrastructure.persistence.entity;
