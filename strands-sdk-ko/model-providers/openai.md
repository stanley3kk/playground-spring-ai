> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/openai/

# OpenAI

[OpenAI](https://platform.openai.com/docs/overview)는 다양한 언어 모델을 제공하는 AI 연구 및 서비스 기업입니다. Strands Agents SDK는 OpenAI 프로바이더를 구현하고 있어, 모든 OpenAI 또는 OpenAI 호환 모델을 대상으로 에이전트를 실행할 수 있습니다.

## 설치

OpenAI는 Strands Agents에서 선택적 의존성(optional dependency)으로 구성되어 있습니다. 설치하려면 다음을 실행하세요.
```bash
pip install 'strands-agents[openai]'
```
## 사용법

의존성을 설치한 후에는 다음과 같이 Strands Agents의 OpenAI 프로바이더를 import하고 초기화할 수 있습니다.
```python
from strands import Agent
from strands.models.openai import OpenAIModel
from strands.vended_tools import notebook

model = OpenAIModel(
    client_args={
        "api_key": "<KEY>",
    },
    # **model_config
    model_id="gpt-4o",
    params={
        "max_tokens": 1000,
        "temperature": 0.7,
    }
)

agent = Agent(model=model, tools=[notebook])
response = agent('Create a notebook named "ideas" and add three project ideas.')
print(response)
```
커스텀 OpenAI 호환 서버에 연결하려면 다음과 같이 합니다.
```python
model = OpenAIModel(
    client_args={
      "api_key": "<KEY>",
      "base_url": "<URL>",
    },
    ...
)
```
[OpenRouter](https://strandsagents.com/docs/integrations/model-providers/openrouter/), [Fireworks AI](https://strandsagents.com/docs/integrations/model-providers/fireworksai/) 등 특정 OpenAI 호환 서비스에 대한 가이드는 [통합(integrations)](https://strandsagents.com/integrations/) 섹션에 있습니다.

## 설정

### 클라이언트 설정
`client_args`는 내부적으로 사용되는 OpenAI 클라이언트를 설정합니다. 사용 가능한 전체 인자 목록은 OpenAI [소스](https://github.com/openai/openai-python)를 참고하세요.
### 모델 설정

모델 설정은 추론 파라미터를 지정합니다.
| 파라미터 | 설명 | 예시 | 옵션 |
| --- | --- | --- | --- |
| `model_id` | 사용할 모델의 ID | `gpt-4o` | [레퍼런스](https://platform.openai.com/docs/models) |
| `params` | 모델별 파라미터 | `{"max_tokens": 1000, "temperature": 0.7}` | [레퍼런스](https://platform.openai.com/docs/api-reference/chat/create) |
## 문제 해결
**모듈을 찾을 수 없음**

`ModuleNotFoundError: No module named 'openai'` 오류가 발생하면 환경에 `openai` 의존성이 설치되지 않았다는 뜻입니다. 해결하려면 `pip install 'strands-agents[openai]'`을 실행하세요.

**관리형이 아닌 엔드포인트에서 GPT-OSS 도구 호출 실패**

GPT-OSS를 관리형 추론 프로바이더가 아닌 엔드포인트에서 실행하고 있고 도구 호출 중에 `Unexpected token ... while expecting start token ...` 같은 오류가 표시된다면, 엔드포인트에 올바른 중지 토큰(stop token)이 설정되어 있지 않을 가능성이 큽니다.

즉각적인 해결책으로 `params`를 통해 GPT-OSS 중지 시퀀스를 명시적으로 전달하세요.

```python
model = OpenAIModel(
    client_args={
        "api_key": "<KEY>",
        "base_url": "http://localhost:8000/v1",
    },
    model_id="<MODEL_ID>",
    params={"stop": ["<|call|>", "<|return|>", "<|end|>"]}
)
```

GPT-OSS 중지 토큰에 대한 자세한 내용은 [OpenAI Harmony 메시지 형식](https://cookbook.openai.com/articles/openai-harmony#message-format)을 참고하세요.

## 고급 기능

### 구조화된 출력 (Structured Output)

OpenAI 모델은 네이티브 도구 호출(tool calling) 기능을 통해 구조화된 출력을 지원합니다. 에이전트에 스키마를 전달하면 Strands가 이를 OpenAI의 함수 호출(function calling) 형식으로 변환하고 응답을 검증합니다.
Pydantic 모델을 정의하여 `agent.structured_output()`에 전달합니다.

```python
from pydantic import BaseModel, Field
from strands import Agent
from strands.models.openai import OpenAIModel

class PersonInfo(BaseModel):
    """Extract person information from text."""
    name: str = Field(description="Full name of the person")
    age: int = Field(description="Age in years")
    occupation: str = Field(description="Job or profession")

model = OpenAIModel(
    client_args={"api_key": "<KEY>"},
    model_id="gpt-4o",
)

agent = Agent(model=model)

result = agent.structured_output(
    PersonInfo,
    "John Smith is a 30-year-old software engineer working at a tech startup."
)

print(f"Name: {result.name}")      # "John Smith"
print(f"Age: {result.age}")        # 30
print(f"Job: {result.occupation}") # "software engineer"
```

스키마 패턴, 오류 처리, 호출별 오버라이드는 [구조화된 출력](../agents/structured-output.md)을 참고하세요.

### 커스텀 클라이언트

Strands Agents가 직접 사용하도록 자신의 OpenAI 클라이언트를 OpenAIModel에 전달할 수 있습니다. 클라이언트의 수명 주기(예: 닫기) 관리는 사용자의 책임입니다.
```python
from strands import Agent
from strands.models.openai import OpenAIModel
from openai import AsyncOpenAI

client = AsyncOpenAI(
    api_key= "<KEY>",
)

agent = Agent(
    model = OpenAIModel(
        model_id="gpt-4o-mini-2024-07-18",
        client=client
    )
)

async def chat(prompt: str):
    result = await agent.invoke_async(prompt)
    print(result)

async def main():
    await chat("What is 2+2")
    await chat("What is 2*2")
    # close the client
    client.close()

if __name__ == "__main__":
    asyncio.run(main())
```
## 참고 자료

-   [OpenAI에서 Strands로 마이그레이션](https://strandsagents.com/docs/user-guide/migrate/openai/) — 직접 작성한 `chat.completions` 루프나 OpenAI Agents SDK 앱을 Strands로 옮깁니다
-   [Python API](https://strandsagents.com/docs/api/python/strands.models.model)
-   [OpenAI](https://platform.openai.com/docs/overview)

## 관련 페이지

- [Writer](writer.md) (공유 태그 2개)
- [LiteLLM](litellm.md) (공유 태그 1개)
- [구조화된 출력 반환하기](../agents/structured-output.md) (공유 태그 1개)
- [구조화된 출력 유사도 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/structured_output_evaluator/) (공유 태그 1개)
- [Google](google.md) (공유 태그 1개)
- [Vercel](https://strandsagents.com/docs/user-guide/sdk/model-providers/vercel/) (공유 태그 1개)
- [구조화된 출력](../agents/structured-output-behavior.md) (공유 태그 1개)
- [Anthropic](anthropic.md) (공유 태그 1개)
- [멀티모달 정확성 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/multimodal_correctness_evaluator/) (공유 태그 1개)
- [멀티모달 충실도 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/multimodal_faithfulness_evaluator/) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/openai.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/openai.py)

