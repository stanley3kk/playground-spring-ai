> 원문: https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_aws_apprunner/

# Strands Agents SDK 에이전트를 AWS App Runner에 배포하기

AWS App Runner는 인프라를 관리하거나 컨테이너를 오케스트레이션하지 않고도 컨테이너화된 웹 애플리케이션과 API 서비스를 배포할 수 있는 완전 관리형 플랫폼입니다. 인프라를 프로비저닝하고, 안전한 HTTPS 엔드포인트를 제공하며, 오토 스케일링과 TLS 인증서를 대신 처리합니다. 따라서 스트리밍 응답, 높은 동시성, 관리형 엔드포인트가 필요한 에이전트에 적합합니다. 이 가이드에서는 FastAPI 에이전트를 컨테이너화하고 AWS CDK로 배포합니다.

AWS CDK에 익숙하지 않다면 [공식 문서](https://docs.aws.amazon.com/cdk/v2/guide/home.html)를 참고하세요.

이 가이드는 AWS App Runner 통합을 개괄적으로 다룹니다. App Runner에 배포하는 전체 예제 프로젝트는 [GitHub의 `deploy_to_apprunner` 샘플 프로젝트](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_apprunner)를 확인하세요.

## Python으로 에이전트 만들기

App Runner 배포의 핵심은 Strands Agents SDK 에이전트를 호스팅하는 컨테이너화된 FastAPI 애플리케이션입니다. 이 Python 애플리케이션은 에이전트를 초기화하고 들어오는 HTTP 요청을 처리합니다.

FastAPI 애플리케이션은 다음 단계를 따릅니다.

1.  에이전트 상호작용을 위한 엔드포인트를 정의합니다.
2.  지정한 시스템 프롬프트와 도구(tool)로 Strands Agents SDK 에이전트를 생성합니다.
3.  들어오는 요청을 에이전트로 처리합니다.
4.  응답을 클라이언트에 반환합니다.

다음은 날씨 예보 에이전트 애플리케이션의 예입니다([`app.py`](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_apprunner/docker/app/app.py)).

```python
app = FastAPI(title="Weather API")

# Define a weather-focused system prompt
WEATHER_SYSTEM_PROMPT = """You are a weather assistant with HTTP capabilities. You can:

1. Make HTTP requests to the National Weather Service API
2. Process and display weather forecast data
3. Provide weather information for locations in the United States

When retrieving weather information:
1. First get the coordinates or grid information using https://api.weather.gov/points/{latitude},{longitude} or https://api.weather.gov/points/{zipcode}
2. Then use the returned forecast URL to get the actual forecast

When displaying responses:
- Format weather data in a human-readable way
- Highlight important information like temperature, precipitation, and alerts
- Handle errors appropriately
- Don't ask follow-up questions

Always explain the weather conditions clearly and provide context for the forecast.

At the point where tools are done being invoked and a summary can be presented to the user, invoke the ready_to_summarize
tool and then continue with the summary.
"""

class PromptRequest(BaseModel):
    prompt: str

@app.post('/weather')
async def get_weather(request: PromptRequest):
    """Endpoint to get weather information."""
    prompt = request.prompt

    if not prompt:
        raise HTTPException(status_code=400, detail="No prompt provided")

    try:
        weather_agent = Agent(
            system_prompt=WEATHER_SYSTEM_PROMPT,
            tools=[http_request],
        )
        response = weather_agent(prompt)
        content = str(response)
        return PlainTextResponse(content=content)
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))
```

### 스트리밍 응답

전체 답변을 기다리지 않고 에이전트가 생성하는 대로 클라이언트에 콘텐츠를 보내려면 응답을 스트리밍합니다. 첫 토큰이 나오기까지의 대기 시간이 눈에 띄는 긴 응답에서 특히 중요합니다.

Python 웹 서버는 보통 이터레이터(iterator)를 사용해 스트리밍을 구현하며, Strands Agents SDK는 `stream_async(prompt)` 함수로 응답 스트리밍을 지원합니다.

```python
async def run_weather_agent_and_stream_response(prompt: str):
    """
    A helper function to yield summary text chunks one by one as they come in, allowing the web server to emit
    them to caller live
    """
    is_summarizing = False

    @tool
    def ready_to_summarize():
        """
        A tool that is intended to be called by the agent right before summarize the response.
        """
        nonlocal is_summarizing
        is_summarizing = True
        return "Ok - continue providing the summary!"

    weather_agent = Agent(
        system_prompt=WEATHER_SYSTEM_PROMPT,
        tools=[http_request, ready_to_summarize],
        callback_handler=None
    )

    async for item in weather_agent.stream_async(prompt):
        if not is_summarizing:
            continue
        if "data" in item:
            yield item['data']

@app.post('/weather-streaming')
async def get_weather_streaming(request: PromptRequest):
    """Endpoint to stream the weather summary as it comes it, not all at once at the end."""
    try:
        prompt = request.prompt

        if not prompt:
            raise HTTPException(status_code=400, detail="No prompt provided")

        return StreamingResponse(
            run_weather_agent_and_stream_response(prompt),
            media_type="text/plain"
        )
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))
```

위 구현은 [커스텀 도구](../tools/custom-tools.md)를 사용하여 정보 수집 단계와 요약 생성 단계의 경계를 표시합니다. 이 방식은 최종적으로 사용자에게 보여줄 콘텐츠만 클라이언트로 스트리밍되도록 하여, 스트리밍하지 않는 엔드포인트와 일관성을 유지하면서 점진적 응답 전달의 이점을 제공합니다.

## 컨테이너화

에이전트를 App Runner에 배포하려면 Podman 또는 Docker로 컨테이너화해야 합니다. Dockerfile은 애플리케이션을 패키징하고 실행하는 방법을 정의합니다. 아래 예제는 의존성과 애플리케이션 코드를 설치하고 Uvicorn으로 FastAPI 서버를 실행하도록 구성합니다([Dockerfile](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_apprunner/docker/Dockerfile)).

```dockerfile
FROM public.ecr.aws/docker/library/python:3.12-slim

WORKDIR /app

# Install system dependencies
RUN apt-get update && apt-get install -y \
    git \
    && rm -rf /var/lib/apt/lists/*

# Install Python dependencies
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

# Copy application code
COPY app/ .

# Create a non-root user to run the application
RUN useradd -m appuser
USER appuser

# Expose the port the app runs on
EXPOSE 8000

# Command to run the application with Uvicorn
# - port: 8000
CMD ["uvicorn", "app:app", "--host", "0.0.0.0", "--port", "8000", "--workers", "2"]
```

## 인프라

TypeScript CDK로 컨테이너화된 에이전트를 App Runner에 배포하려면 인프라 스택을 정의해야 합니다([agent-apprunner-stack.ts](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_apprunner/lib/agent-apprunner-stack.ts)). 설정의 대부분은 표준 App Runner 배포 패턴을 따르지만, 아래 코드 스니펫은 Strands Agents SDK 에이전트 배포에 특화된 핵심 구성 요소를 보여줍니다.

```typescript
// Create IAM role for App Runner instance
const instanceRole = new iam.Role(this, "AppRunnerInstanceRole", {
  assumedBy: new iam.ServicePrincipal("tasks.apprunner.amazonaws.com"),
});

// Add Bedrock permissions
instanceRole.addToPolicy(
  new iam.PolicyStatement({
    actions: ["bedrock:InvokeModel", "bedrock:InvokeModelWithResponseStream"],
    resources: ["*"],
  })
);

// Create IAM role for App Runner to access ECR
const accessRole = new iam.Role(this, "AppRunnerAccessRole", {
  assumedBy: new iam.ServicePrincipal("build.apprunner.amazonaws.com"),
  managedPolicies: [
    iam.ManagedPolicy.fromAwsManagedPolicyName(
      "service-role/AWSAppRunnerServicePolicyForECRAccess"
    ),
  ],
});

// Build Docker image for x86_64 (App Runner requirement)
const dockerAsset = new ecr_assets.DockerImageAsset(this, "AppRunnerImage", {
  directory: path.join(__dirname, "../docker"),
  platform: ecr_assets.Platform.LINUX_AMD64, // App Runner requires x86_64
});

// Grant App Runner access to pull the image
dockerAsset.repository.grantPull(accessRole);

// Create App Runner service
const service = new apprunner.CfnService(this, "AgentAppRunnerService", {
  serviceName: "agent-service",
  sourceConfiguration: {
    authenticationConfiguration: {
      accessRoleArn: accessRole.roleArn,
    },
    imageRepository: {
      imageIdentifier: dockerAsset.imageUri,
      imageRepositoryType: "ECR",
      imageConfiguration: {
        port: "8000",
        runtimeEnvironmentVariables: [
          {
            name: "LOG_LEVEL",
            value: "INFO",
          },
        ],
      },
    },
  },
  instanceConfiguration: {
    cpu: "1 vCPU",
    memory: "2 GB",
    instanceRoleArn: instanceRole.roleArn,
  },
  healthCheckConfiguration: {
    protocol: "HTTP",
    path: "/health",
    interval: 10,
    timeout: 5,
    healthyThreshold: 1,
    unhealthyThreshold: 5,
  },
});

// Output the service URL
this.exportValue(service.attrServiceUrl, {
  name: "AppRunnerServiceUrl",
  description: "The URL of the App Runner service",
});
```

전체 예제([agent-apprunner-stack.ts](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_apprunner/lib/agent-apprunner-stack.ts))는 다음을 수행합니다.

1.  Bedrock API를 호출할 수 있는 권한을 가진 인스턴스 역할을 생성합니다.
2.  App Runner가 ECR에서 이미지를 가져올 수 있도록 액세스 역할을 생성합니다.
3.  x86\_64 아키텍처용 Docker 이미지를 빌드합니다(App Runner 요구 사항).
4.  컨테이너 설정(포트 8000, 환경 변수)으로 App Runner 서비스를 구성합니다.
5.  1 vCPU와 2 GB 메모리로 인스턴스 구성을 설정합니다.
6.  서비스 가용성을 모니터링하도록 헬스 체크를 구성합니다.
7.  애플리케이션에 접근할 수 있는 안전한 HTTPS 서비스 URL을 출력합니다.

## 에이전트 배포 및 테스트

Python 및 Node 의존성이 이미 설치되어 있다고 가정하고, CDK를 실행하여 배포합니다. 이 과정에서 배포를 위한 Docker 파일도 함께 실행됩니다.

```bash
# Bootstrap your AWS environment (if not already done)
npx cdk bootstrap

# Ensure Docker or Podman is running
podman machine start

# Deploy the stack
CDK_DOCKER=podman npx cdk deploy
```

배포가 완료되면 App Runner 서비스 URL로 에이전트를 테스트할 수 있습니다.

```bash
# Get the service URL from the CDK output
SERVICE_URL=$(aws cloudformation describe-stacks --stack-name AgentAppRunnerStack --query "Stacks[0].Outputs[?ExportName=='AppRunnerServiceUrl'].OutputValue" --output text)

# Call the weather service
curl -X POST \
  https://$SERVICE_URL/weather \
  -H 'Content-Type: application/json' \
  -d '{"prompt": "What is the weather in New York?"}'

# Call the streaming endpoint
curl -X POST \
  https://$SERVICE_URL/weather-streaming \
  -H 'Content-Type: application/json' \
  -d '{"prompt": "What is the weather in New York in Celsius?"}'
```

## 요약

위 단계에서 다룬 내용은 다음과 같습니다.

-   Strands Agents SDK 에이전트를 호스팅하는 FastAPI 애플리케이션 만들기
-   Podman으로 애플리케이션 컨테이너화
-   App Runner에 배포하기 위한 CDK 인프라 작성
-   에이전트와 인프라를 AWS 계정에 배포
-   배포된 서비스를 수동으로 테스트

## 전체 예제

모든 파일과 설정을 포함한 전체 예제 코드는 [GitHub의 `deploy_to_apprunner` 샘플 프로젝트](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_apprunner)를 참고하세요.

## 관련 리소스

-   [AWS App Runner 문서](https://docs.aws.amazon.com/apprunner/latest/dg/what-is-apprunner.html)
-   [AWS CDK 문서](https://docs.aws.amazon.com/cdk/v2/guide/home.html)
-   [Podman 문서](https://docs.podman.io/en/latest/)
-   [FastAPI 문서](https://fastapi.tiangolo.com/)

## 관련 페이지

- [Strands Agents SDK 에이전트를 Amazon EC2에 배포하기](deploy_to_amazon_ec2.md) (공유 태그 2개)
- [Strands Agents SDK 에이전트를 Amazon EKS에 배포하기](deploy_to_amazon_eks.md) (공유 태그 2개)
- [Strands Agents SDK 에이전트를 AWS Fargate에 배포하기](deploy_to_aws_fargate.md) (공유 태그 2개)
- [Strands Agents SDK 에이전트를 AWS Lambda에 배포하기](deploy_to_aws_lambda.md) (공유 태그 2개)
- [Kubernetes에 배포하기](deploy_to_kubernetes.md) (공유 태그 1개)
- [프로덕션에 배포하기](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy/) (공유 태그 1개)
- [Terraform에 배포하기](deploy_to_terraform.md) (공유 태그 1개)
- [Nx Plugin for AWS로 배포하기](deploy_with_nx_plugin_for_aws.md) (공유 태그 1개)
- [Strands Agents를 Docker에 배포하기](deploy_to_docker.md) (공유 태그 1개)
- [Docker에 Python 배포](deploy_to_docker/python.md) (공유 태그 1개)
