> 원문: https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_aws_lambda/

# AWS Lambda에 배포하기

AWS Lambda는 서버를 프로비저닝하거나 관리하지 않고도 코드를 실행하며, 사용한 컴퓨팅 시간에 대해서만 비용을 청구합니다. 따라서 짧게 실행되는 에이전트 호출에 적합합니다. 관리할 호스트가 없고, 에이전트가 유휴 상태일 때는 비용이 발생하지 않습니다. 이 가이드는 Python 에이전트 핸들러를 패키징하고 AWS CDK로 배포하는 방법을 설명합니다.

AWS CDK에 익숙하지 않다면 [공식 문서](https://docs.aws.amazon.com/cdk/v2/guide/home.html)를 참고하십시오.

이 가이드는 Lambda 연동을 개괄적으로 다룹니다. Lambda에 배포하는 전체 예제 프로젝트는 [GitHub의 `deploy_to_lambda` 샘플 프로젝트](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_lambda)를 참고하십시오.

참고

이 Lambda 배포 예제는 [스트리밍을 위한 비동기 이터레이터](../streaming/async-iterators.md) 문서에 설명된 응답 스트리밍을 구현하지 않습니다. 스트리밍 기능이 필요하다면 스트리밍 응답을 구현한 [AWS Fargate 배포](deploy_to_aws_fargate.md) 방식을 고려하십시오.

## Python으로 에이전트 만들기

Lambda 배포의 핵심은 에이전트 핸들러 코드입니다. 이 Python 스크립트는 Strands Agents SDK 에이전트를 초기화하고 들어오는 요청을 처리합니다.

Lambda 핸들러는 다음 단계를 따릅니다.

1.  입력 프롬프트가 담긴 이벤트 객체를 받습니다
2.  지정된 시스템 프롬프트와 도구(tool)로 Strands Agents SDK 에이전트를 생성합니다
3.  에이전트를 통해 프롬프트를 처리합니다
4.  에이전트의 응답에서 텍스트를 추출합니다
5.  응답을 포맷하여 클라이언트에 반환합니다

다음은 날씨 예보 에이전트 핸들러의 예시입니다 ([`agent_handler.py`](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_lambda/lambda/agent_handler.py)).

```python
from strands import Agent
from strands.vended_tools import http_request
from typing import Dict, Any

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
- Convert technical terms to user-friendly language

Always explain the weather conditions clearly and provide context for the forecast.
"""

# The handler function signature `def handler(event, context)` is what Lambda
# looks for when invoking your function.
def handler(event: Dict[str, Any], _context) -> str:
    weather_agent = Agent(
        system_prompt=WEATHER_SYSTEM_PROMPT,
        tools=[http_request],
    )

    response = weather_agent(event.get('prompt'))
    return str(response)
```

## 인프라

위 에이전트를 TypeScript CDK로 Lambda에 배포하려면, Lambda 정의를 만들어 배포할 코드를 준비합니다. 빠른 설정을 위해 공식 Strands Agents Lambda 레이어를 사용할 수도 있고, 추가 의존성이 필요하면 커스텀 레이어를 만들 수도 있습니다.

### Strands Agents Lambda 레이어 사용하기

공식 Lambda 레이어에는 기본 `strands-agents` 패키지가 포함되어 있으므로, 직접 레이어를 만드는 대신 함수에 연결하여 사용할 수 있습니다.

```plaintext
arn:aws:lambda:{region}:856699698935:layer:strands-agents-py{python_version}-{architecture}:{layer_version}
```

**예시:**

```plaintext
arn:aws:lambda:us-east-1:856699698935:layer:strands-agents-py3_12-x86_64:2
```

| 구성 요소 | 옵션 |
| --- | --- |
| **Python 버전** | `3.10`, `3.11`, `3.12`, `3.13` |
| **아키텍처** | `x86_64`, `aarch64` |
| **리전** | `us-east-1`, `us-east-2`, `us-west-1`, `us-west-2`, `eu-west-1`, `eu-west-2`, `eu-west-3`, `eu-central-1`, `eu-north-1`, `ap-southeast-1`, `ap-southeast-2`, `ap-northeast-1`, `ap-northeast-2`, `ap-northeast-3`, `ap-south-1`, `sa-east-1`, `ca-central-1` |

#### 레이어 버전과 SDK 버전 매핑

| 레이어 버전 | SDK 버전 |
| --- | --- |
| 2 | strands-agents v1.40.0 |
| 1 | strands-agents v1.23.0 |

레이어 버전의 상세 정보를 직접 확인하려면 다음을 실행합니다.

```bash
aws lambda get-layer-version \
    --layer-name arn:aws:lambda:{region}:856699698935:layer:strands-agents-py{python_version}-{architecture} \
    --version-number {layer_version}
```

### 커스텀 의존성 레이어 사용하기

기본 `strands-agents` SDK 외의 패키지가 필요하다면 커스텀 레이어를 만듭니다 ([`AgentLambdaStack.ts`](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_lambda/lib/agent-lambda-stack.ts)).

```typescript
const packagingDirectory = path.join(__dirname, "../packaging");
const zipDependencies = path.join(packagingDirectory, "dependencies.zip");
const zipApp = path.join(packagingDirectory, "app.zip");

// Create a lambda layer with dependencies
const dependenciesLayer = new lambda.LayerVersion(this, "DependenciesLayer", {
  code: lambda.Code.fromAsset(zipDependencies),
  compatibleRuntimes: [lambda.Runtime.PYTHON_3_12],
  description: "Dependencies needed for agent-based lambda",
});

// Define the Lambda function
const weatherFunction = new lambda.Function(this, "AgentLambda", {
  runtime: lambda.Runtime.PYTHON_3_12,
  functionName: "AgentFunction",
  handler: "agent_handler.handler",
  code: lambda.Code.fromAsset(zipApp),
  timeout: Duration.seconds(30),
  memorySize: 128,
  layers: [dependenciesLayer],
  architecture: lambda.Architecture.ARM_64,
});

// Add permissions for Bedrock apis
weatherFunction.addToRolePolicy(
  new iam.PolicyStatement({
    actions: ["bedrock:InvokeModel", "bedrock:InvokeModelWithResponseStream"],
    resources: ["*"],
  }),
);
```

의존성은 애플리케이션 코드와 별도로 패키징되어 Lambda 레이어를 통해 가져옵니다. 의존성을 레이어로 분리하면 애플리케이션 코드의 크기가 작게 유지되고, Lambda 콘솔에서 함수 코드를 직접 보거나 편집할 수 있습니다.

올바른 아키텍처로 의존성 설치하기

AWS Lambda에 배포할 때는 대상 Lambda 아키텍처와 일치하는 의존성을 설치하는 것이 중요합니다. 위 예제는 ARM64 아키텍처를 사용하므로, 의존성도 이 아키텍처에 맞게 설치해야 합니다.

```shell
# Install Python dependencies for lambda with correct architecture
pip install -r requirements.txt \
    --python-version 3.12 \
    --platform manylinux2014_aarch64 \
    --target ./packaging/_dependencies \
    --only-binary=:all:
```

이렇게 하면 개발에 사용하는 운영 체제와 관계없이 모든 바이너리 의존성이 Lambda ARM64 환경과 호환됩니다.

아키텍처가 일치하지 않으면 Lambda 함수 실행 시 런타임 오류가 발생할 수 있습니다.

### 코드 패키징하기

위의 CDK 구성 요소는 배포를 실행하기 전에 Python 코드가 패키징되어 있어야 합니다. 두 개의 ZIP 파일을 만드는 Python 스크립트로 이를 수행할 수 있습니다 ([`package_for_lambda.py`](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_lambda/bin/package_for_lambda.py)).

```python
def create_lambda_package():
    current_dir = Path.cwd()
    packaging_dir = current_dir / "packaging"

    app_dir = current_dir / "lambda"
    app_deployment_zip = packaging_dir / "app.zip"

    dependencies_dir = packaging_dir / "_dependencies"
    dependencies_deployment_zip = packaging_dir / "dependencies.zip"

    # ...

    with zipfile.ZipFile(dependencies_deployment_zip, 'w', zipfile.ZIP_DEFLATED) as zipf:
        for root, _, files in os.walk(dependencies_dir):
            for file in files:
                file_path = os.path.join(root, file)
                arcname = Path("python") / os.path.relpath(file_path, dependencies_dir)
                zipf.write(file_path, arcname)

    with zipfile.ZipFile(app_deployment_zip, 'w', zipfile.ZIP_DEFLATED) as zipf:
        for root, _, files in os.walk(app_dir):
            for file in files:
                file_path = os.path.join(root, file)
                arcname = os.path.relpath(file_path, app_dir)
                zipf.write(file_path, arcname)
```

이 방식을 사용하면 애플리케이션 코드를 어디에 두고 어떻게 패키징할지 완전히 제어할 수 있습니다.

## 에이전트 배포 및 테스트

Python과 Node 의존성이 이미 설치되어 있다고 가정하고, 에셋을 패키징한 뒤 CDK를 실행하여 배포합니다.

```bash
python ./bin/package_for_lambda.py

# Bootstrap your AWS environment (if not already done)
npx cdk bootstrap
# Deploy the stack
npx cdk deploy
```

배포가 완료되면 AWS CLI로 Lambda를 호출하여 테스트할 수 있습니다.

```bash
aws lambda invoke --function-name AgentFunction \
  --region us-east-1 \
  --cli-binary-format raw-in-base64-out \
  --payload '{"prompt": "What is the weather in Seattle?"}' \
  output.json

# View the formatted output
jq -r '.' ./output.json
```

## Lambda에서 MCP 도구 사용하기

Lambda에서 [Model Context Protocol (MCP)](../tools/mcp-tools.md) 도구를 사용할 때는 연결 수명 주기 관리에 관해 고려할 사항이 있습니다.

### MCP 연결 수명 주기

**Lambda를 호출할 때마다 새로운 MCP 연결을 만드십시오.** `MCPClient` 객체를 생성하는 것 자체는 비용이 크지 않습니다. 비용이 큰 작업은 서버에 실제로 연결을 맺는 일입니다. 컨텍스트 매니저를 사용하면 연결이 올바르게 열리고 닫힙니다.

```python
from strands import Agent
from strands.tools.mcp import MCPClient

def handler(event, context):
    mcp_client = MCPClient(url="https://your-mcp-server.example.com/mcp")

    # Context manager ensures connection is opened and closed safely
    with mcp_client:
        tools = mcp_client.list_tools_sync()
        agent = Agent(tools=tools)
        response = agent(event.get("prompt"))

    return str(response)
```

**고급: 호출 간 연결 재사용**

최적화를 위해 모듈 수준에서 `start()`로 연결을 맺어 Lambda의 웜(warm) 호출 간에 재사용할 수 있습니다.

```python
from strands import Agent
from strands.tools.mcp import MCPClient

# Create and start connection at module level (reused across warm invocations)
mcp_client = MCPClient(url="https://your-mcp-server.example.com/mcp")
mcp_client.start()

def handler(event, context):
    tools = mcp_client.list_tools_sync()
    agent = Agent(tools=tools)
    response = agent(event.get("prompt"))
    return str(response)
```

멀티 테넌시 고려 사항

MCP 연결은 대체로 특정 대화에 대해 상태를 가집니다(stateful). 호출 간에 연결을 재사용하면 서로 다른 사용자나 대화 사이에 상태가 유출될 수 있습니다. **컨텍스트 매니저 방식으로 시작**하고, 필요한 경우에만 테넌시 모델을 신중히 고려하여 연결 재사용으로 최적화하십시오.

## 요약

위 단계에서 다룬 내용은 다음과 같습니다.

-   Lambda가 호출하여 에이전트를 실행하는 Python 핸들러 만들기
-   인프라 옵션: 공식 Lambda 레이어 또는 커스텀 의존성 레이어
-   Lambda 핸들러와 의존성 패키징
-   에이전트와 인프라를 AWS 계정에 배포
-   Lambda에서 HTTP 기반 전송(transport)으로 MCP 도구 사용
-   Lambda 함수 수동 테스트

이후에 할 수 있는 작업은 다음과 같습니다.

-   배포 과정을 자동화하는 CI/CD 파이프라인 구성
-   [Lambda 함수 URL](https://docs.aws.amazon.com/lambda/latest/dg/urls-configuration.html)을 사용하도록 CDK 스택을 구성하거나, [API Gateway](https://docs.aws.amazon.com/apigateway/latest/developerguide/welcome.html)를 추가하여 REST 요청으로 HTTP Lambda 호출

## 전체 예제

모든 파일과 설정을 포함한 전체 예제 코드는 [GitHub의 `deploy_to_lambda` 샘플 프로젝트](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_lambda)를 참고하십시오.

## 관련 자료

-   [AWS Lambda 문서](https://docs.aws.amazon.com/lambda/latest/dg/welcome.html)
-   [AWS CDK 문서](https://docs.aws.amazon.com/cdk/latest/guide/home.html)
-   [Amazon Bedrock 문서](https://docs.aws.amazon.com/bedrock/)

## 관련 페이지

- [Deploying Strands Agents SDK Agents to Amazon EC2](deploy_to_amazon_ec2.md) (공유 태그 2개)
- [Deploying Strands Agents SDK Agents to Amazon EKS](deploy_to_amazon_eks.md) (공유 태그 2개)
- [Deploying Strands Agents SDK Agents to AWS App Runner](deploy_to_aws_apprunner.md) (공유 태그 2개)
- [Deploying Strands Agents SDK Agents to AWS Fargate](deploy_to_aws_fargate.md) (공유 태그 2개)
- [Deploy to Kubernetes](deploy_to_kubernetes.md) (공유 태그 1개)
- [Deploy to production](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy/) (공유 태그 1개)
- [Deploy to Terraform](deploy_to_terraform.md) (공유 태그 1개)
- [Deploy with Nx Plugin for AWS](deploy_with_nx_plugin_for_aws.md) (공유 태그 1개)
- [Deploying Strands Agents to Docker](deploy_to_docker.md) (공유 태그 1개)
- [Python Deployment to Docker](deploy_to_docker/python.md) (공유 태그 1개)
