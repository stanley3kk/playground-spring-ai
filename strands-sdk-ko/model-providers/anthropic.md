> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/anthropic/

# Anthropic

[Anthropic](https://docs.anthropic.com/en/home)은 AI 안전성 및 연구 기업이며 Claude 모델 제품군을 만든 회사입니다. Strands Agents SDK는 Anthropic 프로바이더를 구현하고 있어, Claude 모델을 직접 사용해 에이전트를 실행할 수 있습니다.

## 설치

Anthropic은 Strands Agents에서 선택적 의존성(optional dependency)으로 구성되어 있습니다. 설치하려면 다음을 실행합니다.
```bash
pip install 'strands-agents[anthropic]'
```
## 사용법

의존성을 설치한 후 다음과 같이 Strands Agents의 Anthropic 프로바이더를 가져와 초기화할 수 있습니다.
```python
from strands import Agent
from strands.models.anthropic import AnthropicModel
from strands.vended_tools import notebook

model = AnthropicModel(
    client_args={
        "api_key": "<KEY>",
    },
    # **model_config
    max_tokens=1028,
    model_id="claude-sonnet-5",
    params={
        "temperature": 0.7,
    }
)

agent = Agent(model=model, tools=[notebook])
response = agent('Create a notebook named "ideas" and add three project ideas.')
print(response)
```
## 설정

### 클라이언트 설정
`client_args`는 내부적으로 사용하는 Anthropic 클라이언트를 설정합니다. 사용 가능한 인자의 전체 목록은 [Anthropic Python SDK 문서](https://platform.claude.com/docs/en/api/sdks/python)를 참고하세요.
### 모델 설정
`model_config`는 추론에 사용할 모델을 설정합니다. 지원되는 설정은 다음과 같습니다.

| 매개변수 | 설명 | 예시 | 옵션 |
| --- | --- | --- | --- |
| `max_tokens` | 중단하기 전에 생성할 최대 토큰 수 | `1028` | [참고](https://platform.claude.com/docs/en/api/messages/create#create.max_tokens) |
| `model_id` | 사용할 모델의 ID | `claude-sonnet-5` | [참고](https://platform.claude.com/docs/en/api/messages/create#create.model) |
| `params` | 그대로 전달되는 추가 매개변수 | `{"metadata": {"user_id": "u1"}}` | [참고](https://platform.claude.com/docs/en/api/messages/create) |
| `anthropic_tools` | [내장 도구](#built-in-tools). 에이전트의 함수 도구 뒤에 추가됩니다 | `[{"type": "web_search_20260318", "name": "web_search"}]` | [참고](https://platform.claude.com/docs/en/docs/agents-and-tools/tool-use/overview) |
| `cache_config` | 시스템 프롬프트와 대화에 [프롬프트 캐싱](#prompt-caching)을 활성화합니다 | `CacheConfig(ttl="1h")` | [참고](https://docs.claude.com/en/docs/build-with-claude/prompt-caching) |
| `cache_tools` | 도구 정의를 캐싱합니다(지원 중단됨, `tools_ttl`을 지정한 `cache_config`를 사용하세요) | `"default"` 또는 `CacheToolsConfig(ttl="1h")` | [참고](https://docs.claude.com/en/docs/build-with-claude/prompt-caching) |
## 문제 해결
### 모듈을 찾을 수 없음

`ModuleNotFoundError: No module named 'anthropic'` 오류가 발생한다면 환경에 `anthropic` 의존성이 설치되어 있지 않다는 뜻입니다. 해결하려면 `pip install 'strands-agents[anthropic]'`를 실행하세요.

### 씽킹 블록이 다른 대화에 바인딩되어 있음

Anthropic API가 다음과 같은 400 오류로 요청을 거부하는 경우입니다.

> The block is bound to a different conversation.

이 경우 프로바이더는 요청을 한 번 재시도하며 다음과 같은 경고를 로그로 남깁니다.

```plaintext
model_id=<...> | history edit invalidated replayed thinking blocks, retrying with drop_block
```

씽킹(thinking)을 보존하는 Claude 모델은 각 씽킹 블록을 그 앞에 있던 대화에 바인딩합니다. [컨텍스트 관리](../context-management.md)나 대화 매니저로 메시지를 요약하거나 제거하거나, 세션(session)을 복원하거나, 훅(hook)에서 메시지를 편집하면 앞선 대화가 바뀌므로, 대화 기록에 남아 있는 씽킹 블록이 더 이상 그 대화와 일치하지 않게 됩니다. 이 바인딩을 강제하는 계정(2026년 8월 31일 이후에 생성된 계정의 기본값)은 다음 요청을 거부합니다.

재시도 시에는 `thinking.block_binding` 요청 필드의 `prefix_mismatch_behavior`를 `drop_block`으로 설정하고, `anthropic-beta` 헤더에 `thinking-binding-controls-2026-08-01` 베타를 추가합니다. 그러면 Claude는 요청을 거부하는 대신 오래된 씽킹 블록을 건너뜁니다. 오래된 블록은 대화 기록에 그대로 남아 있으므로, 프로바이더는 모델 인스턴스가 폐기될 때까지 해당 모델 ID에 대해 계속 `drop_block`을 전송합니다. 첫 거부가 발생하기 전의 요청은 변경 없이 전송됩니다.

-   **씽킹이 설정되어 있어야 합니다.** 재시도는 `params`에 `thinking`이 설정된 경우에만 적용됩니다. 그 밖의 오류, 그리고 씽킹 설정이 없을 때 발생한 이 오류는 그대로 발생합니다.
-   **사용자가 설정한 `block_binding`이 우선합니다.** 씽킹 설정에 이미 `block_binding`이 있으면 프로바이더는 이를 작성된 그대로 전송하며 재시도하지 않습니다. 동작을 미리 선택하거나 오류가 그대로 발생하게 하려면 직접 설정하세요.
-   **기존 베타는 유지됩니다.** 이 베타는 모델이 이미 전송하는 베타 목록에 추가됩니다. 베타 목록은 `extra_headers`에서 가져오며, 설정되어 있지 않으면 클라이언트의 `anthropic-beta` 기본 헤더에서 가져옵니다. 미리 설정된 클라이언트는 기본 헤더를 노출하지 않으므로, 베타는 `extra_headers`로 설정하세요.
-   **블록을 버리면 비용이 발생합니다.** Claude는 버려진 블록에 담긴 추론을 잃고, 프롬프트 캐시가 편집된 메시지에서부터 다시 시작되며, 응답에서 더 많은 출력 토큰을 사용할 수 있습니다.
-   **일부 모델은 적응형 씽킹(adaptive thinking)이 필요합니다.** Claude Sonnet 5.5와 Claude Haiku 5.5는 `"type": "adaptive"`일 때만 `drop_block`을 허용합니다. 다른 씽킹 타입에서는 재시도가 실패하고 그 오류가 그대로 발생합니다.

## 고급 기능

### 사용자 정의 클라이언트

미리 설정된 Anthropic 클라이언트를 `AnthropicModel`에 직접 전달할 수 있습니다. 클라이언트의 수명 주기 관리는 사용자의 책임입니다.
Python SDK는 현재 미리 설정된 클라이언트를 전달하는 것을 지원하지 않습니다. 초기화 시 `client_args`로 클라이언트를 설정하세요.
### 구조화된 출력(Structured Output)

Anthropic 모델은 도구 사용(tool use)을 통해 구조화된 출력을 지원합니다. 에이전트에 스키마를 전달하면 Strands가 그 스키마로 도구를 생성하고, 모델이 이 도구를 호출해 검증된 타입 안전 데이터를 반환합니다.
Pydantic 모델을 정의하고 [`agent.structured_output()`](https://strandsagents.com/docs/api/python/strands.agent.agent#Agent.structured_output)에 전달합니다.

```python
from pydantic import BaseModel, Field
from strands import Agent
from strands.models.anthropic import AnthropicModel

class MovieReview(BaseModel):
    """Analyze a movie review."""
    title: str = Field(description="Movie title")
    rating: int = Field(description="Rating from 1-10", ge=1, le=10)
    genre: str = Field(description="Primary genre")
    sentiment: str = Field(description="Overall sentiment: positive, negative, or neutral")
    summary: str = Field(description="Brief summary of the review")

model = AnthropicModel(
    client_args={"api_key": "<KEY>"},
    max_tokens=1028,
    model_id="claude-sonnet-5",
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

### 내장 도구(Built-in Tools)
Anthropic의 내장 서버 측 도구(웹 검색, 웹 가져오기, 코드 실행)는 `anthropic_tools` 설정 옵션으로 전달할 수 있습니다. 이 도구들은 에이전트에 등록된 함수 도구와 함께 추가됩니다.

```python
from strands import Agent
from strands.models.anthropic import AnthropicModel

model = AnthropicModel(
    client_args={"api_key": "<KEY>"},
    model_id="claude-sonnet-4-6",
    max_tokens=1028,
    anthropic_tools=[{"type": "web_search_20260318", "name": "web_search", "max_uses": 5}],
)

agent = Agent(model=model)
response = agent("What are the latest AI news today?")
print(response)
```

Claude가 도구를 직접 호출하는 경우(`allowed_callers: ["direct"]`), 웹 검색 결과는 응답 텍스트의 인용(citation)으로 제공됩니다. `web_search_20260318`의 기본값은 동적 필터링(dynamic filtering)으로, 검색을 코드 실행 안에서 수행하며 인용을 반환하지 않습니다. 사용 가능한 내장 도구와 버전이 지정된 `type` 문자열은 [Anthropic 도구 사용 문서](https://platform.claude.com/docs/en/docs/agents-and-tools/tool-use/overview)를 참고하세요.

제한 사항:

-   원시 서버 도구 블록(검색 결과, 가져온 페이지, 코드 출력)은 대화 기록에 보관되지 않습니다. 따라서 이후 턴에서 모델은 이를 다시 참조할 수 없으며, 필요하면 도구를 다시 호출합니다.
-   Anthropic이 오래 걸리는 서버 도구 턴을 일시 중지하면, 모델 프로바이더는 응답이 에이전트 루프(agent loop)에 도달하기 전에 요청당 최대 10번까지 자동으로 재개합니다. 그 후에도 턴이 여전히 일시 중지된 상태이면 프로바이더가 오류를 발생시킵니다.
-   특정 도구 호출이 강제되는 경우(`tool_choice`가 `any` 또는 `tool`)에는 서버 도구가 전송되지 않으며, 강제로 수행되는 구조화된 출력 재시도도 여기에 포함됩니다. 모델은 자유롭게 선택할 수 있는 턴에서만 서버 도구를 사용할 수 있습니다.
-   서버 도구 호출은 Anthropic이 별도로 과금하며 Strands의 사용량 메트릭에 포함되지 않습니다.

### 프롬프트 캐싱(Prompt Caching)

[프롬프트 캐싱](https://docs.claude.com/en/docs/build-with-claude/prompt-caching)을 사용하면 Claude가 호출할 때마다 프롬프트를 다시 처리하는 대신, 이미 처리된 프롬프트의 앞부분(prefix)을 재사용할 수 있습니다. 동작 원리, 비용 모델, 캐시 메트릭은 [Amazon Bedrock](amazon-bedrock-prompt-caching.md)과 같으며, 이 섹션에서는 여기서 다른 점을 다룹니다.

캐싱은 기본적으로 꺼져 있습니다. `cache_config`를 설정하면 시스템 프롬프트를 캐싱하고 마지막 사용자 메시지에 캐시 포인트를 추가해 그 앞의 모든 내용을 캐싱합니다.
```python
from strands import Agent
from strands.models.anthropic import AnthropicModel
from strands.models import CacheConfig

model = AnthropicModel(
    model_id="claude-sonnet-5",
    max_tokens=1028,
    cache_config=CacheConfig(ttl="1h", tools_ttl="1h"),
)

agent = Agent(model=model)
result = agent("Summarize the attached report.")
print(result.metrics.accumulated_usage)

# Typical output:
# {'inputTokens': 12, ..., 'cacheReadInputTokens': 2505}
```
캐시 활동은 Bedrock과 같은 필드로 사용량 메트릭에 보고됩니다. [캐시 메트릭](amazon-bedrock-prompt-caching.md#cache-metrics)을 참고하세요.

#### 캐싱할 대상 선택
`cache_config`는 시스템 프롬프트와 대화를 캐싱합니다. 시스템 프롬프트를 캐싱하지 않으려면 `system_prompt_ttl=False`로 설정하고, 시스템 프롬프트에 별도의 유지 시간을 지정하려면 TTL 문자열(`system_prompt_ttl="1h"`)을 사용합니다. 도구 정의도 캐싱하려면 같은 `cache_config`에 `tools_ttl`을 추가합니다. TTL 문자열은 유지 시간을 지정하고, `True`는 프로바이더 기본값을 사용합니다. 모델 수준의 `cache_tools` 매개변수(와 `CacheToolsConfig`)는 `tools_ttl`로 대체되어 지원이 중단되었습니다. 아직 동작하며, `tools_ttl`과 달리 `cache_config` 없이도 단독으로 도구 정의를 캐싱합니다. `cache_tools`에 일반 문자열(`"default"`)을 전달하면 캐싱을 켜기만 하며, 그 값은 TTL이 아닙니다.

`strategy`는 이 프로바이더에서 무시됩니다.

#### 캐시 포인트 직접 배치하기

배치 방식은 [Amazon Bedrock](amazon-bedrock-prompt-caching.md#messages-caching)과 같습니다. 마지막 사용자 메시지에 직접 넣은 캐시 포인트는 넣은 위치 그대로 유지되고, 해당 메시지에 대한 자동 배치는 중단되며, 이전 메시지에 있는 포인트는 제거됩니다. 호출할 때마다 다시 만들어지는 콘텐츠 *앞*에 포인트를 배치하세요. 그렇지 않으면 포인트가 캐싱된 앞부분 안에 들어가게 되어, 모든 요청이 아무도 읽지 않는 항목을 계속 기록하게 됩니다.

이 API에만 해당하는 제약이 두 가지 있습니다.

-   **일부 블록 타입만 캐시 포인트를 받을 수 있습니다.** 텍스트, 이미지, 도구 사용, 도구 결과, 문서 블록은 가능하지만 추론(reasoning) 블록은 불가능합니다. 추론 블록만 있거나 그 앞에 위치 기반으로 참조되는 미디어 블록이 있는 경우의 포인트는 적용할 수 없으므로, 대신 자동 배치가 적용됩니다.
-   **요청당 캐시 포인트는 최대 4개입니다.** 도구 정의, 시스템 프롬프트, 메시지가 이 한도를 공유합니다. 자동 배치는 캐싱하는 부분마다 하나씩 사용하므로, 직접 배치한 포인트 여러 개를 함께 쓰면 한도를 초과해 API가 요청을 거부할 수 있습니다.

프롬프트가 모델의 최소 캐싱 가능 길이보다 짧으면 캐싱되지 않습니다. 두 캐시 메트릭이 모두 0으로 유지된다면 이것이 원인일 가능성이 큽니다. 모델별 임계값은 [캐시 제한 사항](https://docs.claude.com/en/docs/build-with-claude/prompt-caching#cache-limitations)을 참고하세요.

### 토큰 카운팅(Token Counting)

토큰 카운팅은 컨텍스트 관리 전략이 각 모델 호출 전에 입력 토큰을 추정하는 데 사용됩니다.
Anthropic 프로바이더는 시스템 프롬프트, 메시지, 도구 명세를 포함한 정확한 토큰 수를 제공하는 네이티브 `messages.count_tokens()` API를 사용할 수 있습니다.

다음과 같이 네이티브 토큰 카운팅을 활성화할 수 있습니다.

```python
model = AnthropicModel(
    model_id="claude-sonnet-5",
    use_native_token_count=True,
)
```

비활성화된 경우(또는 API 호출이 실패한 경우)에는 문자 수 기반 휴리스틱으로 추정합니다(텍스트는 문자 수 ÷ 4, JSON은 문자 수 ÷ 2).

## 참고 자료

-   [Python API](https://strandsagents.com/docs/api/python/strands.models.model)
-   [Anthropic](https://platform.claude.com/docs/en/home)

## 관련 페이지

- [결과 캐싱](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/result_caching/) (공유 태그 1개)
- [LiteLLM](litellm.md) (공유 태그 1개)
- [구조화된 출력 반환하기](../agents/structured-output.md) (공유 태그 1개)
- [구조화된 출력 유사도 평가기](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/structured_output_evaluator/) (공유 태그 1개)
- [구조화된 출력](../agents/structured-output-behavior.md) (공유 태그 1개)
- [OpenAI](openai.md) (공유 태그 1개)
- [Writer](writer.md) (공유 태그 1개)
- [Amazon Bedrock](amazon-bedrock.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/anthropic.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/anthropic.py)

