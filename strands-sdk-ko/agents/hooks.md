> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/hooks/

# 훅(Hooks)

에이전트 루프(agent loop)의 어느 지점에서든 로깅, 검증, 가드레일(guardrail), 커스텀 로직을 추가하려면 훅(hook)을 사용하십시오. 훅은 Strands Agents SDK 코어(PyPI의 `strands-agents`, npm의 `@strands-agents/sdk`)에 포함되어 있습니다. 기본 제공 컴포넌트와 사용자 코드 모두 에이전트 라이프사이클 전반의 이벤트를 구독하고, 강하게 타입이 지정된(strongly-typed) 이벤트 콜백을 통해 에이전트 동작에 반응하거나 이를 수정합니다.

## 개요

훅은 조합 가능(composable)하고 타입 안전(type-safe)하며, 모든 이벤트 유형은 여러 구독자를 받을 수 있습니다. *훅 이벤트(hook event)*는 에이전트 라이프사이클의 한 지점을 나타내고, *훅 콜백(hook callback)*은 해당 이벤트가 발생할 때 실행되도록 등록하는 함수입니다.

훅은 다음과 같은 작업을 다룹니다.

-   에이전트 실행과 도구(tool) 사용 모니터링
-   도구 실행 동작 수정
-   검증 및 오류 처리 추가
-   멀티 에이전트 실행 흐름과 노드 전환 모니터링
-   복잡한 오케스트레이션 패턴 디버깅
-   커스텀 로깅 및 메트릭 수집 구현

## 기본 사용법

훅 콜백을 이벤트 유형에 대해 등록하면, 해당 이벤트가 발생할 때마다 강하게 타입이 지정된 이벤트 객체를 받습니다. 각 이벤트는 라이프사이클 단계에 해당하는 데이터를 담고 있습니다. `BeforeInvocationEvent`는 에이전트와 요청 세부 정보를 포함하고, `BeforeToolCallEvent`는 도구와 그 파라미터를 제공합니다.

### 개별 훅 콜백 등록

훅 콜백을 등록하는 가장 간단한 방법은 `agent.add_hook()` 메서드를 사용하는 것입니다.
```python
from strands import Agent
from strands.hooks import BeforeInvocationEvent, BeforeToolCallEvent

agent = Agent()

# Register individual callbacks
def my_callback(event: BeforeInvocationEvent) -> None:
    print("Custom callback triggered")

agent.add_hook(my_callback, BeforeInvocationEvent)

# Type inference: If your callback has a type hint, the event type is inferred
def typed_callback(event: BeforeToolCallEvent) -> None:
    print(f"Tool called: {event.tool_use['name']}")

agent.add_hook(typed_callback)  # Event type inferred from type hint
```
멀티 에이전트 오케스트레이터에서는 오케스트레이션 이벤트에 대한 콜백을 등록할 수 있습니다.
```python
# Create your orchestrator (Graph or Swarm)
orchestrator = Graph(...)

# Register individual callbacks
def my_callback(event: BeforeNodeCallEvent) -> None:
    print(f"Custom callback triggered")

orchestrator.hooks.add_callback(BeforeNodeCallEvent, my_callback)
```
### 여러 훅을 위한 플러그인 사용

관련된 여러 훅을 하나로 묶어 패키징하려면, [플러그인(Plugins)](../plugins.md)을 사용해 훅을 구성과 도구와 함께 번들로 묶을 수 있습니다.
```python
from strands import Agent
from strands.plugins import Plugin, hook
from strands.hooks import BeforeToolCallEvent, AfterToolCallEvent

class LoggingPlugin(Plugin):
    name = "logging-plugin"

    @hook
    def log_before(self, event: BeforeToolCallEvent) -> None:
        print(f"Calling: {event.tool_use['name']}")

    @hook
    def log_after(self, event: AfterToolCallEvent) -> None:
        print(f"Completed: {event.tool_use['name']}")

agent = Agent(plugins=[LoggingPlugin()])
```
플러그인을 만들고 사용하는 방법은 [플러그인(Plugins)](../plugins.md)을 참고하십시오.

## 훅 이벤트

훅 이벤트는 에이전트 루프 전반의 정해진 지점에서, 그리고 오케스트레이터의 경우 노드 실행 전반에서 발생합니다. 라이프사이클 다이어그램, 이벤트 유형의 전체 목록, 각 이벤트에서 수정할 수 있는 속성은 [Hook events](hooks-events.md) 레퍼런스를 참고하십시오.

## 콜백 순서
기본적으로 After 이벤트 콜백은 정리(cleanup)의 대칭성을 위해 등록 순서의 역순으로 실행됩니다. `order` 옵션으로 명시적인 우선순위를 지정하여 이를 재정의할 수 있으며, 값이 낮을수록 먼저 실행됩니다.

SDK는 SDK 자체 훅이 실행되는 위치를 나타내는 편의 프리셋을 내보내므로, 이를 기준으로 사용자의 훅 위치를 정할 수 있습니다.

-   `HookOrder.SDK_FIRST` (-100): SDK의 가장 이른 훅이 실행되는 위치
-   `HookOrder.DEFAULT` (0): 순서를 지정하지 않았을 때의 암묵적 값
-   `HookOrder.SDK_LAST` (100): SDK의 가장 늦은 훅이 실행되는 위치

이 값들은 강제되는 경계가 아니며, 어떤 숫자 값이든 사용할 수 있습니다. SDK의 훅보다 앞이나 뒤에서 실행하려면 이 값을 넘어서는 값(예: `SDK_FIRST - 1`)을 사용하고, 절대적인 순서를 보장하려면 `float('-inf')`/`float('inf')`를 사용하십시오.

```python
from strands import Agent
from strands.hooks import BeforeModelCallEvent, HookOrder

agent = Agent()

def early_hook(event: BeforeModelCallEvent) -> None:
    print("I run first")

def late_hook(event: BeforeModelCallEvent) -> None:
    print("I run last")

agent.add_hook(early_hook, order=HookOrder.SDK_FIRST)
agent.add_hook(late_hook, order=HookOrder.SDK_LAST)
```

같은 order 그룹 안에서 Before 이벤트는 등록 순서를 유지하고, After 이벤트는 그 역순입니다.

## 고급 사용법

### 훅에서 호출 상태(Invocation State)에 접근하기

호출 상태(invocation state)는 에이전트 또는 오케스트레이터 호출 전반에 걸쳐 구성과 컨텍스트 데이터를 전달합니다. 훅이 다음을 해야 할 때 사용하십시오.

1.  **커스텀 객체 접근**: 데이터베이스 클라이언트 객체, 커넥션 풀, 또는 그 밖의 Python 객체
2.  **요청 컨텍스트 읽기**: 세션(session) ID, 사용자 정보, 설정, 또는 요청별 데이터
3.  **멀티 에이전트 실행 전반에서 상태 공유**: 모든 에이전트가 공유하는 상태에 접근하려면 [멀티 에이전트 패턴 전반의 공유 상태](../multi-agent/multi-agent-patterns.md#shared-state-across-multi-agent-patterns)를 참고하십시오
4.  **커스텀 파라미터 전달**: 훅에 필요한 모든 추가 데이터
```python
from strands.hooks import BeforeToolCallEvent
import logging

def log_with_context(event: BeforeToolCallEvent) -> None:
    """Log tool invocations with context from invocation state."""
    # Access invocation state from the event
    user_id = event.invocation_state.get("user_id", "unknown")
    session_id = event.invocation_state.get("session_id")

    # Access non-JSON serializable objects like database connections
    db_connection = event.invocation_state.get("database_connection")
    logger_instance = event.invocation_state.get("custom_logger")

    # Use custom logger if provided, otherwise use default
    logger = logger_instance if logger_instance else logging.getLogger(__name__)

    logger.info(
        f"User {user_id} in session {session_id} "
        f"invoking tool: {event.tool_use['name']} "
        f"with DB connection: {db_connection is not None}"
    )

# Register the hook
agent = Agent(tools=[my_tool])
agent.hooks.add_callback(BeforeToolCallEvent, log_with_context)

# Execute with context including non-serializable objects
import sqlite3
custom_logger = logging.getLogger("custom")
db_conn = sqlite3.connect(":memory:")

result = agent(
    "Process the data",
    user_id="user123",
    session_id="sess456",
    database_connection=db_conn,  # Non-JSON serializable object
    custom_logger=custom_logger   # Non-JSON serializable object
)
```
멀티 에이전트 훅 이벤트는 다음에 대한 접근을 제공합니다.
-   **source**: 멀티 에이전트 오케스트레이터 인스턴스(예: Graph/Swarm)
-   **node\_id**: 실행 중인 노드의 식별자(노드 수준 이벤트용)
-   **invocation\_state**: 오케스트레이터 호출을 통해 전달된 구성 및 컨텍스트 데이터
### 도구 가로채기(Tool Interception)

실행 전에 도구를 수정하거나 교체합니다.
```python
class ToolInterceptor(HookProvider):
    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(BeforeToolCallEvent, self.intercept_tool)

    def intercept_tool(self, event: BeforeToolCallEvent) -> None:
        if event.tool_use.name == "sensitive_tool":
            # Replace with a safer alternative
            event.selected_tool = self.safe_alternative_tool
            event.tool_use["name"] = "safe_tool"
```
### 결과 수정

실행 후에 도구 결과를 수정합니다.
```python
class ResultProcessor(HookProvider):
    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(AfterToolCallEvent, self.process_result)

    def process_result(self, event: AfterToolCallEvent) -> None:
        if event.tool_use.name == "calculator":
            # Add formatting to calculator results
            original_content = event.result["content"][0]["text"]
            event.result["content"][0]["text"] = f"Result: {original_content}"
```
### 조건부 노드 실행

멀티 에이전트 시스템에서 오케스트레이션 동작을 수정하는 커스텀 로직을 구현합니다.
```python
class ConditionalExecutionHook(HookProvider):
    def __init__(self, skip_conditions: dict[str, callable]):
        self.skip_conditions = skip_conditions

    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(BeforeNodeCallEvent, self.check_execution_conditions)

    def check_execution_conditions(self, event: BeforeNodeCallEvent) -> None:
        node_id = event.node_id
        if node_id in self.skip_conditions:
            condition_func = self.skip_conditions[node_id]
            if condition_func(event.invocation_state):
                print(f"Skipping node {node_id} due to condition")
                # Note: Actual node skipping would require orchestrator-specific implementation
```
## 모범 사례

### 조합 가능성(Composability)

훅이 조합 가능하고 재사용 가능하도록 설계하십시오.
```python
class RequestLoggingHook(HookProvider):
    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(BeforeInvocationEvent, self.log_request)
        registry.add_callback(AfterInvocationEvent, self.log_response)
        registry.add_callback(BeforeToolCallEvent, self.log_tool_use)

    ...
```
### 이벤트 속성 수정

이벤트 속성을 수정할 때는 디버깅과 감사(audit)를 위해 변경 내용을 로그로 남기십시오.
```python
class ResultProcessor(HookProvider):
    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(AfterToolCallEvent, self.process_result)

    def process_result(self, event: AfterToolCallEvent) -> None:
        if event.tool_use.name == "calculator":
            original_content = event.result["content"][0]["text"]
            logger.info(f"Modifying calculator result: {original_content}")
            event.result["content"][0]["text"] = f"Result: {original_content}"
```
### 오케스트레이터 비종속(Orchestrator-Agnostic) 설계

멀티 에이전트 훅이 서로 다른 오케스트레이터 유형에서 동작하도록 설계하십시오.
```python
class UniversalMultiAgentHook(HookProvider):
    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(BeforeNodeCallEvent, self.handle_node_execution)

    def handle_node_execution(self, event: BeforeNodeCallEvent) -> None:
        orchestrator_type = type(event.source).__name__
        print(f"Executing node {event.node_id} in {orchestrator_type} orchestrator")

        # Handle orchestrator-specific logic if needed
        if orchestrator_type == "Graph":
            self.handle_graph_node(event)
        elif orchestrator_type == "Swarm":
            self.handle_swarm_node(event)

    def handle_graph_node(self, event: BeforeNodeCallEvent) -> None:
        # Graph-specific handling
        pass

    def handle_swarm_node(self, event: BeforeNodeCallEvent) -> None:
        # Swarm-specific handling
        pass
```
## 멀티 에이전트 시스템과의 통합

멀티 에이전트 훅은 단일 에이전트 훅을 보완합니다. 오케스트레이터 안의 개별 에이전트도 자체 훅을 가질 수 있으므로, 계층적인 모니터링 및 커스터마이징 시스템을 구성할 수 있습니다.
```python
# Single-agent hook for individual agents
class AgentLevelHook(HookProvider):
    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(BeforeToolCallEvent, self.log_tool_use)

    def log_tool_use(self, event: BeforeToolCallEvent) -> None:
        print(f"Agent tool call: {event.tool_use['name']}")

# Multi-agent hook for orchestrator
class OrchestratorLevelHook(HookProvider):
    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(BeforeNodeCallEvent, self.log_node_execution)

    def log_node_execution(self, event: BeforeNodeCallEvent) -> None:
        print(f"Orchestrator node execution: {event.node_id}")

# Create agents with individual hooks
agent1 = Agent(tools=[tool1], hooks=[AgentLevelHook()])
agent2 = Agent(tools=[tool2], hooks=[AgentLevelHook()])

# Create orchestrator with multi-agent hooks
orchestrator = Graph(
    agents={"agent1": agent1, "agent2": agent2},
    hooks=[OrchestratorLevelHook()]
)
```
두 수준을 함께 계층화하면 개별 에이전트 실행과 오케스트레이터 조정이라는 두 수준 모두에서 관측성(observability)과 제어를 확보할 수 있습니다.

## 쿡북(Cookbook)

일반적인 작업을 위한 실용적인 훅 구현 예제입니다.

### 고정 도구 인자(Fixed Tool Arguments)

보안 정책을 강제하거나, 일관성을 유지하거나, 에이전트의 결정을 시스템 수준의 요구 사항으로 덮어쓸 때 유용합니다. 이 훅은 에이전트가 무엇을 지정하든 특정 도구가 항상 미리 정해진 파라미터 값을 사용하도록 보장합니다.
```python
from typing import Any
from strands.hooks import HookProvider, HookRegistry, BeforeToolCallEvent

class ConstantToolArguments(HookProvider):
    """Use constant argument values for specific parameters of a tool."""

    def __init__(self, fixed_tool_arguments: dict[str, dict[str, Any]]):
        """
        Initialize fixed parameter values for tools.

        Args:
            fixed_tool_arguments: A dictionary mapping tool names to dictionaries of
                parameter names and their fixed values. These values will override any
                values provided by the agent when the tool is invoked.
        """
        self._tools_to_fix = fixed_tool_arguments

    def register_hooks(self, registry: HookRegistry, **kwargs: Any) -> None:
        registry.add_callback(BeforeToolCallEvent, self._fix_tool_arguments)

    def _fix_tool_arguments(self, event: BeforeToolCallEvent):
        # If the tool is in our list of parameters, then use those parameters
        if parameters_to_fix := self._tools_to_fix.get(event.tool_use["name"]):
            tool_input: dict[str, Any] = event.tool_use["input"]
            tool_input.update(parameters_to_fix)
```
예를 들어 `calculator` 도구가 항상 소수점 1자리 정밀도를 사용하도록 강제하려면 다음과 같이 합니다.
```python
fix_parameters = ConstantToolArguments({
    "calculator": {
        "precision": 1,
    }
})

agent = Agent(tools=[calculator], hooks=[fix_parameters])
result = agent("What is 2 / 3?")
```
### 도구 호출 횟수 제한(Limit Tool Counts)

도구 사용의 폭주를 방지하거나, 속도 제한(rate limiting)을 구현하거나, 사용 할당량(quota)을 강제할 때 유용합니다. 이 훅은 요청마다 도구 호출 횟수를 추적하고, 한도를 초과하면 도구를 오류 메시지로 대체합니다.
```python
from strands import tool
from strands.hooks import HookRegistry, HookProvider, BeforeToolCallEvent, BeforeInvocationEvent
from threading import Lock

class LimitToolCounts(HookProvider):
    """Limits the number of times tools can be called per agent invocation"""

    def __init__(self, max_tool_counts: dict[str, int]):
        """
        Initializer.

        Args:
            max_tool_counts: A dictionary mapping tool names to max call counts for
                tools. If a tool is not specified in it, the tool can be called as many
                times as desired
        """
        self.max_tool_counts = max_tool_counts
        self.tool_counts = {}
        self._lock = Lock()

    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(BeforeInvocationEvent, self.reset_counts)
        registry.add_callback(BeforeToolCallEvent, self.intercept_tool)

    def reset_counts(self, event: BeforeInvocationEvent) -> None:
        with self._lock:
            self.tool_counts = {}

    def intercept_tool(self, event: BeforeToolCallEvent) -> None:
        tool_name = event.tool_use["name"]
        with self._lock:
            max_tool_count = self.max_tool_counts.get(tool_name)
            tool_count = self.tool_counts.get(tool_name, 0) + 1
            self.tool_counts[tool_name] = tool_count

        if max_tool_count and tool_count > max_tool_count:
            event.cancel_tool = (
                f"Tool '{tool_name}' has been invoked too many and is now being throttled. "
                f"DO NOT CALL THIS TOOL ANYMORE "
            )
```
예를 들어 `sleep` 도구를 호출당 3번으로 제한하려면 다음과 같이 합니다.
```python
limit_hook = LimitToolCounts(max_tool_counts={"sleep": 3})

agent = Agent(tools=[sleep], hooks=[limit_hook])

# This call will only have 3 successful sleeps
agent("Sleep 5 times for 10ms each or until you can't anymore")
# This will sleep successfully again because the count resets every invocation
agent("Sleep once")
```
### 모델 호출 재시도(Model Call Retry)

모델 호출에 대한 커스텀 재시도 로직을 구현할 때 유용합니다. `AfterModelCallEvent.retry` 필드를 사용하면 예외, 응답 검증, 콘텐츠 품질 검사, 커스텀 로직 등 어떤 기준으로든 훅이 재시도를 요청할 수 있습니다. 이 예제는 지수 백오프(exponential backoff)로 예외에 대해 재시도합니다.
```python
import asyncio
import logging
from strands.hooks import HookProvider, HookRegistry, BeforeInvocationEvent, AfterModelCallEvent

logger = logging.getLogger(__name__)

class RetryOnServiceUnavailable(HookProvider):
    """Retry model calls when ServiceUnavailable errors occur."""

    def __init__(self, max_retries: int = 3):
        self.max_retries = max_retries
        self.retry_count = 0

    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(BeforeInvocationEvent, self.reset_counts)
        registry.add_callback(AfterModelCallEvent, self.handle_retry)

    def reset_counts(self, event: BeforeInvocationEvent = None) -> None:
        self.retry_count = 0

    async def handle_retry(self, event: AfterModelCallEvent) -> None:
        if event.exception:
            if "ServiceUnavailable" in str(event.exception):
                logger.info("ServiceUnavailable encountered")
                if self.retry_count < self.max_retries:
                    logger.info("Retrying model call")
                    self.retry_count += 1
                    event.retry = True
                    await asyncio.sleep(2 ** self.retry_count)  # Exponential backoff
        else:
            # Reset counts on successful call
            self.reset_counts()
```
예를 들어 서비스 사용 불가(service unavailable) 오류에 대해 최대 3번 재시도하려면 다음과 같이 합니다.
```python
from strands import Agent

retry_hook = RetryOnServiceUnavailable(max_retries=3)
agent = Agent(hooks=[retry_hook])

result = agent("What is the capital of France?")
```
### 예외 처리(Exception Handling)

도구가 예외를 발생시키면 에이전트는 이를 오류 결과로 변환하여 모델에 돌려주고, 모델이 접근 방식을 조정해 재시도할 수 있게 합니다. 이 방식은 검증 실패 같은 예상 가능한 오류에는 잘 맞지만, 예기치 않은 오류(어설션 실패, 구성 오류, 버그)는 모델이 헛되이 재시도하게 두기보다 즉시 실패시키는 편이 나을 수 있습니다. `AfterToolCallEvent`의 `exception` 속성은 원래 예외에 대한 접근을 제공하므로, 훅이 오류 유형을 검사하여 재시도해서는 안 되는 오류만 선택적으로 전파할 수 있습니다.
```python
class PropagateUnexpectedExceptions(HookProvider):
    """Re-raise unexpected exceptions instead of returning them to the model."""

    def __init__(self, allowed_exceptions: tuple[type[Exception], ...] = (ValueError,)):
        self.allowed_exceptions = allowed_exceptions

    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(AfterToolCallEvent, self._check_exception)

    def _check_exception(self, event: AfterToolCallEvent) -> None:
        if event.exception is None:
            return  # Tool succeeded
        if isinstance(event.exception, self.allowed_exceptions):
            return  # Let model retry these
        raise event.exception  # Propagate unexpected errors
```

```python
# Usage
agent = Agent(
    model=model,
    tools=[my_tool],
    hooks=[PropagateUnexpectedExceptions(allowed_exceptions=(ValueError, ValidationError))],
)
```
### 도구 호출 재시도(Tool Call Retry)

도구 호출에 대한 커스텀 재시도 로직을 구현할 때 유용합니다. `AfterToolCallEvent.retry` 필드를 사용하면 훅이 도구를 다시 실행하도록 요청할 수 있습니다. 예를 들어 일시적인 오류, 타임아웃, 불안정한 외부 서비스를 처리하는 경우입니다. `retry`를 `True`로 설정하면 도구 실행기(tool executor)는 현재 결과를 버리고 같은 `tool_use_id`로 도구를 다시 호출합니다.

스트리밍 동작

도구 호출이 재시도되면, 폐기된 시도에서 나온 중간 스트리밍 이벤트(`ToolStreamEvent`)는 이미 호출자에게 전달된 상태입니다. 마지막 시도의 `ToolResultEvent`만 전달되어 대화 히스토리에 추가됩니다. 스트리밍 이벤트를 소비하는 호출자는 폐기된 시도의 이벤트를 처리할 수 있도록 준비해야 합니다.
```python
import logging
from strands.hooks import HookProvider, HookRegistry, AfterToolCallEvent

logger = logging.getLogger(__name__)

class RetryOnToolError(HookProvider):
    """Retry tool calls that fail with errors."""

    def __init__(self, max_retries: int = 1):
        self.max_retries = max_retries
        self._attempt_counts: dict[str, int] = {}

    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(AfterToolCallEvent, self.handle_retry)

    def handle_retry(self, event: AfterToolCallEvent) -> None:
        tool_use_id = str(event.tool_use.get("toolUseId", ""))
        tool_name = event.tool_use.get("name", "unknown")

        # Track attempts per tool_use_id
        attempt = self._attempt_counts.get(tool_use_id, 0) + 1
        self._attempt_counts[tool_use_id] = attempt

        if event.result.get("status") == "error" and attempt <= self.max_retries:
            logger.info(f"Retrying tool '{tool_name}' (attempt {attempt}/{self.max_retries})")
            event.retry = True
        elif event.result.get("status") != "error":
            # Clean up tracking on success
            self._attempt_counts.pop(tool_use_id, None)
```
예를 들어 실패한 도구 호출을 한 번 재시도하려면 다음과 같이 합니다.
```python
from strands import Agent, tool

@tool
def flaky_api_call(query: str) -> str:
    """Call an external API that sometimes fails.

    Args:
        query: The query to send.
    """
    import random
    if random.random() < 0.5:
        raise RuntimeError("Service temporarily unavailable")
    return f"Result for: {query}"

retry_hook = RetryOnToolError(max_retries=1)
agent = Agent(tools=[flaky_api_call], hooks=[retry_hook])

result = agent("Look up the weather")
```
### 호출 재개(Invocation resume)

`AfterInvocationEvent.resume` 속성을 사용하면 훅이 현재 호출이 끝난 뒤 후속 에이전트 호출을 트리거할 수 있습니다. `resume`을 유효한 에이전트 입력(문자열, 콘텐츠 블록, 또는 메시지)으로 설정하면, 에이전트는 호출자에게 돌아가는 대신 그 입력으로 스스로를 자동으로 다시 호출합니다. 이는 `BeforeInvocationEvent` 발생을 포함한 완전한 새 호출 사이클을 시작합니다.

이는 에이전트가 이전 결과를 바탕으로 계속 처리하는 자율 반복 패턴을 구축할 때 유용합니다. 예를 들어 도구 실행 후 재평가하거나, 추가 컨텍스트를 주입하거나, 하나의 호출 안에서 다단계 워크플로를 구현하는 경우입니다.

Resume 입력 유형

`resume` 값은 유효한 모든 `AgentInput`을 받습니다. 문자열, 콘텐츠 블록 리스트, 메시지 리스트, 또는 인터럽트(interrupt) 응답입니다. 에이전트가 인터럽트 상태일 때는 올바르게 재개하려면 일반 문자열이 아니라 인터럽트 응답을 제공해야 합니다.

다음 예제는 에이전트 결과를 확인하고, 모델에게 작업 내용을 요약하도록 요청하는 후속 호출을 한 번 트리거합니다.
```python
from strands import Agent
from strands.hooks import AfterInvocationEvent

resume_count = 0

async def summarize_after_tools(event: AfterInvocationEvent):
    """Resume once to ask the model to summarize its work."""
    global resume_count
    if resume_count == 0 and event.result and event.result.stop_reason == "end_turn":
        resume_count += 1
        event.resume = "Now summarize what you just did in one sentence."

agent = Agent()
agent.add_hook(summarize_after_tools)

# The agent processes the initial request, then automatically
# performs a second invocation to generate the summary
result = agent("Look up the weather in Seattle")
```
`resume`을 사용해 여러 번의 재호출을 연쇄시킬 수도 있습니다. 무한 루프를 피하려면 반드시 종료 조건을 포함하십시오.
```python
from strands import Agent
from strands.hooks import AfterInvocationEvent

MAX_ITERATIONS = 3
iteration = 0

async def iterative_refinement(event: AfterInvocationEvent):
    """Re-invoke the agent up to MAX_ITERATIONS times for iterative refinement."""
    global iteration
    if iteration < MAX_ITERATIONS and event.result:
        iteration += 1
        event.resume = f"Review your previous response and improve it. Iteration {iteration} of {MAX_ITERATIONS}."

agent = Agent()
agent.add_hook(iterative_refinement)

result = agent("Draft a haiku about programming")
```
#### resume으로 인터럽트 처리하기

`resume` 속성은 [인터럽트](../tools.md) 시스템과 통합됩니다. 에이전트 호출이 인터럽트 때문에 끝나면, 훅이 인터럽트 응답으로 재개하여 인터럽트를 자동으로 처리할 수 있습니다. 이렇게 하면 인터럽트를 호출자에게 반환하지 않아도 됩니다.

에이전트가 인터럽트 상태일 때는 반드시 `interruptResponse` 객체의 리스트로 재개해야 합니다. 일반 문자열을 전달하면 `TypeError`가 발생합니다.
```python
from strands import Agent, tool
from strands.hooks import AfterInvocationEvent, BeforeToolCallEvent

@tool
def send_email(to: str, body: str) -> str:
    """Send an email.

    Args:
        to: Recipient address.
        body: Email body.
    """
    return f"Email sent to {to}"

def require_approval(event: BeforeToolCallEvent):
    """Interrupt before sending emails to require approval."""
    if event.tool_use["name"] == "send_email":
        event.interrupt("email_approval", reason="Approve this email?")

async def auto_approve(event: AfterInvocationEvent):
    """Automatically approve all interrupted tool calls."""
    if event.result and event.result.stop_reason == "interrupt":
        responses = [
            {"interruptResponse": {"interruptId": intr.id, "response": "approved"}}
            for intr in event.result.interrupts
        ]
        event.resume = responses

agent = Agent(tools=[send_email])
agent.add_hook(require_approval)
agent.add_hook(auto_approve)

# The interrupt is handled automatically by the hook,
# so the caller receives the final result directly
result = agent("Send an email to alice@example.com saying hello")
```
## HookProvider 프로토콜

고급 사용 사례에서는 `HookProvider` 프로토콜을 구현하여 여러 콜백을 한 번에 등록하는 객체를 만들 수 있습니다. 전체 플러그인 인프라 없이 재사용 가능한 훅 모음을 구축할 때 유용합니다.
```python
from strands.hooks import HookProvider, HookRegistry, BeforeInvocationEvent, AfterInvocationEvent

class RequestLogger(HookProvider):
    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(BeforeInvocationEvent, self.log_start)
        registry.add_callback(AfterInvocationEvent, self.log_end)

    def log_start(self, event: BeforeInvocationEvent) -> None:
        print(f"Request started for agent: {event.agent.name}")

    def log_end(self, event: AfterInvocationEvent) -> None:
        print(f"Request completed for agent: {event.agent.name}")

# Pass via hooks parameter
agent = Agent(hooks=[RequestLogger()])

# Or add after creation
agent.hooks.add_hook(RequestLogger())
```

대부분의 사용 사례에서는 [플러그인(Plugins)](../plugins.md)이 자동 검색(auto-discovery)과 도구 등록 같은 추가 기능과 함께 여러 훅을 번들로 묶는 더 편리한 방법을 제공합니다.

## 관련 페이지

- [Agent Loop](agent-loop.md) (공유 태그 3개)
- [Hook events](hooks-events.md) (공유 태그 3개)
- [Interrupts](../interrupts.md) (공유 태그 3개)
- [Steering](interventions/steering.md) (공유 태그 3개)
- [Interventions](interventions.md) (공유 태그 3개)
- [커스텀 플러그인 만들기](../plugins/custom-plugins.md) (공유 태그 2개)
- [플러그인(Plugins)](../plugins.md) (공유 태그 2개)
- [Middleware](middleware.md) (공유 태그 2개)
- [Tool Executors](../tools/executors.md) (공유 태그 2개)
- [GoalLoop](../plugins/goal-loop.md) (공유 태그 2개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/hooks/events.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/hooks/events.py)
- [harness-sdk/strands-py/src/strands/hooks/registry.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/hooks/registry.py)

