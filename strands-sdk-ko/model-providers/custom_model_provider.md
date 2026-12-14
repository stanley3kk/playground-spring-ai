> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/custom_model_provider/

# 커스텀 모델 프로바이더 만들기

Strands Agents가 실행하려는 모델용 프로바이더를 기본 제공하지 않는다면 `Model` 인터페이스를 직접 구현하면 됩니다. 커스텀 모델 프로바이더(model provider)는 어떤 LLM 서비스든 에이전트 루프(agent loop)에 연결하면서, 그 연동 코드를 자신의 코드베이스 안에 비공개로 유지할 수 있게 해 줍니다.

## 모델 프로바이더 아키텍처

모델 서비스를 에이전트 루프에 연결하려면 추상 클래스 `Model`을 확장합니다. 프로바이더는 대화 메시지, 시스템 프롬프트, 도구(tool) 명세를 모델 API에 보낼 요청으로 변환하고, API의 응답을 Strands Agents의 스트리밍 이벤트로 변환합니다.

에이전트 루프는 이 이벤트를 소비하여 응답을 조립하고 요청된 도구를 실행합니다.

## 구현 개요

인터페이스는 두 SDK에서 동일합니다.
`strands.models`의 `Model` 클래스를 확장하고 추상 메서드를 구현합니다.

-   `stream()`: 모델 호출을 처리하고 스트리밍 이벤트를 yield합니다. `StreamEvent` 객체를 yield하는 비동기 제너레이터로 구현합니다.
-   `update_config()`: 모델 설정을 업데이트합니다.
-   `get_config()`: 현재 모델 설정을 반환합니다.
-   `structured_output()`: 스키마로 검증된 응답을 생성합니다. 모델 이벤트를 yield하며 마지막 이벤트에 구조화된 출력(structured output)이 담깁니다.

기본 클래스는 오버라이드할 수 있는 선택적 메서드도 제공합니다.

-   `count_tokens()`: 입력 토큰 수를 추정합니다(기본값은 문자 수 기반 휴리스틱).
-   `estimate_utilization()`: 입력 토큰 수와 `context_window_limit`의 비율을 계산합니다(설정하지 않으면 기본값은 200,000). [사용률 추정](../agents/conversation-management.md#utilization-estimation)을 참고하십시오.

## 커스텀 모델 프로바이더 구현하기

### 1\. 모델 클래스 만들기

코드베이스에 Strands Agents의 `Model` 클래스를 확장하는 새 모듈을 만듭니다.
모델을 호출할 때 사용할 설정을 담는 `ModelConfig` `TypedDict`를 정의합니다.

your\_org/models/custom\_model.py

```python
import logging
import os
from typing import Any, AsyncIterable, Optional, TypedDict
from typing_extensions import Unpack, override

from custom.model import CustomModelClient

from strands.models import Model
from strands.types.content import Messages
from strands.types.streaming import StreamEvent
from strands.types.tools import ToolSpec

logger = logging.getLogger(__name__)

class CustomModel(Model):
    """Your custom model provider implementation."""

    class ModelConfig(TypedDict):
        """
        Configuration your model.

        Attributes:
            model_id: ID of Custom model.
            params: Model parameters (e.g., max_tokens).
        """
        model_id: str
        params: Optional[dict[str, Any]]
        # Add any additional configuration parameters specific to your model

    def __init__(
        self,
        api_key: str,
        *,
        **model_config: Unpack[ModelConfig]
    ) -> None:
        """Initialize provider instance.

        Args:
            api_key: The API key for connecting to your Custom model.
            **model_config: Configuration options for Custom model.
        """
        self.config = CustomModel.ModelConfig(**model_config)
        logger.debug("config=<%s> | initializing", self.config)

        self.client = CustomModelClient(api_key)

    @override
    def update_config(self, **model_config: Unpack[ModelConfig]) -> None:
        """Update the Custom model configuration with the provided arguments.

        Can be invoked by tools to dynamically alter the model state for subsequent invocations by the agent.

        Args:
            **model_config: Configuration overrides.
        """
        self.config.update(model_config)

    @override
    def get_config(self) -> ModelConfig:
        """Get the Custom model configuration.

        Returns:
            The Custom model configuration.
        """
        return self.config
```

### 2\. `stream` 메서드 구현하기

`stream()`은 모든 모델 상호작용의 단일 진입점입니다. 요청을 포맷하고, 모델을 호출하고, 스트리밍으로 돌아오는 응답을 그대로 yield합니다.
`stream` 메서드는 세 가지 매개변수를 받습니다.

-   [`Messages`](https://strandsagents.com/docs/api/python/strands.types.content#Messages): [Role](https://strandsagents.com/docs/api/python/strands.types.content#Role)과 [ContentBlocks](https://strandsagents.com/docs/api/python/strands.types.content#ContentBlock) 목록을 담은 Strands Agents 메시지의 목록입니다.
-   [`list[ToolSpec]`](https://strandsagents.com/docs/api/python/strands.types.tools#ToolSpec): 모델이 사용하기로 결정할 수 있는 도구 명세의 목록입니다.
-   `SystemPrompt`: 모델이 사용자에게 어떻게 답할지 안내하기 위해 모델에 제공하는 시스템 프롬프트 문자열입니다.

```python
    @override
    async def stream(
        self,
        messages: Messages,
        tool_specs: Optional[list[ToolSpec]] = None,
        system_prompt: Optional[str] = None,
        **kwargs: Any
    ) -> AsyncIterable[StreamEvent]:
        """Stream responses from the Custom model.

        Args:
            messages: List of conversation messages
            tool_specs: Optional list of available tools
            system_prompt: Optional system prompt
            **kwargs: Additional keyword arguments for future extensibility

        Returns:
            Iterator of StreamEvent objects
        """
        logger.debug("messages=<%s> tool_specs=<%s> system_prompt=<%s> | formatting request",
                    messages, tool_specs, system_prompt)

        # Format the request for your model API
        request = {
            "messages": messages,
            "tools": tool_specs,
            "system_prompt": system_prompt,
            **self.config,  # Include model configuration
        }

        logger.debug("request=<%s> | invoking model", request)

        # Invoke your model
        try:
            response = await self.client(**request)
        except OverflowException as e:
            raise ContextWindowOverflowException() from e

        logger.debug("response received | processing stream")

        # Process and yield streaming events
        # If your model doesn't return a MessageStart event, create one
        yield {
            "messageStart": {
                "role": "assistant"
            }
        }

        # Process each chunk from your model's response
        async for chunk in response["stream"]:
            # Convert your model's event format to Strands Agents StreamEvent
            if chunk.get("type") == "text_delta":
                yield {
                    "contentBlockDelta": {
                        "delta": {
                            "text": chunk.get("text", "")
                        }
                    }
                }
            elif chunk.get("type") == "message_stop":
                yield {
                    "messageStop": {
                        "stopReason": "end_turn"
                    }
                }

        logger.debug("stream processing complete")
```

더 복잡한 구현에서는 코드를 정리하기 위해 헬퍼 메서드를 만들 수 있습니다.

```python
    def _format_request(
        self,
        messages: Messages,
        tool_specs: Optional[list[ToolSpec]] = None,
        system_prompt: Optional[str] = None
    ) -> dict[str, Any]:
        """Optional helper method to format requests for your model API."""
        return {
            "messages": messages,
            "tools": tool_specs,
            "system_prompt": system_prompt,
            **self.config,
        }

    def _format_chunk(self, event: Any) -> Optional[StreamEvent]:
        """Optional helper method to format your model's response events."""
        if event.get("type") == "text_delta":
            return {
                "contentBlockDelta": {
                    "delta": {
                        "text": event.get("text", "")
                    }
                }
            }
        elif event.get("type") == "message_stop":
            return {
                "messageStop": {
                    "stopReason": "end_turn"
                }
            }
        return None
```

> 참고: `stream`은 반드시 async로 구현해야 합니다. 클라이언트가 비동기 호출을 지원하지 않는다면, 비동기 이벤트 루프가 블로킹되지 않도록 관련 호출을 스레드로 감싸는 방법을 고려할 수 있습니다. 이를 구현하는 예시는 [BedrockModel](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/bedrock.py) 프로바이더 구현을 참고하십시오.

### 3\. StreamEvent 타입 이해하기

커스텀 모델 프로바이더는 모델의 응답 이벤트를 Strands Agents 스트리밍 이벤트 형식으로 변환해야 합니다.
이벤트는 딕셔너리 기반의 [StreamEvent](https://strandsagents.com/docs/api/python/strands.types.streaming#StreamEvent) 형식을 사용합니다.

-   [`messageStart`](https://strandsagents.com/docs/api/python/strands.types.streaming#MessageStartEvent): 스트리밍 응답에서 메시지의 시작을 알리는 이벤트입니다. `role`은 `assistant`여야 합니다

```python
{
    "messageStart": {
        "role": "assistant"
    }
}
```

-   [`contentBlockStart`](https://strandsagents.com/docs/api/python/strands.types.streaming#ContentBlockStartEvent): 콘텐츠 블록의 시작을 알리는 이벤트입니다. 도구 사용 요청의 첫 이벤트라면 `toolUse` 키에 [ContentBlockStartToolUse](https://strandsagents.com/docs/api/python/strands.types.content#ContentBlockStartToolUse) 값을 설정합니다

```python
{
    "contentBlockStart": {
        "start": {
            "name": "someToolName", # Only include name and toolUseId if this is the start of a ToolUseContentBlock
            "toolUseId": "uniqueToolUseId"
        }
    }
}
```

-   [`contentBlockDelta`](https://strandsagents.com/docs/api/python/strands.types.streaming#ContentBlockDeltaEvent): 콘텐츠 블록을 이어가는 이벤트입니다. 이 이벤트는 여러 번 전송될 수 있으며, 각 콘텐츠 조각은 이전에 전송된 콘텐츠 뒤에 추가됩니다.

```python
{
    "contentBlockDelta": {
        "delta": { # Only include one of the following keys in each event
            "text": "Some text", # String response from a model
            "reasoningContent": { # Dictionary representing the reasoning of a model.
                "redactedContent": b"Some encrypted bytes",
                "signature": "verification token",
                "text": "Some reasoning text"
            },
            "toolUse": { # Dictionary representing a toolUse request. This is a partial json string.
                "input": "Partial json serialized response"
            }
        }
    }
}
```

-   [`contentBlockStop`](https://strandsagents.com/docs/api/python/strands.types.streaming#ContentBlockStopEvent): 콘텐츠 블록의 끝을 표시하는 이벤트입니다. 이 이벤트가 전송되면 이전 [ContentBlockStartEvent](https://strandsagents.com/docs/api/python/strands.types.streaming#ContentBlockStartEvent)부터 이 이벤트 사이의 모든 이벤트를 결합하여 [ContentBlock](https://strandsagents.com/docs/api/python/strands.types.content#ContentBlock)을 만들 수 있습니다

```python
{
    "contentBlockStop": {}
}
```

-   [`messageStop`](https://strandsagents.com/docs/api/python/strands.types.streaming#MessageStopEvent): 스트리밍 응답의 끝과 [StopReason](https://strandsagents.com/docs/api/python/strands.types.event_loop#StopReason)을 표시하는 이벤트입니다. 이 이벤트가 반환된 뒤에는 더 이상 콘텐츠 블록 이벤트가 오지 않습니다.

```python
{
    "messageStop": {
        "stopReason": "end_turn"
    }
}
```

-   [`metadata`](https://strandsagents.com/docs/api/python/strands.types.streaming#MetadataEvent): 응답의 메타데이터를 나타내는 이벤트입니다. 입력, 출력, 전체 토큰 수와 요청의 지연 시간이 들어 있습니다.

```python
{
    "metrics": {
        "latencyMs": 123 # Latency of the model request in milliseconds.
    },
    "usage": {
        "inputTokens": 234, # Number of tokens sent in the request to the model.
        "outputTokens": 234, # Number of tokens that the model generated for the request.
        "totalTokens": 468 # Total number of tokens (input + output).
    }
}
```

-   [`redactContent`](https://strandsagents.com/docs/api/python/strands.types.streaming#RedactContentEvent): 사용자의 입력 메시지나 모델이 생성한 응답을 가리는(redact) 데 사용하는 이벤트입니다. 가드레일(guardrail)이 작동했을 때 콘텐츠를 가리는 데 유용합니다.

```python
{
    "redactContent": {
        "redactUserContentMessage": "User input Redacted",
        "redactAssistantContentMessage": "Assistant output Redacted"
    }
}
```

### 4\. 커스텀 모델 프로바이더 사용하기

구현이 끝나면 애플리케이션에서 일반적인 에이전트 호출에 커스텀 모델 프로바이더를 사용할 수 있습니다.
```python
from strands import Agent
from your_org.models.custom_model import CustomModel

# Initialize your custom model provider
custom_model = CustomModel(
    api_key="your-api-key",
    model_id="your-model-id",
    params={
        "max_tokens": 2000,
        "temperature": 0.7,
    },
)

# Create a Strands agent using your model
agent = Agent(model=custom_model)

# Use the agent as usual
response = agent("Hello, how are you today?")
```
## 구현 시 핵심 고려 사항

### 메시지 포맷 변환

Strands Agents는 `role`과 `content` 필드로 구성된 구조화된 메시지 형식을 사용하지만, 모델 API는 다른 형태를 기대할 가능성이 높습니다. 들어오는 방향에서는 Strands Agents의 `Messages`, `ToolSpec`, `SystemPrompt` 타입을 API 형식으로 변환하고, 나가는 방향에서는 API의 스트리밍 응답을 다시 `StreamEvent`로 변환합니다. 두 변환 모두 `stream()` 안에서 수행합니다.

### 도구 지원

모델 API가 도구 호출을 지원한다면, `stream()`에서 도구 명세를 포맷하고, 응답을 처리하는 동안 도구 사용 스트림 이벤트를 내보내며, 메시지 변환 과정에서 도구 호출과 결과를 포맷합니다.

### 오류 처리

API의 실패를 SDK의 예외에 매핑하여 에이전트 루프가 대응할 수 있게 합니다. 컨텍스트 윈도우 초과(`ContextWindowOverflowException` 발생), 연결 오류, 인증 실패, 속도 제한(rate limit), 잘못된 응답을 처리하십시오.

## 관련 페이지

- [Tools](../bidi/tools.md) (공유 태그 1개)
- [Middleware](../agents/middleware.md) (공유 태그 1개)
- [Tool Executors](../tools/executors.md) (공유 태그 1개)
- [Available Sandboxes](../sandbox/available-sandboxes.md) (공유 태그 1개)
- [Building a Custom Sandbox](../sandbox/custom-sandbox.md) (공유 태그 1개)
- [Human in the loop](../agents/interventions/human-in-the-loop.md) (공유 태그 1개)
- [Sandbox](../sandbox.md) (공유 태그 1개)
- [Agents as tools](../multi-agent/agents-as-tools.md) (공유 태그 1개)
- [Hook events](../agents/hooks-events.md) (공유 태그 1개)
- [Hooks](../agents/hooks.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/model.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/model.py)

