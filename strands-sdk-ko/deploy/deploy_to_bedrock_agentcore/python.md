> 원문: https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_bedrock_agentcore/python/

# Python으로 Amazon Bedrock AgentCore Runtime에 배포하기

이 가이드는 Python 기반 Strands 에이전트를 [Amazon Bedrock AgentCore Runtime](../deploy_to_bedrock_agentcore.md)에 배포하는 방법을 다룹니다.

## 사전 요구 사항

-   Python 3.10 이상
-   적절한 [권한](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/runtime-permissions.html)을 가진 AWS 계정
-   선택 사항: 컨테이너 엔진(Docker, Finch 또는 Podman) - 로컬 테스트와 고급 배포 시나리오에서만 필요

---

## 배포 방식 선택

사용 사례에 맞는 아래 두 가지 방식 중 하나를 따르세요. 둘 다 따를 필요는 없습니다.

### SDK 통합

**[옵션 A: SDK 통합](#option-a-sdk-integration)**

-   **사용 시점**: 기존 에이전트 함수를 빠르게 배포하고 싶을 때
-   **적합한 경우**: 단순한 에이전트, 프로토타이핑, 최소한의 설정
-   **장점**: HTTP 서버 자동 설정, 내장 배포 도구
-   **단점**: 서버 구성에 대한 제어가 적음

### 커스텀 구현

**[옵션 B: 커스텀 에이전트](#option-b-custom-agent)**

-   **사용 시점**: 에이전트의 HTTP 인터페이스를 완전히 제어해야 할 때
-   **적합한 경우**: 복잡한 에이전트, 커스텀 미들웨어, 프로덕션 시스템
-   **장점**: FastAPI를 완전히 제어, 커스텀 라우팅, 고급 기능
-   **단점**: 더 많은 설정이 필요하며 서버를 수동으로 구성해야 함

---

## 옵션 A: SDK 통합

AgentCore Runtime Python SDK는 에이전트 함수를 HTTP 서비스로 배포할 수 있게 해 주는 경량 래퍼를 제공합니다.

### 1단계: SDK 설치

```bash
pip install bedrock-agentcore
```

### 2단계: 에이전트 코드 준비

기본 설정은 세 단계로 이루어집니다.

런타임 import

```python
from bedrock_agentcore.runtime import BedrockAgentCoreApp
```

앱 초기화

```python
app = BedrockAgentCoreApp()
```

함수에 데코레이터 적용

```python
@app.entrypoint
def invoke(payload):
    # Your existing code remains unchanged
    return payload

if __name__ == "__main__":
    app.run()
```

전체 예제

-   기본 예제

```python
from bedrock_agentcore.runtime import BedrockAgentCoreApp
from strands import Agent

app = BedrockAgentCoreApp()
agent = Agent()

@app.entrypoint
def invoke(payload):
    """Process user input and return a response"""
    user_message = payload.get("prompt", "Hello")
    result = agent(user_message)
    return {"result": result.message}

if __name__ == "__main__":
    app.run()
```

-   스트리밍 예제

```python
from strands import Agent
from bedrock_agentcore import BedrockAgentCoreApp

app = BedrockAgentCoreApp()
agent = Agent()

@app.entrypoint
async def agent_invocation(payload):
    """Handler for agent invocation"""
    user_message = payload.get(
        "prompt", "No prompt found in input, please guide customer to create a json payload with prompt key"
    )
    stream = agent.stream_async(user_message)
    async for event in stream:
        print(event)
        yield (event)

if __name__ == "__main__":
    app.run()
```

### 3단계: 로컬 테스트

```bash
python my_agent.py

# Test with curl:
curl -X POST http://localhost:8080/invocations \
-H "Content-Type: application/json" \
-d '{"prompt": "Hello world!"}'
```

### 4단계: 배포 방법 선택

> **다음 배포 방법 중 하나만 선택하세요.**

#### 방법 A: AgentCore CLI (빠른 프로토타이핑에 권장)

[AgentCore CLI](https://github.com/aws/agentcore-cli)는 Amazon Bedrock AgentCore에서 에이전트를 만들고, 개발하고, 배포하는 과정을 간소화한 경험을 제공합니다.

CLI 설치

```bash
npm install -g @aws/agentcore
```

새 프로젝트 생성

대화형 마법사를 사용해 새 Strands 에이전트 프로젝트의 기본 구조를 생성합니다.

```bash
agentcore create
cd myproject
```

마법사는 프레임워크(Strands Agents), 모델 프로바이더, 에이전트 구성을 선택하도록 안내합니다. 다음과 같은 구조의 프로젝트가 생성됩니다.

```plaintext
myproject/
├── agentcore/
│   ├── agentcore.json      # Resource specifications
│   └── aws-targets.json    # Deployment targets
├── app/
│   └── MyAgent/
│       ├── main.py         # Agent entry point
│       ├── pyproject.toml  # Python dependencies
│       └── model/          # Model configuration
```

또는 2단계에서 작성한 에이전트 코드가 이미 있다면 생성된 `main.py`에 통합할 수 있습니다.

로컬에서 개발

```bash
agentcore dev
```

AWS에 배포

```bash
agentcore deploy
```

배포된 에이전트 테스트

```bash
agentcore invoke
```

> **참고**: AgentCore CLI는 이전에 제공되던 `bedrock-agentcore-starter-toolkit`을 대체합니다. 이전 툴킷이 설치되어 있다면 충돌을 피하기 위해 제거하세요.
> 
> ```bash
> pip uninstall bedrock-agentcore-starter-toolkit
> ```

#### 방법 B: boto3를 이용한 수동 배포

배포 과정을 더 세밀하게 제어하려는 경우입니다.

1.  코드를 컨테이너 이미지로 패키징하여 ECR에 푸시합니다
2.  CreateAgentRuntime으로 에이전트를 생성합니다.

```python
import boto3

# Create the client
client = boto3.client('bedrock-agentcore-control', region_name="us-east-1")

# Call the CreateAgentRuntime operation
response = client.create_agent_runtime(
    agentRuntimeName='hello-strands',
    agentRuntimeArtifact={
        'containerConfiguration': {
            # Your ECR image Uri
            'containerUri': '123456789012.dkr.ecr.us-east-1.amazonaws.com/my-agent:latest'
        }
    },
    networkConfiguration={"networkMode":"PUBLIC"},
    # Your AgentCore Runtime role arn
    roleArn='arn:aws:iam::123456789012:role/AgentRuntimeRole'
)
```

에이전트 호출

```python
import boto3
import json

# Initialize the AgentCore Runtime client
agent_core_client = boto3.client('bedrock-agentcore')

# Prepare the payload
payload = json.dumps({"prompt": prompt}).encode()

# Invoke the agent
response = agent_core_client.invoke_agent_runtime(
    agentRuntimeArn=agent_arn, # you will get this from deployment
    runtimeSessionId=session_id, # you will get this from deployment
    payload=payload
)
```

다음 단계: 관측성

에이전트가 배포되었습니다. [관측성(Observability)](#observability-enablement)도 설정할 수 있습니다.

---

## 옵션 B: 커스텀 에이전트

> **이 섹션은 완결된 내용입니다.** 커스텀 에이전트 방식을 선택했다면 아래의 모든 단계를 따르세요.

이 방식은 AgentCore Runtime 요구 사항에 따라 FastAPI와 Docker로 커스텀 에이전트를 배포하는 방법을 보여 줍니다.

**요구 사항**

-   **FastAPI 서버**: 요청을 처리하기 위한 웹 서버 프레임워크
-   **`/invocations` 엔드포인트**: 에이전트 상호작용을 위한 POST 엔드포인트 (필수)
-   **`/ping` 엔드포인트**: 상태 확인(health check)을 위한 GET 엔드포인트 (필수)
-   **컨테이너 엔진**: Docker, Finch 또는 Podman (이 예제에서는 필수)
-   **Docker 컨테이너**: ARM64 컨테이너화된 배포 패키지

### 1단계: 퀵스타트 설정

uv 설치

```bash
curl -LsSf https://astral.sh/uv/install.sh | sh
```

프로젝트 생성

```bash
mkdir my-custom-agent && cd my-custom-agent
uv init --python 3.11
uv add fastapi 'uvicorn[standard]' pydantic httpx strands-agents
```

프로젝트 구조 예시

```plaintext
my-custom-agent/
├── agent.py                 # FastAPI application
├── Dockerfile               # ARM64 container configuration
├── pyproject.toml          # Created by uv init
└── uv.lock                 # Created automatically by uv
```

### 2단계: 에이전트 코드 준비

예제: agent.py

```python
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel
from typing import Dict, Any
from datetime import datetime,timezone
from strands import Agent

app = FastAPI(title="Strands Agent Server", version="1.0.0")

# Initialize Strands agent
strands_agent = Agent()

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
    return {"status": "Healthy"}

if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=8080)
```

### 3단계: 로컬 테스트

```bash
# Run the application
uv run uvicorn agent:app --host 0.0.0.0 --port 8080

# Test /ping endpoint
curl http://localhost:8080/ping

# Test /invocations endpoint
curl -X POST http://localhost:8080/invocations \
  -H "Content-Type: application/json" \
  -d '{
    "input": {"prompt": "What is artificial intelligence?"}
  }'
```

### 4단계: Docker 이미지 준비

Dockerfile 생성

```dockerfile
# Use uv's ARM64 Python base image
FROM --platform=linux/arm64 ghcr.io/astral-sh/uv:python3.11-bookworm-slim

WORKDIR /app

# Copy uv files
COPY pyproject.toml uv.lock ./

# Install dependencies (including strands-agents)
RUN uv sync --frozen --no-cache

# Copy agent file
COPY agent.py ./

# Expose port
EXPOSE 8080

# Run application
CMD ["uv", "run", "uvicorn", "agent:app", "--host", "0.0.0.0", "--port", "8080"]
```

Docker buildx 설정

```bash
docker buildx create --use
```

빌드 및 로컬 테스트

```bash
# Build the image
docker buildx build --platform linux/arm64 -t my-agent:arm64 --load .

# Test locally with credentials
docker run --platform linux/arm64 -p 8080:8080 \
  -e AWS_ACCESS_KEY_ID="$AWS_ACCESS_KEY_ID" \
  -e AWS_SECRET_ACCESS_KEY="$AWS_SECRET_ACCESS_KEY" \
  -e AWS_SESSION_TOKEN="$AWS_SESSION_TOKEN" \
  -e AWS_REGION="$AWS_REGION" \
  my-agent:arm64
```

ECR에 배포

```bash
# Create ECR repository
aws ecr create-repository --repository-name my-strands-agent --region us-west-2

# Login to ECR
aws ecr get-login-password --region us-west-2 | docker login --username AWS --password-stdin <account-id>.dkr.ecr.us-west-2.amazonaws.com

# Build and push to ECR
docker buildx build --platform linux/arm64 -t <account-id>.dkr.ecr.us-west-2.amazonaws.com/my-strands-agent:latest --push .

# Verify the image
aws ecr describe-images --repository-name my-strands-agent --region us-west-2
```

### 5단계: 에이전트 런타임 배포

예제: deploy\_agent.py

```python
import boto3

client = boto3.client('bedrock-agentcore-control')

response = client.create_agent_runtime(
    agentRuntimeName='strands_agent',
    agentRuntimeArtifact={
        'containerConfiguration': {
            'containerUri': '<account-id>.dkr.ecr.us-west-2.amazonaws.com/my-strands-agent:latest'
        }
    },
    networkConfiguration={"networkMode": "PUBLIC"},
    roleArn='arn:aws:iam::<account-id>:role/AgentRuntimeRole'
)

print(f"Agent Runtime created successfully!")
print(f"Agent Runtime ARN: {response['agentRuntimeArn']}")
print(f"Status: {response['status']}")
```

Python 파일 실행

```bash
uv run deploy_agent.py
```

### 6단계: 에이전트 호출

예제: invoke\_agent.py

```python
import boto3
import json

agent_core_client = boto3.client('bedrock-agentcore', region_name='us-west-2')
payload = json.dumps({
    "input": {"prompt": "Explain machine learning in simple terms"}
})

response = agent_core_client.invoke_agent_runtime(
    agentRuntimeArn='arn:aws:bedrock-agentcore:us-west-2:<account-id>:runtime/myStrandsAgent-suffix',
    runtimeSessionId='dfmeoagmreaklgmrkleafremoigrmtesogmtrskhmtkrlshmt',  # Must be 33+ chars
    payload=payload,
    qualifier="DEFAULT"
)

response_body = response['response'].read()
response_data = json.loads(response_body)
print("Agent Response:", response_data)
```

Python 파일 실행

```bash
uv run invoke_agent.py
```

예상 응답 형식

```json
{
  "output": {
    "message": {
      "role": "assistant",
      "content": [
        {
          "text": "# Artificial Intelligence in Simple Terms\n\nArtificial Intelligence (AI) is technology that allows computers to do tasks that normally need human intelligence. Think of it as teaching machines to:\n\n- Learn from information (like how you learn from experience)\n- Make decisions based on what they've learned\n- Recognize patterns (like identifying faces in photos)\n- Understand language (like when I respond to your questions)\n\nInstead of following specific step-by-step instructions for every situation, AI systems can adapt to new information and improve over time.\n\nExamples you might use every day include voice assistants like Siri, recommendation systems on streaming services, and email spam filters that learn which messages are unwanted."
        }
      ]
    },
    "timestamp": "2025-07-13T01:48:06.740668",
    "model": "strands-agent"
  }
}
```

---

## 공통 정보

> **이 섹션은 두 배포 방식 모두에 적용됩니다.** 어떤 옵션을 선택했든 필요에 따라 참고하세요.

### AgentCore Runtime 요구 사항 요약

-   **플랫폼**: linux/arm64여야 합니다
-   **엔드포인트**: `/invocations` POST와 `/ping` GET은 필수입니다
-   **ECR**: 이미지는 ECR에 배포해야 합니다
-   **포트**: 애플리케이션은 8080 포트에서 실행됩니다
-   **Strands 통합**: AI 처리에 Strands Agent를 사용합니다
-   **자격 증명**: 동작하려면 AWS 자격 증명이 필요합니다

### 모범 사례

**개발**

-   배포 전에 로컬에서 테스트합니다
-   버전 관리를 사용합니다
-   의존성을 최신 상태로 유지합니다

**구성**

-   적절한 IAM 역할을 사용합니다
-   올바른 오류 처리를 구현합니다
-   에이전트 성능을 모니터링합니다

**보안**

-   최소 권한 원칙을 따릅니다
-   민감한 정보를 보호합니다
-   정기적으로 보안 업데이트를 적용합니다

### 문제 해결

**배포 실패**

-   AWS 자격 증명이 올바르게 구성되어 있는지 확인합니다
-   IAM 역할 권한을 확인합니다
-   컨테이너 엔진이 실행 중인지 확인합니다(로컬 테스트 및 컨테이너 기반 배포의 경우)

**런타임 오류**

-   CloudWatch 로그를 확인합니다
-   환경 변수를 확인합니다
-   먼저 에이전트를 로컬에서 테스트합니다

**컨테이너 문제**

-   컨테이너 엔진(Docker, Finch 또는 Podman)이 설치되어 있는지 확인합니다
-   포트 구성을 확인합니다
-   Dockerfile을 커스터마이즈했다면 검토합니다

---

## 관측성 활성화

Amazon Bedrock AgentCore는 Strands 에이전트를 모니터링할 수 있는 내장 메트릭을 제공합니다. 이 섹션에서는 CloudWatch에서 메트릭, 스팬(span), 트레이스(trace)를 볼 수 있도록 에이전트의 관측성을 활성화하는 방법을 설명합니다.

> AgentCore를 사용하면 AgentCore 런타임에서 실행되지 않는 에이전트의 메트릭도 볼 수 있습니다. AgentCore 외부의 에이전트에는 텔레메트리 출력을 구성하기 위한 추가 설정 단계가 필요합니다. 자세한 내용은 [AgentCore 런타임 외부에서 호스팅되는 에이전트의 관측성 구성](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/observability-configure.html#observability-configure-3p)의 안내를 참고하세요.

### 1단계: CloudWatch Transaction Search 활성화

메트릭과 트레이스를 보려면 먼저 다음의 일회성 설정을 완료해야 합니다.

**AgentCore 콘솔을 통해**

메모리 리소스를 생성할 때 **"Enable Observability"** 버튼을 찾으세요.

> 에이전트를 구성하는 동안 이 버튼이 보이지 않으면(예: 콘솔에서 메모리 리소스를 생성하지 않는 경우) 다음 절차에 설명된 대로 CloudWatch 콘솔에서 Transaction Search를 활성화하여 관측성을 수동으로 활성화해야 합니다.

**CloudWatch 콘솔을 통해**

1.  CloudWatch 콘솔을 엽니다
2.  Application Signals (APM) > Transaction search로 이동합니다
3.  "Enable Transaction Search"를 선택합니다
4.  스팬을 구조화된 로그로 수집하는 체크박스를 선택합니다
5.  선택 사항으로 X-Ray 트레이스 인덱싱 비율을 조정합니다(기본값은 1%)
6.  Save를 선택합니다

### 2단계: Strands 에이전트에 ADOT 추가

`requirements.txt`에 다음을 추가합니다.

```text
aws-opentelemetry-distro>=0.10.1
boto3
```

또는 직접 설치합니다.

```bash
pip install aws-opentelemetry-distro>=0.10.1 boto3
```

자동 계측(auto-instrumentation)으로 실행

-   SDK 통합(옵션 A)의 경우:

```bash
opentelemetry-instrument python my_agent.py
```

-   Docker 배포의 경우:

```dockerfile
CMD ["opentelemetry-instrument", "python", "main.py"]
```

-   커스텀 에이전트(옵션 B)의 경우:

```dockerfile
CMD ["opentelemetry-instrument", "uvicorn", "agent:app", "--host", "0.0.0.0", "--port", "8080"]
```

### 3단계: 에이전트의 관측성 데이터 보기

1.  CloudWatch 콘솔을 엽니다
2.  GenAI Observability 페이지로 이동합니다
3.  에이전트 서비스를 찾습니다
4.  트레이스, 메트릭, 로그를 확인합니다

### 세션 ID 지원

세션 ID를 전파하려면 OTEL baggage에 세션 식별자를 넣어 호출해야 합니다.

```python
from opentelemetry import baggage,context

ctx = baggage.set_baggage("session.id", session_id) # Set the session.id in baggage
context.attach(ctx)
```

### 커스텀 헤더를 이용한 향상된 AgentCore 관측성 (선택 사항)

추가 HTTP 헤더와 함께 에이전트를 호출하면 향상된 관측성 옵션을 사용할 수 있습니다. 다음 예제는 AgentCore 런타임에서 호스팅되는 에이전트에 대해 선택적 추가 헤더 요청을 포함한 호출을 보여 줍니다.

```python
import boto3

def invoke_agent(agent_id, payload, session_id=None):
    client = boto3.client("bedrock-agentcore", region_name="us-west-2")
    response = client.invoke_agent_runtime(
        agentRuntimeArn=f"arn:aws:bedrock-agentcore:us-west-2:123456789012:runtime/{agent_id}",
        runtimeSessionId="12345678-1234-5678-9abc-123456789012",
        payload=payload
    )
    return response
```

일반적인 트레이싱 헤더 예시:

| 헤더 | 설명 | 샘플 값 |
| --- | --- | --- |
| `X-Amzn-Trace-Id` | X-Ray 형식의 트레이스 ID | `Root=1-5759e988-bd862e3fe1be46a994272793;Parent=53995c3f42cd8ad8;Sampled=1` |
| `traceparent` | W3C 표준 트레이싱 헤더 | `00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01` |
| `X-Amzn-Bedrock-AgentCore-Runtime-Session-Id` | 세션 식별자 | `aea8996f-dcf5-4227-b5ea-f9e9c1843729` |
| `baggage` | 사용자 정의 속성 | `userId=alice,serverRegion=us-east-1` |

지원되는 헤더에 대한 자세한 내용은 [Bedrock AgentCore Runtime 관측성 구성](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/observability-configure.html)을 확인하세요.

### 모범 사례

-   관련된 요청 전반에서 일관된 세션 ID를 사용합니다
-   적절한 샘플링 비율을 설정합니다(기본값은 1%)
-   지연 시간, 오류율, 토큰 사용량 같은 핵심 메트릭을 모니터링합니다
-   중요한 임계값에 대해 CloudWatch 경보를 설정합니다

---

## 참고 사항

-   최신 기능과 보안 수정을 적용받으려면 AgentCore Runtime과 Strands 패키지를 최신 상태로 유지하세요

## 추가 자료

-   [Amazon Bedrock AgentCore Runtime 문서](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/what-is-bedrock-agentcore.html)
-   [Strands 문서](https://strandsagents.com/latest/)
-   [AWS IAM 문서](https://docs.aws.amazon.com/IAM/latest/UserGuide/introduction.html)
-   [Docker 문서](https://docs.docker.com/)
-   [Amazon Bedrock AgentCore 관측성](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/observability.html)

## 관련 페이지

- [Strands Agents를 Amazon Bedrock AgentCore Runtime에 배포하기](../deploy_to_bedrock_agentcore.md) (공유 태그 4개)
- [TypeScript로 Amazon Bedrock AgentCore Runtime에 배포하기](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_bedrock_agentcore/typescript/) (공유 태그 4개)
- [AgentCore 평가](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/agentcore_evaluation_dashboard/) (공유 태그 3개)
- [Strands Agents SDK 에이전트를 Amazon EC2에 배포하기](../deploy_to_amazon_ec2.md) (공유 태그 2개)
- [Strands Agents SDK 에이전트를 Amazon EKS에 배포하기](../deploy_to_amazon_eks.md) (공유 태그 2개)
- [Strands Agents SDK 에이전트를 AWS App Runner에 배포하기](../deploy_to_aws_apprunner.md) (공유 태그 2개)
- [Strands Agents SDK 에이전트를 AWS Fargate에 배포하기](../deploy_to_aws_fargate.md) (공유 태그 2개)
- [Strands Agents SDK 에이전트를 AWS Lambda에 배포하기](../deploy_to_aws_lambda.md) (공유 태그 2개)
- [가드레일](../../safety-security/guardrails.md) (공유 태그 2개)
- [Bedrock Nova Sonic](../../bidi/models/bedrock.md) (공유 태그 2개)
