> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/litellm/

# LiteLLM

[LiteLLM](https://docs.litellm.ai/docs/)은 다양한 LLM 프로바이더를 위한 통합 인터페이스로, 단일 API를 통해 Amazon, Anthropic, OpenAI 등 여러 곳의 모델과 상호작용할 수 있습니다. Strands Agents SDK는 LiteLLM 프로바이더를 구현하고 있어, LiteLLM이 지원하는 모든 모델을 대상으로 에이전트를 실행할 수 있습니다.

## 설치

LiteLLM은 Strands Agents에서 선택적 의존성(optional dependency)으로 구성되어 있습니다. 설치하려면 다음을 실행하세요.

```bash
pip install 'strands-agents[litellm]'
```

## 사용법

`litellm`을 설치한 후에는 다음과 같이 Strands Agents의 LiteLLM 프로바이더를 import하고 초기화할 수 있습니다.

```python
from strands import Agent
from strands.models.litellm import LiteLLMModel
from strands.vended_tools import notebook

model = LiteLLMModel(
    client_args={
        "api_key": "<KEY>",
    },
    # **model_config
    model_id="anthropic/claude-3-7-sonnet-20250219",
    params={
        "max_tokens": 1000,
        "temperature": 0.7,
    }
)

agent = Agent(model=model, tools=[notebook])
response = agent('Create a notebook named "ideas" and add three project ideas.')
print(response)
```

## LiteLLM 프록시 사용

[LiteLLM Proxy Server](https://docs.litellm.ai/docs/simple_proxy)를 사용하는 방법은 두 가지입니다.

### 옵션 1: `use_litellm_proxy` 파라미터 사용

```python
from strands import Agent
from strands.models.litellm import LiteLLMModel

model = LiteLLMModel(
    client_args={
        "api_key": "<PROXY_KEY>",
        "api_base": "<PROXY_URL>",
        "use_litellm_proxy": True
    },
    model_id="amazon.nova-lite-v1:0"
)

agent = Agent(model=model)
response = agent("Tell me a story")
```

### 옵션 2: 모델 ID에 `litellm_proxy/` 접두사 사용

```python
model = LiteLLMModel(
    client_args={
        "api_key": "<PROXY_KEY>",
        "api_base": "<PROXY_URL>"
    },
    model_id="litellm_proxy/amazon.nova-lite-v1:0"
)
```

## 설정

### 클라이언트 설정

`client_args`는 내부적으로 사용되는 LiteLLM `completion` API를 설정합니다. 사용 가능한 전체 인자 목록은 LiteLLM [문서](https://docs.litellm.ai/docs/completion/input)를 참고하세요.

### 모델 설정

`model_config`는 추론에 사용할 모델을 설정합니다. 지원되는 설정은 다음과 같습니다.

| 파라미터 | 설명 | 예시 | 옵션 |
| --- | --- | --- | --- |
| `model_id` | 사용할 모델의 ID | `anthropic/claude-3-7-sonnet-20250219` | [레퍼런스](https://docs.litellm.ai/docs/providers) |
| `params` | 모델별 파라미터 | `{"max_tokens": 1000, "temperature": 0.7}` | [레퍼런스](https://docs.litellm.ai/docs/completion/input) |

## 문제 해결

### 모듈을 찾을 수 없음

`ModuleNotFoundError: No module named 'litellm'` 오류가 발생하면 환경에 `litellm` 의존성이 설치되지 않았다는 뜻입니다. 해결하려면 `pip install 'strands-agents[litellm]'`을 실행하세요.

## 고급 기능

### 캐싱

LiteLLM은 SystemContentBlock 배열을 통한 프로바이더 독립적인 캐싱을 지원하므로, 지원되는 모든 모델 프로바이더에서 동작하는 캐시 포인트(cache point)를 정의할 수 있습니다. 이를 통해 이전 요청의 일부를 재사용하여 토큰 사용량과 지연 시간을 크게 줄일 수 있습니다.

#### 시스템 프롬프트 캐싱

SystemContentBlock 배열을 사용해 시스템 프롬프트에 캐시 포인트를 정의합니다.

```python
from strands import Agent
from strands.models.litellm import LiteLLMModel
from strands.types.content import SystemContentBlock

# Define system content with cache points
system_content = [
    SystemContentBlock(
        text="You are a helpful assistant that provides concise answers. "
             "This is a long system prompt with detailed instructions..."
             "..." * 1000  # needs to be at least 1,024 tokens
    ),
    SystemContentBlock(cachePoint={"type": "default"})
]

# Create an agent with SystemContentBlock array
model = LiteLLMModel(
    model_id="bedrock/us.anthropic.claude-3-7-sonnet-20250219-v1:0"
)

agent = Agent(model=model, system_prompt=system_content)

# First request will cache the system prompt
response1 = agent("Tell me about Python")
# Cache metrics like cacheWriteInputTokens will be present in response1.metrics.accumulated_usage

# Second request will reuse the cached system prompt
response2 = agent("Tell me about JavaScript")
# Cache metrics like cacheReadInputTokens will be present in response2.metrics.accumulated_usage
```

> **참고**: 캐싱의 사용 가능 여부와 동작은 LiteLLM을 통해 접근하는 기반 모델 프로바이더에 따라 달라집니다. 일부 프로바이더는 캐시 생성에 필요한 최소 토큰 수 등의 제한이 있을 수 있습니다.

### 구조화된 출력 (Structured Output)

LiteLLM은 도구 호출(tool calling)을 지원하는 기반 모델 프로바이더로 요청을 프록시하는 방식으로 구조화된 출력을 지원합니다. 구조화된 출력의 사용 가능 여부는 LiteLLM을 통해 사용하는 구체적인 모델과 프로바이더에 따라 달라집니다.

```python
from pydantic import BaseModel, Field
from strands import Agent
from strands.models.litellm import LiteLLMModel

class BookAnalysis(BaseModel):
    """Analyze a book's key information."""
    title: str = Field(description="The book's title")
    author: str = Field(description="The book's author")
    genre: str = Field(description="Primary genre or category")
    summary: str = Field(description="Brief summary of the book")
    rating: int = Field(description="Rating from 1-10", ge=1, le=10)

model = LiteLLMModel(
    model_id="bedrock/us.anthropic.claude-3-7-sonnet-20250219-v1:0"
)

agent = Agent(model=model)

result = agent.structured_output(
    BookAnalysis,
    """
    Analyze this book: "The Hitchhiker's Guide to the Galaxy" by Douglas Adams.
    It's a science fiction comedy about Arthur Dent's adventures through space
    after Earth is destroyed. It's widely considered a classic of humorous sci-fi.
    """
)

print(f"Title: {result.title}")
print(f"Author: {result.author}")
print(f"Genre: {result.genre}")
print(f"Rating: {result.rating}")
```

## 참고 자료

-   [Python API](https://strandsagents.com/docs/api/python/strands.models.model)
-   [LiteLLM](https://docs.litellm.ai/docs/)

## 관련 페이지

- [구조화된 출력 반환하기](../agents/structured-output.md) (공유 태그 1개)
- [구조화된 출력 유사도 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/structured_output_evaluator/) (공유 태그 1개)
- [구조화된 출력](../agents/structured-output-behavior.md) (공유 태그 1개)
- [OpenAI](openai.md) (공유 태그 1개)
- [Writer](writer.md) (공유 태그 1개)
- [Anthropic](anthropic.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/litellm.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/litellm.py)
