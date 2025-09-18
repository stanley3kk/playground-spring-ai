# 개발 환경 설정

이 디렉토리는 로컬 개발 환경을 위한 Docker 구성 파일을 포함하고 있습니다.

## Kafka 환경 설정

`docker-compose.yml` 파일은 다음 서비스를 포함합니다:

1. **Zookeeper**: Kafka가 사용하는 분산 코디네이션 서비스
2. **Kafka**: 메시지 브로커 서비스
3. **Kafka UI**: Kafka 토픽과 메시지를 관리하기 위한 웹 인터페이스

## 사용 방법

### 시작하기

다음 명령어로 모든 서비스를 시작할 수 있습니다:

```bash
cd dev
docker-compose up -d
```

### 서비스 확인

서비스가 실행 중인지 확인하려면:

```bash
docker-compose ps
```

### Kafka UI 접속

Kafka UI는 다음 URL에서 접근할 수 있습니다:

```
http://localhost:8081
```

### 서비스 중지

다음 명령어로 모든 서비스를 중지할 수 있습니다:

```bash
docker-compose down
```

## 애플리케이션 연결

Spring 애플리케이션은 `application.yaml` 파일에 다음과 같이 설정되어 있어 Kafka에 자동으로 연결됩니다:

```yaml
spring:
  kafka:
    bootstrap-servers: localhost:9092
```

이 설정은 Docker로 실행되는 Kafka 서비스와 일치합니다.