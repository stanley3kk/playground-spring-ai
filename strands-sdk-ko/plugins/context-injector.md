> 원문: https://strandsagents.com/docs/user-guide/sdk/plugins/context-injector/

# Context Injector

`ContextInjector` 플러그인은 매 모델 호출 전에 실시간 텍스트를 모델 입력에 반영합니다. 이 텍스트는 해당 호출의 입력에만 추가되며, 대화 히스토리에는 기록되지 않으므로 저장되지도, 이후 턴에서 재생되지도 않습니다. 에이전트가 항상 알고 있어야 하지만 저장된 히스토리에는 속하지 않는 컨텍스트, 예를 들어 현재 시각, 샌드박스 설명, 환경 정보, 검색(retrieval) 조회 결과 등에 사용하십시오.

## 동작 방식

`ContextInjector`는 두 부분으로 구성됩니다. 콜백 함수는 다음 모델 호출의 입력에 **어떤** 텍스트를 반영할지 결정합니다. 트리거(trigger)는 콜백을 **언제** 호출할지 결정합니다. 주입된 텍스트는 **설계상 일시적(ephemeral)**입니다. 해당 호출 한 번의 모델 입력만 보강하며, 영속적인 대화나 세션(session)에는 저장되지 않습니다.

이는 [메모리 컨텍스트 주입](../memory/managing-memory.md#context-injection)을 구동하는 것과 동일한 주입 메커니즘입니다. `ContextInjector`는 모든 소비자를 위한 범용 인터페이스입니다.

## 시작하기

렌더링할 텍스트를 반환하는 콜백과 함께 `ContextInjector`를 에이전트의 `plugins` 리스트에 전달합니다. 기본적으로는 채팅 에이전트의 일반적인 경우인, 새로운 사용자 턴(user turn)에서만 주입합니다.
```python
from datetime import datetime, timezone

from strands import Agent
from strands.vended_plugins.context_injector import ContextInjector

agent = Agent(
    plugins=[
        ContextInjector(lambda context: f"<now>{datetime.now(timezone.utc).isoformat()}</now>"),
    ],
)
```
## 주입 시점

트리거는 콜백이 실행되는 시점을 제어합니다.

-   `'userTurn'`(기본값)은 가장 최근 메시지가 새로운 사용자 요청, 즉 도구 결과를 포함하지 않는 사용자 메시지일 때만 주입합니다. 채팅 에이전트의 일반적인 경우입니다.
-   `'everyTurn'`은 작업 중간의 도구 결과 턴을 포함해 모든 모델 호출 전에 주입합니다. 각 단계에서 주입된 컨텍스트를 참고해야 하는 자율 에이전트에 사용하십시오.
```python
from datetime import datetime, timezone

from strands.vended_plugins.context_injector import ContextInjector

clock = ContextInjector(
    lambda context: f"<now>{datetime.now(timezone.utc).isoformat()}</now>",
    name="clock",
    trigger="everyTurn",  # inject before every model call, not just fresh user asks
)
```
더 세밀하게 제어하려면 프레디케이트(predicate)를 전달합니다. 프레디케이트는 주입 컨텍스트(injection context)를 받아 이번 호출에서 주입할지 여부를 반환하는 함수입니다. 컨텍스트에는 현재 메시지, `context.state`를 통해 호출 간에 공유되는 영속 상태, 그리고 에이전트가 담겨 있습니다. 예외를 던지는 프레디케이트는 fail-open으로 처리되므로 모델 호출은 그대로 진행됩니다.
```python
from strands.vended_plugins.context_injector import ContextInjector

injector = ContextInjector(
    lambda context: f"<context>{len(context.messages)} turns so far</context>",
    # Inject only when a tool stashed a flag in agent state last turn.
    trigger=lambda context: context.state.get("recall_enabled") is True,
)
```
## 구성

| 필드 | 용도 |
| --- | --- |
| `render_content` | 이번 호출에 주입할 텍스트를 반환하거나, 건너뛰려면 `None / empty string`을 반환합니다. 필수이며, 유일한 위치 인자(positional argument)입니다. |
| `trigger` | `'userTurn'`(기본값), `'everyTurn'`, 또는 주입 컨텍스트에 대한 프레디케이트입니다. |
| `name` | 로깅과 중복 감지에 사용하는 플러그인 이름입니다. 기본값은 `'strands:context-injector'`입니다. 둘 이상을 등록할 때는 서로 다른 이름을 지정하십시오. |

주입된 텍스트는 그대로 모델에 전달됩니다

렌더링된 텍스트는 프롬프트 인젝션(prompt-injection)의 공격 표면입니다. 공격자가 영향을 줄 수 있는 데이터(도구 출력, 사용자에서 파생된 상태)를 텍스트에 삽입한다면, 반환하기 전에 직접 이스케이프하십시오. 예외를 던지는 콜백은 fail-open으로 처리되어, 주입은 건너뛰고 모델 호출은 그대로 진행됩니다.

## 관련 항목

-   [Memory](../memory/managing-memory.md#context-injection)는 이 엔진을 기반으로 모델 호출 전에 검색된 지식을 주입합니다.

## 관련 페이지

- [Built-in Modes](../context-management/built-in-modes.md) (공유 태그 1개)
- [Context Estimation](../context-management/context-estimation.md) (공유 태그 1개)
- [Context management](../context-management.md) (공유 태그 1개)
- [Custom Strategies](../context-management/custom-strategies.md) (공유 태그 1개)
- [Strategy Presets](../context-management/presets.md) (공유 태그 1개)
- [Skills](skills.md) (공유 태그 1개)
- [Context Offloader](context-offloader.md) (공유 태그 1개)
- [Conversation Management](../agents/conversation-management.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_plugins/context_injector/plugin.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_plugins/context_injector/plugin.py)

