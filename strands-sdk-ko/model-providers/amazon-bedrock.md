> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/amazon-bedrock/

# Amazon Bedrock

Amazon Bedrock은 하나의 AWS API로 여러 프로바이더의 파운데이션 모델(foundation model)을 에이전트에 제공합니다. Strands는 `BedrockModel` 클래스로 Bedrock에 연결하며, 모델을 지정하지 않고 `Agent`를 만들면 이 클래스가 기본 모델 프로바이더(model provider)로 사용됩니다.

이 페이지에서는 Bedrock에서 에이전트를 실행하는 방법, 즉 AWS 자격 증명 설정, 모델 선택, `BedrockModel`이 제공하는 옵션 설정을 다룹니다. `BedrockModel`은 다음을 지원합니다.

-   텍스트 생성
-   멀티모달 입력(이미지, 문서 등)
-   도구(tool) 호출
-   가드레일(guardrail)
-   시스템 프롬프트, 도구, 메시지에 대한 프롬프트 캐싱(prompt caching)

## 시작하기

### 사전 요구 사항

1.  **AWS 계정**: Amazon Bedrock에 접근할 수 있는 AWS 계정이 필요합니다.
2.  **AWS 자격 증명**: 적절한 권한이 있는 AWS 자격 증명을 설정합니다.

#### 필요한 IAM 권한

Strands에서 Amazon Bedrock을 사용하려면 IAM 사용자 또는 역할에 다음 권한이 필요합니다.

-   `bedrock:InvokeModelWithResponseStream` (스트리밍 모드용)
-   `bedrock:InvokeModel` (비스트리밍 모드용)

다음은 필요한 권한을 부여하는 IAM 정책 예시입니다.

```json
{
    "Version": "2012-10-17",
    "Statement": [
        {
            "Effect": "Allow",
            "Action": [
                "bedrock:InvokeModelWithResponseStream",
                "bedrock:InvokeModel"
            ],
            "Resource": "*"
        }
    ]
}
```

프로덕션에서는 `Resource`를 특정 모델 ARN으로 제한하세요.

#### AWS 자격 증명 설정하기
Strands는 [boto3](https://boto3.amazonaws.com/v1/documentation/api/latest/index.html)(AWS용 Python SDK)를 사용해 Amazon Bedrock을 호출합니다. Boto3에는 AWS에 요청할 때 어떤 자격 증명을 사용할지 결정하는 자체 자격 증명 해석 시스템이 있습니다.

개발 환경에서는 다음 방법 중 하나로 자격 증명을 설정합니다.

**옵션 1: AWS CLI**

```bash
aws configure
```

**옵션 2: 환경 변수**

```bash
export AWS_ACCESS_KEY_ID=your_access_key
export AWS_SECRET_ACCESS_KEY=your_secret_key
export AWS_SESSION_TOKEN=your_session_token  # If using temporary credentials
export AWS_REGION="us-west-2"  # Used if a custom Boto3 Session is not provided
```

리전 해석 우선순위

boto3의 동작 방식 때문에 리전은 다음 우선순위로 결정됩니다.

1.  `BedrockModel(region_name="...")`에 명시적으로 전달한 리전
2.  boto3 세션(session)의 리전(AWS\_DEFAULT\_REGION 또는 ~/.aws/config의 프로파일 리전)
3.  AWS\_REGION 환경 변수
4.  기본 리전(us-west-2)

즉 `AWS_REGION`은 AWS 프로파일에 설정된 리전보다 우선순위가 낮습니다. 예상과 다른 리전으로 동작한다면 AWS 설정 파일을 확인하고, `AWS_DEFAULT_REGION`을 사용하거나 BedrockModel 생성자에 `region_name`을 명시적으로 전달하는 것을 고려하세요.

자세한 내용은 [boto3 이슈 논의](https://github.com/boto/boto3/issues/2574)를 참고하세요.

**옵션 3: 사용자 정의 Boto3 세션**

사용자 정의 [boto3 Session](https://boto3.amazonaws.com/v1/documentation/api/latest/reference/core/session.html)을 설정해 `BedrockModel`에 전달할 수 있습니다.

```python
import boto3
from strands.models import BedrockModel

# Create a custom boto3 session
session = boto3.Session(
    aws_access_key_id='your_access_key',
    aws_secret_access_key='your_secret_key',
    aws_session_token='your_session_token',  # If using temporary credentials
    region_name='us-west-2',
    profile_name='your-profile'  # Optional: Use a specific profile
)

# Create a Bedrock model with the custom session
bedrock_model = BedrockModel(
    model_id="global.anthropic.claude-sonnet-5",
    boto_session=session
)
```

자격 증명 설정과 해석에 대한 자세한 내용은 [boto3 자격 증명 문서](https://boto3.amazonaws.com/v1/documentation/api/latest/guide/credentials.html#configuring-credentials)를 참고하세요.

**옵션 4: aws login**

`aws login`은 브라우저 기반 인증으로 임시 자격 증명을 제공합니다. AWS CLI 버전 2.32.0 이상이 필요합니다.

```bash
aws login
```

`aws login`을 더 빠르게 사용하려면 CRT를 지원하는 botocore를 설치합니다.

```bash
pip install botocore[crt]
```

자세한 내용은 [콘솔 자격 증명을 사용한 AWS 로컬 개발용 로그인](https://docs.aws.amazon.com/cli/latest/userguide/cli-configure-sign-in.html) 문서를 참고하세요.

## 기본 사용법
기본 `Agent`는 [`BedrockModel`](https://strandsagents.com/docs/api/python/strands.models.bedrock) 프로바이더와 [Claude Sonnet 4.6](https://www.anthropic.com/claude/sonnet)을 기본값으로 사용합니다.

```python
from strands import Agent

agent = Agent()

response = agent("Tell me about Amazon Bedrock.")
```

Agent 생성자에 모델 ID 문자열을 직접 전달해 사용할 Bedrock 모델을 지정할 수 있습니다.

```python
from strands import Agent

# Create an agent with a specific model by passing the model ID string
agent = Agent(model="global.anthropic.claude-sonnet-5")

response = agent("Tell me about Amazon Bedrock.")
```

> **참고:** 문제가 발생하면 [Bedrock 문제 해결](amazon-bedrock.md#troubleshooting)을 참고하세요.

### 사용자 정의 설정
모델 설정을 더 세밀하게 제어하려면 [`BedrockModel`](https://strandsagents.com/docs/api/python/strands.models.bedrock) 클래스의 인스턴스를 만듭니다.

```python
from strands import Agent
from strands.models import BedrockModel

# Create a Bedrock model instance
bedrock_model = BedrockModel(
    model_id="us.amazon.nova-premier-v1:0",
    temperature=0.3,
    top_p=0.8,
)

# Create an agent using the BedrockModel instance
agent = Agent(model=bedrock_model)

# Use the agent
response = agent("Tell me about Amazon Bedrock.")
```

## 설정 옵션
[`BedrockModel`](https://strandsagents.com/docs/api/python/strands.models.bedrock)은 다양한 설정 매개변수를 지원합니다. 사용 가능한 옵션의 전체 목록은 [BedrockModel API 레퍼런스](https://strandsagents.com/docs/api/python/strands.models.bedrock)를 참고하세요.

일반적인 설정 매개변수는 다음과 같습니다.

-   `model_id` - Bedrock 모델 식별자
-   `temperature` - 무작위성을 제어합니다(값이 클수록 더 무작위적임)
-   `max_tokens` - 생성할 최대 토큰 수입니다. 기본값은 모델에 알려진 출력 한도이며(`get_config()`로 값을 확인할 수 있음), 설정하지 않으려면 `None`을 전달합니다. Bedrock은 요청이 시작될 때 분당 토큰 할당량(tokens-per-minute quota)에서 `input + max_tokens`만큼을 예약하므로, 동시성이 높은 워크로드에서는 명시적으로 설정하세요
-   `streaming` - 스트리밍 모드 활성화/비활성화
-   `guardrail_id` - 적용할 가드레일의 ID
-   `cache_prompt` - 시스템 프롬프트의 캐시 포인트 타입(지원 중단됨, `cache_config`를 사용하세요)
-   `cache_config` - 프롬프트 캐싱 설정(예: `CacheConfig(strategy="auto")`)
-   `cache_tools` - 도구 캐싱 활성화(지원 중단됨, `CacheConfig(tools_ttl=...)`을 지정한 `cache_config`를 사용하세요)
-   `strict_tools` - 도구 정의에 구조화된 출력(structured output)을 강제합니다. Bedrock의 strict 모드는 도구 입력 스키마가 사용할 수 있는 JSON Schema 기능을 제한하므로(예: `oneOf`는 지원되지 않음), 지원되지 않는 기능을 사용하는 스키마는 요청 시점에 실패합니다. [Bedrock 구조화된 출력 문서](https://docs.aws.amazon.com/bedrock/latest/userguide/structured-output.html)를 참고하세요
-   `boto_session` - AWS 자격 증명에 사용할 사용자 정의 boto3 세션
-   `api_key` - 베어러 토큰(bearer token) 인증을 위한 Amazon Bedrock API 키. 요청은 SigV4 서명 대신 이 키를 사용합니다
-   `additional_request_fields` - 모델별 추가 매개변수

### 설정 예제
```python
from strands import Agent
from strands.models import BedrockModel
from botocore.config import Config as BotocoreConfig

# Create a boto client config with custom settings
boto_config = BotocoreConfig(
    retries={"max_attempts": 3, "mode": "standard"},
    connect_timeout=5,
    read_timeout=60
)

# Create a configured Bedrock model
bedrock_model = BedrockModel(
    model_id="global.anthropic.claude-sonnet-5",
    region_name="us-east-1",  # Specify a different region than the default
    temperature=0.3,
    stop_sequences=["###", "END"],
    boto_client_config=boto_config,
)

# Create an agent with the configured model
agent = Agent(model=bedrock_model)

# Use the agent
response = agent("Write a short story about an AI assistant.")
```
## 고급 기능

### 스트리밍 모드와 비스트리밍 모드

일부 Bedrock 모델은 비스트리밍 방식의 도구 사용만 지원합니다. 이러한 모델을 사용하려면 스트리밍 설정을 false로 지정하세요. Strands가 내부적으로 비스트리밍 응답을 스트리밍 형식으로 변환하므로, 두 모드 모두 에이전트에 동일한 이벤트 구조와 동작을 제공합니다.
```python
# Streaming model (default)
streaming_model = BedrockModel(
    model_id="global.anthropic.claude-sonnet-5",
    streaming=True,  # This is the default
)

# Non-streaming model
non_streaming_model = BedrockModel(
    model_id="us.meta.llama3-2-90b-instruct-v1:0",
    streaming=False,  # Disable streaming
)
```
모델별 스트리밍 지원 여부는 Amazon Bedrock 문서의 [지원되는 모델 및 모델 기능](https://docs.aws.amazon.com/bedrock/latest/userguide/conversation-inference-supported-models-features.html)을 참고하세요.

### 멀티모달 지원

일부 Bedrock 모델은 문서, 이미지, 오디오와 같은 멀티모달 입력을 받습니다. 콘텐츠 블록을 에이전트에 직접 전달하세요.
```python
from strands import Agent
from strands.models import BedrockModel

# Create a Bedrock model that supports multimodal inputs
bedrock_model = BedrockModel(
    model_id="global.anthropic.claude-sonnet-5"
)
agent = Agent(model=bedrock_model)

# Send the multimodal message to the agent
response = agent(
    [
        {
            "document": {
                "format": "txt",
                "name": "example",
                "source": {
                    "bytes": b"Once upon a time..."
                }
            }
        },
        {
            "text": "Tell me about the document."
        }
    ]
)
```
지원되는 입력 타입의 전체 목록은 [API 레퍼런스](https://strandsagents.com/docs/api/python/strands.types.content)를 참고하세요.

#### S3 위치 지원

미디어 콘텐츠를 바이트로 제공하는 대신, Amazon Bedrock은 Amazon S3에 저장된 문서, 이미지, 비디오, 오디오를 직접 참조하는 방식도 지원합니다. 큰 파일을 다루거나 콘텐츠가 이미 S3에 저장되어 있을 때 유용합니다.

필요한 IAM 권한

S3 위치를 사용하려면 Bedrock API를 호출하는 IAM 역할 또는 사용자에게 참조하는 S3 버킷과 객체에 대한 `s3:GetObject` 권한이 있어야 합니다.
```python
from strands import Agent
from strands.models import BedrockModel

agent = Agent(model=BedrockModel())

response = agent(
    [
        {
            "document": {
                "format": "pdf",
                "name": "report.pdf",
                "source": {
                    "location": {
                        "type": "s3",
                        "uri": "s3://my-bucket/documents/report.pdf",
                        "bucketOwner": "123456789012"  # Optional: for cross-account access
                    }
                }
            }
        },
        {
            "text": "Summarize this document."
        }
    ]
)
```
지원되는 미디어 타입

같은 `location` 패턴은 이미지, 비디오, 오디오에도 사용할 수 있습니다.

### 가드레일(Guardrails)
모델 출력이 정책을 벗어나지 않도록 [`BedrockModel`](https://strandsagents.com/docs/api/python/strands.models.bedrock)에 [가드레일](https://docs.aws.amazon.com/bedrock/latest/userguide/guardrails.html)을 설정합니다.

```python
from strands import Agent
from strands.models import BedrockModel

# Using guardrails with BedrockModel
bedrock_model = BedrockModel(
    model_id="global.anthropic.claude-sonnet-5",
    guardrail_id="your-guardrail-id",
    guardrail_version="DRAFT",
    guardrail_trace="enabled",  # Options: "enabled", "disabled", "enabled_full"
    guardrail_stream_processing_mode="sync",  # Options: "sync", "async"
    guardrail_redact_input=True,  # Default: True
    guardrail_redact_input_message="Blocked Input!", # Default: [User input redacted.]
    guardrail_redact_output=False,  # Default: False
    guardrail_redact_output_message="Blocked Output!", # Default: [Assistant output redacted.]
    guardrail_latest_message=True,  # Only evaluate the latest user message (default: False)
)

guardrail_agent = Agent(model=bedrock_model)

response = guardrail_agent("Can you tell me about the Strands Harness SDK?")
```

가드레일이 작동하면 다음과 같이 처리됩니다.

-   입력 마스킹(redaction, 기본 활성화): 가드레일 정책이 작동하면 입력이 마스킹됩니다.
-   출력 마스킹(기본 비활성화): 가드레일 정책이 작동하면 출력이 마스킹됩니다.
-   입력과 출력 마스킹 모두에 대해 사용자 정의 마스킹 메시지를 지정할 수 있습니다.

최신 메시지 평가

`guardrail_latest_message=True`로 설정하면 전체 대화 대신 가장 최근의 사용자 메시지만 평가를 위해 가드레일로 전송됩니다. 이전 메시지가 이미 검증된 멀티 턴 대화에서 성능을 높이고 비용을 줄일 수 있습니다.

### 캐싱(Caching)

Strands는 토큰 사용량과 지연 시간을 줄이기 위해 Bedrock에서 시스템 프롬프트, 도구, 메시지를 캐싱합니다. 캐시 포인트의 자동 및 수동 배치, 모델별 최소 토큰 수, 캐시 메트릭은 [Bedrock 프롬프트 캐싱](amazon-bedrock-prompt-caching.md)을 참고하세요.

### 런타임에 설정 업데이트하기

런타임에 모델 설정을 업데이트할 수 있습니다.
```python
# Create the model with initial configuration
bedrock_model = BedrockModel(
    model_id="global.anthropic.claude-sonnet-5",
    temperature=0.7
)

# Update configuration later
bedrock_model.update_config(
    temperature=0.3,
)
```
이 기능은 모델 설정을 업데이트해야 하는 도구에서 특히 유용합니다.
```python
@tool
def update_model_id(model_id: str, agent: Agent) -> str:
    """
    Update the model id of the agent

    Args:
      model_id: Bedrock model id to use.
    """
    print(f"Updating model_id to {model_id}")
    agent.model.update_config(model_id=model_id)
    return f"Model updated to {model_id}"

@tool
def update_temperature(temperature: float, agent: Agent) -> str:
    """
    Update the temperature of the agent

    Args:
      temperature: Temperature value for the model to use.
    """
    print(f"Updating Temperature to {temperature}")
    agent.model.update_config(temperature=temperature)
    return f"Temperature updated to {temperature}"
```
### 추론(Reasoning) 지원

Amazon Bedrock 모델은 응답을 생성할 때 상세한 추론 단계를 제공할 수 있습니다. 지원되는 모델과 추론 토큰 설정에 대한 자세한 내용은 [추론 기능에 관한 Amazon Bedrock 문서](https://docs.aws.amazon.com/bedrock/latest/userguide/inference-reasoning.html)를 참고하세요.
[`BedrockModel`](https://strandsagents.com/docs/api/python/strands.models.bedrock)에서 추론을 활성화합니다.

```python
from strands import Agent
from strands.models import BedrockModel

# Create a Bedrock model with reasoning configuration
bedrock_model = BedrockModel(
    model_id="global.anthropic.claude-sonnet-5",
    additional_request_fields={
        "thinking": {
            "type": "enabled",
            "budget_tokens": 4096 # Minimum of 1,024
        }
    }
)

# Create an agent with the reasoning-enabled model
agent = Agent(model=bedrock_model)

# Ask a question that requires reasoning
response = agent("If a train travels at 120 km/h and needs to cover 450 km, how long will the journey take?")
```

> **참고**: 모든 모델이 구조화된 추론 출력을 지원하는 것은 아닙니다. 지원되는 모델은 [추론 기능 문서](https://docs.aws.amazon.com/bedrock/latest/userguide/inference-reasoning.html)를 확인하세요.

### 구조화된 출력(Structured Output)

Amazon Bedrock 모델은 도구 호출 기능을 통해 구조화된 출력을 지원합니다. 에이전트에 스키마를 전달하면 Strands가 이를 Bedrock의 도구 명세 형식으로 변환하고 응답을 검증합니다.
Pydantic 모델을 정의하고 `agent.structured_output()`에 전달합니다.

```python
from pydantic import BaseModel, Field
from strands import Agent
from strands.models import BedrockModel
from typing import List, Optional

class ProductAnalysis(BaseModel):
    """Analyze product information from text."""
    name: str = Field(description="Product name")
    category: str = Field(description="Product category")
    price: float = Field(description="Price in USD")
    features: List[str] = Field(description="Key product features")
    rating: Optional[float] = Field(description="Customer rating 1-5", ge=1, le=5)

bedrock_model = BedrockModel()

agent = Agent(model=bedrock_model)

result = agent.structured_output(
    ProductAnalysis,
    """
    Analyze this product: The UltraBook Pro is a premium laptop computer
    priced at $1,299. It features a 15-inch 4K display, 16GB RAM, 512GB SSD,
    and 12-hour battery life. Customer reviews average 4.5 stars.
    """
)

print(f"Product: {result.name}")
print(f"Category: {result.category}")
print(f"Price: ${result.price}")
print(f"Features: {result.features}")
print(f"Rating: {result.rating}")
```

스키마 패턴, 오류 처리, 호출별 재정의에 대해서는 [구조화된 출력](../agents/structured-output.md)을 참고하세요.

### 토큰 카운팅(Token Counting)

컨텍스트 관리는 각 모델 호출 전에 입력 토큰을 추정하기 위해 토큰 카운팅을 사용합니다.
Bedrock 프로바이더는 Converse API의 `CountTokens` 액션을 통해 네이티브 `count_tokens` API를 사용할 수 있습니다. 시스템 프롬프트, 메시지, 도구 명세가 카운트에 포함됩니다.

모든 Bedrock 모델이 `CountTokens` API를 지원하는 것은 아닙니다. 모델이 이를 지원하지 않거나 호출자에게 필요한 IAM 권한이 없으면, 프로바이더는 이 결과를 캐싱하고 이후 호출에서는 문자 수 기반 휴리스틱으로 추정합니다(텍스트는 문자 수 ÷ 4, JSON은 문자 수 ÷ 2).

다음과 같이 네이티브 토큰 카운팅을 활성화할 수 있습니다.

```python
model = BedrockModel(
    model_id="global.anthropic.claude-sonnet-5",
    use_native_token_count=True,
)
```

### OpenAI 호환 엔드포인트(Mantle)

Mantle은 별도의 서비스나 모델 카탈로그가 아닙니다. Amazon Bedrock의 두 번째 엔드포인트 계열인 [`bedrock-mantle`](https://docs.aws.amazon.com/bedrock/latest/userguide/bedrock-mantle.html)로, Bedrock에서 호스팅하는 모델을 OpenAI 호환 API로 제공합니다. 두 엔드포인트 계열은 서로 다르면서 일부 겹치는 모델 집합을 제공합니다. 많은 모델은 `BedrockModel`이 사용하는 표준 `bedrock-runtime` 엔드포인트에만 있고, 일부 모델 라인은 `bedrock-mantle`에만 있으며, 일부는 양쪽 모두에 있습니다. 각 모델을 어느 엔드포인트가 제공하는지는 AWS의 [모델별 엔드포인트 제공 현황](https://docs.aws.amazon.com/bedrock/latest/userguide/models-endpoint-availability.html)에 나와 있습니다.

모델이 제공되는 위치에 따라 프로바이더를 선택하세요. 모델이 `bedrock-runtime`에 있으면 이 페이지의 나머지 부분에서 설명하는 대로 `BedrockModel`을 사용합니다(양쪽 모두에 있으면 AWS는 해당 엔드포인트를 권장합니다). 모델이 Mantle을 통해 제공된다면, 대신 SDK의 [OpenAI Responses 프로바이더](openai-responses.md)를 아래 두 가지 방법 중 하나로 사용해 연결합니다. Python에서는 이 프로바이더가 `bedrock-runtime`을 대상으로 할 수도 있습니다. [엔드포인트 선택](#choosing-the-endpoint)을 참고하세요.

#### AWS 자격 증명으로 연결하기

`bedrock_mantle_config`를 전달하면 프로바이더가 리전에서 엔드포인트를 결정하고, 모델을 올바른 Mantle 기본 경로로 라우팅하며, (표준 자격 증명 체인을 통해) AWS 자격 증명으로 수명이 짧은 베어러 토큰을 발급하고 갱신하므로, 오래 실행되는 에이전트도 토큰이 만료되어도 중단 없이 동작합니다.
```python
from strands import Agent
from strands.models.openai_responses import OpenAIResponsesModel

model = OpenAIResponsesModel(
    model_id="openai.gpt-oss-120b",
    bedrock_mantle_config={"region": "us-east-1"},
)

agent = Agent(model=model)
response = agent("What is 2+2?")
print(response)
```

리전을 생략하면 AWS 환경에서 리전을 결정합니다. 이 설정은 토큰 생성기에 전달할 AWS 자격 증명(`credentials_provider`, Python은 botocore CredentialProvider, TypeScript는 정적 자격 증명 또는 프로바이더 함수)과 토큰 수명 재정의(`expiry`)도 받습니다. Python에서는 `boto_session`으로 설정된 프로파일의 리전을 지정할 수도 있습니다.

#### 엔드포인트 선택

이 설정은 기본적으로 `bedrock-mantle`을 대상으로 합니다. Python에서는 `endpoint`를 `bedrock-runtime`으로 설정할 수 있으며, OpenAI GPT 모델은 `global.openai.gpt-5.6-luna` 같은 [리전 간 추론(cross-Region inference)](https://docs.aws.amazon.com/bedrock/latest/userguide/cross-region-inference.html) 프로파일 ID를 통해 이곳에서 제공됩니다.
```python
from strands import Agent
from strands.models.openai_responses import OpenAIResponsesModel

model = OpenAIResponsesModel(
    model_id="global.openai.gpt-5.6-luna",
    bedrock_mantle_config={"endpoint": "bedrock-runtime", "region": "us-east-1"},
)

agent = Agent(model=model)
response = agent("What is 2+2?")
print(response)
```
두 엔드포인트가 지원하는 항목의 비교는 AWS의 [Amazon Bedrock에서 지원하는 엔드포인트](https://docs.aws.amazon.com/bedrock/latest/userguide/endpoints.html)를 참고하세요.

#### Bedrock API 키로 연결하기

[Bedrock API 키](https://docs.aws.amazon.com/bedrock/latest/userguide/api-key-management.html)로 인증하고, 클라이언트가 해당 리전의 Mantle 엔드포인트를 가리키도록 직접 설정합니다. 일부 모델 라인은 `/v1`이 아니라 `/openai/v1`에서 제공되므로 주의하세요. 위의 설정 기반 방식은 올바른 경로를 자동으로 선택해 줍니다.
```python
from strands import Agent
from strands.models.openai_responses import OpenAIResponsesModel

region = "us-east-1"
model = OpenAIResponsesModel(
    model_id="openai.gpt-oss-120b",
    client_args={
        "api_key": "<BEDROCK_API_KEY>",
        "base_url": f"https://bedrock-mantle.{region}.api.aws/v1",
    },
)

agent = Agent(model=model)
response = agent("What is 2+2?")
print(response)
```
## 문제 해결

### 온디맨드 처리량이 지원되지 않음

다음과 같은 오류가 발생하는 경우입니다.

> Invocation of model ID XXXX with on-demand throughput isn’t supported. Retry your request with the ID or ARN of an inference profile that contains this model.

이는 보통 해당 모델이 [추론 프로파일에 관한 Amazon Bedrock 문서](https://docs.aws.amazon.com/bedrock/latest/userguide/inference-profiles-support.html#inference-profiles-support-system)에 설명된 리전 간 추론(Cross-Region Inference)을 필요로 한다는 의미입니다. 이 문제를 해결하려면 에이전트가 실행되는 위치에 맞는 리전 식별자(`us.` 또는 `eu.`)를 모델 ID 앞에 붙이세요. 예를 들면 다음과 같습니다.

다음 대신:

```plaintext
anthropic.claude-sonnet-5
```

이렇게 사용합니다.

```plaintext
us.anthropic.claude-sonnet-5
```

### 모델 식별자가 유효하지 않음

다음과 같은 오류가 발생하는 경우입니다.

> ValidationException: An error occurred (ValidationException) when calling the ConverseStream operation: The provided model identifier is invalid

[추론 프로파일을 지원하지 않는](https://docs.aws.amazon.com/bedrock/latest/userguide/inference-profiles-support.html) 리전에서 `us.anthropic.claude-sonnet-5` 같은 추론 모델 ID로 Bedrock을 호출했기 때문일 가능성이 매우 높습니다. 그런 경우에는 다음과 같이 유효한 모델 ID를 전달하세요.
```python
agent = Agent(model="anthropic.claude-3-5-sonnet-20241022-v2:0")
```
기본 추론 모델

모델을 지정하지 않으면 Strands는 자격 증명의 리전에서 제공하는 기본 Claude 4 Sonnet 추론 모델을 사용합니다. 따라서 모델 ID를 전달하지 않았는데 위 오류가 발생한다면, 자격 증명의 `region`이 추론 프로파일을 지원하지 않기 때문일 가능성이 매우 높습니다.

### ARN 기반 추론 프로파일에서의 CacheConfig

ARN 기반 애플리케이션 추론 프로파일(예: `arn:aws:bedrock:us-east-1:123456789012:application-inference-profile/abc123`)을 `model_id`로 사용하는 경우, `CacheConfig(strategy="auto")`는 프롬프트 캐싱을 자동으로 활성화하지 않습니다.

`strategy="auto"`의 감지는 모델 ID 문자열에 `"claude"` 또는 `"anthropic"`이라는 부분 문자열이 있는지 확인합니다. `us.anthropic.claude-sonnet-5` 같은 리전 간 추론 프로파일 ID는 `"anthropic"`을 포함하므로 올바르게 감지됩니다. 하지만 애플리케이션 추론 프로파일은 모델 이름 정보가 없는 불투명한 리소스 ID(`application-inference-profile/abc123`)를 사용하므로 감지 결과가 `None`이 되어 캐싱이 건너뛰어지고, Strands는 `model_id=<your-arn> | cache_config is enabled but this model does not support automatic caching` 경고를 로그로 남깁니다.

이를 해결하려면 `strategy="anthropic"`을 명시적으로 사용하세요.
```python
from strands import Agent
from strands.models import BedrockModel, CacheConfig

bedrock_model = BedrockModel(
    model_id="arn:aws:bedrock:us-east-1:123456789012:application-inference-profile/abc123",
    cache_config=CacheConfig(strategy="anthropic")
)

agent = Agent(model=bedrock_model)
```
`strategy="anthropic"`은 `strategy="auto"`와 성능이 동일하며, 추가 API 호출이나 IAM 권한이 필요하지 않습니다.

### 씽킹 블록이 다른 대화에 바인딩되어 있음

Amazon Bedrock이 다음 오류로 요청을 거부하는 경우입니다.

> ValidationException: The block is bound to a different conversation.

이 경우 프로바이더는 요청을 한 번 재시도하며 다음과 같은 경고를 로그로 남깁니다.

```plaintext
model_id=<...> | history edit invalidated replayed thinking blocks, retrying with drop_block
```

씽킹(thinking)을 보존하는 Claude 모델은 각 씽킹 블록을 그 앞에 있던 대화에 바인딩합니다. [컨텍스트 관리](../context-management.md)나 대화 매니저로 메시지를 요약하거나 제거하거나, 세션을 복원하거나, 훅(hook)에서 메시지를 편집하면 앞선 대화가 바뀌므로, 대화 기록에 남아 있는 씽킹 블록이 더 이상 그 대화와 일치하지 않게 됩니다. 이 바인딩을 강제하는 계정(2026년 8월 31일 이후에 생성된 계정의 기본값)은 다음 요청을 거부합니다.

재시도 시에는 `thinking.block_binding` 요청 필드의 `prefix_mismatch_behavior`를 `drop_block`으로 설정하고, `anthropic_beta`에 이미 있는 베타 목록에 `thinking-binding-controls-2026-08-01` 베타를 추가합니다. 그러면 Claude는 요청을 거부하는 대신 오래된 씽킹 블록을 건너뜁니다. 오래된 블록은 대화 기록에 그대로 남아 있으므로, 프로바이더는 모델 인스턴스가 폐기될 때까지 해당 모델 ID에 대해 계속 `drop_block`을 전송합니다. 첫 거부가 발생하기 전의 요청은 변경 없이 전송됩니다.

-   **씽킹이 설정되어 있어야 합니다.** 재시도는 `additional_request_fields`에 `thinking`이 설정된 경우에만 적용됩니다. 그 밖의 오류, 그리고 씽킹 설정이 없을 때 발생한 이 오류는 그대로 발생합니다.
-   **사용자가 설정한 `block_binding`이 우선합니다.** 씽킹 설정에 이미 `block_binding`이 있으면 프로바이더는 이를 작성된 그대로 전송하며 재시도하지 않습니다. 동작을 미리 선택하거나 오류가 그대로 발생하게 하려면 직접 설정하세요.
-   **블록을 버리면 비용이 발생합니다.** Claude는 버려진 블록에 담긴 추론을 잃고, 프롬프트 캐시가 편집된 메시지에서부터 다시 시작되며, 응답에서 더 많은 출력 토큰을 사용할 수 있습니다.
-   **일부 모델은 적응형 씽킹(adaptive thinking)이 필요합니다.** Claude Sonnet 5.5와 Claude Haiku 5.5는 `"type": "adaptive"`일 때만 `drop_block`을 허용합니다. 다른 씽킹 타입에서는 재시도가 실패하고 그 오류가 그대로 발생합니다.

## 관련 리소스

-   [Amazon Bedrock 문서](https://docs.aws.amazon.com/bedrock/)
-   [Bedrock 모델 ID 레퍼런스](https://docs.aws.amazon.com/bedrock/latest/userguide/model-ids.html)
-   [Bedrock 요금](https://aws.amazon.com/bedrock/pricing/)

## 관련 페이지

- [Amazon Nova](amazon-nova.md) (공유 태그 3개)
- [가드레일](../safety-security/guardrails.md) (공유 태그 3개)
- [Bedrock Nova Sonic](../bidi/models/bedrock.md) (공유 태그 2개)
- [Bedrock Knowledge Base 스토어](../memory/bedrock-knowledge-base.md) (공유 태그 2개)
- [Strands 에이전트를 Amazon Bedrock AgentCore Runtime에 배포하기](../deploy/deploy_to_bedrock_agentcore.md) (공유 태그 2개)
- [Python을 Amazon Bedrock AgentCore Runtime에 배포하기](../deploy/deploy_to_bedrock_agentcore/python.md) (공유 태그 2개)
- [TypeScript를 Amazon Bedrock AgentCore Runtime에 배포하기](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_bedrock_agentcore/typescript/) (공유 태그 2개)
- [AgentCore 평가](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/agentcore_evaluation_dashboard/) (공유 태그 2개)
- [PII 마스킹](../safety-security/pii-redaction.md) (공유 태그 2개)
- [결과 캐싱](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/result_caching/) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/bedrock.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/bedrock.py)

