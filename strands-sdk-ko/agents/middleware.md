> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/middleware/

# 미들웨어 (Middleware)

미들웨어는 에이전트의 각 단계(stage)를 감싸서 에이전트의 실행 방식에 영향을 주거나 변경하는 메커니즘입니다. 미들웨어 핸들러는 모델 호출이나 도구(tool) 실행에 들어가는 입력을 변환하거나, 돌아오는 결과를 변환하거나, 전체 작업을 감싸서 재시도, 캐시, 경로 재지정을 하거나 아예 건너뛸 수도 있습니다.

단계의 흐름을 제어해야 할 때는 미들웨어를 사용하고, 라이프사이클 이벤트를 관찰하고 반응할 때는 [훅(hook)](hooks.md)을 사용하십시오. 단계를 감싸서 그 단계를 실행할지, 몇 번 실행할지를 결정하고 싶다면 미들웨어가 적합합니다. 예를 들어 스로틀 시 재시도하거나, 캐시된 응답을 반환하거나, 사람의 승인을 받을 때까지 도구 호출을 보류하는 경우입니다.

## 단계와 페이즈

단계(stage)는 에이전트 실행 중의 개입 지점입니다. 각 단계에는 컨텍스트(들어가는 값)와 결과(돌아오는 값)가 있으며, 핸들러는 둘 중 어느 쪽이든 변환할 수 있습니다.

### 사용 가능한 단계
| 단계 | 감싸는 대상 | 컨텍스트 | 결과 |
| --- | --- | --- | --- |
| [`InvokeModelStage`](https://strandsagents.com/docs/api/python/strands.middleware.stages#InvokeModelStage) | 단일 모델 호출 | [`InvokeModelContext`](https://strandsagents.com/docs/api/python/strands.middleware.stages#InvokeModelContext) | [`InvokeModelResult`](https://strandsagents.com/docs/api/python/strands.middleware.stages#InvokeModelResult) |
| [`ExecuteToolStage`](https://strandsagents.com/docs/api/python/strands.middleware.stages#ExecuteToolStage) | 단일 도구 호출 | [`ExecuteToolContext`](https://strandsagents.com/docs/api/python/strands.middleware.stages#ExecuteToolContext) | [`ExecuteToolResult`](https://strandsagents.com/docs/api/python/strands.middleware.stages#ExecuteToolResult) |
도구 실행은 [휴먼 인 더 루프(human-in-the-loop) 인터럽트](#gating-tool-execution-on-human-approval)도 지원합니다.

### 페이즈

각 단계는 세 가지 페이즈(phase)를 제공하며, 핸들러를 등록한 순서와 관계없이 모든 페이즈는 항상 같은 고정된 순서로 실행됩니다.

-   **Input**은 단계가 실행되기 전에 컨텍스트를 변환합니다.
-   **Wrap**은 전체를 감싸는 페이즈입니다. 핸들러가 컨텍스트와 `next` 함수를 받아, `next`를 언제(그리고 호출할지 말지) 결정합니다. `next`를 0번 호출하면 단계를 단락(short-circuit)시키고, 한 번 호출하면 그대로 통과시키며, 여러 번 호출하면 재시도합니다.
-   **Output**은 단계가 실행된 후 결과를 변환합니다. 핸들러는 단계의 결과 타입(`InvokeModelResult` 또는 `ExecuteToolResult`)을 받아서 반환합니다.

Input은 컨텍스트를 변환하고, Wrap은 단계를 감싸며(단계의 실제 작업은 그 안에서 실행됩니다), Output은 나가는 길에 결과를 변환합니다.

```mermaid
flowchart LR
  BH["Before hook"] --> IN["Input: transform context"]
  IN --> WB["Wrap: before next"]
  WB --> T["Stage runs"]
  T --> WA["Wrap: after next"]
  WA --> OUT["Output: transform result"]
  OUT --> AH["After hook"]
```

## 미들웨어 등록

`agent.add_middleware()`로 핸들러를 등록합니다. Wrap 페이즈에는 단계 토큰을, 순수 변환에는 페이즈 하위 토큰을 전달합니다.

Input 페이즈로 모델이 실행되기 전에 컨텍스트를 변환합니다.
```python
from strands import Agent
from strands.middleware import InvokeModelStage

agent = Agent()

def be_concise(context):
    return context.replace(system_prompt="Be concise.")

agent.add_middleware(InvokeModelStage.Input, be_concise)
```

컨텍스트는 불변으로 취급하십시오. 직접 수정하지 말고 `replace()` 메서드로 수정된 복사본을 만드십시오.

새 프롬프트는 이 모델 호출에만 적용됩니다. `agent.system_prompt`는 변경되지 않으므로, 다음 호출은 다시 원래 값에서 시작합니다.

Output 페이즈로 모델이 실행된 후 결과를 변환합니다.
```python
from strands import Agent
from strands.middleware import InvokeModelStage

agent = Agent()

def log_stop_reason(result):
    print(f"model stopped with reason {result.result.stop_reason}")
    return result

agent.add_middleware(InvokeModelStage.Output, log_stop_reason)
```
완전한 제어가 필요하면 단계 토큰 자체에 Wrap 핸들러를 등록합니다. Wrap 핸들러는 비동기 제너레이터입니다. 이벤트를 그대로 흘려보내고, 단계 결과는 제너레이터의 최종 값으로 돌려줍니다.
```python
import time
from strands import Agent
from strands.middleware import InvokeModelStage

agent = Agent()

async def timing(context, next_fn):
    start = time.monotonic()
    async for event in next_fn(context):
        yield event
    print(f"model call took {time.monotonic() - start:.2f}s")

agent.add_middleware(InvokeModelStage, timing)
```

비동기 제너레이터는 값을 반환할 수 없으므로, 단계 결과는 스트림 안의 이벤트로 전달됩니다. 모델 호출에서는 [`ModelStopReason`](https://strandsagents.com/docs/api/python/strands.types.events#ModelStopReason), 도구 호출에서는 [`ToolResultEvent`](https://strandsagents.com/docs/api/python/strands.types.events#ToolResultEvent)입니다. 에이전트는 타입으로 이를 골라내므로, 핸들러는 그 앞이나 뒤에 자체 이벤트를 yield해도 됩니다.

## 재시도, 캐싱, 단락

Wrap 페이즈는 단계가 실행되는 횟수를 제어하며, 이 덕분에 재시도, 캐시, 단락이 가능합니다. 재시도하려면 `next`를 다시 호출합니다.
```python
import asyncio
from strands import Agent
from strands.middleware import InvokeModelStage
from strands.types.exceptions import ModelThrottledException

agent = Agent()

async def retry_on_throttle(context, next_fn):
    for attempt in range(3):
        try:
            async for event in next_fn(context):
                yield event
            return
        except ModelThrottledException:
            if attempt == 2:
                raise
            await asyncio.sleep(2 ** attempt)

agent.add_middleware(InvokeModelStage, retry_on_throttle)
```
이 방식은 에이전트의 [재시도 전략(retry strategy)](retry-strategies.md)의 대안입니다. 재시도 전략은 기본적으로 스로틀된 모델 호출을 지수 백오프(exponential backoff)로 이미 재시도합니다. 대신 재시도 미들웨어를 사용한다면 두 가지가 중첩되지 않도록 재시도 전략을 비활성화하십시오. 재시도 전략은 미들웨어 체인 바깥에서 실행되므로, 전략이 재시도할 때마다 미들웨어가 다시 실행됩니다.

단락(short-circuit)하려면 `next`를 호출하지 않고 결과를 생성합니다. 응답 캐시가 이 방식을 사용합니다. 캐시에 적중하면 저장된 결과를 반환하고, 적중하지 않을 때만 모델을 호출합니다.
```python
import json
from strands import Agent
from strands.middleware import InvokeModelStage, ModelStopReason

agent = Agent()
response_cache = {}

async def cache_responses(context, next_fn):
    key = json.dumps(context.messages, default=str)
    if key in response_cache:
        yield response_cache[key]
        return

    async for event in next_fn(context):
        if isinstance(event, ModelStopReason):
            response_cache[key] = event
        yield event

agent.add_middleware(InvokeModelStage, cache_responses)
```

`ModelStopReason` 이벤트가 모델 호출의 결과이므로, 캐시는 이 이벤트를 저장해 두었다가 적중 시 다시 yield합니다.
## 호출을 다른 모델로 라우팅하기

컨텍스트의 모델은 호출마다 따로 존재하며 교체할 수 있습니다. Input 핸들러에서 모델을 교체하면 에이전트 상태를 건드리지 않고 단일 호출을 다른 모델로 라우팅할 수 있습니다. 설정한 모델은 해당 호출의 트레이스 스팬에 기록되는 모델 ID에도 반영됩니다. 다음 예제는 크기가 큰 요청을 더 큰 컨텍스트의 모델로 라우팅합니다.
```python
from strands import Agent
from strands.middleware import InvokeModelStage
from strands.models import BedrockModel

agent = Agent()
large_context_model = BedrockModel(
    model_id="global.anthropic.claude-sonnet-4-6"
)

def route_by_size(context):
    if (context.projected_input_tokens or 0) > 50_000:
        return context.replace(model=large_context_model)
    return context

agent.add_middleware(InvokeModelStage.Input, route_by_size)
```
## 사람의 승인으로 도구 실행 제어하기

도구 실행 미들웨어는 컨텍스트의 `interrupt` 메서드를 사용하여 실행을 일시 중지하고 사람을 기다릴 수 있습니다. 첫 호출은 [인터럽트(interrupt)](../interrupts.md)와 함께 에이전트를 멈추고, 호출자가 응답과 함께 재개하면 같은 호출이 그 응답을 반환합니다. 오류 결과를 반환하면 호출을 거부하고, `next`로 통과시키면 승인합니다.
```python
from strands import Agent
from strands.middleware import ExecuteToolStage, ToolResultEvent

agent = Agent()

async def approval_gate(context, next_fn):
    approval = context.interrupt(
        "approve_tool", reason=f"Run {context.tool_use['name']}?"
    )
    if approval.response != "approved":
        yield ToolResultEvent({
            "toolUseId": context.tool_use["toolUseId"],
            "status": "error",
            "content": [{"text": "Denied by reviewer"}],
        })
        return
    async for event in next_fn(context):
        yield event

agent.add_middleware(ExecuteToolStage, approval_gate)
```
## 미들웨어와 훅의 관계

미들웨어와 [훅](hooks.md)은 모두 실행 중인 에이전트를 확장하며, 같은 단계에서 둘 다 동작할 수 있습니다. 차이는 위치입니다. 훅은 미들웨어 체인 바깥에서 이를 감싸듯 실행되며, 다음과 같이 다르게 동작합니다.

-   **미들웨어가 단락시켜도 훅은 항상 실행됩니다.** `next`를 호출하지 않고 반환하는 캐시도 해당 단계의 Before 및 After 훅은 트리거하므로, 호출 횟수를 세는 로직은 그 시도를 확인할 수 있습니다.
-   **재시도해도 훅 쌍은 하나만 생성됩니다.** `next`를 세 번 호출하는 미들웨어는 훅에는 보이지 않으며, 훅은 가장 바깥쪽의 호출과 결과만 봅니다. 시도별 관측이 필요하다면 그 로직을 훅이 아니라 미들웨어에 두십시오.
-   **훅은 에이전트 상태를 바꾸고, 미들웨어는 호출을 바꿉니다.** 훅으로 한 번의 모델 호출에만 다른 시스템 프롬프트를 주려면 `agent.system_prompt`를 설정하고 이후에 복원해야 합니다. 미들웨어는 수정된 컨텍스트를 `next`에 전달하므로 에이전트 자체의 상태는 전혀 건드리지 않습니다.

트레이스 스팬은 미들웨어 적용 후의 상태를 기록합니다. 모델 호출 스팬은 호출이 실제로 사용한 메시지, 시스템 프롬프트, 모델을 캡처하며, 입력 방향에서 미들웨어가 적용한 모든 변환을 반영합니다.

## 관련 페이지

- [도구 실행기](../tools/executors.md) (공통 태그 2개)
- [에이전트 루프](agent-loop.md) (공통 태그 2개)
- [훅 이벤트](hooks-events.md) (공통 태그 2개)
- [훅](hooks.md) (공통 태그 2개)
- [인터럽트](../interrupts.md) (공통 태그 2개)
- [사용자 지정 모델 프로바이더 만들기](../model-providers/custom_model_provider.md) (공통 태그 1개)
- [스티어링](interventions/steering.md) (공통 태그 2개)
- [인터벤션](interventions.md) (공통 태그 2개)
- [프로덕션 라이프사이클 제어](lifecycle-controls.md) (공통 태그 1개)
- [재시도 전략](retry-strategies.md) (공통 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/middleware/stages.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/middleware/stages.py)
- [harness-sdk/strands-py/src/strands/middleware/_registry.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/middleware/_registry.py)
- [harness-sdk/strands-py/src/strands/types/events.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/types/events.py)

