# ========== 构建阶段 ==========
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

# 默认使用国内镜像加速依赖下载，可构建参数覆盖
ARG MAVEN_MIRROR=https://maven.aliyun.com/repository/public
RUN mkdir -p /root/.m2 && \
    printf '%s' "<settings><mirrors><mirror><id>mirror</id><mirrorOf>central</mirrorOf><url>${MAVEN_MIRROR}</url></mirror></mirrors></settings>" > /root/.m2/settings.xml

COPY pom.xml .
COPY src ./src
RUN mvn -q -B -DskipTests package -Dmaven.wagon.http.retryHandler.count=5

# ========== 运行阶段 ==========
FROM eclipse-temurin:17-jre
WORKDIR /app

ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms256m -Xmx512m"

COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
