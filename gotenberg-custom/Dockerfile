# 基于 Gotenberg 官方镜像，添加中文字体
FROM gotenberg/gotenberg:8

LABEL maintainer="DocHub"
LABEL description="Gotenberg with Chinese font support"

# 切换 root 安装字体
USER root

# 安装中文字体
RUN apt-get update && apt-get install -y --no-install-recommends \
    fonts-noto-cjk \
    fonts-noto-cjk-extra \
    fonts-wqy-zenhei \
    fonts-wqy-microhei \
    && rm -rf /var/lib/apt/lists/* \
    && fc-cache -f

# 切换回 gotenberg 用户
USER gotenberg

# 健康检查
HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
    CMD curl -f http://localhost:3000/health || exit 1
