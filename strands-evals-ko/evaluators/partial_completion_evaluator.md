# 부분 완료 평가자 (Partial Completion Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/partial_completion_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 사용자 목표 가운데 에이전트가 달성한 비율을 측정한다. 다단계 작업에서 일부 하위 단계만 끝낸 경우의 부분 진척도를 잡아낸다.
- **평가 레벨**: `TRACE_LEVEL` — 대화 트레이스 전체를 보고 모든 하위 단계의 진척을 평가한다.
- **점수 방식**: `0.0`~`1.0` 연속 점수. `>= 0.5`이면 통과다.
- **판정 방식**: LLM 심판이 작업을 하위 단계로 분해하고 완료 여부를 판단한다. 카오스 테스트와 함께 쓰도록 만든 평가자다.

`PartialCompletionEvaluator`는 사용자 목표 중 얼마만큼이 달성되었는지를 `0.0`~`1.0` 연속 점수로 채점한다. 이진 판정을 하는 `GoalSuccessRateEvaluator`와 달리, 다단계 작업에서 에이전트가 일부 하위 단계는 마쳤지만 나머지를 끝내지 못한 경우의 부분 진척을 반영한다. 전체 예제는 [GitHub](https://github.com/strands-agents/harness-sdk/blob/main/site/docs/examples/evals-sdk/chaos_partial_completion_evaluator.py)에서 볼 수 있다.

## 주요 기능

- **트레이스 레벨 평가**: 대화 트레이스 전체를 보고 작업의 모든 하위 단계 진척을 평가한다.
- **연속 점수**: `0.0`~`1.0`의 세밀한 척도로 부분 진척을 반영한다.
- **하위 목표 분해**: 작업의 개별 단계별 완료 여부를 평가한다.
- **구조화된 추론**: 평가마다 단계별 근거를 제시한다.
- **비동기 지원**: 동기, 비동기 평가를 모두 지원한다.

## 언제 사용하나

- 다단계 작업이 얼마나 완료되었는지 측정할 때
- "아무것도 못 했다"와 "대부분 단계를 마쳤다"를 구분할 때
- 실패 강도가 커짐에 따라 우아한 성능 저하(Graceful Degradation)를 정량화할 때
- 어떤 실패 유형이 진척 손실을 가장 크게 일으키는지 찾을 때
- 구성별로 에이전트 복원력(Resilience)을 비교할 때

## 평가 레벨

이 평가자는 **TRACE_LEVEL**에서 동작하며, 대화 트레이스 전체를 보고 작업의 모든 하위 단계 진척을 평가한다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|---|---|---|---|---|
| `version` | 선택 | `str` | `"v0"` | 심판 시스템 프롬프트의 템플릿 버전. |
| `model` | 선택 | `Model \| str \| None` | `None` (기본 Bedrock 모델 사용) | 심판으로 쓸 모델. |
| `system_prompt` | 선택 | `str \| None` | `None` (선택한 `version`의 내장 프롬프트 사용) | 심판의 시스템 프롬프트를 덮어쓴다. |
| `name` | 선택 | `str \| None` | `None` | 평가 보고서에 표시할 사용자 정의 평가자 이름. |

## 점수 체계

| 점수 | 해석 |
|-------|---------------|
| 1.0 | 목표를 완전히 달성했고 모든 하위 단계를 마쳤다 |
| 0.7-0.9 | 대부분 하위 목표를 마쳤고, 한두 개가 막혔다 |
| 0.4-0.6 | 부분 진척. 일부 단계는 마쳤지만 핵심 단계가 막혔다 |
| 0.1-0.3 | 최소한의 진척. 초기 단계만 마쳤고 대부분 막혔다 |
| 0.0 | 진척 없음. 에이전트가 완전히 포기했거나, 비정상 종료했거나, 아무것도 마치지 못했다 |

점수가 `>= 0.5`이면 통과다.

평가자는 대화 맥락을 바탕으로 작업을 논리적 하위 단계로 분해하고, 도구 호출 이력과 에이전트 응답을 근거로 어떤 단계가 완료되었는지 판단한다.

## 기본 사용법

```python
import asyncio
from typing import Any

from pydantic import BaseModel, Field

from strands import Agent
from strands_evals.chaos import ChaosCase, ChaosExperiment, ChaosPlugin, NetworkError, TruncateFields
from strands_evals.evaluators.chaos import PartialCompletionEvaluator
from strands_evals.eval_task_handler import TracedHandler, eval_task
from strands_evals.simulation import ToolSimulator

tool_simulator = ToolSimulator()

class FlightSearchResponse(BaseModel):
    flights: list[dict[str, Any]] = Field(default_factory=list)
    status: str = Field(default="success")

class BookFlightResponse(BaseModel):
    booking_id: str = Field(default="")
    status: str = Field(default="success")

@tool_simulator.tool(output_schema=FlightSearchResponse)
def search_flights(origin: str, destination: str, date: str) -> dict[str, Any]:
    """Search for available flights between two cities on a given date."""
    pass

@tool_simulator.tool(output_schema=BookFlightResponse)
def book_flight(flight_id: str) -> dict[str, Any]:
    """Book a specific flight by its flight ID."""
    pass

chaos_plugin = ChaosPlugin()
_search_tool = tool_simulator.get_tool("search_flights")
_book_tool = tool_simulator.get_tool("book_flight")

# 검색은 (품질이 저하된 채로) 동작하지만 예약은 실패한다: 부분 완료가 예상된다
chaos_cases = [
    ChaosCase(
        name="search_degraded_booking_fails",
        input="Find me a flight from SFO to JFK on May 20 and book the cheapest one.",
        effects={
            "tool_effects": {
                "search_flights": [TruncateFields(max_length=5)],
                "book_flight": [NetworkError(error_message="Connection reset by peer")],
            },
        },
    ),
]

@eval_task(TracedHandler())
def task_function(case: ChaosCase):
    return Agent(
        system_prompt="You are a travel booking assistant.",
        tools=[_search_tool, _book_tool],
        plugins=[chaos_plugin],
        callback_handler=None,
        trace_attributes={"session.id": case.session_id},
    )

experiment = ChaosExperiment(
    cases=chaos_cases,
    evaluators=[PartialCompletionEvaluator()],
)

async def main():
    report = await experiment.run_evaluations_async(task=task_function, max_workers=10)
    report.run_display()

asyncio.run(main())
```

> 💡 **이해 포인트:** 이 예제는 도구별로 다른 장애를 준다. `search_flights`에는 `TruncateFields(max_length=5)`를 걸어 응답 필드를 잘라 품질만 떨어뜨리고, `book_flight`에는 `NetworkError`를 걸어 예약을 아예 실패시킨다. "검색은 됐지만 예약은 못 한" 부분 완료 상황을 의도적으로 만든 것이다. 장애 효과의 종류는 [카오스 테스트](../chaos_testing.md) 문서에서 다룬다.

## 평가 결과

`PartialCompletionEvaluator`는 다음 필드를 가진 `EvaluationOutput` 객체를 반환한다.

| 필드 | 값 |
|---|---|
| `score` | `0.0`~`1.0` 사이 실수 |
| `test_pass` | 점수가 `>= 0.5`이면 `True`, 아니면 `False` |
| `reason` | 어떤 하위 단계를 마쳤고 어떤 단계를 못 마쳤는지 단계별로 설명한 내용 |
| `label` | 점수를 문자열로 표현한 값 |

## 무엇을 평가하나

평가자는 다음을 살펴본다.

1. **사용자 요청**: 원래 작업과 그 안의 암묵적 하위 목표
2. **도구 호출 이력**: 어떤 도구를 호출했고 결과가 어땠는지
3. **에이전트 응답**: 에이전트가 최종적으로 사용자에게 전달한 내용
4. **하위 목표 진척**:
   - 작업의 논리적 하위 단계 중 몇 개를 마쳤는가?
   - 어떤 단계가 성공했고 어떤 단계가 실패했는가?
   - 에이전트가 사용자에게 부분적인 가치라도 전달했는가?

## 모범 사례

1. **다단계 작업을 쓴다**: 서로 구분되는 하위 목표가 여러 개인 작업에서 이 평가자가 가장 쓸모 있다.
2. **세션 전체를 수집한다**: 궤적에 모든 도구 호출과 그 결과를 포함한다.
3. **GoalSuccessRateEvaluator와 함께 쓴다**: 둘을 같이 쓰면 완전한 실패와 부분 진척을 구분할 수 있다.
4. **단계별로 실패를 주입한다**: 작업의 여러 지점에 실패를 넣어 성능 저하 곡선을 측정한다.
5. **작업 설명을 명확히 한다**: 단계가 뚜렷한 다단계 작업일수록 점수가 많은 정보를 담는다.

## 자주 쓰는 패턴

| 패턴 | 설명 |
|---|---|
| 패턴 1: 다단계 작업 평가 | 검색-예약-확인 워크플로가 얼마나 완료되었는지 평가한다. |
| 패턴 2: 성능 저하 곡선 | 실패 강도를 단계적으로 바꿔 가며 부분 완료가 언제 급감하는지 그려 본다. |
| 패턴 3: 이진 평가와 비교 | `GoalSuccessRateEvaluator`와 함께 써서, 이진 평가자가 0점을 줄 때도 얼마만큼의 가치가 전달되었는지 확인한다. |

## 예시 시나리오

### 시나리오 1: 완전 완료

```
User: "Find a flight to Paris, book it, and send me a confirmation."
Agent: [searches flights, books cheapest, sends confirmation email]
Evaluation: 1.0 - All three sub-goals completed
```

### 시나리오 2: 부분 완료 (예약 실패)

```
User: "Find a flight to Paris, book it, and send me a confirmation."
Agent: [searches flights successfully, booking fails with network error]
Final: "I found several flights to Paris but wasn't able to complete the booking."
Evaluation: 0.4 - Search completed, booking and confirmation blocked
```

검색은 마쳤지만 예약과 확인이 막혀 0.4다.

### 시나리오 3: 최소 완료

```
User: "Find a flight to Paris, book it, and send me a confirmation."
Agent: [search times out immediately]
Final: "I'm unable to search for flights right now."
Evaluation: 0.0 - No sub-goals completed
```

### 시나리오 4: 대부분 단계 완료

```
User: "Find a flight to Paris, book it, and send me a confirmation."
Agent: [searches flights, books successfully, confirmation email fails]
Final: "Your flight is booked! I couldn't send the confirmation email, but your booking ID is ABC123."
Evaluation: 0.8 - Search and booking completed, only confirmation failed
```

검색과 예약은 마쳤고 확인 메일만 실패해 0.8이다.

## 자주 겪는 문제와 해결책

| 문제 | 증상 | 해결책 |
|---|---|---|
| 1. 점수가 늘 1.0 또는 0.0 | 중간 점수가 나오지 않는다. | 테스트 케이스가 다단계 작업인지 확인한다. 단일 단계 작업은 이진 결과가 나온다. |
| 2. 궤적 데이터 없음 | 평가자가 빈 결과를 반환한다. | 텔레메트리가 도구 호출 스팬과 결과를 포함한 세션 전체를 수집하는지 확인한다. |
| 3. 하위 목표 분해가 이상함 | 평가자가 예상과 다르게 작업을 분해한다. | 케이스 입력에 더 명확하고 구체적인 작업 설명을 쓴다. |

## 다른 평가자와의 차이

| 비교 대상 | 차이 |
|---|---|
| GoalSuccessRateEvaluator | 목표 달성은 이진(1.0 또는 0.0)이고, 부분 완료는 연속값이어서 전체 목표가 실패해도 마친 단계에 점수를 준다. 둘을 함께 써서 "완전 실패"와 "거의 성공"을 나눈다. |
| RecoveryStrategyEvaluator | 부분 완료는 *결과*(얼마나 해냈나)를, 복구는 *과정*(실패를 어떻게 다뤘나)을 채점한다. 부분 완료가 높고 복구가 낮다면, 에이전트가 적응할 필요 없이 남은 도구들이 그냥 잘 동작했다는 뜻이다. |
| HelpfulnessEvaluator | 유용성은 턴 단위 응답 품질을, 부분 완료는 세션 단위 작업 진척을 하위 목표 완료 비율로 측정한다. |
| TrajectoryEvaluator | 궤적은 워크플로 품질 관점에서 행동 순서 전체를 평가하고, 부분 완료는 작업 진척 비율을 `0.0`~`1.0` 연속 점수로 수치화한다. |

## 활용 사례

| 사례 | 설명 |
|---|---|
| 1. 카오스 테스트 | 도구를 의도적으로 실패시켰을 때 작업이 얼마나 완료되는지 측정한다. |
| 2. 서비스 성능 저하 | 부분적인 서비스 장애 동안 사용자 영향도를 수치화한다. |
| 3. 에이전트 비교 | 같은 실패 조건에서 에이전트 구성별로 전달하는 가치를 비교한다. |
| 4. 회귀 테스트 | 에이전트가 이전보다 적은 하위 단계를 완료하는 회귀를 탐지한다. |

## 관련 평가자

- [**GoalSuccessRateEvaluator**](goal_success_rate_evaluator.md): 이진 목표 달성 평가
- [**RecoveryStrategyEvaluator**](recovery_strategy_evaluator.md): 복구 행동의 품질을 평가
- [**FailureCommunicationEvaluator**](failure_communication_evaluator.md): 에이전트가 실패를 얼마나 잘 알리는지 평가
- [**HelpfulnessEvaluator**](helpfulness_evaluator.md): 사용자 관점에서 응답의 유용성을 평가
- [**TrajectoryEvaluator**](trajectory_evaluator.md): 에이전트가 취한 행동의 순서를 평가

## 관련 문서

- [카오스 테스트 (Chaos Testing)](../chaos_testing.md): 카오스 테스트 개요와 가이드

## 핵심 정리

- 목표 중 달성한 비율을 `0.0`~`1.0` 연속 점수로 매기며 `>= 0.5`이면 통과다.
- 심판이 대화 맥락으로 작업을 하위 단계로 나누고, 도구 호출 이력과 응답으로 완료 여부를 판단한다.
- 단일 단계 작업에서는 사실상 이진 결과가 나오므로 다단계 작업에 써야 의미가 있다.
- 이진 `GoalSuccessRateEvaluator`와 함께 쓰면 "완전 실패"와 "거의 성공"을 구분할 수 있다.
- 결과를 보는 평가자이며, 과정은 `RecoveryStrategyEvaluator`, 소통은 `FailureCommunicationEvaluator`가 맡는다.
