> 원문: https://strandsagents.com/docs/user-guide/sdk/interrupts/

# 인터럽트(Interrupts)

에이전트가 계속 진행하기 전에 사람의 승인이나 입력이 필요할 때는 인터럽트(interrupt)를 발생시킵니다. 에이전트는 루프를 멈추고, 대기 중인 인터럽트와 함께 제어권을 호출자에게 돌려줍니다. 호출자가 응답을 제공하면 에이전트는 멈췄던 지점부터 다시 시작합니다. 인터럽트는 훅(hook) 콜백이나 도구(tool) 정의에서 발생시킬 수 있습니다. 전체 흐름은 다음과 같습니다.

> **다이어그램:** 인터럽트와 재개. 애플리케이션이 에이전트에 요청을 보내면 훅 또는 도구가 실행됩니다. 훅이나 도구가 인터럽트를 발생시키면 에이전트가 멈추고 인터럽트를 애플리케이션에 반환합니다. 애플리케이션은 각 인터럽트에 대한 응답을 수집하여 이를 담아 에이전트를 재개합니다. 훅 또는 도구는 해당 응답과 함께 다시 실행되며, 새 인터럽트가 발생하면 이 사이클이 반복됩니다. 인터럽트가 발생하지 않으면 에이전트 루프가 계속됩니다.

## 훅(Hooks)

[에이전트 루프(agent loop)](agents/agent-loop.md)의 특정 라이프사이클 이벤트에서 에이전트를 일시 중지하려면 [훅 콜백](agents/hooks.md) 안에서 인터럽트를 발생시킵니다.
`BeforeToolCallEvent`와 `BeforeToolsEvent`는 모두 인터럽트할 수 있습니다. `BeforeToolCallEvent`에서 인터럽트하면 실행 전에 개별 도구 호출을 가로채고, `BeforeToolsEvent`에서 인터럽트하면 도구 호출 전체 묶음(batch)이 하나도 실행되기 전에 일시 중지됩니다. 후자는 여러 도구 호출을 한 번에 승인할 때 유용합니다.

#### BeforeToolCallEvent

```python
import json
from typing import Any

from strands import Agent, tool
from strands.hooks import BeforeToolCallEvent, HookProvider, HookRegistry

@tool
def delete_files(paths: list[str]) -> bool:
    # Implementation here
    pass

@tool
def inspect_files(paths: list[str]) -> dict[str, Any]:
    # Implementation here
    pass

class ApprovalHook(HookProvider):
    def __init__(self, app_name: str) -> None:
        self.app_name = app_name

    def register_hooks(self, registry: HookRegistry, **kwargs: Any) -> None:
        registry.add_callback(BeforeToolCallEvent, self.approve)

    def approve(self, event: BeforeToolCallEvent) -> None:
        if event.tool_use["name"] != "delete_files":
            return

        approval = event.interrupt(f"{self.app_name}-approval", reason={"paths": event.tool_use["input"]["paths"]})
        if approval.lower() != "y":
            event.cancel_tool = "User denied permission to delete files"

agent = Agent(
    hooks=[ApprovalHook("myapp")],
    system_prompt="You delete files older than 5 days",
    tools=[delete_files, inspect_files],
    callback_handler=None,
)

paths = ["a/b/c.txt", "d/e/f.txt"]
result = agent(f"paths=<{paths}>")

while True:
    if result.stop_reason != "interrupt":
        break

    responses = []
    for interrupt in result.interrupts:
        if interrupt.name == "myapp-approval":
            user_input = input(f"Do you want to delete {interrupt.reason['paths']} (y/N): ")
            responses.append({
                "interruptResponse": {
                    "interruptId": interrupt.id,
                    "response": user_input
                }
            })

    result = agent(responses)

print(f"MESSAGE: {json.dumps(result.message)}")
```

#### BeforeToolsEvent

```python
from typing import Any

from strands import Agent, tool
from strands.hooks import BeforeToolsEvent, HookProvider, HookRegistry

@tool
def delete_files(paths: list[str]) -> bool:
    # Implementation here
    pass

class BatchApprovalHook(HookProvider):
    def __init__(self, app_name: str) -> None:
        self.app_name = app_name

    def register_hooks(self, registry: HookRegistry, **kwargs: Any) -> None:
        registry.add_callback(BeforeToolsEvent, self.approve)

    def approve(self, event: BeforeToolsEvent) -> None:
        dangerous_tools = [
            content["toolUse"]["name"]
            for content in event.message["content"]
            if "toolUse" in content and content["toolUse"]["name"] == "delete_files"
        ]
        if not dangerous_tools:
            return

        approval = event.interrupt(f"{self.app_name}-batch-approval", reason={"tools": dangerous_tools})
        if approval.lower() != "y":
            event.cancel = "Batch cancelled by user"

agent = Agent(
    hooks=[BatchApprovalHook("myapp")],
    system_prompt="You delete files older than 5 days",
    tools=[delete_files],
    callback_handler=None,
)

result = agent("Delete a/b/c.txt and d/e/f.txt")

while result.stop_reason == "interrupt":
    responses = []
    for interrupt in result.interrupts:
        if interrupt.name == "myapp-batch-approval":
            user_input = input(f"Approve running {interrupt.reason['tools']}? (y/N): ")
            responses.append({"interruptResponse": {"interruptId": interrupt.id, "response": user_input}})

    result = agent(responses)
```

`event.cancel`을 설정하면(기본 메시지를 사용하려면 `True`, 커스텀 메시지를 사용하려면 문자열) 묶음에 속한 모든 도구에 대해 오류 도구 결과가 생성되고 실행이 완전히 건너뛰어지므로, 도구별 `BeforeToolCallEvent`는 발생하지 않습니다.

### 구성 요소

Strands의 인터럽트는 다음 구성 요소로 이루어집니다.
-   `event.interrupt` - 고유한 이름과 선택적인 reason으로 인터럽트를 발생시킵니다
    -   `name`은 같은 이벤트(`BeforeToolCallEvent` 또는 `BeforeToolsEvent`)에 설정된 모든 인터럽트 호출에 걸쳐 고유해야 합니다. 위 예제에서는 `app_name`을 사용하여 인터럽트 호출에 네임스페이스를 부여했습니다. 훅을 다른 사용자에게 배포(vend)할 계획이라면 특히 유용합니다.
    -   인터럽트를 발생시키는 이유에 대한 추가 컨텍스트를 `reason` 필드에 지정할 수 있습니다. 단, `reason`은 JSON으로 직렬화할 수 있어야 합니다.
-   `result.stop_reason` - 에이전트가 "interrupt" 때문에 멈췄는지 확인합니다
-   `result.interrupts` - 발생한 인터럽트의 목록입니다
    -   각 `interrupt`에는 사용자가 지정한 이름과 reason, 그리고 인스턴스 ID가 들어 있습니다.
-   `interruptResponse` - 인터럽트 응답을 구성하기 위한 콘텐츠 블록 타입입니다.
    -   각 `response`는 해당 인터럽트의 ID로 고유하게 식별되며, 두 번째로 호출될 때 연결된 인터럽트 호출의 반환값으로 전달됩니다. 단, `response`는 JSON으로 직렬화할 수 있어야 합니다.
-   `event.cancel_tool` (`BeforeToolCallEvent`) - 인터럽트 응답에 따라 단일 도구 호출을 취소합니다
    -   `cancel_tool`을 `True`로 설정하거나 커스텀 취소 메시지를 제공할 수 있습니다.
-   `event.cancel` (`BeforeToolsEvent`) - 인터럽트 응답에 따라 묶음의 모든 도구 호출을 취소합니다
    -   `cancel`을 `True`로 설정하거나 커스텀 취소 메시지를 제공할 수 있습니다.

각 구성 요소에 대한 자세한 내용은 [Python API 레퍼런스](https://strandsagents.com/docs/api/python/strands.types.interrupt)를 참고하십시오.
### 규칙

Strands는 인터럽트에 대해 다음 규칙을 적용합니다.
-   인터럽트된 이벤트에 설정된 모든 훅이 실행됩니다
-   인터럽트된 이벤트에 설정된 모든 훅이 인터럽트를 발생시킬 수 있습니다
-   하나의 훅은 여러 인터럽트를 발생시킬 수 있지만 한 번에 하나씩만 가능합니다
    -   즉, 하나의 훅 안에서 인터럽트하고, 그 인터럽트에 응답한 다음, 다시 인터럽트할 수 있습니다.
-   동시에 실행되는 모든 도구는 인터럽트할 수 있습니다
-   동시에 실행되는 도구 중 인터럽트되지 않은 도구는 실행됩니다
-   `BeforeToolCallEvent`에서 인터럽트가 발생하면 해당 도구에 대해 `AfterToolCallEvent`는 발생하지 않지만, `AfterToolsEvent`는 여전히 발생합니다
-   `AfterToolsEvent`는 논리적 묶음마다가 아니라 이벤트 루프 사이클마다 한 번 발생합니다. 도구별 인터럽트는 하나의 묶음을 여러 사이클로 나누므로, 인터럽트 사이클에서(그때까지 수집된 결과만 담은 채) 한 번, 재개 시(해당 사이클에서 생성된 결과를 담은 채) 다시 한 번 발생합니다. 따라서 여기에 부수 효과가 있는 훅을 두면 하나의 어시스턴트 메시지에 대해 두 번 이상 실행될 수 있습니다
-   `BeforeToolsEvent`에서 인터럽트가 발생하면 인터럽트에 응답할 때까지 묶음의 어떤 도구도 실행되지 않으며(`BeforeToolCallEvent`도 발생하지 않음), 재개 시 묶음 훅이 다시 실행되고 다시 인터럽트되지 않으면 도구가 실행됩니다
## 도구(Tools)

도구 정의에서도 인터럽트를 발생시킬 수 있습니다.
```python
from typing import Any

from strands import Agent, tool
from strands.types.tools import ToolContext

class DeleteTool:
    def __init__(self, app_name: str) -> None:
        self.app_name = app_name

    @tool(context=True)
    def delete_files(self, tool_context: ToolContext, paths: list[str]) -> bool:
        approval = tool_context.interrupt(f"{self.app_name}-approval", reason={"paths": paths})
        if approval.lower() != "y":
            return False

        # Implementation here

        return True

@tool
def inspect_files(paths: list[str]) -> dict[str, Any]:
    # Implementation here
    pass

agent = Agent(
    system_prompt="You delete files older than 5 days",
    tools=[DeleteTool("myapp").delete_files, inspect_files],
    callback_handler=None,
)

...
```

인터럽트는 [직접 도구 호출](tools/using-tools.md#direct-method-calls)(예: `agent.tool.my_tool()` 같은 호출)에서는 지원되지 않습니다.

### 구성 요소

도구 인터럽트는 훅 인터럽트와 동일하게 동작하지만 두 가지 차이가 있습니다. 도구는 `event` 대신 `context`를 받으며, 인터럽트 이름은 이벤트의 모든 훅에 걸쳐서가 아니라 하나의 도구 정의 안에서만 고유하면 됩니다. 도구 컨텍스트에 대한 자세한 내용은 [ToolContext](tools/custom-tools.md#toolcontext)를 참고하십시오.
-   `tool_context` - 인터럽트 호출을 정의하는 Strands 객체입니다
-   `tool_context.interrupt` - 고유한 이름과 선택적인 reason으로 인터럽트를 발생시킵니다
    -   `name`은 같은 도구 정의에 설정된 인터럽트 호출 사이에서만 고유하면 됩니다. 그래도 에이전트 외부에서 응답을 구성할 때 호출을 더 쉽게 구분할 수 있도록 인터럽트에 네임스페이스를 붙이는 것이 좋습니다.
### 규칙

Strands는 도구 인터럽트에 대해 다음 규칙을 적용합니다.
-   동시에 실행되는 모든 도구가 실행됩니다
-   동시에 실행되는 모든 도구는 인터럽트할 수 있습니다
-   하나의 도구는 여러 인터럽트를 발생시킬 수 있지만 한 번에 하나씩만 가능합니다
    -   즉, 하나의 도구 안에서 인터럽트하고, 그 인터럽트에 응답한 다음, 다시 인터럽트할 수 있습니다.

## 세션 관리(Session Management)

세션 매니저로 인터럽트 상태를 영속화하면 사용자가 나중에 새 에이전트 세션에서 응답할 수 있습니다. 응답 자체도 영속화할 수 있으므로, 신뢰(trust)한 승인에 대해서는 이후 도구 호출에서 다시 묻지 않습니다.

세션 상태는 신뢰할 수 있는 입력으로 취급되므로, 복제한 저장소 안의 세션 파일처럼 신뢰할 수 없는 출처의 세션은 불러오지 마십시오.
```python
##### server.py #####

import json
from typing import Any

from strands import Agent, tool
from strands.agent import AgentResult
from strands.hooks import BeforeToolCallEvent, HookProvider, HookRegistry
from strands.session import FileSessionManager
from strands.types.agent import AgentInput

@tool
def delete_files(paths: list[str]) -> bool:
    # Implementation here
    pass

@tool
def inspect_files(paths: list[str]) -> dict[str, Any]:
    # Implementation here
    pass

class ApprovalHook(HookProvider):
    def __init__(self, app_name: str) -> None:
        self.app_name = app_name

    def register_hooks(self, registry: HookRegistry, **kwargs: Any) -> None:
        registry.add_callback(BeforeToolCallEvent, self.approve)

    def approve(self, event: BeforeToolCallEvent) -> None:
        if event.tool_use["name"] != "delete_files":
            return

        if event.agent.state.get(f"{self.app_name}-approval") == "t":  # (t)rust
            return

        approval = event.interrupt(f"{self.app_name}-approval", reason={"paths": event.tool_use["input"]["paths"]})
        if approval.lower() not in ["y", "t"]:
            event.cancel_tool = "User denied permission to delete files"

        event.agent.state.set(f"{self.app_name}-approval", approval.lower())

def server(prompt: AgentInput) -> AgentResult:
    agent = Agent(
        hooks=[ApprovalHook("myapp")],
        session_manager=FileSessionManager(session_id="myapp", storage_dir="/path/to/storage"),
        system_prompt="You delete files older than 5 days",
        tools=[delete_files, inspect_files],
        callback_handler=None,
    )
    return agent(prompt)

##### client.py #####

def client(paths: list[str]) -> AgentResult:
    result = server(f"paths=<{paths}>")

    while True:
        if result.stop_reason != "interrupt":
            break

        responses = []
        for interrupt in result.interrupts:
            if interrupt.name == "myapp-approval":
                user_input = input(f"Do you want to delete {interrupt.reason['paths']} (t/y/N): ")
                responses.append({
                    "interruptResponse": {
                        "interruptId": interrupt.id,
                        "response": user_input
                    }
                })

        result = server(responses)

    return result

paths = ["a/b/c.txt", "d/e/f.txt"]
result = client(paths)
print(f"MESSAGE: {json.dumps(result.message)}")
```
### 구성 요소

세션으로 인터럽트를 관리하는 데는 다음 핵심 구성 요소가 사용됩니다.
-   `session_manager` - 에이전트 종료와 시작 사이에 에이전트의 인터럽트 상태를 자동으로 영속화합니다
    -   자세한 내용은 [세션 관리](agents/session-management.md)를 참고하십시오.
-   `agent.state` - 인터럽트 응답을 영속화하는 데 사용할 수 있는 범용 키-값 저장소입니다
    -   이후 도구 호출에서 `agent.state`에 저장된 응답을 참조하여 다시 인터럽트가 필요한지 판단할 수 있습니다. 자세한 내용은 [에이전트 상태](agents/state.md#agent-state)를 참고하십시오.
## MCP Elicitation

MCP 도구 호출 중에 사용자에게서 추가 정보를 받으려면 elicitation을 사용합니다. MCP 서버가 연결된 클라이언트에 elicitation 요청을 보내면 elicitation 콜백이 이를 처리합니다. 자세한 내용은 [MCP Elicitation](tools/mcp-tools.md#elicitation)을 참고하십시오.

## 멀티 에이전트 시스템

인터럽트는 여기에 나온 것과 동일한 인터페이스로 스웜(swarm)과 그래프(graph) 오케스트레이션에서도 동작합니다. `BeforeNodeCallEvent` 훅이나 노드 내부에서 인터럽트를 발생시킵니다. 스웜과 그래프 예제는 [멀티 에이전트 시스템의 인터럽트](interrupts-multi-agent.md)를 참고하십시오.

## 관련 페이지

- [Agent Loop](agents/agent-loop.md) (공유 태그 3개)
- [Hook events](agents/hooks-events.md) (공유 태그 3개)
- [Hooks](agents/hooks.md) (공유 태그 3개)
- [Interrupts in Multi-Agent Systems](interrupts-multi-agent.md) (공유 태그 3개)
- [Steering](agents/interventions/steering.md) (공유 태그 3개)
- [Interventions](agents/interventions.md) (공유 태그 3개)
- [Build a custom plugin](plugins/custom-plugins.md) (공유 태그 2개)
- [Plugins](plugins.md) (공유 태그 2개)
- [Production Lifecycle Controls](agents/lifecycle-controls.md) (공유 태그 2개)
- [Retry Strategies](agents/retry-strategies.md) (공유 태그 2개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/interrupt.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/interrupt.py)
- [harness-sdk/strands-py/src/strands/types/interrupt.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/types/interrupt.py)

