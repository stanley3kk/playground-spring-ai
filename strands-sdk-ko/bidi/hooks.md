> 원문: https://strandsagents.com/docs/user-guide/sdk/bidi/hooks/

# 훅(Hooks)

`BidiAgent`가 대화 기록을 갱신하거나, 도구(tool)를 호출하거나, 연결을 재시작할 때 애플리케이션 코드를 실행하려면 훅(hook)을 사용합니다. 각 콜백은 에이전트와 발생한 일의 세부 정보를 담은 타입이 지정된 이벤트를 받습니다. 이 정보를 활용해 활동을 기록하거나, 애플리케이션 상태를 갱신하거나, 도구 호출이 실행되기 전에 이를 조정할 수 있습니다.

훅은 [에이전트 훅](../agents/hooks.md)과 같은 등록 시스템을 사용합니다. 훅은 에이전트의 처리 과정의 일부로 실행되며, [스트림 이벤트](events.md)는 재생이나 표시를 위해 출력을 애플리케이션으로 전달합니다.

## 훅 등록하기

다음 예제는 `BidiAgent`의 `hooks` 인자로 로거(logger)를 전달해 에이전트가 초기화되고 중지될 때 로그를 남깁니다.

```python
from typing import Any

from strands import LocalAgent
from strands.bidi.agent import BidiAgent
from strands.bidi.hooks import BidiAgentStopEvent
from strands.hooks import AgentInitializedEvent, HookRegistry

class LifecycleLogger:
    def on_initialized(self, event: AgentInitializedEvent[LocalAgent]) -> None:
        print(f"Agent {event.agent.name} initialized")

    def on_stop(self, event: BidiAgentStopEvent) -> None:
        print(f"Agent {event.agent.name} stopped")

    def register_hooks(self, registry: HookRegistry, **kwargs: Any) -> None:
        registry.add_callback(AgentInitializedEvent, self.on_initialized)
        registry.add_callback(BidiAgentStopEvent, self.on_stop)

agent = BidiAgent(hooks=[LifecycleLogger()])
```

`LocalAgent`는 `Agent`와 `BidiAgent`가 공유하는 인터페이스입니다. 초기화, 메시지, 도구 호출처럼 공유되는 이벤트에서 콜백이 두 에이전트 타입 모두에서 동작해야 한다면 `MessageAddedEvent[LocalAgent]` 같은 어노테이션을 사용하세요. `Bidi` 접두사가 붙은 이벤트는 이미 `event.agent`를 `BidiAgent`로 타입 지정하므로 타입 매개변수를 받지 않습니다.

개별 등록이나 이벤트 타입 추론을 포함해 이러한 콜백을 등록하는 다른 방법은 [에이전트 훅](../agents/hooks.md)을 참고하세요.

## 훅 이벤트

대화에서 관찰하거나 사용자 정의하려는 부분에 맞는 훅을 선택하세요. 모든 훅 이벤트는 `agent`를 포함합니다. 공유 이벤트는 `strands.hooks`에서, `Bidi` 접두사가 붙은 이벤트는 `strands.bidi.hooks`에서 가져옵니다.

### 초기화와 종료

에이전트가 생성될 때 애플리케이션 리소스를 설정하고 중지될 때 해제하려면 다음 훅을 사용합니다.

| 이벤트 | 실행 시점 |
| --- | --- |
| [`AgentInitializedEvent`](https://strandsagents.com/docs/api/python/strands.hooks.events#strands.hooks.events.AgentInitializedEvent) | 에이전트가 초기화된 후, 모델 연결이 열리기 전. |
| [`BidiAgentStopEvent`](https://strandsagents.com/docs/api/python/strands.bidi.hooks#strands.bidi.hooks.BidiAgentStopEvent) | `stop()`이 끝날 때. [우선순위](../agents/hooks.md#callback-ordering)가 같은 콜백은 등록 순서의 역순으로 실행됩니다. |

### 메시지

`agent.messages`의 변경을 추적하려면 메시지 훅을 사용합니다.

| 이벤트 | 실행 시점 |
| --- | --- |
| [`MessageAddedEvent`](https://strandsagents.com/docs/api/python/strands.hooks.events#strands.hooks.events.MessageAddedEvent) | 에이전트가 메시지를 추가한 후. `message`에 새 항목이 들어 있습니다. |
| [`MessageUpdatedEvent`](https://strandsagents.com/docs/api/python/strands.hooks.events#strands.hooks.events.MessageUpdatedEvent) | 에이전트가 메시지를 교체한 후. `tracking_id`와 교체된 `message`를 포함합니다. |

스트리밍되는 텍스트, 추론(reasoning), 트랜스크립트(transcript)는 먼저 빈 플레이스홀더를 추가한 다음, 해당 콘텐츠 스트림이 끝나면 이를 갱신합니다. 이러한 대화 기록 변경을 관찰하려면 두 훅을 모두 구독하세요. 갱신 시 완료되지 않은 콘텐츠를 불완전한 것으로 표시할 수도 있습니다. 에이전트가 스트리밍된 콘텐츠를 조립하고 저장하는 방식은 [메시지](events.md#messages)를 참고하세요.

### 도구

개별 도구 호출을 검사하거나 수정하려면 도구 훅을 사용합니다.

| 이벤트 | 실행 시점 |
| --- | --- |
| [`BeforeToolCallEvent`](https://strandsagents.com/docs/api/python/strands.hooks.events#strands.hooks.events.BeforeToolCallEvent) | 도구가 실행되기 전. `tool_use`로 도구 이름과 인자를 확인할 수 있습니다. |
| [`AfterToolCallEvent`](https://strandsagents.com/docs/api/python/strands.hooks.events#strands.hooks.events.AfterToolCallEvent) | 도구 호출 후. `result`와 발생한 `exception`을 포함합니다. |

이 훅들은 `Agent`와 동일한 [도구 가로채기](../agents/hooks.md#tool-interception), [결과 수정](../agents/hooks.md#result-modification), [재시도](../agents/hooks.md#tool-call-retry) 패턴을 지원합니다.

### 응답

응답 완료와 중단을 추적하려면 응답 훅을 사용합니다.

| 이벤트 | 실행 시점 |
| --- | --- |
| [`BidiResponseStopEvent`](https://strandsagents.com/docs/api/python/strands.bidi.hooks#strands.bidi.hooks.BidiResponseStopEvent) | 모델이 응답을 끝낼 때. `response_id`를 포함합니다. |
| [`BidiBargeInEvent`](https://strandsagents.com/docs/api/python/strands.bidi.hooks#strands.bidi.hooks.BidiBargeInEvent) | 모델이 오디오나 텍스트 같은 자신의 출력에 대한 인터럽트(interrupt)를 알릴 때. |

에이전트는 해당하는 [스트림 이벤트](events.md#responses)를 애플리케이션에 전달하기 전에 이 훅들을 실행합니다.

### 연결

재시작에 반응하고 그 결과를 확인하려면 연결 훅을 사용합니다.

| 이벤트 | 실행 시점 |
| --- | --- |
| [`BidiBeforeConnectionRestartEvent`](https://strandsagents.com/docs/api/python/strands.bidi.hooks#strands.bidi.hooks.BidiBeforeConnectionRestartEvent) | 에이전트가 모델 연결을 재시작하기 전. |
| [`BidiAfterConnectionRestartEvent`](https://strandsagents.com/docs/api/python/strands.bidi.hooks#strands.bidi.hooks.BidiAfterConnectionRestartEvent) | 재시작 시도 후. 성공 여부와 관계없이 실행됩니다. |

두 이벤트 모두 `"scheduled"` 또는 `"timeout"` 값을 가지는 `reason`을 포함합니다. 모델 타임아웃의 경우 before 이벤트에는 `timeout_error`도 포함됩니다. after 이벤트의 `exception`은 성공 시 `None`이고, 실패 시 해당 오류를 담고 있습니다.

설정과 컨텍스트 보존에 대해서는 [연결 재시작](agent.md#connection-restarts)을 참고하세요.

## 관련 페이지

- [BidiAgent](agent.md) (공유 태그 1개)
- [양방향 스트리밍](../bidi.md) (공유 태그 1개)
- [양방향 스트리밍 모델](models.md) (공유 태그 1개)
- [Google Gemini Live](models/google.md) (공유 태그 1개)
- [I/O 스트림](io.md) (공유 태그 1개)
- [입력 콘텐츠](content.md) (공유 태그 1개)
- [인터럽트](interrupts.md) (공유 태그 1개)
- [OpenAI Live](models/openai/live.md) (공유 태그 1개)
- [OpenAI Realtime](models/openai/realtime.md) (공유 태그 1개)
- [스트림 이벤트](events.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/bidi/hooks/events.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/hooks/events.py)
- [harness-sdk/strands-py/src/strands/bidi/agent/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/agent.py)
- [harness-sdk/strands-py/src/strands/bidi/agent/loop.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/loop.py)
- [harness-sdk/strands-py/src/strands/hooks/events.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/hooks/events.py)
- [harness-sdk/strands-py/src/strands/hooks/registry.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/hooks/registry.py)
- [harness-sdk/strands-py/src/strands/types/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/types/agent.py)
