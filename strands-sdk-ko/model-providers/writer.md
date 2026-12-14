> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/writer/

# Writer

[Writer](https://writer.com/)는 금융, 헬스케어, 크리에이티브, 범용 용도를 위한 특화된 Palmyra 모델을 제공하는 엔터프라이즈 생성형 AI 플랫폼입니다. 이 모델들은 도구 호출, 구조화된 출력, 도메인 특화 작업을 지원하며, Palmyra X5는 100만 토큰 컨텍스트 윈도우를 제공합니다.

## 설치

Writer는 Strands Agents에서 선택적 의존성(optional dependency)으로 구성되어 있습니다. 설치하려면 다음을 실행합니다.

```bash
pip install 'strands-agents[writer]'
```

## 사용법

`writer`를 설치한 후 다음과 같이 Strands Agents의 Writer 프로바이더를 import하고 초기화할 수 있습니다.

```python
from strands import Agent
from strands.models.writer import WriterModel
from strands.vended_tools import notebook

model = WriterModel(
    client_args={"api_key": "<WRITER_API_KEY>"},
    # **model_config
    model_id="palmyra-x5",
)

agent = Agent(model=model, tools=[notebook])
response = agent('Create a notebook named "ideas" and add three project ideas.')
print(response)
```

> **참고**: 기본적으로 Strands Agents는 응답이 생성되는 대로 stdout에 스트리밍하는 `PrintingCallbackHandler`를 사용합니다. `agent(...)`를 호출하면 응답이 실시간으로 나타납니다. 위의 `print(response)` 호출은 최종적으로 수집된 결과도 출력합니다. 자세한 내용은 [콜백 핸들러](../streaming/callback-handlers.md)를 참고하세요.

## 구성

### 클라이언트 구성

`client_args`는 내부의 Writer 클라이언트를 구성합니다. 클라이언트 동작을 커스터마이즈하기 위해 추가 인자를 전달할 수 있습니다.

```python
model = WriterModel(
    client_args={
        "api_key": "<WRITER_API_KEY>",
        "timeout": 30,
        "base_url": "https://api.writer.com/v1",
        # Additional client configuration options
    },
    model_id="palmyra-x5"
)
```

### 모델 구성

`WriterModel`은 구성 파라미터를 모델 생성자의 키워드 인자로 받습니다.

| 파라미터 | 타입 | 설명 | 기본값 | 옵션 |
| --- | --- | --- | --- | --- |
| `model_id` | `str` | 사용할 모델 이름(예: `palmyra-x5`, `palmyra-x4` 등) | 필수 | [레퍼런스](https://dev.writer.com/home/models) |
| `max_tokens` | `Optional[int]` | 생성할 최대 토큰 수 | [사용 가능한 각 모델](#available-models)의 컨텍스트 윈도우 참고 | \[reference\]([https://dev.writer.com/api-reference/completion-api/chat-completion#body-max-](https://dev.writer.com/api-reference/completion-api/chat-completion#body-max-) tokens) |
| `stop` | `Optional[Union[str, List[str]]]` | 생성되면 모델이 더 이상 콘텐츠를 생성하지 않고 멈추게 하는 토큰 또는 토큰 시퀀스입니다. 단일 토큰 또는 토큰 배열일 수 있으며, 출력을 끝내는 신호로 작동합니다. | `None` | [레퍼런스](https://dev.writer.com/api-reference/completion-api/chat-completion#body-stop) |
| `stream_options` | `Dict[str, Any]` | 스트리밍을 위한 추가 옵션입니다. `include_usage`를 지정하면 응답의 `accumulated_usage` 필드에 사용량 정보가 포함됩니다. 지정하지 않으면 `accumulated_usage`의 각 값이 `0`으로 표시됩니다. | `None` | [레퍼런스](https://dev.writer.com/api-reference/completion-api/chat-completion#body-stream) |
| `temperature` | `Optional[float]` | 사용할 샘플링 temperature(0.0~2.0)입니다. temperature가 높을수록 출력이 더 무작위적입니다. | `1` | [레퍼런스](https://dev.writer.com/api-reference/completion-api/chat-completion#body-temperature) |
| `top_p` | `Optional[float]` | "핵 샘플링(nucleus sampling)"의 임계값 | `None` | [레퍼런스](https://dev.writer.com/api-reference/completion-api/chat-completion#body-top_p) |

### 사용 가능한 모델

Writer는 여러 특화된 Palmyra 모델을 제공합니다.

| 모델 | 모델 ID | 컨텍스트 윈도우 | 설명 |
| --- | --- | --- | --- |
| Palmyra X5 | `palmyra-x5` | 1M 토큰 | 복잡한 워크플로를 위한 100만 토큰 컨텍스트를 갖춘 최신 모델로, 비전과 멀티 콘텐츠를 지원합니다 |
| Palmyra X4 | `palmyra-x4` | 128k 토큰 | 워크플로 자동화와 도구 호출을 위한 고급 모델 |
| Palmyra Fin | `palmyra-fin` | 128k 토큰 | 금융 특화 모델(CFA 시험을 최초로 통과) |
| Palmyra Med | `palmyra-med` | 32k 토큰 | 의료 분석을 위한 헬스케어 특화 모델 |
| Palmyra Creative | `palmyra-creative` | 128k 토큰 | 창작 글쓰기와 브레인스토밍을 위한 모델 |

사용 가능한 모델과 각각의 사용 사례에 대한 자세한 내용은 [Writer API 문서](https://dev.writer.com/home/models)를 참고하세요.

## 환경 변수

Writer API 키를 직접 전달하는 대신 환경 변수로 설정할 수 있습니다.

```bash
export WRITER_API_KEY="your_api_key_here"
```

그런 다음 `client_args["api_key"]` 파라미터 없이 모델을 초기화합니다.

```python
model = WriterModel(model_id="palmyra-x5")
```

## 예제

### 엔터프라이즈 워크플로 자동화

```python
from strands import Agent
from strands.models.writer import WriterModel
from my_tools import web_search, email_sender  # Custom tools from your local module

# Use Palmyra X5 for tool calling and workflow automation
model = WriterModel(
    client_args={"api_key": "<WRITER_API_KEY>"},
    model_id="palmyra-x5",
)

agent = Agent(
    model=model,
    tools=[web_search, email_sender],  # Custom tools that you would define
    system_prompt="You are an enterprise assistant that helps automate business workflows."
)

response = agent("Research our competitor's latest product launch and draft a summary email for the leadership team")
```

> **참고**: 이 예제의 `web_search`와 `email_sender` 도구는 직접 정의해야 하는 커스텀 도구입니다. 커스텀 도구 작성 방법은 [Python 도구](../tools/custom-tools.md)를 참고하거나, SDK의 [제공형 도구(vended tools)](../tools/vended-tools.md)를 사용하세요.

### Palmyra Fin을 이용한 금융 분석

```python
from strands import Agent
from strands.models.writer import WriterModel

# Use specialized finance model for financial analysis
model = WriterModel(
    client_args={"api_key": "<WRITER_API_KEY>"},
    model_id="palmyra-fin"
)

agent = Agent(
    model=model,
    system_prompt="You are a financial analyst assistant. Provide accurate, data-driven analysis."
)

# Replace the placeholder with your actual financial report content
actual_report = """
[Your quarterly earnings report content would go here - this could include:
- Revenue figures
- Profit margins
- Growth metrics
- Risk factors
- Market analysis
- Any other financial data you want analyzed]
"""

response = agent(f"Analyze the key financial risks in this quarterly earnings report: {actual_report}")
```

### 긴 컨텍스트 문서 처리

```python
from strands import Agent
from strands.models.writer import WriterModel

# Use Palmyra X5 for processing very long documents
model = WriterModel(
    client_args={"api_key": "<WRITER_API_KEY>"},
    model_id="palmyra-x5",
    temperature=0.2
)

agent = Agent(
    model=model,
    system_prompt="You are a document analysis assistant that can process and summarize lengthy documents."
)

# Can handle documents up to 1M tokens
# Replace the placeholder with your actual document content
actual_transcripts = """
[Meeting transcript content would go here - this could be thousands of lines of text
from meeting recordings, documents, or other long-form content that you want to analyze]
"""

response = agent(f"Summarize the key decisions and action items from these meeting transcripts: {actual_transcripts}")
```

### 구조화된 출력 생성

Palmyra X5와 X4는 [Pydantic 모델](https://docs.pydantic.dev/latest/)을 사용한 구조화된 출력 생성을 지원합니다. 일관되고 검증된 응답을 보장하는 데 유용합니다. 아래 예제는 Palmyra X5로 구조화된 출력 생성을 사용해 마케팅 캠페인을 생성하는 방법을 보여 줍니다.

> **참고**: 구조화된 출력은 스트리밍을 비활성화하고 전체 응답을 한 번에 반환합니다. 기본적으로 스트리밍하는 일반 채팅 완성(chat completion)과 다릅니다. 자세한 내용은 [콜백 핸들러](../streaming/callback-handlers.md)를 참고하세요.

```python
from strands import Agent
from strands.models.writer import WriterModel
from pydantic import BaseModel
from typing import List

# Define a structured schema for creative content
class MarketingCampaign(BaseModel):
    campaign_name: str
    target_audience: str
    key_messages: List[str]
    call_to_action: str
    tone: str
    estimated_engagement: float

# Use Palmyra X5 for creative marketing content
model = WriterModel(
    client_args={"api_key": "<WRITER_API_KEY>"},
    model_id="palmyra-x5",
    temperature=0.8  # Higher temperature for creative output
)

agent = Agent(
    model=model,
    system_prompt="You are a creative marketing strategist. Generate innovative marketing campaigns with structured data."
)

# Generate structured marketing campaign
response = agent.structured_output(
    output_model=MarketingCampaign,
    prompt="Create a marketing campaign for a new eco-friendly water bottle targeting young professionals aged 25-35."
)

print(f"Campaign Name: {response.campaign_name}\nTarget Audience: {response.target_audience}\nKey Messages: {response.key_messages}\nCall to Action: {response.call_to_action}\nTone: {response.tone}\nEstimated Engagement: {response.estimated_engagement}")
```

### 비전 및 이미지 분석

Palmyra X5는 비전 기능을 지원하므로 이미지를 분석하고 시각적 콘텐츠에서 정보를 추출할 수 있습니다. 이미지 설명, 콘텐츠 분석, 시각 데이터 추출 같은 작업에 유용합니다. 비전 기능을 사용할 때는 이미지 데이터를 바이트 형식으로 제공하세요.

```python
from strands import Agent
from strands.models.writer import WriterModel

# Use Palmyra X5 for vision tasks
model = WriterModel(
    client_args={"api_key": "<WRITER_API_KEY>"},
    model_id="palmyra-x5"
)

agent = Agent(
    model=model,
    system_prompt="You are a visual analysis assistant. Provide detailed, accurate descriptions of images and extract relevant information."
)

# Read the image file
with open("path/to/image.png", "rb") as image_file:
    image_data = image_file.read()

messages = [
    {
        "role": "user",
        "content": [
            {
                "image": {
                    "format": "png",
                    "source": {
                        "bytes": image_data
                    }
                }
            },
            {
                "text": "Analyze this image and describe what you see. What are the key elements, colors, and any text or objects visible?"
            }
        ]
    }
]

# Create an agent with the image message
vision_agent = Agent(model=model, messages=messages)

# Analyze the image
response = vision_agent("What are the main features of this image and what might it be used for?")

print(response)
```

## 문제 해결

### 모듈을 찾을 수 없음

`ModuleNotFoundError: No module named 'writer'` 오류가 발생하면 환경에 `writer` 의존성을 설치하지 않았다는 뜻입니다. 해결하려면 `pip install 'strands-agents[writer]'`를 실행하세요.

### 인증 오류

Writer API 키가 유효하고 필요한 권한을 가지고 있는지 확인하세요. API 키는 [Writer AI Studio](https://app.writer.com/aistudio) 대시보드에서 발급받을 수 있습니다. 자세한 내용은 [Writer API 키](https://dev.writer.com/api-reference/api-keys)를 참고하세요.

## 참고 자료

-   [Python API 레퍼런스](https://strandsagents.com/docs/api/python/strands.models.model)
-   [Writer 문서](https://dev.writer.com/)
-   [Writer 모델 가이드](https://dev.writer.com/home/models)
-   [Writer API 레퍼런스](https://dev.writer.com/api-reference)

## 관련 페이지

- [OpenAI](openai.md) (공유 태그 2개)
- [LiteLLM](litellm.md) (공유 태그 1개)
- [구조화된 출력 반환하기](../agents/structured-output.md) (공유 태그 1개)
- [구조화된 출력 유사도 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/structured_output_evaluator/) (공유 태그 1개)
- [Google](google.md) (공유 태그 1개)
- [Vercel](https://strandsagents.com/docs/user-guide/sdk/model-providers/vercel/) (공유 태그 1개)
- [구조화된 출력](../agents/structured-output-behavior.md) (공유 태그 1개)
- [Anthropic](anthropic.md) (공유 태그 1개)
- [멀티모달 정확성 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/multimodal_correctness_evaluator/) (공유 태그 1개)
- [멀티모달 충실성 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/multimodal_faithfulness_evaluator/) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/writer.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/writer.py)
