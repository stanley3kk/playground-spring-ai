> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/lifecycle-controls/

# 라이프사이클 제어(Lifecycle Controls)

단일 에이전트 인스턴스에 대한 프롬프트는 제한하지 않으면 원하는 것보다 오래 반복되거나, 예산보다 많은 토큰을 소비하거나, 호출자가 떠난 뒤에도 계속 실행될 수 있습니다. 프로덕션에서 에이전트를 실행할 때는 그 작업량에 상한을 두고, 필요할 때 중단하고, 끝난 이유를 명확하게 확인할 수 있어야 합니다.

이 페이지는 [에이전트 루프(agent loop)](agent-loop.md)가 바로 이런 목적을 위해 노출하는 제어 수단을 모아 설명합니다. 단일 호출의 범위 제한, 진행 중인 호출의 취소, 반환된 중단 사유(stop reason)의 해석, 도구와 모델 오류로부터의 복구, 그리고 하나의 에이전트를 여러 동시 요청에서 안전하게 실행하는 방법을 다룹니다. 각 제어 수단은 독립적으로 동작하며, 마지막의 [실전 예제](#worked-example-a-high-concurrency-service)는 이를 하나의 요청 핸들러로 결합합니다.

## 한 번의 호출이 수행할 수 있는 작업량 제한

단일 호출의 범위를 제한하려면 프롬프트와 함께 제한값(limits)을 전달합니다. 턴 수(루프 반복 횟수), 출력 토큰, 전체 토큰, 또는 [구조화된 출력 시도 실패 횟수](structured-output-behavior.md#limit-attempts)에 상한을 둘 수 있습니다. 각 항목은 모두 선택 사항입니다.
```python
from strands import Agent

agent = Agent()

result = agent(
    "Summarize this document",
    limits={
        "turns": 5,
        "output_tokens": 2000,
        "total_tokens": 10000,
    },
)

if result.stop_reason == "limit_turns":
    print("Hit turn budget")
elif result.stop_reason == "limit_total_tokens":
    print("Hit token budget")
```

같은 파라미터가 `invoke_async`와 `stream_async`에서도 동작합니다. 각 상한은 양의 정수여야 합니다.

제한은 호출 도중이 아니라 각 루프 반복의 시작 시점에 검사됩니다. 한 턴이 토큰 예산을 초과할 수는 있지만, 검사는 다음 턴이 시작되기 전에 이루어지며, 이전 턴이 요청한 도구는 항상 먼저 끝까지 실행됩니다. 여러 상한이 동시에 걸리면 보고되는 중단 사유는 턴, 전체 토큰, 출력 토큰, 구조화된 출력 시도 순의 우선순위를 따릅니다.

제한은 현재 호출에만 적용됩니다. 재사용하는 에이전트는 매 호출을 새 카운터로 시작하며, 메시지 히스토리는 유효하고 다시 호출할 수 있는 상태로 유지되므로, 더 높은 예산으로 재시도할 수 있습니다.

## 루프가 멈춘 이유 확인

대부분의 호출은 애플리케이션이 다음에 무엇을 해야 하는지 알려 주는 중단 사유가 담긴 결과를 반환합니다. `result.stop_reason`에서 읽을 수 있습니다.

-   `end_turn` 또는 `stop_sequence`: 완료된 결과를 반환합니다.
-   `limit_turns`, `limit_total_tokens`, `limit_output_tokens`, 또는 `limit_structured_output_attempts`: 예산 소진을 보고하거나 더 높은 제한으로 다시 호출합니다.
-   `cancelled`: 호출자 또는 애플리케이션이 시작한 중단으로 처리합니다. 조립이 끝나지 않은 모델 메시지는 결과와 히스토리에서 제외됩니다. 이미 소비자에게 전달된 스트리밍 델타는 그대로 남아 있습니다.
-   `content_filtered` 또는 `guardrail_intervened`: 무작정 재시도하지 말고 애플리케이션의 정책을 적용합니다.
-   `interrupt`: 요청된 사람의 입력을 수집한 뒤 에이전트를 재개합니다. [Interrupts](../interrupts.md)를 참고하십시오.

제한 관련 사유(limit reason)는 실패가 아니라 예산이 정상적으로 소진되었음을 알리는 신호입니다. 콘텐츠 필터링과 가드레일(guardrail) 개입은 모두 루프를 종료시키므로, 무작정 재시도하지 말고 의도적으로 처리해야 합니다.

## 실행 중인 에이전트 중단

클라이언트 연결 끊김, 타임아웃, "중지" 버튼처럼 루프 바깥에서 호출을 중단하려면 취소(cancel)하십시오. 에이전트는 정해진 체크포인트에서 취소 여부를 확인하고 `cancelled` 중단 사유가 담긴 결과를 반환합니다. 중단이 하나의 요청에 속할 때는 호출별 시그널(per-invocation signal)을 사용하십시오. 다른 컴포넌트가 실행 중인 에이전트는 소유하지만 그 시그널은 소유하지 않을 때는 `agent.cancel()`을 사용하십시오.
```python
import threading

from strands import Agent

agent = Agent()

cancel_signal = threading.Event()
deadline = threading.Timer(30.0, cancel_signal.set)
deadline.start()

try:
    result = agent(
        "Analyze this large dataset",
        cancel_signal=cancel_signal,
    )
finally:
    deadline.cancel()
```

취소가 사용자에 의해 이루어지는 경우에는 같은 이벤트를 요청 연결 끊김 핸들러나 "중지" 버튼 핸들러에 전달하십시오. 에이전트는 호출자가 소유한 이벤트를 설정하거나 해제하지 않습니다. `agent.cancel()`은 스레드 안전(thread-safe)하고 멱등(idempotent)하지만, 실행 중인 것이 확실한 호출에 대해서만 사용하십시오. 에이전트가 유휴 상태일 때 호출하면 다음 호출이 취소됩니다.

에이전트는 도구를 실행하기 전과 안전한 루프 경계에서 취소 여부를 확인합니다. 순차 도구 실행에서는 아직 시작하지 않은 도구를 건너뛸 수 있습니다. 기본 동시(concurrent) 실행기에서는 형제 도구들이 이미 실행 중일 수 있습니다. 도구가 시작된 후의 취소는 협력적(cooperative)입니다. 일찍 멈출지는 도구가 결정합니다. 오래 실행되는 도구는 단계 사이에 취소 시그널을 폴링하거나, 시그널을 받을 수 있는 API에 이를 전달해야 합니다.
```python
from strands import tool
from strands.types.tools import ToolContext

@tool(context=True)
def normalize_records(
    records: list[str],
    tool_context: ToolContext,
) -> str:
    """Normalize records while checking for cancellation between items."""
    normalized = []
    for record in records:
        if tool_context.cancel_signal.is_set():
            return f"cancelled after {len(normalized)} records"
        normalized.append(record.strip().upper())
    return "\n".join(normalized)
```
전체 체크포인트 표와 프로바이더 수준의 중단(abort) 동작은 에이전트 루프 레퍼런스의 [Cancellation](agent-loop.md#cancellation)을 참고하십시오. 취소는 에이전트를 완전히 중지시킵니다. 사람의 입력을 기다리며 일시 정지했다가 재개할 수 있는 [인터럽트(interrupt)](../interrupts.md)와는 다릅니다.

## 도구와 모델 오류로부터 복구

도구 본문(tool body)의 실패는 기본적으로 루프를 중단시키지 않습니다. 실행 시스템은 오류를 포착해 오류 결과로 모델에 돌려주고, 모델이 접근 방식을 조정하거나 대안을 시도하게 합니다. 라이프사이클 훅(hook) 실패, 소진된 모델 재시도, 잘못된 구성, 그 밖의 SDK 오류는 여전히 애플리케이션으로 전파됩니다. 반환된 중단 사유와 발생한 예외는 별개의 결과로 취급하십시오.

두 가지 메커니즘으로 더 많은 제어가 가능합니다.

-   속도 제한(rate limit) 같은 **모델 프로바이더 오류**는 지수 백오프(exponential backoff)로 자동 재시도됩니다. 시도 횟수, 백오프, 재시도 가능한 오류의 종류를 바꾸려면 전략(strategy)을 구성하십시오. [Retry Strategies](retry-strategies.md)를 참고하십시오.
-   불안정한 도구의 재시도, 예기치 않은 예외를 모델에 되돌려 주지 않고 전파하기, 도구의 실행 빈도 제한 같은 **도구 수준의 복구**는 [Hooks](hooks.md)로 수행합니다. 훅 쿡북은 [모델 호출 재시도](hooks.md#model-call-retry), [도구 호출 재시도](hooks.md#tool-call-retry), [예외 처리](hooks.md#exception-handling)를 다룹니다.

### 잘린 모델 응답 처리

하나의 모델 응답이 프로바이더의 호출당 출력 상한을 초과하면, 루프는 불완전한 메시지에서 계속 진행할 수 없습니다. 이는 정상적인 `limit_*` 중단 사유와는 다릅니다. 이 경우 루프는 결과를 반환하지 않고 `MaxTokensReachedException`를 발생시킵니다.
SDK는 `MaxTokensReachedException`을 발생시키기 전에 복구한 부분 메시지를 대화 히스토리에 추가합니다. 다음 요청을 줄이거나, 프로바이더의 출력 상한을 높이거나, 작업을 더 작은 단계로 나눈 뒤, 같은 에이전트를 다시 호출하여 그 히스토리에서 이어서 진행하십시오.
## 하나의 에이전트로 여러 요청 처리

에이전트는 각 호출이 실행되는 동안 대화 히스토리를 변경하므로, 하나의 인스턴스에서 호출이 겹치면 메시지가 뒤섞여 히스토리가 손상될 수 있습니다. 기본적으로 에이전트는 한 번에 하나의 호출만 처리하며 겹치는 호출은 거부합니다.
이미 실행 중인 에이전트를 호출하면 `ConcurrencyException`이 발생합니다. 생성자 파라미터 `concurrent_invocation_mode`가 이를 제어하며, `ConcurrentInvocationMode`의 `THROW`(기본값) 또는 `UNSAFE_REENTRANT` 중 하나를 받습니다.

```python
from strands import Agent
from strands.types.exceptions import ConcurrencyException

agent = Agent()

try:
    result = agent("Summarize this report")
except ConcurrencyException:
    # Another invocation is already running on this agent instance
    ...
```

아직 처리 중인 요청에 대한 재시도가 도착하면, 오류를 내거나 같은 작업을 두 번 하는 대신 중복을 제거하십시오. 어떤 호출 메서드에든 `idempotency_token`을 전달하여 논리적 요청을 식별합니다. 같은 토큰으로 두 번째 호출을 하면 원래 호출이 끝나기를 기다렸다가 동일한 `AgentResult`를 반환하며, 다른 토큰으로 호출하면 여전히 `ConcurrencyException`이 발생합니다.

```python
result = agent("Process order 1234", idempotency_token="order-1234")
```

`UNSAFE_REENTRANT`는 단일 호출 보호 장치를 완전히 제거하며, 그러면 동시 변경으로부터 히스토리를 보호하는 것이 아무것도 없습니다. 독립적인 작업을 병렬로 실행하려면 하나의 에이전트를 공유하기보다 작업마다 별도의 에이전트를 두는 편이 더 안전합니다.
## 실전 예제: 높은 동시성의 서비스

수천 개의 동시 호출을 처리하는 서비스는 위의 모든 제어 수단을 한꺼번에 활용합니다. 확장 가능한 패턴은 요청마다 새 에이전트를 하나씩 쓰는 것입니다. 어떤 두 요청도 인스턴스를 공유하지 않으므로 동시성 보호 장치를 아예 피해 갈 수 있습니다. 각 요청에는 제한된 턴 수, 실행당 토큰 예산, 데드라인이 부여되며, 핸들러는 중단 사유를 호출자가 분기 처리할 수 있는 타입이 있는 결과(typed outcome)로 매핑합니다.
```python
import threading
from dataclasses import dataclass
from enum import Enum

from strands import Agent
from strands.models import BedrockModel

MODEL_ID = "global.anthropic.claude-sonnet-5"

class Outcome(str, Enum):
    COMPLETED = "completed"
    BUDGET_EXCEEDED = "budget_exceeded"
    CANCELLED = "cancelled"
    BLOCKED = "blocked"
    STOPPED = "stopped"

@dataclass
class Reply:
    outcome: Outcome
    text: str | None

def classify(stop_reason: str) -> Outcome:
    if stop_reason in ("end_turn", "stop_sequence"):
        return Outcome.COMPLETED
    if stop_reason == "cancelled":
        return Outcome.CANCELLED
    if stop_reason in (
        "limit_turns",
        "limit_total_tokens",
        "limit_output_tokens",
        "limit_structured_output_attempts",
    ):
        return Outcome.BUDGET_EXCEEDED
    if stop_reason in ("content_filtered", "guardrail_intervened"):
        return Outcome.BLOCKED
    return Outcome.STOPPED

def handle_request(prompt: str, deadline_seconds: float = 20.0) -> Reply:
    """Run one request on its own agent with bounded turns, tokens, and time."""
    # A fresh agent per request keeps concurrent calls from sharing history
    agent = Agent(model=BedrockModel(model_id=MODEL_ID))

    cancel_signal = threading.Event()
    deadline = threading.Timer(deadline_seconds, cancel_signal.set)
    deadline.start()

    try:
        result = agent(
            prompt,
            limits={"turns": 6, "total_tokens": 20_000},
            cancel_signal=cancel_signal,
        )
    finally:
        deadline.cancel()

    outcome = classify(result.stop_reason)
    text = str(result) if outcome == Outcome.COMPLETED else None
    return Reply(outcome=outcome, text=text)
```
이 핸들러는 예산이나 취소 시그널로 에이전트가 멈춰도 예외를 발생시키지 않습니다. 타입이 있는 결과를 반환하며, 응답 텍스트는 정상적으로 완료된 경우에만 노출합니다. 잘린 모델 응답처럼 SDK가 복구할 수 없는 오류는 여전히 요청 경계까지 전파됩니다. 이 상태 비저장(stateless) 패턴은 인터럽트를 재개하지 않습니다. 사람의 입력이 필요한 애플리케이션은 [Interrupts](../interrupts.md)에 설명된 대로 에이전트 또는 세션(session) 상태와 반환된 인터럽트 ID를 보존해야 합니다.

## 관련 페이지

- [Retry Strategies](retry-strategies.md) (공유 태그 2개)
- [Interrupts](../interrupts.md) (공유 태그 2개)
- [Model Routing](../model-providers/model-routing.md) (공유 태그 1개)
- [Interrupts in Multi-Agent Systems](../interrupts-multi-agent.md) (공유 태그 2개)
- [Middleware](middleware.md) (공유 태그 1개)
- [Tool Executors](../tools/executors.md) (공유 태그 1개)
- [Build a custom plugin](../plugins/custom-plugins.md) (공유 태그 1개)
- [Plugins](../plugins.md) (공유 태그 1개)
- [Chaos testing](https://strandsagents.com/docs/user-guide/evals-sdk/chaos_testing/) (공유 태그 1개)
- [Structured output](structured-output-behavior.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/agent/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/agent/agent.py)
- [harness-sdk/strands-py/src/strands/types/event_loop.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/types/event_loop.py)

