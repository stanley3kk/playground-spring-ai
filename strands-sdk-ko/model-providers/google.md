> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/google/

# Google Gemini

[Google Gemini](https://ai.google.dev/api)는 Google의 멀티모달 대규모 언어 모델 제품군입니다. Strands Agents SDK는 Google/Gemini 프로바이더를 구현하고 있어, Google AI API를 통해 사용할 수 있는 Gemini 모델로 에이전트를 실행할 수 있습니다.

## 설치

Gemini는 Strands Agents에서 선택적 의존성(optional dependency)으로 구성되어 있습니다.

설치하려면 다음을 실행합니다.
```bash
pip install 'strands-agents[gemini]'
```
## 사용법

의존성을 설치한 후 다음과 같이 Strands Agents의 Gemini 프로바이더를 import하고 초기화할 수 있습니다.
```python
from strands import Agent
from strands.models.gemini import GeminiModel
from strands.vended_tools import notebook

model = GeminiModel(
    client_args={
        "api_key": "<KEY>",
    },
    # **model_config
    model_id="gemini-2.5-flash",
    params={
        # some sample model parameters
        "temperature": 0.7,
        "max_output_tokens": 2048,
        "top_p": 0.9,
        "top_k": 40
    }
)

agent = Agent(model=model, tools=[notebook])
response = agent('Create a notebook named "ideas" and add three project ideas.')
print(response)
```
## 구성

### 클라이언트 구성
`client_args`는 내부의 Google GenAI 클라이언트를 구성합니다. 사용 가능한 인자의 전체 목록은 [Google GenAI 문서](https://googleapis.github.io/python-genai/)를 참고하세요.
### 모델 구성
`model_config`는 추론에 사용할 모델을 구성합니다. 지원되는 구성은 다음과 같습니다.

| 파라미터 | 설명 | 예시 | 옵션 |
| --- | --- | --- | --- |
| `model_id` | 사용할 Gemini 모델의 ID | `"gemini-2.5-flash"` | [사용 가능한 모델](#available-models) |
| `params` | 모델별 파라미터 | `{"temperature": 0.7, "maxOutputTokens": 2048}` | [파라미터 레퍼런스](#model-parameters) |
### 모델 파라미터

지원되는 파라미터의 전체 목록은 [Gemini API 문서](https://ai.google.dev/api/generate-content#generationconfig)를 참고하세요.
| 파라미터 | 설명 | 타입 |
| --- | --- | --- |
| `temperature` | 응답의 무작위성을 제어합니다 | `float` |
| `max_output_tokens` | 생성할 최대 토큰 수 | `int` |
| `top_p` | 핵 샘플링(nucleus sampling) 파라미터 | `float` |
| `top_k` | Top-k 샘플링 파라미터 | `int` |
| `candidate_count` | 응답 후보의 개수 | `int` |
| `stop_sequences` | 커스텀 중지 시퀀스 | `list[str]` |

**예시:**

```python
params = {
    "temperature": 0.8,
    "max_output_tokens": 4096,
    "top_p": 0.95,
    "top_k": 40,
    "candidate_count": 1,
    "stop_sequences": ['STOP!']
}
```

### 사용 가능한 모델

지원되는 모델의 전체 목록은 [Gemini API 문서](https://ai.google.dev/gemini-api/docs/models)를 참고하세요.

**주요 모델:**

-   `gemini-2.5-pro` - 복잡한 추론과 사고(thinking)를 위한 가장 고급 모델
-   `gemini-2.5-flash` - 성능과 비용의 균형이 가장 좋은 모델
-   `gemini-2.5-flash-lite` - 가장 비용 효율적인 옵션
-   `gemini-2.0-flash` - 속도가 개선된 차세대 기능
-   `gemini-2.0-flash-lite` - 2.0의 비용 최적화 버전

### 내장 도구
Google의 내장 도구(Google Search, Code Execution, URL Context)는 `gemini_tools` 구성 옵션으로 전달할 수 있습니다. 이 도구들은 에이전트에 등록된 함수 도구와 함께 추가됩니다.

```python
from google import genai
from strands import Agent
from strands.models.gemini import GeminiModel

model = GeminiModel(
    client_args={"api_key": "<KEY>"},
    model_id="gemini-2.5-flash",
    gemini_tools=[
        genai.types.Tool(google_search=genai.types.GoogleSearch()),
    ],
)

agent = Agent(model=model)
response = agent("What are the latest AI news today?")
print(response)
```

사용 가능한 내장 도구는 [Gemini 도구 문서](https://ai.google.dev/gemini-api/docs/tools)를 참고하세요.

## 문제 해결

### 모듈을 찾을 수 없음
`ModuleNotFoundError: No module named 'google.genai'` 오류가 발생하면 `google-genai` 의존성이 환경에 제대로 설치되지 않았다는 뜻입니다. 해결하려면 `pip install 'strands-agents[gemini]'`를 실행하세요.
### API 키 문제

Google AI API 키가 `client_args`를 통해, 또는 `GOOGLE_API_KEY` / `GEMINI_API_KEY` 환경 변수로 올바르게 설정되어 있는지 확인하세요. API 키는 [Google AI Studio](https://aistudio.google.com/app/apikey)에서 발급받을 수 있습니다.

### 속도 제한 및 안전성 문제

Gemini 프로바이더는 여러 유형의 오류를 자동으로 처리합니다.

-   **안전성/콘텐츠 정책**: 안전성 문제로 콘텐츠가 차단되면 모델이 안전성 메시지를 반환합니다
-   **속도 제한(Rate Limiting)**: 할당량 한도를 초과하면 `ModelThrottledException`이 발생합니다
-   **서버 오류**: 일시적인 서버 문제는 적절한 오류 메시지로 처리됩니다
```python
from strands.types.exceptions import ModelThrottledException

try:
    response = agent("Your query here")
except ModelThrottledException as e:
    print(f"Rate limit exceeded: {e}")
    # Implement backoff strategy
```
## 고급 기능

### 구조화된 출력(Structured Output)

Gemini 모델은 네이티브 JSON 스키마 기능을 통해 구조화된 출력을 지원합니다. 에이전트에 스키마를 전달하면 Strands가 이를 Gemini의 JSON 스키마 형식으로 변환하고 응답을 검증합니다.
Pydantic 모델을 정의하고 [`agent.structured_output()`](https://strandsagents.com/docs/api/python/strands.agent.agent#Agent.structured_output)에 전달합니다.

```python
from pydantic import BaseModel, Field
from strands import Agent
from strands.models.gemini import GeminiModel

class MovieReview(BaseModel):
    """Analyze a movie review."""
    title: str = Field(description="Movie title")
    rating: int = Field(description="Rating from 1-10", ge=1, le=10)
    genre: str = Field(description="Primary genre")
    sentiment: str = Field(description="Overall sentiment: positive, negative, or neutral")
    summary: str = Field(description="Brief summary of the review")

model = GeminiModel(
    client_args={"api_key": "<KEY>"},
    model_id="gemini-2.5-flash",
    params={
        "temperature": 0.3,
        "max_output_tokens": 1024,
        "top_p": 0.85
    }
)

agent = Agent(model=model)

result = agent.structured_output(
    MovieReview,
    """
    Just watched "The Matrix" - what an incredible sci-fi masterpiece!
    The groundbreaking visual effects and philosophical themes make this
    a must-watch. Keanu Reeves delivers a solid performance. 9/10!
    """
)

print(f"Movie: {result.title}")
print(f"Rating: {result.rating}/10")
print(f"Genre: {result.genre}")
print(f"Sentiment: {result.sentiment}")
```

스키마 패턴, 오류 처리, 호출별 재정의에 대해서는 [구조화된 출력](../agents/structured-output.md)을 참고하세요.

### 커스텀 클라이언트

Strands Agents가 직접 사용하도록 자체 Gemini 클라이언트를 GeminiModel에 전달할 수 있습니다. 클라이언트의 수명 주기(예: 닫기)는 사용자가 직접 관리해야 합니다.
```python
from google import genai
from strands import Agent
from strands.models.gemini import GeminiModel
from strands.vended_tools import notebook

client = genai.Client(api_key="<KEY>")

model = GeminiModel(
    client=client,
    # **model_config
    model_id="gemini-2.5-flash",
    params={
        # some sample model parameters
        "temperature": 0.7,
        "max_output_tokens": 2048,
        "top_p": 0.9,
        "top_k": 40
    }
)

agent = Agent(model=model, tools=[notebook])
response = agent('Create a notebook named "ideas" and add three project ideas.')
print(response)
```
### 멀티모달 기능

Gemini 모델은 텍스트, 이미지, 문서, 비디오 입력을 지원하므로 멀티모달 애플리케이션에 적합합니다.

#### 이미지 입력
```python
from strands import Agent
from strands.models.gemini import GeminiModel

model = GeminiModel(
    client_args={"api_key": "<KEY>"},
    model_id="gemini-2.5-flash",
    params={
        "temperature": 0.5,
        "max_output_tokens": 2048,
        "top_p": 0.9
    }
)

agent = Agent(model=model)

# Process image with text
response = agent([
    {
        "role": "user",
        "content": [
            {"text": "What do you see in this image?"},
            {"image": {"format": "png", "source": {"bytes": image_bytes}}}
        ]
    }
])
```
#### 문서 입력
```python
response = agent([
    {
        "role": "user",
        "content": [
            {"text": "Summarize this document"},
            {"document": {"format": "pdf", "source": {"bytes": document_bytes}}}
        ]
    }
])
```
#### 비디오 입력
```python
response = agent([
    {
        "role": "user",
        "content": [
            {"text": "Describe what happens in this video"},
            {"video": {"format": "mp4", "source": {"bytes": video_bytes}}}
        ]
    }
])
```
**지원되는 형식:**

-   **이미지**: PNG, JPEG, GIF, WebP (MIME 타입으로 자동 감지)
-   **문서**: PDF 및 기타 바이너리 형식 (MIME 타입으로 자동 감지)
-   **비디오**: MP4 및 기타 비디오 형식 (MIME 타입으로 자동 감지)

### 토큰 카운팅

토큰 카운팅은 컨텍스트 관리 전략이 각 모델 호출 전에 입력 토큰을 추정하는 데 사용됩니다.
Google 프로바이더는 메시지 콘텐츠에 대해 네이티브 `models.count_tokens()` API를 사용할 수 있습니다. 다만 Gemini API는 시스템 지침과 도구 사양의 토큰 카운팅을 네이티브로 지원하지 않습니다. 이 항목들은 문자 기반 휴리스틱(텍스트는 문자 수 ÷ 4, JSON은 문자 수 ÷ 2)으로 별도로 추정됩니다.

다음과 같이 네이티브 토큰 카운팅을 활성화할 수 있습니다.

```python
model = GeminiModel(
    model_id="gemini-2.5-flash",
    use_native_token_count=True,
)
```

## 참고 자료

-   [Python API](https://strandsagents.com/docs/api/python/strands.models.model)
-   [Google Gemini](https://ai.google.dev/api)
-   [Google GenAI SDK 문서](https://googleapis.github.io/python-genai/)
-   [Google AI Studio](https://aistudio.google.com/)
-   [@google/genai TypeScript SDK](https://github.com/googleapis/js-genai)

## 관련 페이지

- [Vercel](https://strandsagents.com/docs/user-guide/sdk/model-providers/vercel/) (공유 태그 1개)
- [OpenAI](openai.md) (공유 태그 1개)
- [Writer](writer.md) (공유 태그 1개)
- [멀티모달 정확성 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/multimodal_correctness_evaluator/) (공유 태그 1개)
- [멀티모달 충실성 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/multimodal_faithfulness_evaluator/) (공유 태그 1개)
- [멀티모달 지시 따르기 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/multimodal_instruction_following_evaluator/) (공유 태그 1개)
- [멀티모달 출력 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/multimodal_output_evaluator/) (공유 태그 1개)
- [멀티모달 전반적 품질 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/multimodal_overall_quality_evaluator/) (공유 태그 1개)
- [Amazon Nova](amazon-nova.md) (공유 태그 1개)
- [Amazon Bedrock](amazon-bedrock.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/gemini.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/gemini.py)

