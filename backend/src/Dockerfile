# ---- 构建阶段 ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q clean package -DskipTests

# ---- 运行阶段 ----
FROM eclipse-temurin:21-jre
WORKDIR /app

# 时区与语言环境
ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8

COPY --from=build /app/target/ticket.jar app.jar

EXPOSE 8080

# 生产环境必须通过环境变量注入数据库与 JWT 配置，镜像内不含任何密钥
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
