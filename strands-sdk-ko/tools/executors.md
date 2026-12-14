> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/executors/

# 도구 실행기 (Tool Executors)

도구 실행기(tool executor)는 하나의 어시스턴트 턴에서 호출된 도구(tool)들을 동시에 실행할지, 순차적으로 실행할지 제어합니다. 두 SDK 모두 기본값은 동시 실행입니다.

## 동시 실행기 (Concurrent Executor)

동시 실행은 하나의 턴에서 발생한 모든 도구 호출을 병렬로 실행합니다. 두 SDK 모두 이것이 기본값이므로 별도 설정 없이 사용할 수 있습니다.
```python
from strands import Agent
from strands.tools.executors import ConcurrentToolExecutor

agent = Agent(
    tool_executor=ConcurrentToolExecutor(),
    tools=[weather_tool, time_tool]
)
# equivalent to Agent(tools=[weather_tool, time_tool])

agent("What is the weather and time in New York?")
```

모델이 `weather_tool`과 `time_tool` 사용 요청을 반환했다고 가정하면, 동시 실행기는 두 도구를 동시에 실행합니다. 전체 지연 시간은 각 도구 실행 시간의 합이 아니라 가장 느린 도구에 비례합니다.

### 순차 동작

모델이 한 번에 하나의 도구 사용 요청만 반환하는 경우도 있습니다. 이 경우 도구는 순차적으로 실행됩니다. 동시 실행은 모델이 하나의 응답에서 여러 도구 사용 요청을 반환할 때만 일어납니다. 일부 모델은 이 동작에 영향을 줄 수 있는 설정을 제공합니다. 예를 들어 Anthropic은 명시적인 병렬 도구 사용 설정을 제공합니다([문서](https://platform.claude.com/docs/en/agents-and-tools/tool-use/parallel-tool-use)).

## 순차 실행기 (Sequential Executor)

도구 실행 순서가 중요한 경우, 예를 들어 나중에 실행되는 도구가 앞선 도구의 부수 효과에 의존하는 경우에는 순차 실행을 사용합니다.
```python
from strands import Agent
from strands.tools.executors import SequentialToolExecutor

agent = Agent(
    tool_executor=SequentialToolExecutor(),
    tools=[screenshot_tool, email_tool]
)

agent("Please take a screenshot and then email the screenshot to my friend")
```

모델이 `screenshot_tool`과 `email_tool` 사용 요청을 반환했다고 가정하면, 순차 실행기는 두 도구를 주어진 순서대로 실행합니다.

## 이벤트 순서

두 모드 모두 도구별 이벤트 순서를 보존합니다. 동시 실행 모드에서는 서로 다른 도구의 이벤트가 도구별 순서 사이사이에 섞여(interleave) 나타날 수 있습니다.
도구별 이벤트 순서: `BeforeToolCallEvent` → `ToolStreamEvent*` → `AfterToolCallEvent` → `ToolResultEvent`.
## 취소

취소는 두 모드에서 동일하게 동작합니다. 협력적 취소(cooperative cancellation)를 요청하려면 `agent.cancel()`을 호출합니다. TypeScript에서는 `agent.cancelSignal`이 전환됩니다.
-   **실행 전 취소**: 도구별 훅(hook)에서 `BeforeToolCallEvent.cancel_tool`을 설정하면 해당 도구에 대한 오류 결과가 생성됩니다. 배치 수준 훅에서 `BeforeToolsEvent.cancel`을 설정하면 어떤 도구도 실행되기 전에 배치 내 모든 도구에 대한 오류 결과가 생성됩니다. 또는 배치가 시작되기 전에 `agent.cancel()`을 호출하여 대기 중인 모든 도구를 취소할 수 있습니다.
-   **실행 중 취소**: 순차 모드에서는 아직 시작되지 않은 도구를 건너뜁니다. 동시 모드에서는 모든 도구가 이미 시작된 상태이므로, 실행 중인 각 도구가 협력적으로 취소 여부를 확인해야 일찍 중단할 수 있습니다.
## 사용자 지정 실행기

사용자 지정 도구 실행기는 현재 지원하지 않지만 이후 릴리스에서 지원할 계획입니다. 이 기능의 진행 상황은 [GitHub Issue #762](https://github.com/strands-agents/harness-sdk/issues/762)에서 확인할 수 있습니다.

## 관련 페이지

- [미들웨어](../agents/middleware.md) (공통 태그 2개)
- [에이전트 루프](../agents/agent-loop.md) (공통 태그 2개)
- [훅 이벤트](../agents/hooks-events.md) (공통 태그 2개)
- [훅](../agents/hooks.md) (공통 태그 2개)
- [인터럽트](../interrupts.md) (공통 태그 2개)
- [사용자 지정 모델 프로바이더 만들기](../model-providers/custom_model_provider.md) (공통 태그 1개)
- [스티어링](../agents/interventions/steering.md) (공통 태그 2개)
- [인터벤션](../agents/interventions.md) (공통 태그 2개)
- [프로덕션 라이프사이클 제어](../agents/lifecycle-controls.md) (공통 태그 1개)
- [재시도 전략](../agents/retry-strategies.md) (공통 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/tools/executors/concurrent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/tools/executors/concurrent.py)
- [harness-sdk/strands-py/src/strands/tools/executors/sequential.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/tools/executors/sequential.py)

