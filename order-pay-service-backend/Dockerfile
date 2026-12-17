# syntax=docker/dockerfile:1

# ============ 第一阶段：构建 ============
# 用完整的 JDK 编译和打包，这一阶段的内容不会进入最终镜像
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# 1. 先只复制 Maven Wrapper 和 pom.xml，下载依赖。
#    pom.xml 不变时，这一层直接使用缓存，改 Java 代码不会重新下载依赖。
#    --mount=type=cache：把 Maven 本地仓库缓存在构建机上，多次构建之间共用
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline

# 2. 再复制源码并打包。测试由 CI 负责，这里跳过
COPY src src
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q package -DskipTests

# ============ 第二阶段：运行 ============
# 只需要 JRE，不需要编译器和 Maven
FROM eclipse-temurin:21-jre
WORKDIR /app

# 创建普通用户：应用即使被攻破，攻击者也拿不到容器内的 root 权限。
# 日志目录交给这个用户，没有挂载目录时也能写入
RUN groupadd --system app && useradd --system --gid app --no-create-home app \
    && mkdir -p /app/logs && chown app:app /app/logs

# 只从第一阶段复制打好的 jar。
# spring-boot 插件会把原始 jar 改名为 .jar.original，所以这里只会匹配到可执行的那一个
COPY --from=build /workspace/target/order-payment-service-*.jar app.jar

# 启动脚本：计算启动次数，再启动 Java。--chmod 直接设置执行权限
COPY --chmod=755 docker-entrypoint.sh /app/docker-entrypoint.sh

# 在容器里启用 docker profile：写文件日志、关闭 SQL 调试输出
ENV SPRING_PROFILES_ACTIVE=docker

USER app
EXPOSE 8080

ENTRYPOINT ["/app/docker-entrypoint.sh"]
