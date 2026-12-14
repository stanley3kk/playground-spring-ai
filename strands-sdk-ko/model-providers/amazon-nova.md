> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/amazon-nova/

# Amazon Nova

[Amazon Nova](https://nova.amazon.com/)는 자연어 프롬프트로 텍스트, 코드, 이미지를 생성하는 Amazon의 파운데이션 모델 제품군입니다. [`strands-amazon-nova`](https://pypi.org/project/strands-amazon-nova/) 패키지([GitHub](https://github.com/amazon-nova-api/strands-nova))는 Strands Agents SDK용 모델 프로바이더(model provider)를 제공합니다.

## 설치

Amazon Nova 연동은 별도의 패키지로 제공됩니다.

```bash
pip install strands-agents strands-amazon-nova
```

## 사용법

`strands-amazon-nova`를 설치한 후 Amazon Nova API 프로바이더를 import하고 초기화할 수 있습니다.

```python
import os

from strands import Agent
from strands_amazon_nova import NovaAPIModel

model = NovaAPIModel(
    api_key=os.getenv("NOVA_API_KEY"),  # or set NOVA_API_KEY env var
    model_id="nova-2-lite-v1",
    params={
      "max_tokens": 1000,
      "temperature": 0.7,
    }
)

agent = Agent(model=model)
response = await agent.invoke_async("Can you write a short story?")
print(response.message)
```

## 설정

### 환경 변수

```bash
export NOVA_API_KEY="your-api-key"
```

### 모델 설정

```python
import os

from strands_amazon_nova import NovaAPIModel

model = NovaAPIModel(
    api_key=os.getenv("NOVA_API_KEY"),          # Required: Nova API key
    model_id="nova-2-lite-v1",              # Required: Model ID
    base_url="https://api.nova.amazon.com/v1",  # Optional, default shown
    timeout=300.0,                       # Optional, request timeout in seconds
    params={                             # Optional: Model parameters
        "max_tokens": 4096,              # Maximum tokens to generate
        "max_completion_tokens": 4096,   # Alternative to max_tokens
        "temperature": 0.7,              # Sampling temperature (0.0-1.0)
        "top_p": 0.9,                    # Nucleus sampling (0.0-1.0)
        "reasoning_effort": "medium",    # For reasoning models: "low", "medium", "high"
        "system_tools": ["nova_grounding", "nova_code_interpreter"],  # Available system tools from Nova API
        "metadata": {},                  # Additional metadata
    }
)
```

**`params`에서 지원하는 파라미터:**

-   `max_tokens` (int): 생성할 최대 토큰 수 (더 이상 권장되지 않으며 max\_completion\_tokens를 사용하십시오)
-   `max_completion_tokens` (int): 생성할 최대 토큰 수
-   `temperature` (float): 무작위성을 제어합니다 (0.0 = 결정적, 1.0 = 최대 무작위성)
-   `top_p` (float): 뉴클리어스 샘플링(nucleus sampling) 임계값
-   `reasoning_effort` (str): 추론 모델용 설정으로, “low”, “medium”, “high” 중 하나입니다
-   `system_tools` (list): Nova API에서 사용할 수 있는 시스템 도구(tool)로, 현재 `nova_grounding`과 `nova_code_interpreter`가 있습니다
-   `metadata` (dict): 요청에 추가하는 메타데이터

## 참고 자료

-   [strands-amazon-nova GitHub 저장소](https://github.com/amazon-nova-api/strands-nova)
-   [Amazon Nova](https://nova.amazon.com/)
-   **이슈**: 버그와 기능 요청은 [strands-amazon-nova 저장소](https://github.com/amazon-nova-api/strands-nova/issues/new/choose)에 등록하십시오

## 관련 페이지

- [Amazon Bedrock](amazon-bedrock.md) (공통 태그 3개)
- [가드레일](../safety-security/guardrails.md) (공통 태그 2개)
- [Bedrock Nova Sonic](../bidi/models/bedrock.md) (공통 태그 2개)
- [Bedrock Knowledge Base Store](../memory/bedrock-knowledge-base.md) (공통 태그 2개)
- [Strands Agents를 Amazon Bedrock AgentCore Runtime에 배포하기](../deploy/deploy_to_bedrock_agentcore.md) (공통 태그 2개)
- [Amazon Bedrock AgentCore Runtime용 Python 배포](../deploy/deploy_to_bedrock_agentcore/python.md) (공통 태그 2개)
- [Amazon Bedrock AgentCore Runtime용 TypeScript 배포](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_bedrock_agentcore/typescript/) (공통 태그 2개)
- [AgentCore 평가](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/agentcore_evaluation_dashboard/) (공통 태그 2개)
- [Google](google.md) (공통 태그 1개)
- [Vercel](https://strandsagents.com/docs/user-guide/sdk/model-providers/vercel/) (공통 태그 1개)
