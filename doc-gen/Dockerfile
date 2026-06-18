# 阶段1：构建
FROM maven:3.9-eclipse-temurin-17 AS builder

WORKDIR /build

# 先复制 pom.xml 预下载依赖（利用 Docker 缓存）
COPY pom.xml .
RUN mvn dependency:go-offline -B

# 复制源码并构建
COPY src ./src
RUN mvn clean package -DskipTests -B

# 阶段2：运行时
FROM eclipse-temurin:17-jre-alpine

LABEL maintainer="DocHub"
LABEL description="DOC-Hub 文枢 - 智能文档生成平台"

# 安装中文字体（POI 渲染 Word/Excel 中文需要）
# 如果 apk 镜像慢，先设置阿里云镜像源
RUN echo "https://mirrors.aliyun.com/alpine/v3.20/main" > /etc/apk/repositories \
    && echo "https://mirrors.aliyun.com/alpine/v3.20/community" >> /etc/apk/repositories \
    && apk update \
    && apk add --no-cache \
        font-noto-cjk \
        ttf-dejavu \
    && fc-cache -f

# 创建数据目录
RUN mkdir -p /app/data /app/logs /app/templates /app/generated

WORKDIR /app

# 复制构建产物
COPY --from=builder /build/target/*.jar app.jar

# 创建非 root 用户
RUN addgroup -S dochub && adduser -S dochub -G dochub
RUN chown -R dochub:dochub /app
USER dochub

# 暴露端口
EXPOSE 8080

# 健康检查
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD wget -qO- http://localhost:8080/actuator/health || exit 1

# JVM 参数
ENV JAVA_OPTS="-Xms256m -Xmx512m -XX:+UseG1GC -XX:MaxGCPauseMillis=200 -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai"
ENV SPRING_PROFILES_ACTIVE=prod

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
