> 원문: https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_docker/python/

# Docker에 Python 에이전트 배포하기

이 가이드는 로컬 및 클라우드 개발을 위해 Docker를 사용하여 Python 기반 Strands 에이전트를 배포하는 방법을 설명합니다.

## 사전 요구 사항

-   Python 3.10 이상
-   [Docker](https://www.docker.com/)가 설치되어 실행 중일 것
-   모델 프로바이더(model provider) 자격 증명

---

## 빠른 시작 설정

uv를 설치합니다.

```bash
curl -LsSf https://astral.sh/uv/install.sh | sh
```

모델 프로바이더 자격 증명을 설정합니다.

```bash
export OPENAI_API_KEY='<your-api-key>'
```

**참고**: 이 예제는 OpenAI를 사용하지만, 지원되는 모든 모델 프로바이더를 설정할 수 있습니다. 지원되는 전체 모델 프로바이더는 [Strands 문서](https://strandsagents.com/latest/documentation/docs/user-guide/sdk/model-providers)를 참고하십시오.

예를 들어 AWS 자격 증명을 설정하려면 다음과 같이 합니다.

```bash
  export AWS_ACCESS_KEY_ID=<'your-access-key-id'>
  export AWS_SECRET_ACCESS_KEY='<your-secret-access-key'>
```

### 프로젝트 설정

**빠른 설정 올인원 Bash 명령 열기**  
선택 사항: 아래의 나머지 "프로젝트 설정" 단계를 건너뛰고, 필요한 모든 파일이 포함된 프로젝트를 만들려면 다음 bash 명령을 복사하여 붙여 넣으십시오.

```bash
setup_agent() {
mkdir my-python-agent && cd my-python-agent
uv init --python 3.11
uv add fastapi "uvicorn[standard]" pydantic strands-agents "strands-agents[openai]"

# Remove the auto-generated main.py
rm -f main.py

cat > agent.py << 'EOF'
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel
from typing import Dict, Any
from datetime import datetime, timezone
from strands import Agent
from strands.models.openai import OpenAIModel

app = FastAPI(title="Strands Agent Server", version="1.0.0")

# Note: Any supported model provider can be configured
# Automatically uses process.env.OPENAI_API_KEY
model = OpenAIModel(model_id="gpt-4o")

strands_agent = Agent(model=model)

class InvocationRequest(BaseModel):
    input: Dict[str, Any]

class InvocationResponse(BaseModel):
    output: Dict[str, Any]

@app.post("/invocations", response_model=InvocationResponse)
async def invoke_agent(request: InvocationRequest):
    try:
        user_message = request.input.get("prompt", "")
        if not user_message:
            raise HTTPException(
                status_code=400,
                detail="No prompt found in input. Please provide a 'prompt' key in the input."
            )

        result = strands_agent(user_message)
        response = {
            "message": result.message,
            "timestamp": datetime.now(timezone.utc).isoformat(),
            "model": "strands-agent",
        }

        return InvocationResponse(output=response)

    except Exception as e:
        raise HTTPException(status_code=500, detail=f"Agent processing failed: {str(e)}")

@app.get("/ping")
async def ping():
    return {"status": "healthy"}

def main():
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=8080)

if __name__ == "__main__":
    main()
EOF

cat > Dockerfile << 'EOF'
# Use uv's Python base image
FROM ghcr.io/astral-sh/uv:python3.11-bookworm-slim

WORKDIR /app

# Copy uv files
COPY pyproject.toml uv.lock ./

# Install dependencies
RUN uv sync --frozen --no-cache

# Copy agent file
COPY agent.py ./

# Expose port
EXPOSE 8080

# Run application
CMD ["uv", "run", "python", "agent.py"]
EOF

echo "Setup complete! Project created in my-python-agent/"
}

setup_agent
```

1단계: 프로젝트 디렉터리를 만들고 초기화합니다

```bash
mkdir my-python-agent && cd my-python-agent
uv init --python 3.11
```

2단계: 의존성을 추가합니다

```bash
uv add fastapi "uvicorn[standard]" pydantic strands-agents "strands-agents[openai]"
```

3단계: agent.py를 만듭니다

```python
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel
from typing import Dict, Any
from datetime import datetime, timezone
from strands import Agent
from strands.models.openai import OpenAIModel
app = FastAPI(title="Strands Agent Server", version="1.0.0")

# Note: Any supported model provider can be configured
# Automatically uses process.env.OPENAI_API_KEY
model = OpenAIModel(model_id="gpt-4o")

strands_agent = Agent(model=model)

class InvocationRequest(BaseModel):
    input: Dict[str, Any]

class InvocationResponse(BaseModel):
    output: Dict[str, Any]

@app.post("/invocations", response_model=InvocationResponse)
async def invoke_agent(request: InvocationRequest):
    try:
        user_message = request.input.get("prompt", "")
        if not user_message:
            raise HTTPException(
                status_code=400,
                detail="No prompt found in input. Please provide a 'prompt' key in the input."
            )

        result = strands_agent(user_message)
        response = {
            "message": result.message,
            "timestamp": datetime.now(timezone.utc).isoformat(),
            "model": "strands-agent",
        }

        return InvocationResponse(output=response)

    except Exception as e:
        raise HTTPException(status_code=500, detail=f"Agent processing failed: {str(e)}")

@app.get("/ping")
async def ping():
    return {"status": "healthy"}

def main():
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=8080)

if __name__ == "__main__":
    main()
```

4단계: Dockerfile을 만듭니다

```dockerfile
# Use uv's Python base image
FROM ghcr.io/astral-sh/uv:python3.11-bookworm-slim

WORKDIR /app

# Copy uv files
COPY pyproject.toml uv.lock ./

# Install dependencies
RUN uv sync --frozen --no-cache

# Copy agent file
COPY agent.py ./

# Expose port
EXPOSE 8080

# Run application
CMD ["uv", "run", "python", "agent.py"]
```

이제 프로젝트 구조는 다음과 같습니다.

```plaintext
my-python-agent/
├── agent.py                # FastAPI application
├── Dockerfile              # Container configuration
├── pyproject.toml          # Created by uv init
└── uv.lock                 # Created automatically by uv
```

### 로컬 테스트

Docker로 배포하기 전에 애플리케이션을 로컬에서 테스트합니다.

```bash
# Run the application
uv run python agent.py

# Test /ping endpoint
curl http://localhost:8080/ping

# Test /invocations endpoint
curl -X POST http://localhost:8080/invocations \
  -H "Content-Type: application/json" \
  -d '{
    "input": {"prompt": "What is artificial intelligence?"}
  }'
```

## Docker에 배포

### 1단계: Docker 이미지 빌드

Docker 이미지를 빌드합니다.

```bash
docker build -t my-agent-image:latest .
```

### 2단계: Docker 컨테이너 실행

모델 프로바이더 자격 증명과 함께 컨테이너를 실행합니다.

```bash
docker run -p 8080:8080 \
  -e OPENAI_API_KEY=$OPENAI_API_KEY \
  my-agent-image:latest
```

이 예제는 기본적으로 OpenAI 자격 증명을 사용하지만, 이미지를 실행할 때 환경 변수로 어떤 모델 프로바이더의 자격 증명이든 전달할 수 있습니다. 예를 들어 AWS 자격 증명을 전달하려면 다음과 같이 합니다.

```bash
docker run -p 8080:8080 \
  -e AWS_ACCESS_KEY_ID=$AWS_ACCESS_KEY_ID \
  -e AWS_SECRET_ACCESS_KEY=$AWS_SECRET_ACCESS_KEY \
  -e AWS_REGION=us-east-1 \
  my-agent-image:latest
```

### 3단계: 배포 테스트

엔드포인트를 테스트합니다.

```bash
# Health check
curl http://localhost:8080/ping

# Test agent invocation
curl -X POST http://localhost:8080/invocations \
  -H "Content-Type: application/json" \
  -d '{"input": {"prompt": "What is artificial intelligence?"}}'
```

### 4단계: 변경 사항 반영

코드를 수정했다면 다시 빌드하고 실행합니다.

```bash
# Rebuild image
docker build -t my-agent-image:latest .

# Stop existing container (if running)
docker stop $(docker ps -q --filter ancestor=my-agent-image:latest)

# Run new container
docker run -p 8080:8080 \
  -e OPENAI_API_KEY=$OPENAI_API_KEY \
  my-agent-image:latest
```

## 문제 해결

-   **컨테이너가 시작되지 않음**: `docker logs $(docker ps -q --filter ancestor=my-agent-image:latest)`로 로그를 확인합니다
-   **연결 거부(Connection refused)**: 앱이 0.0.0.0:8080에서 수신 대기 중인지 확인합니다
-   **이미지 빌드 실패**: `pyproject.toml`과 의존성을 확인합니다
-   **포트가 이미 사용 중**: 다른 포트 매핑 `-p 8081:8080`을 사용합니다

## 로컬 개발을 위한 Docker Compose

**선택 사항**: Docker Compose는 로컬 개발에만 권장됩니다. 대부분의 클라우드 서비스 제공업체는 Docker Compose가 아닌 순수 Docker 명령만 지원합니다.

로컬 개발과 테스트에서는 Docker Compose를 사용하면 컨테이너를 더 편리하게 관리할 수 있습니다.

```yaml
# Example for OpenAI
version: '3.8'
services:
  my-python-agent:
    build: .
    ports:
      - "8080:8080"
    environment:
      - OPENAI_API_KEY=<your-api-key>
```

Docker Compose로 실행합니다.

```bash
# Start services
docker-compose up --build

# Run in background
docker-compose up -d --build

# Stop services
docker-compose down
```

## 선택 사항: 클라우드 컨테이너 서비스에 배포

애플리케이션이 Docker에서 로컬로 정상 동작하면, 클라우드에서 호스팅되는 모든 컨테이너 서비스에 배포할 수 있습니다. 지금까지 만든 Docker 컨테이너는 원하는 클라우드 플랫폼(AWS, GCP, Azure 등)에 배포하기 위한 기반입니다.

다른 배포 가이드는 이 Docker 기반을 토대로 특정 클라우드 서비스에 배포하는 방법을 설명합니다.

-   [Amazon Bedrock AgentCore](../deploy_to_bedrock_agentcore/python.md) - Bedrock 통합과 함께 AWS에 배포
-   [AWS Fargate](../deploy_to_aws_fargate.md) - AWS의 관리형 컨테이너 서비스에 배포
-   [Amazon EKS](../deploy_to_amazon_eks.md) - AWS의 Kubernetes에 배포
-   [Amazon EC2](../deploy_to_amazon_ec2.md) - EC2 인스턴스에 직접 배포

## 추가 자료

-   [Strands 문서](https://strandsagents.com/latest/)
-   [Docker 문서](https://docs.docker.com/)
-   [uv 문서](https://docs.astral.sh/uv/)
-   [FastAPI 문서](https://fastapi.tiangolo.com/)
-   [Python Docker 가이드](https://docs.docker.com/guides/python/)

## 관련 페이지

- [Deploy to Kubernetes](../deploy_to_kubernetes.md) (공유 태그 1개)
- [Deploy to production](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy/) (공유 태그 1개)
- [Deploy to Terraform](../deploy_to_terraform.md) (공유 태그 1개)
- [Deploy with Nx Plugin for AWS](../deploy_with_nx_plugin_for_aws.md) (공유 태그 1개)
- [Deploying Strands Agents to Docker](../deploy_to_docker.md) (공유 태그 1개)
- [TypeScript Deployment to Docker](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_docker/typescript/) (공유 태그 1개)
- [Deploying Strands Agents SDK Agents to Amazon EC2](../deploy_to_amazon_ec2.md) (공유 태그 1개)
- [Deploying Strands Agents SDK Agents to Amazon EKS](../deploy_to_amazon_eks.md) (공유 태그 1개)
- [Deploying Strands Agents SDK Agents to AWS App Runner](../deploy_to_aws_apprunner.md) (공유 태그 1개)
- [Deploying Strands Agents SDK Agents to AWS Fargate](../deploy_to_aws_fargate.md) (공유 태그 1개)
