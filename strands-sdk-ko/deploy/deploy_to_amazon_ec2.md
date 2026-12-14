> 원문: https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_amazon_ec2/

# Amazon EC2에 Strands Agents SDK 에이전트 배포하기

Amazon EC2(Elastic Compute Cloud)는 클라우드에서 크기를 조정할 수 있는 컴퓨팅 용량을 제공하므로 Strands Agents SDK 에이전트를 배포하기에 유연한 선택지입니다. 이 배포 방식은 기반 인프라를 완전히 제어하면서도 필요에 따라 확장할 수 있는 능력을 유지해 줍니다.

AWS CDK에 익숙하지 않다면 [공식 문서](https://docs.aws.amazon.com/cdk/v2/guide/home.html)를 확인하십시오.

이 가이드는 EC2 통합을 상위 수준에서 다룹니다. EC2에 배포하는 전체 예제 프로젝트는 [GitHub의 `deploy_to_ec2` 샘플 프로젝트](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_ec2)를 확인하십시오.

## Python으로 에이전트 만들기

EC2 배포의 핵심은 Strands Agents SDK 에이전트를 호스팅하는 FastAPI 애플리케이션입니다. 이 Python 애플리케이션은 에이전트를 초기화하고 들어오는 HTTP 요청을 처리합니다.

FastAPI 애플리케이션은 다음 단계를 따릅니다.

1.  에이전트 상호작용을 위한 엔드포인트를 정의합니다
2.  지정된 시스템 프롬프트와 도구(tool)로 Strands Agents SDK 에이전트를 생성합니다
3.  들어오는 요청을 에이전트를 통해 처리합니다
4.  응답을 클라이언트에 반환합니다

다음은 날씨 예보 에이전트 애플리케이션의 예제입니다([`app.py`](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_ec2/app/app.py)).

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

@app.route('/weather', methods=['POST'])
def get_weather():
    """Endpoint to get weather information."""
    data = request.json
    prompt = data.get('prompt')

    if not prompt:
        return jsonify({"error": "No prompt provided"}), 400

    try:
        weather_agent = Agent(
            system_prompt=WEATHER_SYSTEM_PROMPT,
            tools=[http_request],
        )
        response = weather_agent(prompt)
        content = str(response)
        return content, {"Content-Type": "plain/text"}
    except Exception as e:
        return jsonify({"error": str(e)}), 500
```

### 스트리밍 응답

전체 답변을 기다리지 않고 에이전트가 콘텐츠를 생성하는 대로 클라이언트에 전송하려면 응답을 스트리밍하십시오. 이는 첫 토큰까지의 대기 시간이 눈에 띄는 긴 응답에서 가장 중요합니다.

EC2 배포는 에이전트의 출력을 FastAPI가 소비할 수 있는 이터레이터로 변환하는 커스텀 방식으로 스트리밍을 구현합니다. 구현 방법은 다음과 같습니다.

```python
def run_weather_agent_and_stream_response(prompt: str):
    is_summarizing = False

    @tool
    def ready_to_summarize():
        nonlocal is_summarizing

        is_summarizing = True
        return "Ok - continue providing the summary!"

    def thread_run(callback_handler):
        weather_agent = Agent(
            system_prompt=WEATHER_SYSTEM_PROMPT,
            tools=[http_request, ready_to_summarize],
            callback_handler=callback_handler
        )
        weather_agent(prompt)

    iterator = adapt_to_iterator(thread_run)

    for item in iterator:
        if not is_summarizing:
            continue
        if "data" in item:
            yield item['data']

@app.route('/weather-streaming', methods=['POST'])
def get_weather_streaming():
    try:
        data = request.json
        prompt = data.get('prompt')

        if not prompt:
            return jsonify({"error": "No prompt provided"}), 400

        return run_weather_agent_and_stream_response(prompt), {"Content-Type": "plain/text"}
    except Exception as e:
        return jsonify({"error": str(e)}), 500
```

위 구현은 [커스텀 도구](../tools/custom-tools.md#creating-custom-tools)를 사용하여 정보 수집 단계와 요약 생성 단계의 경계를 표시합니다. 이 방식은 최종적으로 사용자에게 보여 줄 콘텐츠만 클라이언트로 스트리밍되도록 보장하여, 비스트리밍 엔드포인트와의 일관성을 유지하면서 점진적 응답 전달의 이점을 제공합니다.

## 인프라

TypeScript CDK를 사용해 에이전트를 EC2에 배포하려면 인프라 스택([agent-ec2-stack.ts](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_ec2/lib/agent-ec2-stack.ts))을 정의해야 합니다. 다음 코드 스니펫은 Strands Agents SDK 에이전트를 EC2에 배포하는 데 특화된 핵심 구성 요소를 보여 줍니다.

```typescript
// ... instance role & security-group omitted for brevity ...

// Upload the application code to S3
 const appAsset = new Asset(this, "AgentAppAsset", {
   path: path.join(__dirname, "../app"),
 });

 // Upload dependencies to S3
 // This could also be replaced by a pip install if all dependencies are public
 const dependenciesAsset = new Asset(this, "AgentDependenciesAsset", {
   path: path.join(__dirname, "../packaging/_dependencies"),
 });

 instanceRole.addToPolicy(
   new iam.PolicyStatement({
     actions: ["bedrock:InvokeModel", "bedrock:InvokeModelWithResponseStream"],
     resources: ["*"],
   }),
 );

 // Create an EC2 instance in a public subnet with a public IP
 const instance = new ec2.Instance(this, "AgentInstance", {
   vpc,
   vpcSubnets: { subnetType: ec2.SubnetType.PUBLIC }, // Use public subnet
   instanceType: ec2.InstanceType.of(ec2.InstanceClass.T4G, ec2.InstanceSize.MEDIUM), // ARM-based instance
   machineImage: ec2.MachineImage.latestAmazonLinux2023({
     cpuType: ec2.AmazonLinuxCpuType.ARM_64,
   }),
   securityGroup: instanceSG,
   role: instanceRole,
   associatePublicIpAddress: true, // Assign a public IP address
 });
```

EC2 배포에서는 애플리케이션 코드와 의존성을 별도로 패키징하여 S3에 에셋(asset)으로 업로드합니다. 인스턴스 초기화 중에 두 패키지를 모두 내려받아 적절한 위치에 압축 해제한 뒤 Linux 서비스로 실행되도록 구성합니다.

```typescript
 // Create user data script to set up the application
 const userData = ec2.UserData.forLinux();
 userData.addCommands(
   "#!/bin/bash",
   "set -o verbose",
   "yum update -y",
   "yum install -y python3.12 python3.12-pip git unzip ec2-instance-connect",

   // Create app directory
   "mkdir -p /opt/agent-app",

   // Download application files from S3
   `aws s3 cp ${appAsset.s3ObjectUrl} /tmp/app.zip`,
   `aws s3 cp ${dependenciesAsset.s3ObjectUrl} /tmp/dependencies.zip`,

   // Extract application files
   "unzip /tmp/app.zip -d /opt/agent-app",
   "unzip /tmp/dependencies.zip -d /opt/agent-app/_dependencies",

   // Create a systemd service file
   "cat > /etc/systemd/system/agent-app.service << 'EOL'",
   "[Unit]",
   "Description=Weather Agent Application",
   "After=network.target",
   "",
   "[Service]",
   "User=ec2-user",
   "WorkingDirectory=/opt/agent-app",
   "ExecStart=/usr/bin/python3.12 -m uvicorn app:app --host=0.0.0.0 --port=8000 --workers=2",
   "Restart=always",
   "Environment=PYTHONPATH=/opt/agent-app:/opt/agent-app/_dependencies",
   "Environment=LOG_LEVEL=INFO",
   "",
   "[Install]",
   "WantedBy=multi-user.target",
   "EOL",

   // Enable and start the service
   "systemctl enable agent-app.service",
   "systemctl start agent-app.service",
 );
```

전체 예제([agent-ec2-stack.ts](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_ec2/lib/agent-ec2-stack.ts))는 다음을 수행합니다.

1.  퍼블릭 서브넷이 있는 VPC를 생성합니다
2.  적절한 IAM 역할로 EC2 인스턴스를 설정합니다
3.  Bedrock API를 호출할 수 있는 권한을 정의합니다
4.  애플리케이션 코드와 의존성을 S3에 업로드합니다
5.  다음을 수행하는 사용자 데이터(user data) 스크립트를 생성합니다.
    -   Python 및 기타 의존성 설치
    -   애플리케이션 코드와 의존성을 내려받아 압축 해제
    -   애플리케이션을 systemd 서비스로 설정
6.  쉽게 접근할 수 있도록 인스턴스 ID, 퍼블릭 IP, 서비스 엔드포인트를 출력합니다

## 에이전트 배포 및 테스트

에이전트를 EC2에 배포하려면 다음을 실행합니다.

```bash
# Bootstrap your AWS environment (if not already done)
npx cdk bootstrap

# Package Python dependencies for the target architecture
pip install -r requirements.txt --target ./packaging/_dependencies --python-version 3.12 --platform manylinux2014_aarch64 --only-binary=:all:

# Deploy the stack
npx cdk deploy
```

배포가 끝나면 퍼블릭 IP 주소와 포트로 에이전트를 테스트할 수 있습니다.

```bash
# Get the service URL from the CDK output
SERVICE_URL=$(aws cloudformation describe-stacks --stack-name AgentEC2Stack --region us-east-1 --query "Stacks[0].Outputs[?ExportName=='Ec2ServiceEndpoint'].OutputValue" --output text)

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

위 단계에서는 다음을 다루었습니다.

-   Strands Agents SDK 에이전트를 호스팅하는 FastAPI 애플리케이션 만들기
-   EC2 배포를 위해 애플리케이션과 의존성 패키징하기
-   EC2에 배포하기 위한 CDK 인프라 만들기
-   애플리케이션을 systemd 서비스로 설정하기
-   에이전트와 인프라를 AWS 계정에 배포하기
-   배포된 서비스를 수동으로 테스트하기

이후 수행할 수 있는 작업은 다음과 같습니다.

-   애플리케이션 업데이트 메커니즘 구현
-   가용성과 확장성 향상을 위한 로드 밸런서 추가
-   여러 인스턴스를 사용하는 오토 스케일링 설정
-   안전한 접근을 위한 API 인증 구현
-   커스텀 도메인 이름 및 HTTPS 지원 추가
-   모니터링 및 알림 설정
-   자동 배포를 위한 CI/CD 파이프라인 구현

## 전체 예제

모든 파일과 구성을 포함한 전체 예제 코드는 [GitHub의 `deploy_to_ec2` 샘플 프로젝트](https://github.com/strands-agents/harness-sdk/tree/main/site/docs/examples/cdk/deploy_to_ec2)를 참고하십시오.

## 관련 리소스

-   [Amazon EC2 문서](https://docs.aws.amazon.com/ec2/)
-   [AWS CDK 문서](https://docs.aws.amazon.com/cdk/v2/guide/home.html)
-   [FastAPI 문서](https://fastapi.tiangolo.com/)

## 관련 페이지

- [Amazon EKS에 Strands Agents SDK 에이전트 배포하기](deploy_to_amazon_eks.md) (공유 태그 2개)
- [AWS App Runner에 Strands Agents SDK 에이전트 배포하기](deploy_to_aws_apprunner.md) (공유 태그 2개)
- [AWS Fargate에 Strands Agents SDK 에이전트 배포하기](deploy_to_aws_fargate.md) (공유 태그 2개)
- [AWS Lambda에 Strands Agents SDK 에이전트 배포하기](deploy_to_aws_lambda.md) (공유 태그 2개)
- [Kubernetes에 배포하기](deploy_to_kubernetes.md) (공유 태그 1개)
- [프로덕션 배포](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy/) (공유 태그 1개)
- [Terraform으로 배포하기](deploy_to_terraform.md) (공유 태그 1개)
- [AWS용 Nx 플러그인으로 배포하기](deploy_with_nx_plugin_for_aws.md) (공유 태그 1개)
- [Strands Agents를 Docker에 배포하기](deploy_to_docker.md) (공유 태그 1개)
- [Docker에 Python 배포하기](deploy_to_docker/python.md) (공유 태그 1개)
