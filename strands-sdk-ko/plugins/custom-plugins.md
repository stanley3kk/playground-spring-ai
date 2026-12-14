> 원문: https://strandsagents.com/docs/user-guide/sdk/plugins/custom-plugins/

# 사용자 지정 플러그인

플러그인은 훅(hook)과 도구(tool)를 하나의 재사용 가능한 객체로 묶어 에이전트에 연결할 수 있게 합니다. 플러그인은 Agent 클래스가 노출하는 저수준 프리미티브인 `model`, `system_prompt`, `messages`, `tools`, `hooks`를 대상으로 동작합니다. 내장 플러그인이 맞지 않는 경우 직접 만들어 배포할 수 있습니다. 플러그인을 커뮤니티와 공유하려면 [Get Featured](https://strandsagents.com/docs/integrations/get-featured/)를 참고하세요.

## 플러그인 사용하기

플러그인은 초기화 시 `plugins` 매개변수를 통해 에이전트에 전달합니다.
```python
from strands import Agent
from strands.vended_plugins.steering import LLMSteeringHandler

# Create an agent with plugins
agent = Agent(
    tools=[my_tool],
    plugins=[LLMSteeringHandler(system_prompt="Guide the agent...")]
)
```
## 플러그인 만들기

### 기본 플러그인 구조

플러그인은 `Plugin` 기반 클래스를 상속하고 `name` 속성을 정의하는 클래스입니다. 예를 들어 간단한 로깅 플러그인은 다음과 같습니다.
```python
from strands import Agent, tool
from strands.plugins import Plugin, hook
from strands.hooks import BeforeToolCallEvent, AfterToolCallEvent

class LoggingPlugin(Plugin):
    """A plugin that logs all tool calls and provides a utility tool."""

    name = "logging-plugin"

    @hook
    def log_before_tool(self, event: BeforeToolCallEvent) -> None:
        """Called before each tool execution."""
        print(f"[LOG] Calling tool: {event.tool_use['name']}")
        print(f"[LOG] Input: {event.tool_use['input']}")

    @hook
    def log_after_tool(self, event: AfterToolCallEvent) -> None:
        """Called after each tool execution."""
        print(f"[LOG] Tool completed: {event.tool_use['name']}")

    @tool
    def debug_print(self, message: str) -> str:
        """Print a debug message.

        Args:
            message: The message to print
        """
        print(f"[DEBUG] {message}")
        return f"Printed: {message}"

# Using the plugin
agent = Agent(plugins=[LoggingPlugin()])
agent("Calculate 2 + 2 and print the result")
```
### 연결 시 일어나는 일

플러그인을 만들어 에이전트에 연결하면 다음과 같은 일이 일어납니다.
1.  **탐색(Discovery)**: 플러그인이 생성될 때 `Plugin` 기반 클래스가 `@hook`과 `@tool`로 데코레이트된 메서드를 검색합니다
2.  **초기화(Initialization)**: 사용자 지정 설정을 위해 `init_agent(agent)` 메서드가 호출됩니다
3.  **훅 등록(Hook Registration)**: 각 `@hook` 메서드가 이벤트 타입 힌트에 따라 에이전트의 훅 레지스트리에 등록됩니다
4.  **도구 등록(Tool Registration)**: 각 `@tool` 메서드가 에이전트의 도구 목록에 추가됩니다

> **다이어그램:** 플러그인을 에이전트에 연결할 때 일어나는 일입니다. 플러그인의 init 메서드가 먼저 실행되며 에이전트의 프리미티브(모델, 시스템 프롬프트, 메시지)를 설정할 수 있습니다. 플러그인의 훅은 에이전트의 훅 레지스트리에 들어가 라이프사이클 이벤트에서 실행되고, 도구는 마지막으로 에이전트의 도구 레지스트리에 들어가 모델이 호출할 수 있게 됩니다. TypeScript에는 별도의 훅 단계가 없으며, init 메서드가 agent.addHook()으로 직접 훅을 등록합니다.

### 플러그인에 훅 등록하기
#### `@hook` 데코레이터

`@hook` 데코레이터는 메서드를 훅 콜백으로 표시합니다. 이벤트 타입은 타입 힌트에서 자동으로 추론됩니다.

```python
from strands.plugins import Plugin, hook
from strands.hooks import BeforeModelCallEvent, AfterModelCallEvent

class ModelMonitorPlugin(Plugin):
    name = "model-monitor"

    @hook
    def before_model(self, event: BeforeModelCallEvent) -> None:
        """Event type inferred from type hint."""
        print("Model call starting...")

    @hook
    def on_model_event(self, event: BeforeModelCallEvent | AfterModelCallEvent) -> None:
        """Handle multiple event types with a union."""
        print(f"Model event: {type(event).__name__}")
```

### 훅과 도구 수동 등록

더 세밀하게 제어하려면 `init_agent` 메서드에서 훅과 도구를 직접 등록할 수 있습니다.
```python
from strands.plugins import Plugin
from strands.hooks import BeforeToolCallEvent

class ManualPlugin(Plugin):
    name = "manual-plugin"

    def __init__(self, verbose: bool = False):
        super().__init__()
        self.verbose = verbose

    def init_agent(self, agent: "Agent") -> None:
        # Conditionally register additional hooks
        if self.verbose:
            agent.add_hook(self.verbose_log, BeforeToolCallEvent)

        # Access agent properties
        print(f"Attached to agent with {len(agent.tool_names)} tools")

    def verbose_log(self, event: BeforeToolCallEvent) -> None:
        print(f"[VERBOSE] {event.tool_use}")
```
### 플러그인 상태 관리

플러그인은 에이전트 호출 간에 유지되는 상태를 가질 수 있습니다. 직렬화하거나 공유해야 하는 상태에는 [에이전트 상태](../agents/state.md) 메커니즘을 사용하세요.
```python
from strands import Agent
from strands.plugins import Plugin, hook
from strands.hooks import BeforeToolCallEvent, AfterToolCallEvent

class MetricsPlugin(Plugin):
    """Track tool execution metrics using agent state."""

    name = "metrics-plugin"

    def init_agent(self, agent: "Agent") -> None:
        # Initialize state values if not present
        if "metrics_call_count" not in agent.state:
            agent.state.set("metrics_call_count", 0)

    @hook
    def count_calls(self, event: BeforeToolCallEvent) -> None:
        current = event.agent.state.get("metrics_call_count", 0)
        event.agent.state.set("metrics_call_count", current + 1)

# Usage
agent = Agent(plugins=[MetricsPlugin()])
agent("Do some work")
print(f"Tool calls: {agent.state.get('metrics_call_count')}")
```
상태 관리에 대한 자세한 내용은 [에이전트 상태](../agents/state.md)를 참고하세요.

### 비동기 플러그인 초기화

플러그인은 비동기 초기화를 수행할 수 있습니다.
```python
import asyncio
from strands.plugins import Plugin, hook
from strands.hooks import BeforeToolCallEvent

class AsyncConfigPlugin(Plugin):
    name = "async-config"

    async def init_agent(self, agent: "Agent") -> None:
        # Async initialization
        self.config = await self.load_config()

    async def load_config(self) -> dict:
        await asyncio.sleep(0.1)  # Simulate async operation
        return {"setting": "value"}

    @hook
    def use_config(self, event: BeforeToolCallEvent) -> None:
        print(f"Config: {self.config}")
```
## 다음 단계

-   [훅](../agents/hooks.md) - 기반이 되는 훅 시스템에 대해 알아봅니다
-   [에이전트 상태](../agents/state.md) - 플러그인 상태를 영속화하고 공유합니다
-   [Get Featured](https://strandsagents.com/docs/integrations/get-featured/) - 플러그인을 커뮤니티와 공유합니다

## 관련 페이지

- [플러그인](../plugins.md) (공유 태그 2개)
- [에이전트 루프](../agents/agent-loop.md) (공유 태그 2개)
- [훅 이벤트](../agents/hooks-events.md) (공유 태그 2개)
- [훅](../agents/hooks.md) (공유 태그 2개)
- [GoalLoop](goal-loop.md) (공유 태그 2개)
- [인터럽트](../interrupts.md) (공유 태그 2개)
- [멀티 에이전트 시스템의 인터럽트](../interrupts-multi-agent.md) (공유 태그 2개)
- [스티어링(Steering)](../agents/interventions/steering.md) (공유 태그 2개)
- [인터벤션(Interventions)](../agents/interventions.md) (공유 태그 2개)
- [훅](../bidi/hooks.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/plugins/plugin.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/plugins/plugin.py)

