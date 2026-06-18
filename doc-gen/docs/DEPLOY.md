# DocHub 部署说明

## 概述

DocHub 支持两种部署方式：
1. **Docker Compose 一键部署**（推荐生产环境）
2. **本地开发运行**（开发调试）

## Docker Compose 部署

### 前置条件

- Docker 20.10+
- Docker Compose 2.0+
- 服务器配置：2核 CPU / 4GB 内存 / 20GB 磁盘（最小）

### 一键部署

```bash
# 克隆项目
git clone <repo-url> dochub
cd dochub

# 启动全部服务
docker-compose up -d

# 查看服务状态
docker-compose ps

# 查看日志
docker-compose logs -f doc-gen
```

### 服务清单

| 服务 | 端口 | 说明 |
|------|------|------|
| doc-gen | 8080 | 主应用（Spring Boot） |
| gotenberg | 3000 | PDF 转换服务 |
| minio | 9000/9001 | 对象存储（API/控制台） |
| doc-editor | 3001 | 模板编辑器前端 |

### 健康检查

```bash
# 主应用健康检查
curl http://localhost:8080/actuator/health

# Gotenberg 健康检查
curl http://localhost:3000/health

# MinIO 健康检查
curl http://localhost:9000/minio/health/live
```

### 配置自定义

修改 `docker-compose.yml` 中的环境变量：

| 环境变量 | 默认值 | 说明 |
|----------|--------|------|
| SPRING_PROFILES_ACTIVE | prod | Spring Profile |
| DOCHUB_STORAGE_TYPE | local | 存储类型（local/minio） |
| DOCHUB_GOTENBERG_ENDPOINT | http://gotenberg:3000 | Gotenberg 地址 |
| DOCHUB_SECURITY_TEMPLATE_MAX_SIZE_MB | 10 | 模板大小限制 |
| DOCHUB_SECURITY_OUTPUT_MAX_SIZE_MB | 50 | 产物大小限制 |
| DOCHUB_SECURITY_HASH_INTEGRITY_ENABLED | false | 哈希存证开关 |
| JAVA_OPTS | -Xms256m -Xmx512m | JVM 参数 |

### 使用 MinIO 存储

修改 `docker-compose.yml` 中 doc-gen 的环境变量：

```yaml
environment:
  - DOCHUB_STORAGE_TYPE=minio
  - DOCHUB_MINIO_ENDPOINT=http://minio:9000
  - DOCHUB_MINIO_ACCESS_KEY=minioadmin
  - DOCHUB_MINIO_SECRET_KEY=minioadmin
  - DOCHUB_MINIO_BUCKET=doc-platform
```

### 数据持久化

| 卷 | 挂载点 | 说明 |
|----|--------|------|
| dochub-data | /app/data | 应用数据（H2 数据库、模板文件） |
| dochub-logs | /app/logs | 应用日志 |
| minio-data | /data | MinIO 存储数据 |

### 镜像构建

```bash
# 构建主应用镜像
docker-compose build doc-gen

# 构建 Gotenberg 定制镜像
docker-compose build gotenberg

# 构建编辑器镜像
docker-compose build doc-editor

# 构建全部
docker-compose build
```

### 镜像大小验证

```bash
# 查看镜像大小
docker images | grep dochub

# 主应用镜像应 ≤500MB
```

### 停止服务

```bash
# 停止全部服务
docker-compose down

# 停止并删除数据卷（谨慎！）
docker-compose down -v
```

## 本地开发运行

### 前置条件

- JDK 17+
- Maven 3.9+
- Node.js 20+（前端开发）
- Docker（运行 Gotenberg）

### 启动后端

```bash
cd doc-gen
mvn spring-boot:run
```

### 启动 Gotenberg

```bash
docker run -d --name gotenberg -p 3000:3000 gotenberg/gotenberg:8
```

### 启动前端编辑器

```bash
cd doc-editor
npm install
npm run dev
```

### 访问服务

- 后端 API：http://localhost:8080
- Swagger UI：http://localhost:8080/swagger-ui.html
- 模板编辑器：http://localhost:3001
- MinIO 控制台：http://localhost:9001

## 生产环境建议

### 1. 数据库

生产环境建议使用 PostgreSQL 替代 H2：

```yaml
# docker-compose.yml 添加 postgres 服务
postgres:
  image: postgres:16-alpine
  environment:
    POSTGRES_DB: dochub
    POSTGRES_USER: dochub
    POSTGRES_PASSWORD: ${DB_PASSWORD}
  volumes:
    - pg-data:/var/lib/postgresql/data

# doc-gen 环境变量
environment:
  - SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/dochub
  - SPRING_DATASOURCE_USERNAME=dochub
  - SPRING_DATASOURCE_PASSWORD=${DB_PASSWORD}
  - SPRING_JPA_DATABASE_PLATFORM=org.hibernate.dialect.PostgreSQLDialect
```

### 2. 反向代理

生产环境建议使用 Nginx 反向代理：

```nginx
server {
    listen 443 ssl;
    server_name dochub.example.com;

    ssl_certificate /path/to/cert.pem;
    ssl_certificate_key /path/to/key.pem;

    # API
    location /api/ {
        proxy_pass http://doc-gen:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }

    # 编辑器
    location / {
        proxy_pass http://doc-editor:80;
    }

    # 文件大小限制
    client_max_body_size 20m;
}
```

### 3. 监控

集成 Prometheus + Grafana 监控：

```yaml
# docker-compose.yml 添加
prometheus:
  image: prom/prometheus
  ports:
    - "9090:9090"
  volumes:
    - ./prometheus.yml:/etc/prometheus/prometheus.yml

grafana:
  image: grafana/grafana
  ports:
    - "3000:3000"
```

Prometheus 抓取配置：

```yaml
scrape_configs:
  - job_name: 'dochub'
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets: ['doc-gen:8080']
```

### 4. 日志

生产环境使用 JSON 结构化日志，便于 ELK 采集：

```bash
# 查看日志
docker-compose logs -f doc-gen

# 日志文件位置
docker exec dochub-app ls /app/logs/
```

## 故障排查

### 服务无法启动

```bash
# 查看启动日志
docker-compose logs doc-gen

# 常见问题
# 1. 端口被占用：修改 docker-compose.yml 端口映射
# 2. 内存不足：增加 JAVA_OPTS 的 -Xmx
# 3. 数据卷权限：检查卷挂载权限
```

### PDF 转换失败

```bash
# 检查 Gotenberg 健康
curl http://localhost:3000/health

# 检查网络连通
docker exec dochub-app wget -qO- http://gotenberg:3000/health
```

### 模板文件丢失

Docker 容器重建后本地文件可能丢失。使用数据卷持久化或切换到 MinIO 存储。

## 升级

```bash
# 拉取最新代码
git pull

# 重新构建镜像
docker-compose build

# 滚动重启
docker-compose up -d
```
