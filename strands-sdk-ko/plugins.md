> 원문: https://strandsagents.com/docs/user-guide/sdk/plugins/

# 플러그인(Plugins)

플러그인(plugin)은 에이전트의 일반적인 동작을 바꿉니다. Agent 클래스가 노출하는 저수준 기본 요소(`model`, `system_prompt`, `messages`, `tools`, `hooks`)를 조합하여 [Skills](https://agentskills.io/specification), [steering](agents/interventions/steering.md) 같은 개념이나 그 밖의 동작 변경을 에이전트 루프(agent loop)에 도입할 수 있습니다. SDK가 제공하는 기본 플러그인을 붙이거나 직접 작성할 수 있습니다.

## 에이전트 확장하기

[Skills](plugins/skills.md)AgentSkills 사양에 따라 에이전트가 특화된 지침(instruction)에 필요할 때 접근할 수 있게 합니다.

[Context Offloader](plugins/context-offloader.md)크기가 큰 도구(tool) 결과를 스토리지로 옮기고, 다시 가져올 수 있는 미리보기만 남깁니다.

[Context Injector](plugins/context-injector.md)모델을 호출하기 전에 실시간 텍스트를 모델 입력에 반영하되, 히스토리에는 저장하지 않습니다.

[GoalLoop](plugins/goal-loop.md)응답이 목표를 만족하는지 검증하고, 만족할 때까지 피드백과 함께 반복합니다.

[커스텀 플러그인 만들기](plugins/custom-plugins.md)직접 플러그인을 작성합니다. 훅(hook)과 도구를 등록하고, 상태를 관리하고, 초기화하는 방법을 다룹니다.

## 플러그인 연결하기

가장 간단한 설정은 에이전트의 `plugins` 리스트에 플러그인을 전달하는 것입니다. 에이전트는 플러그인의 로직을 자신의 루프의 일부로 실행합니다.
```python
from datetime import datetime, timezone

from strands import Agent
from strands.vended_plugins.context_injector import ContextInjector

agent = Agent(
    plugins=[
        ContextInjector(lambda context: f"<now>{datetime.now(timezone.utc).isoformat()}</now>"),
    ],
)
agent("What time is it right now?")
```
여기서부터는 애플리케이션에 필요한 플러그인을 연결하거나 직접 만들면 됩니다.

## 다음으로 살펴볼 내용

플러그인이 처음이라면 위 목록에서 기본 제공 플러그인([Skills](plugins/skills.md), [Context Offloader](plugins/context-offloader.md), [Context Injector](plugins/context-injector.md), [GoalLoop](plugins/goal-loop.md)) 중 하나를 연결해 에이전트의 동작이 어떻게 달라지는지 확인해 보십시오.

직접 작성할 준비가 되었다면 [커스텀 플러그인 만들기](plugins/custom-plugins.md)에서 훅과 도구 등록, 상태 관리, 비동기 초기화를 단계별로 설명합니다. [Hooks](agents/hooks.md)는 훅 시스템의 동작 방식을, [Hook events](agents/hooks-events.md)는 플러그인이 반응할 수 있는 모든 라이프사이클 이벤트의 레퍼런스를 다룹니다.

## 관련 페이지

- [커스텀 플러그인 만들기](plugins/custom-plugins.md) (공유 태그 2개)
- [Agent Loop](agents/agent-loop.md) (공유 태그 2개)
- [Hook events](agents/hooks-events.md) (공유 태그 2개)
- [Hooks](agents/hooks.md) (공유 태그 2개)
- [GoalLoop](plugins/goal-loop.md) (공유 태그 2개)
- [Interrupts](interrupts.md) (공유 태그 2개)
- [Interrupts in Multi-Agent Systems](interrupts-multi-agent.md) (공유 태그 2개)
- [Steering](agents/interventions/steering.md) (공유 태그 2개)
- [Interventions](agents/interventions.md) (공유 태그 2개)
- [Hooks](bidi/hooks.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/plugins/plugin.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/plugins/plugin.py)

