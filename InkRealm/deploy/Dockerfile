# 云昭·曦月联机服务器 · Docker 镜像
# 构建（在服务器根目录执行）：  docker build -f deploy/Dockerfile -t inkrealm-server:1.4.0 .
FROM eclipse-temurin:17-jre
ENV LANG=C.UTF-8 TZ=Asia/Shanghai
WORKDIR /app
COPY InkServer.jar /app/InkServer.jar
COPY lib/gdx-1.14.2.jar /app/lib/gdx-1.14.2.jar
COPY lib/gdx-jnigen-loader-2.5.2.jar /app/lib/gdx-jnigen-loader-2.5.2.jar
RUN mkdir -p /app/conf /app/server-data
COPY deploy/conf/server.properties /app/conf/server.properties
VOLUME ["/app/server-data"]
EXPOSE 25570 8788
ENTRYPOINT ["java", "-Xms256m", "-Xmx1G", "-Dfile.encoding=UTF-8", "-jar", "/app/InkServer.jar", "--config", "/app/conf/server.properties", "--data", "/app/server-data"]
