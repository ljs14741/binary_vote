# 자바 17 기본 이미지
FROM eclipse-temurin:17-jdk-jammy

WORKDIR /app

# Jenkins 가 gradle 로 만든 war 를 넣음
COPY build/libs/vote-0.0.1-SNAPSHOT.war /app/vote.war

# 예전 Nginx 용 오류 페이지 복사. 지금은 Nginx 가 없어 안 쓰임 (정리 예정)
COPY src/main/resources/templates/error/*.html /usr/share/nginx/html/

ENV TZ=Asia/Seoul

CMD ["java", "-jar", "-Duser.timezone=Asia/Seoul", "/app/vote.war"]
