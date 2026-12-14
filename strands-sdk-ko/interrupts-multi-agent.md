> 원문: https://strandsagents.com/docs/user-guide/sdk/interrupts-multi-agent/

# 멀티 에이전트 인터럽트

인터럽트(interrupt)는 멀티 에이전트 오케스트레이션에서도 동작하므로, 단일 에이전트를 일시 중지하는 것과 같은 방식으로 스웜(swarm)이나 그래프(graph)를 일시 중지하여 사람의 승인이나 입력을 받을 수 있습니다. 각 노드 실행 전에 동작하는 `BeforeNodeCallEvent` 훅(hook)에서 인터럽트를 발생시키거나, 노드 내부에서 직접 발생시킬 수 있습니다. 세션 관리도 여기에서 동작하므로, 인터럽트된 멀티 에이전트 실행을 영속화하고 나중에 재개할 수 있습니다.

인터페이스는 [단일 에이전트 인터럽트](interrupts.md)에서 사용하는 것과 동일합니다. 인터럽트/재개 루프를 만들어 본 적이 없다면 해당 페이지를 먼저 읽으세요.

## 도구로서의 에이전트

[Agents as Tools](multi-agent/agents-as-tools.md)로 도구처럼 사용되는 에이전트는 자신의 인터럽트를 오케스트레이터로 전파하며, 오케스트레이터에서 다른 인터럽트와 똑같이 발생하고 응답됩니다. 인터럽트 ID는 오케스트레이터의 도구 호출 범위로 한정되므로 불투명한(opaque) 값으로 취급하세요.

## 스웜(Swarm)

[Swarm](multi-agent/swarm.md)은 여러 에이전트가 팀으로 협력하여 복잡한 작업을 해결하는 협업형 에이전트 오케스트레이션 시스템입니다. 다음 예제는 `BeforeNodeCallEvent` 훅으로 스웜 호출을 인터럽트합니다.
```python
import json

from strands import Agent
from strands.hooks import BeforeNodeCallEvent, HookProvider, HookRegistry
from strands.multiagent import Swarm, Status

class ApprovalHook(HookProvider):
    def __init__(self, app_name: str) -> None:
        self.app_name = app_name

    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(BeforeNodeCallEvent, self.approve)

    def approve(self, event: BeforeNodeCallEvent) -> None:
        if event.node_id != "cleanup":
            return

        approval = event.interrupt(f"{self.app_name}-approval", reason={"resources": "example"})
        if approval.lower() != "y":
            event.cancel_node = "User denied permission to cleanup resources"

swarm = Swarm(
    [
        Agent(name="cleanup", system_prompt="You clean up resources older than 5 days.", callback_handler=None),
    ],
    hooks=[ApprovalHook("myapp")],
)

result = swarm("Clean up my resources")
while result.status == Status.INTERRUPTED:
    responses = []
    for interrupt in result.interrupts:
        if interrupt.name == "myapp-approval":
            user_input = input(f"Do you want to cleanup {interrupt.reason['resources']} (y/N): ")
            responses.append({
                "interruptResponse": {
                    "interruptId": interrupt.id,
                    "response": user_input,
                },
            })

    result = swarm(responses)

print(f"MESSAGE: {json.dumps(result.results['cleanup'].result.message, indent=2)}")
```
스웜은 [단일 에이전트 인터럽트 패턴](interrupts.md) 중 어느 것이든 따라 노드 내부에서 발생시킨 인터럽트도 지원합니다.

### 구성 요소
-   `event.interrupt` - 고유한 이름과 선택적인 사유(reason)를 지정해 인터럽트를 발생시킵니다
    -   `name`은 `BeforeNodeCallEvent`에 구성된 모든 인터럽트 호출에서 고유해야 합니다. 위 예제에서는 `app_name`을 사용해 인터럽트 호출의 네임스페이스를 구분합니다. 훅을 다른 사용자에게 배포할 계획이라면 특히 유용합니다.
    -   인터럽트를 발생시키는 추가 컨텍스트를 `reason` 필드에 지정할 수 있습니다. `reason`은 JSON으로 직렬화할 수 있어야 합니다.
-   `result.status` - 스웜이 `Status.INTERRUPTED` 때문에 중단되었는지 확인합니다
-   `result.interrupts` - 발생한 인터럽트의 목록
    -   각 `interrupt`에는 사용자가 지정한 이름과 사유, 그리고 인스턴스 ID가 들어 있습니다.
-   `interruptResponse` - 인터럽트 응답을 구성하는 콘텐츠 블록 타입
    -   각 `response`는 해당 인터럽트의 ID로 고유하게 식별되며, 두 번째로 호출될 때 연결된 인터럽트 호출에서 반환됩니다. `response`는 JSON으로 직렬화할 수 있어야 합니다.
-   `event.cancel_node` - 인터럽트 응답에 따라 노드 실행을 취소합니다
    -   `cancel_node`를 `True`로 설정하거나 사용자 정의 취소 메시지를 제공할 수 있습니다.
### 규칙

Strands는 스웜의 인터럽트에 다음 규칙을 적용합니다.

-   인터럽트된 이벤트에 구성된 모든 훅이 실행됩니다
-   인터럽트된 이벤트에 구성된 모든 훅은 인터럽트를 발생시킬 수 있습니다
-   하나의 훅은 여러 인터럽트를 발생시킬 수 있지만 한 번에 하나씩만 가능합니다
    -   즉, 하나의 훅 안에서 인터럽트하고, 그 인터럽트에 응답한 뒤, 다시 인터럽트를 이어서 발생시킬 수 있습니다.
-   하나의 노드는 위에서 설명한 단일 에이전트 인터럽트 패턴 중 어느 것이든 따라 여러 인터럽트를 발생시킬 수 있습니다.

## 그래프(Graph)

[Graph](multi-agent/graph.md)는 방향 그래프(directed graph)를 기반으로 하는 결정론적 에이전트 오케스트레이션 시스템으로, 에이전트가 노드이며 엣지 의존성에 따라 실행됩니다. 다음 예제는 `BeforeNodeCallEvent` 훅으로 그래프 호출을 인터럽트합니다.
```python
import json

from strands import Agent
from strands.hooks import BeforeNodeCallEvent, HookProvider, HookRegistry
from strands.multiagent import GraphBuilder, Status

class ApprovalHook(HookProvider):
    def __init__(self, app_name: str) -> None:
        self.app_name = app_name

    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(BeforeNodeCallEvent, self.approve)

    def approve(self, event: BeforeNodeCallEvent) -> None:
        if event.node_id != "cleanup":
            return

        approval = event.interrupt(f"{self.app_name}-approval", reason={"resources": "example"})
        if approval.lower() != "y":
            event.cancel_node = "User denied permission to cleanup resources"

inspector_agent = Agent(name="inspector", system_prompt="You inspect resources.", callback_handler=None)
cleanup_agent = Agent(name="cleanup", system_prompt="You clean up resources older than 5 days.", callback_handler=None)

builder = GraphBuilder()
builder.add_node(inspector_agent, "inspector")
builder.add_node(cleanup_agent, "cleanup")
builder.add_edge("inspector", "cleanup")
builder.set_entry_point("inspector")
builder.set_hook_providers([ApprovalHook("myapp")])
graph = builder.build()

result = graph("Inspect and clean up my resources")
while result.status == Status.INTERRUPTED:
    responses = []
    for interrupt in result.interrupts:
        if interrupt.name == "myapp-approval":
            user_input = input(f"Do you want to cleanup {interrupt.reason['resources']} (y/N): ")
            responses.append({
                "interruptResponse": {
                    "interruptId": interrupt.id,
                    "response": user_input,
                },
            })

    result = graph(responses)

print(f"MESSAGE: {json.dumps(result.results['cleanup'].result.message, indent=2)}")
```
그래프는 [단일 에이전트 인터럽트 패턴](interrupts.md) 중 어느 것이든 따라 노드 내부에서 발생시킨 인터럽트도 지원합니다.

### 구성 요소
-   `event.interrupt` - 고유한 이름과 선택적인 사유(reason)를 지정해 인터럽트를 발생시킵니다
    -   `name`은 `BeforeNodeCallEvent`에 구성된 모든 인터럽트 호출에서 고유해야 합니다. 위 예제에서는 `app_name`을 사용해 인터럽트 호출의 네임스페이스를 구분합니다. 훅을 다른 사용자에게 배포할 계획이라면 특히 유용합니다.
    -   인터럽트를 발생시키는 추가 컨텍스트를 `reason` 필드에 지정할 수 있습니다. `reason`은 JSON으로 직렬화할 수 있어야 합니다.
-   `result.status` - 그래프가 `Status.INTERRUPTED` 때문에 중단되었는지 확인합니다
-   `result.interrupts` - 발생한 인터럽트의 목록
    -   각 `interrupt`에는 사용자가 지정한 이름과 사유, 그리고 인스턴스 ID가 들어 있습니다.
-   `interruptResponse` - 인터럽트 응답을 구성하는 콘텐츠 블록 타입
    -   각 `response`는 해당 인터럽트의 ID로 고유하게 식별되며, 두 번째로 호출될 때 연결된 인터럽트 호출에서 반환됩니다. `response`는 JSON으로 직렬화할 수 있어야 합니다.
-   `event.cancel_node` - 인터럽트 응답에 따라 노드 실행을 취소합니다
    -   `cancel_node`를 `True`로 설정하거나 사용자 정의 취소 메시지를 제공할 수 있습니다.
### 규칙

Strands는 그래프의 인터럽트에 다음 규칙을 적용합니다.

-   인터럽트된 이벤트에 구성된 모든 훅이 실행됩니다
-   인터럽트된 이벤트에 구성된 모든 훅은 인터럽트를 발생시킬 수 있습니다
-   하나의 훅은 여러 인터럽트를 발생시킬 수 있지만 한 번에 하나씩만 가능합니다
    -   즉, 하나의 훅 안에서 인터럽트하고, 그 인터럽트에 응답한 뒤, 다시 인터럽트를 이어서 발생시킬 수 있습니다.
-   하나의 노드는 위에서 설명한 단일 에이전트 인터럽트 패턴 중 어느 것이든 따라 여러 인터럽트를 발생시킬 수 있습니다
-   동시에 실행되는 모든 노드가 실행됩니다
-   동시에 실행되는 모든 노드는 인터럽트할 수 있습니다

## 관련 페이지

- [인터럽트](interrupts.md) (공유 태그 3개)
- [사용자 정의 플러그인 만들기](plugins/custom-plugins.md) (공유 태그 2개)
- [플러그인](plugins.md) (공유 태그 2개)
- [프로덕션 수명 주기 제어](agents/lifecycle-controls.md) (공유 태그 2개)
- [재시도 전략](agents/retry-strategies.md) (공유 태그 2개)
- [에이전트 루프](agents/agent-loop.md) (공유 태그 2개)
- [훅 이벤트](agents/hooks-events.md) (공유 태그 2개)
- [훅](agents/hooks.md) (공유 태그 2개)
- [GoalLoop](plugins/goal-loop.md) (공유 태그 2개)
- [스티어링(Steering)](agents/interventions/steering.md) (공유 태그 2개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/agent/_agent_as_tool.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/agent/_agent_as_tool.py)
- [harness-sdk/strands-py/src/strands/multiagent/swarm.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/multiagent/swarm.py)
- [harness-sdk/strands-py/src/strands/multiagent/graph.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/multiagent/graph.py)
- [harness-sdk/strands-py/src/strands/hooks/events.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/hooks/events.py)

