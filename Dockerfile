# ===================================================================
# Book-MGT 生产镜像
#
# 两阶段构建：
#   builder  —— 用 Maven 镜像编译并打出可执行 jar
#   runtime  —— 只放 JRE + jar，镜像更小、不含源码与依赖缓存
#
# 构建：docker build -t book-mgt:1.0.0 .
# 一般不用手动构建，docker compose up -d 会自动完成。
# ===================================================================

# ---------- 阶段一：编译 ----------
FROM maven:3.9-eclipse-temurin-17 AS builder

WORKDIR /build

# 国内网络拉取 Maven 依赖很慢时，取消下面两行注释，改用阿里云镜像。
# （docker/maven-settings.xml 已在仓库里，取消注释即可生效）
# COPY docker/maven-settings.xml /root/.m2/settings.xml

# 先只拷贝 pom.xml 并预拉依赖。只要 pom 没变，这一层就命中缓存，
# 改代码后重新构建不用再下载几百兆依赖。
# 末尾的 || true 是容错：go-offline 偶尔会因个别插件解析不到而返回非零退出码，
# 但依赖其实已经下好了，不该因此中断构建（真有问题下一步会暴露出来）。
COPY pom.xml .
RUN mvn -B -q dependency:go-offline || true

# 再拷源码打包。跳过测试：项目当前没有测试用例，跑不跑结果一样。
COPY src ./src
RUN mvn -B -q clean package -DskipTests

# ---------- 阶段二：运行 ----------
FROM eclipse-temurin:17-jre-jammy

# 时区固定东八区，否则日志时间会比北京时间慢 8 小时
ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8 \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseG1GC"

RUN apt-get update \
    && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends curl tzdata \
    && ln -snf /usr/share/zoneinfo/$TZ /etc/localtime \
    && echo $TZ > /etc/timezone \
    && rm -rf /var/lib/apt/lists/*

# 用固定 uid=1000 的非 root 用户运行。
# 这个 uid 与 Ubuntu 默认创建的第一个用户一致，所以宿主机上用同一个账号
# 建出来的 data 目录，容器里可以直接写，不需要额外 chown。
# -o 允许 uid/gid 与基础镜像里已有账号重复，避免某些 JRE 镜像自带 1000 号用户导致构建失败。
RUN groupadd -o --gid 1000 app \
    && useradd -o --uid 1000 --gid 1000 --home-dir /app --no-create-home --shell /usr/sbin/nologin app

WORKDIR /app

COPY --from=builder /build/target/*.jar /app/app.jar

# 上传目录与日志目录由 compose 挂载进来，这里先建好并交给 app 用户
RUN mkdir -p /app/upload /app/logs && chown -R app:app /app

USER app

EXPOSE 8088

# 容器自身健康检查，compose 里也配了一份（以 compose 为准）
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD curl -fsS http://127.0.0.1:8088/login > /dev/null || exit 1

# 用 sh -c 启动，才能让 JAVA_OPTS 里的参数真正生效（exec 保证 java 是 1 号进程，能收到 SIGTERM）
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
