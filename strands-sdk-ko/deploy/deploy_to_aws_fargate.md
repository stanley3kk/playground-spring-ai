> 원문: https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_aws_fargate/

# Strands Agents SDK 에이전트를 AWS Fargate에 배포하기

AWS Fargate는 Amazon ECS 및 EKS와 함께 동작하는 컨테이너용 서버리스 컴퓨팅 엔진으로, 관리할 서버나 클러스터 없이 컨테이너를 실행합니다. 스트리밍 응답, 높은 동시성, 고가용성이 필요한 에이전트에 적합합니다. 이 가이드에서는 컨테이너화한 FastAPI 에이전트를 Fargate에서 실행하고 AWS CDK로 배포합니다.

AWS CDK에 익숙하지 않다면 [공식 문서](https://docs.aws.amazon.com/cdk/v2/guide/home.html)를 확인하세요.

이 가이드는 Fargate 통합을 개괄적으로 다룹니다. Fargate에 배포하는 전체 예제 프로젝트는 [GitHub의 `deploy_to_fargate` 샘플 프로젝트](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_fargate)를 확인하세요.

## Python으로 에이전트 만들기

Fargate 배포의 핵심은 Strands Agents SDK 에이전트를 호스팅하는 컨테이너화된 FastAPI 애플리케이션입니다. 이 Python 애플리케이션은 에이전트를 초기화하고 들어오는 HTTP 요청을 처리합니다.

FastAPI 애플리케이션은 다음 단계를 따릅니다.

1.  에이전트 상호작용을 위한 엔드포인트를 정의합니다.
2.  지정한 시스템 프롬프트와 도구(tool)로 Strands Agents SDK 에이전트를 생성합니다.
3.  들어오는 요청을 에이전트로 처리합니다.
4.  응답을 클라이언트에 반환합니다.

다음은 날씨 예보 에이전트 애플리케이션 예제입니다([`app.py`](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_fargate/docker/app/app.py)).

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

### 응답 스트리밍

전체 답변이 완성될 때까지 기다리지 않고, 에이전트가 콘텐츠를 생성하는 대로 클라이언트에 전송하려면 응답을 스트리밍합니다. 응답이 긴 경우에 특히 중요한데, 그렇지 않으면 첫 토큰까지의 대기 시간이 눈에 띄기 때문입니다.

Python 웹 서버는 보통 이터레이터(iterator)로 스트리밍을 구현하며, Strands Agents SDK는 `stream_async(prompt)` 함수로 응답 스트리밍을 지원합니다.

```python
async def run_weather_agent_and_stream_response(prompt: str):
    is_summarizing = False

    @tool
    def ready_to_summarize():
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

@app.route('/weather-streaming', methods=['POST'])
async def get_weather_streaming(request: PromptRequest):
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

위 구현은 [사용자 정의 도구](../tools/custom-tools.md#creating-custom-tools)를 사용해 정보 수집 단계와 요약 생성 단계의 경계를 표시합니다. 이 방식을 사용하면 사용자에게 보여줄 최종 콘텐츠만 클라이언트로 스트리밍되므로, 비스트리밍 엔드포인트와의 일관성을 유지하면서 응답을 점진적으로 전달하는 이점을 얻을 수 있습니다.

## 컨테이너화

에이전트를 Fargate에 배포하려면 Podman 또는 Docker로 컨테이너화해야 합니다. Dockerfile은 애플리케이션을 패키징하고 실행하는 방식을 정의합니다. 아래 예제는 의존성과 애플리케이션 코드를 설치하고 Uvicorn으로 FastAPI 서버를 실행하도록 구성합니다([Dockerfile](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_fargate/docker/Dockerfile)).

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

TypeScript CDK로 컨테이너화한 에이전트를 Fargate에 배포하려면 인프라 스택을 정의해야 합니다([agent-fargate-stack.ts](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_fargate/lib/agent-fargate-stack.ts)). 대부분의 설정은 표준적인 Fargate 배포 패턴을 따르지만, 다음 코드 스니펫은 Strands Agents SDK 에이전트를 배포할 때 특히 중요한 핵심 구성 요소를 보여줍니다.

```typescript
// ... vpc, cluster, logGroup, executionRole, and taskRole omitted for brevity ...

// Add permissions for the task to invoke Bedrock APIs
taskRole.addToPolicy(
  new iam.PolicyStatement({
    actions: ["bedrock:InvokeModel", "bedrock:InvokeModelWithResponseStream"],
    resources: ["*"],
  }),
);

// Create a task definition
const taskDefinition = new ecs.FargateTaskDefinition(this, "AgentTaskDefinition", {
  memoryLimitMiB: 512,
  cpu: 256,
  executionRole,
  taskRole,
  runtimePlatform: {
    cpuArchitecture: ecs.CpuArchitecture.ARM64,
    operatingSystemFamily: ecs.OperatingSystemFamily.LINUX,
  },
});

// This will use the Dockerfile in the docker directory
const dockerAsset = new ecrAssets.DockerImageAsset(this, "AgentImage", {
  directory: path.join(__dirname, "../docker"),
  file: "./Dockerfile",
  platform: ecrAssets.Platform.LINUX_ARM64,
});

// Add container to the task definition
taskDefinition.addContainer("AgentContainer", {
  image: ecs.ContainerImage.fromDockerImageAsset(dockerAsset),
  logging: ecs.LogDrivers.awsLogs({
    streamPrefix: "agent-service",
    logGroup,
  }),
  environment: {
    // Add any environment variables needed by your application
    LOG_LEVEL: "INFO",
  },
  portMappings: [
    {
      containerPort: 8000, // The port your application listens on
      protocol: ecs.Protocol.TCP,
    },
  ],
});

// Create a Fargate service
const service = new ecs.FargateService(this, "AgentService", {
  cluster,
  taskDefinition,
  desiredCount: 2, // Run 2 instances for high availability
  assignPublicIp: false, // Use private subnets with NAT gateway
  vpcSubnets: { subnetType: ec2.SubnetType.PRIVATE_WITH_EGRESS },
  circuitBreaker: {
    rollback: true,
  },
  securityGroups: [
    new ec2.SecurityGroup(this, "AgentServiceSG", {
      vpc,
      description: "Security group for Agent Fargate Service",
      allowAllOutbound: true,
    }),
  ],
  minHealthyPercent: 100,
  maxHealthyPercent: 200,
  healthCheckGracePeriod: Duration.seconds(60),
});

// ... load balancer omitted for brevity ...
```

전체 예제([agent-fargate-stack.ts](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_fargate/lib/agent-fargate-stack.ts))는 다음을 수행합니다.

1.  퍼블릭 서브넷과 프라이빗 서브넷이 있는 VPC를 생성합니다.
2.  ECS 클러스터를 설정합니다.
3.  Bedrock API를 호출할 권한이 있는 태스크 역할(task role)을 정의합니다.
4.  Fargate 태스크 정의를 생성합니다.
5.  Dockerfile로 Docker 이미지를 빌드합니다.
6.  고가용성을 위해 여러 인스턴스로 Fargate 서비스를 구성합니다.
7.  헬스 체크가 포함된 Application Load Balancer를 설정합니다.
8.  서비스에 접근할 수 있도록 로드 밸런서 DNS 이름을 출력합니다.

## 에이전트 배포 및 테스트

Python과 Node 의존성이 이미 설치되어 있다고 가정하고, CDK를 실행해 배포합니다. 이때 배포를 위해 Dockerfile도 함께 실행됩니다.

```bash
# Bootstrap your AWS environment (if not already done)
npx cdk bootstrap

# Ensure Docker or Podman is running
podman machine start

# Deploy the stack
CDK_DOCKER=podman npx cdk deploy
```

배포가 완료되면 Application Load Balancer URL로 에이전트를 테스트할 수 있습니다.

```bash
# Get the service URL from the CDK output
SERVICE_URL=$(aws cloudformation describe-stacks --stack-name AgentFargateStack --query "Stacks[0].Outputs[?ExportName=='AgentServiceEndpoint'].OutputValue" --output text)

# Call the weather service
curl -X POST \
  http://$SERVICE_URL/weather \
  -H 'Content-Type: application/json' \
  -d '{"prompt": "What is the weather in Seattle?"}'

# Call the streaming endpoint
curl -X POST \
  http://$SERVICE_URL/weather-streaming \
  -H 'Content-Type: application/json' \
  -d '{"prompt": "What is the weather in New York in Celsius?"}'
```

## 요약

위 단계에서는 다음을 다뤘습니다.

-   Strands Agents SDK 에이전트를 호스팅하는 FastAPI 애플리케이션 만들기
-   Podman으로 애플리케이션 컨테이너화하기
-   Fargate에 배포하기 위한 CDK 인프라 만들기
-   에이전트와 인프라를 AWS 계정에 배포하기
-   배포된 서비스를 수동으로 테스트하기

이후에 수행할 수 있는 작업은 다음과 같습니다.

-   CPU/메모리 사용량이나 요청 수에 따른 오토 스케일링 설정
-   안전한 접근을 위한 API 인증 구현
-   커스텀 도메인 이름과 HTTPS 지원 추가
-   모니터링 및 알림 설정
-   자동 배포를 위한 CI/CD 파이프라인 구현

## 전체 예제

모든 파일과 설정을 포함한 전체 예제 코드는 [GitHub의 `deploy_to_fargate` 샘플 프로젝트](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_fargate)를 참고하세요.

## 관련 리소스

-   [AWS Fargate 문서](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/AWS_Fargate.html)
-   [AWS CDK 문서](https://docs.aws.amazon.com/cdk/v2/guide/home.html)
-   [Podman 문서](https://docs.podman.io/en/latest/)
-   [FastAPI 문서](https://fastapi.tiangolo.com/)

## 관련 페이지

- [Strands Agents SDK 에이전트를 Amazon EC2에 배포하기](deploy_to_amazon_ec2.md) (공유 태그 2개)
- [Strands Agents SDK 에이전트를 Amazon EKS에 배포하기](deploy_to_amazon_eks.md) (공유 태그 2개)
- [Strands Agents SDK 에이전트를 AWS App Runner에 배포하기](deploy_to_aws_apprunner.md) (공유 태그 2개)
- [Strands Agents SDK 에이전트를 AWS Lambda에 배포하기](deploy_to_aws_lambda.md) (공유 태그 2개)
- [Kubernetes에 배포하기](deploy_to_kubernetes.md) (공유 태그 1개)
- [프로덕션에 배포하기](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy/) (공유 태그 1개)
- [Terraform으로 배포하기](deploy_to_terraform.md) (공유 태그 1개)
- [AWS용 Nx 플러그인으로 배포하기](deploy_with_nx_plugin_for_aws.md) (공유 태그 1개)
- [Strands 에이전트를 Docker에 배포하기](deploy_to_docker.md) (공유 태그 1개)
- [Python을 Docker에 배포하기](deploy_to_docker/python.md) (공유 태그 1개)
