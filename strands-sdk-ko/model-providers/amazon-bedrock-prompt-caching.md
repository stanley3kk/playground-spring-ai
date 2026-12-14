> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/amazon-bedrock-prompt-caching/

# Amazon Bedrock 프롬프트 캐싱

고정된 시스템 프롬프트나 도구(tool) 정의 모음 같은 요청의 정적인 부분을 Amazon Bedrock에 캐시하면, 모델이 호출할 때마다 이를 다시 처리하지 않고 재사용합니다. 이렇게 하면 반복되는 요청에서 토큰 사용량과 지연 시간이 줄어듭니다. 이 페이지에서는 [Amazon Bedrock](amazon-bedrock.md) 프로바이더에서 시스템 프롬프트, 도구, 메시지를 캐싱하는 방법을 다룹니다.

프롬프트 캐싱을 활성화하면 Amazon Bedrock은 **캐시 포인트(cache point)**를 기준으로 캐시를 만듭니다. 캐시 포인트는 캐시할 프롬프트의 연속된 구간을 정의하는 마커입니다. 캐시된 콘텐츠는 요청 간에 변경되지 않아야 하며, 조금이라도 바뀌면 캐시가 무효화됩니다.

프롬프트 캐싱은 Bedrock의 Anthropic Claude 및 Amazon Nova 모델에서 지원됩니다. 모델마다 최소 토큰 요구 사항이 있으며(예: Claude Sonnet은 1,024 토큰, Claude Haiku는 4,096 토큰), 캐시된 콘텐츠는 5분 동안 사용되지 않으면 만료됩니다. 캐시 쓰기는 일반 입력 토큰보다 비용이 더 들지만 캐시 읽기는 비용이 훨씬 적습니다. 모델별 요금은 [Amazon Bedrock 요금](https://aws.amazon.com/bedrock/pricing/)을 참고하십시오.

지원되는 모델, 토큰 요구 사항, 캐시 필드 지원에 대한 자세한 내용은 [Amazon Bedrock 프롬프트 캐싱 문서](https://docs.aws.amazon.com/bedrock/latest/userguide/prompt-caching.html#prompt-caching-models)를 참고하십시오.

## 시스템 프롬프트 캐싱

여러 요청에서 변하지 않는 시스템 프롬프트를 캐시합니다. 시스템 프롬프트에 변수, 타임스탬프, 동적 콘텐츠가 없고, 사용하는 모델의 최소 캐시 가능 토큰 임계값을 넘으며, 같은 시스템 프롬프트로 여러 번 요청하는 경우에 유용합니다.

`cache_config`를 `auto`(또는 `anthropic`) 전략으로 설정하면 Strands는 시스템 프롬프트를 **기본적으로** 캐시합니다. 모든 요청에서 시스템 프롬프트 끝에 캐시 포인트를 추가하므로, 동일한 정적 시스템 접두사를 가진 반복 호출(같은 시스템 프롬프트를 공유하는 새 에이전트 포함)은 캐시에서 읽습니다. 요청마다 바뀌는 시스템 프롬프트는 캐시 읽기가 전혀 발생하지 않으므로, 추가되는 캐시 쓰기는 상쇄되는 절감 없이 작은 추가 비용만 발생시킵니다. 시스템 프롬프트가 동적이라면 `system_prompt_ttl=False`로 설정하여 이를 해제하십시오. 이 설정은 자동으로 삽입되는 시스템 캐시 포인트만 끄며, 도구 및 메시지 캐싱에는 영향을 주지 않습니다. 시스템 프롬프트의 어느 위치든 직접 둔 캐시 포인트는 그대로 존중되며, 두 번째 포인트는 추가되지 않습니다.

자동 삽입되는 시스템 캐시 포인트는 설정한 TTL을 상속하므로, `ttl` 하나만 설정하면 요청의 모든 캐시 포인트가 같은 유지 시간을 갖습니다. Bedrock은 도구 정의, 시스템 프롬프트, 메시지에 걸쳐 TTL이 감소하지 않는(non-increasing) 순서일 것을 요구하며, 더 짧은 TTL 뒤에 더 긴 TTL이 오는 요청은 거부합니다.

아래 예제는 세밀한 제어를 위해 캐시 포인트를 직접 배치합니다. `cache_config`를 사용하면 그럴 필요 없이 포인트가 자동으로 추가됩니다.
```python
from strands import Agent
from strands.types.content import SystemContentBlock

system_content = [
    SystemContentBlock(
        text="You are a helpful assistant..." * 1600  # Must exceed minimum tokens
    ),
    SystemContentBlock(cachePoint={"type": "default"})
]

# Create an agent with SystemContentBlock array
agent = Agent(system_prompt=system_content)

# First request will cache the system prompt
response1 = agent("Tell me about Python")
print(f"Cache write tokens: {response1.metrics.accumulated_usage.get('cacheWriteInputTokens')}")
print(f"Cache read tokens: {response1.metrics.accumulated_usage.get('cacheReadInputTokens')}")

# Second request will reuse the cached system prompt
response2 = agent("Tell me about JavaScript")
print(f"Cache write tokens: {response2.metrics.accumulated_usage.get('cacheWriteInputTokens')}")
print(f"Cache read tokens: {response2.metrics.accumulated_usage.get('cacheReadInputTokens')}")
```
## 도구 캐싱

도구 캐싱을 사용하면 캐시된 도구 정의를 여러 요청에서 재사용할 수 있습니다.
Python에서는 `CacheConfig(tools_ttl=...)`로 도구 정의를 캐시합니다. `True`를 전달하면 프로바이더 기본 TTL로 캐시하고, `"1h"` 같은 TTL 문자열을 전달하면 유지 시간을 지정합니다. 모델 수준의 `cache_tools` 파라미터는 `tools_ttl`로 대체되어 더 이상 권장되지 않지만, 기존 설정에서는 여전히 동작합니다.

```python
from strands import Agent, tool
from strands.models import BedrockModel, CacheConfig
from strands.vended_tools import notebook

# Cache the tool definitions with CacheConfig(tools_ttl=...)
bedrock_model = BedrockModel(
    model_id="global.anthropic.claude-sonnet-5",
    cache_config=CacheConfig(tools_ttl=True)
)

# Create an agent with the model and tools
agent = Agent(
    model=bedrock_model,
    tools=[notebook]
)
# First request will cache the tools
response1 = agent('Create a notebook named "ideas" and add three project ideas.')
print(f"Cache write tokens: {response1.metrics.accumulated_usage.get('cacheWriteInputTokens')}")
print(f"Cache read tokens: {response1.metrics.accumulated_usage.get('cacheReadInputTokens')}")

# Second request will reuse the cached tools
response2 = agent('Add two more ideas to the "ideas" notebook.')
print(f"Cache write tokens: {response2.metrics.accumulated_usage.get('cacheWriteInputTokens')}")
print(f"Cache read tokens: {response2.metrics.accumulated_usage.get('cacheReadInputTokens')}")
```

## 메시지 캐싱

메시지 캐싱을 사용하면 캐시된 대화 컨텍스트를 여러 요청에서 재사용할 수 있습니다. 기본적으로 메시지 캐싱은 활성화되어 있지 않습니다. 활성화하려면 에이전트 워크플로에서 캐시를 자동으로 관리하는 옵션 A, 또는 캐시 배치를 직접 제어하는 옵션 B를 선택하십시오.

두 옵션은 함께 사용할 수 있습니다. 자동 배치를 활성화한 상태에서 마지막 사용자 메시지에 직접 캐시 포인트를 두면, 그 포인트는 둔 위치 그대로 유지되고 해당 메시지에 대한 자동 배치는 중단됩니다. 이전 메시지에 있는 캐시 포인트는 제거되므로 턴마다 하나씩 누적되지 않습니다.

캐시 포인트는 검색된 컨텍스트나 타임스탬프처럼 호출마다 바뀌는 콘텐츠 *앞*에 두십시오. 그 콘텐츠 뒤에 캐시 포인트를 두면 해당 콘텐츠가 캐시된 접두사 안에 들어가므로, 모든 요청이 새 항목을 쓰기만 하고 읽는 경우는 없게 됩니다. 또한 Bedrock은 포인트 앞에 캐시할 내용이 있어야 하므로, 메시지의 첫 번째 블록에 있는 포인트는 제거됩니다.

**옵션 A: 자동 캐시 전략 (Claude 모델 전용)**

멀티턴 대화가 있는 에이전트 워크플로에서 캐시 포인트를 자동으로 관리하도록 활성화합니다. SDK는 수동 관리 없이도 캐시 적중을 극대화하도록 마지막 사용자 메시지 끝에 캐시 포인트를 자동으로 배치합니다. 같은 `cache_config`는 시스템 프롬프트도 기본적으로 캐시하므로([시스템 프롬프트 캐싱](#system-prompt-caching) 참고), 멀티턴 대화는 정적인 시스템 접두사와 누적된 대화 컨텍스트를 모두 재사용합니다.
```python
from strands import Agent, tool
from strands.models import BedrockModel, CacheConfig

@tool
def web_search(query: str) -> str:
    """Search the web for information."""
    return f"""
    Search results for '{query}':
    1. Comprehensive Guide - [Long article with detailed explanations...]
    2. Research Paper - [Detailed findings and methodology...]
    3. Stack Overflow - [Multiple answers and code snippets...]
    """

model = BedrockModel(
    model_id="global.anthropic.claude-sonnet-5",
    cache_config=CacheConfig(strategy="auto")
)
agent = Agent(model=model, tools=[web_search])

# Agent call with tool uses - cache write and read occur as context accumulates
response1 = agent("Search for Python async patterns, then compare with error handling")
print(f"Cache write tokens: {response1.metrics.accumulated_usage.get('cacheWriteInputTokens')}")
print(f"Cache read tokens: {response1.metrics.accumulated_usage.get('cacheReadInputTokens')}")

# Follow-up reuses cached context from previous conversation
response2 = agent("Summarize the key differences")
print(f"Cache write tokens: {response2.metrics.accumulated_usage.get('cacheWriteInputTokens')}")
print(f"Cache read tokens: {response2.metrics.accumulated_usage.get('cacheReadInputTokens')}")
```
> **참고**: 요약이나 이전 메시지 편집처럼 과거 대화 컨텍스트를 의도적으로 수정하면 캐시 미스가 발생합니다.

**옵션 B: 수동 캐시 포인트**

워크로드 특성에 맞춰 캐시 배치를 세밀하게 제어해야 할 때는, 대화 내 특정 위치에 캐시 포인트를 명시적으로 배치합니다. 반복되는 쿼리 패턴이 있는 정적인 사용 사례에서 특정 지점까지만 캐시하고 싶을 때 유용합니다. 수동 캐시 제어를 사용하는 에이전트 루프나 멀티턴 대화에서는 [훅(Hooks)](https://strandsagents.com/latest/documentation/docs/api-reference/python/hooks/events/)을 사용하여 특정 이벤트에 따라 캐시 포인트를 동적으로 제어하십시오.
```python
from strands import Agent

messages = [
    {
        "role": "user",
        "content": [
            {"text": """Here is a technical document:
            [Long document content with multiple sections covering architecture,
            implementation details, code examples, and best practices spanning
            over 1000 tokens...]"""},
            {"cachePoint": {"type": "default"}}  # Cache only up to this point
        ]
    }
]

agent = Agent(messages=messages)

# First request writes the document to cache
response1 = agent("Summarize the key points from the document")
print(f"Cache write tokens: {response1.metrics.accumulated_usage.get('cacheWriteInputTokens')}")
print(f"Cache read tokens: {response1.metrics.accumulated_usage.get('cacheReadInputTokens')}")

# Subsequent requests read the cached document
response2 = agent("What are the implementation recommendations?")
print(f"Cache write tokens: {response2.metrics.accumulated_usage.get('cacheWriteInputTokens')}")
print(f"Cache read tokens: {response2.metrics.accumulated_usage.get('cacheReadInputTokens')}")
```
## 캐시 메트릭

프롬프트 캐싱을 사용하면 Amazon Bedrock이 캐시 성능을 모니터링할 수 있는 캐시 통계를 제공합니다.

-   `CacheWriteInputTokens`: 캐시에 기록된 입력 토큰 수 (새로운 콘텐츠의 첫 요청에서 발생)
-   `CacheReadInputTokens`: 캐시에서 읽은 입력 토큰 수 (캐시된 콘텐츠가 있는 이후 요청에서 발생)

Strands는 이 메트릭을 자동으로 수집하여 다음과 같이 제공합니다.
캐시 통계는 `AgentResult.metrics.accumulated_usage`에 자동으로 포함됩니다.

```python
from strands import Agent

agent = Agent()
response = agent("Hello!")

# Access cache metrics
cache_write = response.metrics.accumulated_usage.get('cacheWriteInputTokens', 0)
cache_read = response.metrics.accumulated_usage.get('cacheReadInputTokens', 0)

print(f"Cache write tokens: {cache_write}")
print(f"Cache read tokens: {cache_read}")
```

텔레메트리가 활성화되어 있으면 캐시 메트릭은 OpenTelemetry 트레이스에도 자동으로 기록됩니다.

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/bedrock.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/bedrock.py)

