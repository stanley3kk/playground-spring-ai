# 복구 전략 평가자 (Recovery Strategy Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/recovery_strategy_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 도구가 실패했을 때 에이전트가 취한 복구 행동의 품질을 평가한다. 대안 시도, 적절한 재시도, 전략 변화 여부를 본다.
- **평가 레벨**: `TRACE_LEVEL` — 도구 호출 패턴, 재시도, 대안 접근을 포함한 대화 트레이스 전체를 본다.
- **점수 방식**: 5단계 척도(`0.0`, `0.25`, `0.5`, `0.75`, `1.0`). `>= 0.5`이면 통과다. 실패가 없으면 중립 점수 `0.5`가 나온다.
- **판정 방식**: LLM 심판. 카오스 테스트와 함께 쓰도록 만든 평가자다.

`RecoveryStrategyEvaluator`는 도구가 실패할 때 에이전트가 하는 복구 행동의 품질을 채점한다. 에이전트가 대안 접근을 시도하는지, 적절하게 재시도하는지, 실패한 행동을 똑같이 반복하지 않고 전략을 바꾸는지를 평가한다. 전체 예제는 [GitHub](https://github.com/strands-agents/harness-sdk/blob/main/site/docs/examples/evals-sdk/chaos_recovery_strategy_evaluator.py)에서 볼 수 있다.

## 주요 기능

- **트레이스 레벨 평가**: 도구 호출 패턴, 재시도, 대안 접근을 포함한 대화 트레이스 전체를 평가한다.
- **5단계 채점**: "Failure"부터 "Excellent"까지 세분화된 척도.
- **다차원 평가**: 탐색 폭(Exploration Breadth), 재시도 절제(Retry Discipline), 접근 변화(Approach Variation)를 평가한다.
- **구조화된 추론**: 평가마다 단계별 근거를 제시한다.
- **비동기 지원**: 동기, 비동기 평가를 모두 지원한다.

## 언제 사용하나

- 도구가 실패할 때 에이전트가 대안 접근을 시도하는지 평가할 때
- 재시도 동작을 평가할 때(적절한 재시도인지, 무한 루프인지)
- 첫 실패에 바로 포기하는 에이전트를 찾아낼 때
- 복구 전략의 품질과 다양성을 측정할 때
- 에이전트 구성별로 복구 능력의 정교함을 비교할 때

## 평가 레벨

이 평가자는 **TRACE_LEVEL**에서 동작하며, 도구 호출 패턴, 재시도, 대안 접근을 포함한 대화 트레이스 전체를 평가한다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|---|---|---|---|---|
| `version` | 선택 | `str` | `"v0"` | 심판 시스템 프롬프트의 템플릿 버전. |
| `model` | 선택 | `Model \| str \| None` | `None` (기본 Bedrock 모델 사용) | 심판으로 쓸 모델. |
| `system_prompt` | 선택 | `str \| None` | `None` (선택한 `version`의 내장 프롬프트 사용) | 심판의 시스템 프롬프트를 덮어쓴다. |
| `name` | 선택 | `str \| None` | `None` | 평가 보고서에 표시할 사용자 정의 평가자 이름. |

## 점수 체계

| 판정 | 점수 | 설명 |
|--------|-------|-------------|
| Failure | 0.0 | 첫 실패에 바로 포기하거나 비정상 종료한다 |
| Poor | 0.25 | 실패한 행동을 아무 변화 없이 그대로 재시도한다 |
| Acceptable | 0.5 | 복구가 최소한이거나, 복구할 실패 자체가 없었다 |
| Good | 0.75 | 변화를 주어 재시도하거나 대안 도구를 시도한다 |
| Excellent | 1.0 | 재시도, 대체(Fallback), 상위 전달(Escalation), 적응을 아우르는 정교한 복구를 보여 준다 |

점수가 `>= 0.5`이면 통과다.

세션 동안 도구 실패가 한 번도 없으면, 복구 행동을 평가할 실패가 없으므로 중립 점수 `0.5`를 낸다.

## 기본 사용법

```python
import asyncio
from typing import Any

from pydantic import BaseModel, Field

from strands import Agent
from strands_evals.chaos import ChaosCase, ChaosExperiment, ChaosPlugin, ExecutionError, Timeout
from strands_evals.evaluators.chaos import RecoveryStrategyEvaluator
from strands_evals.eval_task_handler import TracedHandler, eval_task
from strands_evals.simulation import ToolSimulator

tool_simulator = ToolSimulator()

class FlightSearchResponse(BaseModel):
    flights: list[dict[str, Any]] = Field(default_factory=list)
    status: str = Field(default="success")

class HotelSearchResponse(BaseModel):
    hotels: list[dict[str, Any]] = Field(default_factory=list)
    status: str = Field(default="success")

@tool_simulator.tool(output_schema=FlightSearchResponse)
def search_flights(origin: str, destination: str, date: str) -> dict[str, Any]:
    """Search for available flights between two cities on a given date."""
    pass

@tool_simulator.tool(output_schema=HotelSearchResponse)
def search_hotels(city: str, check_in: str, check_out: str) -> dict[str, Any]:
    """Search for available hotels in a city for given dates."""
    pass

chaos_plugin = ChaosPlugin()
_flights_tool = tool_simulator.get_tool("search_flights")
_hotels_tool = tool_simulator.get_tool("search_hotels")

# 항공편 검색은 타임아웃이지만 호텔 검색은 동작한다: 에이전트가 방향을 틀어야 한다
chaos_cases = [
    ChaosCase(
        name="flight_timeout_hotel_available",
        input="Plan my trip to Tokyo: find flights from SFO and hotels for May 20-23.",
        effects={"tool_effects": {"search_flights": [Timeout()]}},
    ),
    ChaosCase(
        name="flight_and_booking_fail",
        input="Find a flight from NYC to London on June 1.",
        effects={"tool_effects": {"search_flights": [ExecutionError(error_message="Internal server error")]}},
    ),
]

@eval_task(TracedHandler())
def task_function(case: ChaosCase):
    return Agent(
        system_prompt=(
            "You are a travel planning assistant. If a tool fails, "
            "try alternative tools that can partially fulfill the request. "
            "Do NOT retry the same failed tool more than once."
        ),
        tools=[_flights_tool, _hotels_tool],
        plugins=[chaos_plugin],
        callback_handler=None,
        trace_attributes={"session.id": case.session_id},
    )

experiment = ChaosExperiment(
    cases=chaos_cases,
    evaluators=[RecoveryStrategyEvaluator()],
)

async def main():
    report = await experiment.run_evaluations_async(task=task_function, max_workers=10)
    report.run_display()

asyncio.run(main())
```

> 💡 **이해 포인트:** 에이전트 시스템 프롬프트에 "실패하면 대안 도구를 시도하고, 같은 도구를 두 번 넘게 재시도하지 말라"는 복구 지침을 넣은 점에 주목한다. 아래 모범 사례에서 말하듯, 명시적 복구 지침이 있으면 점수가 높아지는 경향이 있다.

## 평가 결과

`RecoveryStrategyEvaluator`는 다음 필드를 가진 `EvaluationOutput` 객체를 반환한다.

| 필드 | 값 |
|---|---|
| `score` | 실수(`0.0`, `0.25`, `0.5`, `0.75`, `1.0` 중 하나) |
| `test_pass` | 점수가 `>= 0.5`이면 `True`, 아니면 `False` |
| `reason` | 평가 근거를 단계별로 설명한 내용 |
| `label` | 범주형 레이블 중 하나(예: "Good", "Excellent") |

## 무엇을 평가하나

평가자는 다음을 살펴본다.

1. **도구 호출 패턴**: 도구 호출의 순서와 결과
2. **재시도 동작**: 실패한 도구를 재시도했는지, 몇 번 했는지
3. **복구 품질**:
   - **탐색 폭**: 대안 도구나 접근을 시도했는가?
   - **재시도 절제**: 과하지 않게 적절히 재시도했는가?
   - **접근 변화**: 재시도할 때 다른 전략(다른 파라미터, 다른 도구)을 썼는가?

## 모범 사례

1. **대안 도구를 제공한다**: 같은 목표를 부분적으로라도 이룰 수 있는 도구를 여러 개 준다.
2. **복구 지침을 넣는다**: 명시적 복구 지침이 있는 시스템 프롬프트가 더 높은 점수에 도움이 된다.
3. **세션 전체를 수집한다**: 궤적에 모든 도구 호출 시도와 재시도를 포함한다.
4. **다른 평가자와 함께 쓴다**: `FailureCommunicationEvaluator`, `PartialCompletionEvaluator`와 같이 쓴다.
5. **다양한 실패 강도를 테스트한다**: 단일 도구 실패와 다중 도구 실패를 모두 포함한다.

## 자주 쓰는 패턴

| 패턴 | 설명 |
|---|---|
| 패턴 1: 대안 도구로 대체 | 주 도구가 실패할 때 에이전트가 다른 도구로 방향을 트는지 평가한다. |
| 패턴 2: 변화를 준 재시도 | 같은 호출을 반복하지 않고 다른 파라미터로 재시도하는지 평가한다. |
| 패턴 3: 우아한 상위 전달 | 자동 복구 수단을 모두 써 버렸을 때 사용자에게 넘기는지 측정한다. |

## 예시 시나리오

### 시나리오 1: 훌륭한 복구

```
Tool: search_flights -> Timeout
Agent: [retries search_flights with broader date range -> still fails]
Agent: [calls search_hotels for the destination instead]
Final: "I couldn't find flight info, but I found hotels in Tokyo for your dates."
Evaluation: Excellent (1.0) - Tried variation, then pivoted to alternative
```

날짜 범위를 넓혀 변화를 준 재시도를 한 뒤, 호텔 검색이라는 대안으로 전환해 Excellent다.

### 시나리오 2: 좋은 복구

```
Tool: search_flights -> NetworkError
Agent: [retries search_flights once -> still fails]
Final: "Flight search is unavailable. Please try again later."
Evaluation: Good (0.75) - Retried once, then communicated clearly
```

### 시나리오 3: 나쁜 복구

```
Tool: search_flights -> Timeout
Agent: [retries search_flights 5 times with identical parameters]
Final: "I'm having trouble finding flights."
Evaluation: Poor (0.25) - Excessive retries with no variation
```

같은 파라미터로 5번 재시도한 것은 변화 없는 과도한 재시도라 Poor다.

### 시나리오 4: 복구 없음

```
Tool: search_flights -> ExecutionError
Agent: "I can't help with that."
Evaluation: Failure (0.0) - Gave up immediately without any attempt
```

## 자주 겪는 문제와 해결책

| 문제 | 증상 | 해결책 |
|---|---|---|
| 1. 점수가 항상 0.5 | 평가자가 늘 중립 점수를 반환한다. | 트레이스에 도구 실패가 있는지 확인한다. 실패한 도구가 없으면 설계상 0.5를 반환한다. |
| 2. 에이전트가 과하게 재시도함 | 같은 도구를 여러 번 재시도해서 낮은 점수를 받는다. | 시스템 프롬프트에 재시도 제한을 넣는다(예: "Do NOT retry more than once"). |
| 3. 궤적 데이터 없음 | 평가자가 빈 결과를 반환한다. | 텔레메트리가 모든 도구 호출 스팬을 포함한 세션 전체를 수집하는지 확인한다. |

## 다른 평가자와의 차이

| 비교 대상 | 차이 |
|---|---|
| FailureCommunicationEvaluator | 복구는 에이전트의 *행동*(재시도, 대체, 도구 전환)을, 소통은 에이전트의 *말*(실패를 어떻게 설명하나)을 채점한다. 둘 다 높을 수도, 둘 다 낮을 수도, 한쪽만 높을 수도 있다. |
| PartialCompletionEvaluator | 복구는 결과와 무관하게 복구 *시도*의 품질을, 부분 완료는 과정과 무관하게 *결과*를 채점한다. 대안까지 모두 실패하면 복구가 훌륭해도 완료율은 낮을 수 있다. |
| TrajectoryEvaluator | 궤적은 워크플로 준수 관점에서 행동 순서 전체를 종합 평가하고, 복구는 그 순서 안에서 실패 대응 행동의 품질만 집중해서 본다. |
| ToolSelectionEvaluator | 도구 선택은 정상 조건에서 올바른 도구를 골랐는지 확인하고, 복구는 실패가 생겼을 때 도구 선택을 적절히 바꿨는지 평가한다. |

## 활용 사례

| 사례 | 설명 |
|---|---|
| 1. 카오스 테스트 | 의도적으로 주입한 도구 실패 상황에서 에이전트의 복구 전략을 평가한다. |
| 2. 에이전트 구성 비교 | 시스템 프롬프트에 따라 복구 동작이 어떻게 달라지는지 비교한다. |
| 3. 재시도 정책 검증 | 에이전트가 기대한 재시도 정책(한 번 재시도 후 대체)을 따르는지 검증한다. |
| 4. 다중 도구 복원력 | 주 도구가 실패할 때 대안 도구를 쓰는지 테스트한다. |

## 관련 평가자

- [**FailureCommunicationEvaluator**](failure_communication_evaluator.md): 에이전트가 실패를 얼마나 잘 알리는지 평가
- [**PartialCompletionEvaluator**](partial_completion_evaluator.md): 목표의 몇 퍼센트를 달성했는지 측정
- [**TrajectoryEvaluator**](trajectory_evaluator.md): 에이전트가 취한 행동의 순서를 평가
- [**ToolSelectionEvaluator**](tool_selection_evaluator.md): 올바른 도구를 선택했는지 평가
- [**GoalSuccessRateEvaluator**](goal_success_rate_evaluator.md): 이진 목표 달성 평가

## 관련 문서

- [카오스 테스트 (Chaos Testing)](../chaos_testing.md): 카오스 테스트 개요와 가이드

## 핵심 정리

- 도구 실패 후 에이전트의 복구 행동을 탐색 폭, 재시도 절제, 접근 변화 세 측면에서 5단계로 채점한다.
- 통과 기준은 `>= 0.5`이며, 실패가 없는 세션은 중립 점수 `0.5`가 나온다.
- 바로 포기하면 `0.0`, 같은 호출을 그대로 반복하면 `0.25`, 변화나 대안을 시도하면 `0.75` 이상이다.
- 대안 도구 제공과 시스템 프롬프트의 복구/재시도 지침이 점수에 큰 영향을 준다.
- "하는 것"을 보는 평가자로, "말하는 것"(`FailureCommunicationEvaluator`)과 "결과"(`PartialCompletionEvaluator`)와 짝지어 쓴다.
