> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/llamaapi/

# Llama API

[Llama API](https://llama.developer.meta.com?utm_source=partner-strandsagent&utm_medium=website)는 Llama 모델을 실행하기 위한 Meta 호스팅 API 서비스입니다. 추론은 Meta가 실행하므로, 자체 추론 인프라를 관리하지 않고 API를 통해 Llama 모델을 호출할 수 있습니다.

## 설치

Llama API는 Strands Agents에서 선택적 의존성(optional dependency)으로 구성됩니다. 설치하려면 다음을 실행하세요.

```bash
pip install 'strands-agents[llamaapi]'
```

## 사용법

`llamaapi`를 설치한 후, 다음과 같이 Strands Agents의 Llama API 모델 프로바이더(model provider)를 임포트하고 초기화할 수 있습니다.

```python
from strands import Agent
from strands.models.llamaapi import LlamaAPIModel
from strands.vended_tools import notebook

model = LlamaAPIModel(
    client_args={
        "api_key": "<KEY>",
    },
    # **model_config
    model_id="Llama-4-Maverick-17B-128E-Instruct-FP8",
)

agent = Agent(model=model, tools=[notebook])
response = agent('Create a notebook named "ideas" and add three project ideas.')
print(response)
```

## 설정

### 클라이언트 설정

`client_args`는 내부적으로 사용되는 LlamaAPI 클라이언트를 구성합니다. 사용 가능한 인자의 전체 목록은 LlamaAPI [문서](https://llama.developer.meta.com/docs/)를 참고하세요.

### 모델 설정

`model_config`는 추론에 사용할 모델을 구성합니다. 지원되는 설정은 다음과 같습니다.

| 매개변수 | 설명 | 예시 | 옵션 |
| --- | --- | --- | --- |
| `model_id` | 사용할 모델의 ID | `Llama-4-Maverick-17B-128E-Instruct-FP8` | [레퍼런스](https://llama.developer.meta.com/docs/) |
| `repetition_penalty` | 반복적인 응답이 생성될 가능성을 제어합니다. (최소: 1, 최대: 2, 기본값: 1) | `1` | [레퍼런스](https://llama.developer.meta.com/docs/api/chat) |
| `temperature` | 온도(temperature)를 설정하여 응답의 무작위성을 제어합니다. | `0.7` | [레퍼런스](https://llama.developer.meta.com/docs/api/chat) |
| `top_p` | 다음 토큰을 선택할 때 확률 임계값을 설정하여 응답의 다양성을 제어합니다. | `0.9` | [레퍼런스](https://llama.developer.meta.com/docs/api/chat) |
| `max_completion_tokens` | 생성할 최대 토큰 수입니다. | `4096` | [레퍼런스](https://llama.developer.meta.com/docs/api/chat) |
| `top_k` | 이후 각 토큰에 대해 상위 K개의 선택지에서만 샘플링합니다. | `10` | [레퍼런스](https://llama.developer.meta.com/docs/api/chat) |

## 문제 해결

### 모듈을 찾을 수 없음

`ModuleNotFoundError: No module named 'llamaapi'` 오류가 발생한다면 환경에 `llamaapi` 의존성이 설치되지 않았다는 뜻입니다. 해결하려면 `pip install 'strands-agents[llamaapi]'`를 실행하세요.

## 고급 기능

### 구조화된 출력(Structured Output)

Llama API 모델은 도구 호출 기능을 통해 구조화된 출력을 지원합니다. [`Agent.structured_output()`](https://strandsagents.com/docs/api/python/strands.agent.agent#Agent.structured_output)를 사용하면 Strands Harness SDK가 Pydantic 모델을 Llama 모델이 이해할 수 있는 도구 사양(tool specification)으로 변환합니다.

```python
from pydantic import BaseModel, Field
from strands import Agent
from strands.models.llamaapi import LlamaAPIModel

class BookAnalysis(BaseModel):
    """Analyze a book's key information."""
    title: str = Field(description="The book's title")
    author: str = Field(description="The book's author")
    genre: str = Field(description="Primary genre or category")
    summary: str = Field(description="Brief summary of the book")
    rating: int = Field(description="Rating from 1-10", ge=1, le=10)

model = LlamaAPIModel(
    client_args={"api_key": "<KEY>"},
    model_id="Llama-4-Maverick-17B-128E-Instruct-FP8",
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
-   [LlamaAPI](https://llama.developer.meta.com/docs/)

## 관련 페이지

- [llama.cpp](llamacpp.md) (공유 태그 1개)
- [Ollama](ollama.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/llamaapi.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/llamaapi.py)
