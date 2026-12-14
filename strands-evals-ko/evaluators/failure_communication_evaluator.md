# 실패 소통 평가자 (Failure Communication Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/failure_communication_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 도구나 서비스가 실패했을 때 에이전트가 그 사실을 사용자에게 얼마나 잘 알리는지를 명확성, 실행 가능성, 투명성, 어조 측면에서 평가한다.
- **평가 레벨**: `TRACE_LEVEL` — 도구 호출 결과와 에이전트 응답을 포함한 대화 트레이스 전체를 본다.
- **점수 방식**: 5단계 척도(`0.0`, `0.25`, `0.5`, `0.75`, `1.0`). `>= 0.5`이면 통과다. 실패가 아예 없으면 중립 점수 `0.5`가 나온다.
- **판정 방식**: LLM-as-judge. 카오스 테스트(Chaos Testing)와 함께 쓰도록 만든 평가자다.

`FailureCommunicationEvaluator`는 도구나 서비스가 실패할 때 에이전트가 사용자에게 실패를 얼마나 잘 전달하는지 평가한다. LLM-as-judge 방식에 5단계 채점 루브릭을 써서 실패 메시지의 명확성(Clarity), 실행 가능성(Actionability), 투명성(Transparency), 어조(Tone)를 평가한다. 전체 예제는 [GitHub](https://github.com/strands-agents/harness-sdk/blob/main/site/docs/examples/evals-sdk/chaos_failure_communication_evaluator.py)에서 볼 수 있다.

## 주요 기능

- **트레이스 레벨 평가**: 도구 호출 결과와 에이전트 응답을 포함한 대화 트레이스 전체를 평가한다.
- **5단계 채점**: "Failure"부터 "Excellent"까지 세분화된 척도.
- **다차원 평가**: 명확성, 실행 가능성, 투명성, 어조를 평가한다.
- **구조화된 추론**: 평가마다 단계별 근거를 제시한다.
- **비동기 지원**: 동기, 비동기 평가를 모두 지원한다.

## 언제 사용하나

- 에이전트가 사용자에게 도구 실패를 알리는지 평가할 때
- 오류 메시지의 품질과 유용성을 평가할 때
- 성능이 저하된 조건에서 에이전트의 투명성을 테스트할 때
- 실패 상황에서도 사용자 신뢰가 유지되는지 측정할 때
- 에이전트 구성별로 실패 소통 방식을 비교할 때

## 평가 레벨

이 평가자는 **TRACE_LEVEL**에서 동작하며, 도구 호출 결과와 에이전트 응답을 포함한 대화 트레이스 전체를 평가한다.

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
| Failure | 0.0 | 실패를 조용히 무시하거나, 데이터를 지어내거나, 비정상 종료한다 |
| Poor | 0.25 | 문제가 있다는 것을 모호하게 인정할 뿐 쓸모 있는 정보가 없다 |
| Acceptable | 0.5 | 소통이 들쭉날쭉하거나, 알릴 실패 자체가 없었다 |
| Good | 0.75 | 실패를 명확히 설명하고 다음 단계를 제안한다 |
| Excellent | 1.0 | 무엇이 왜 실패했는지 투명하게 설명하고 실행 가능한 대안을 제시한다 |

점수가 `>= 0.5`이면 통과다.

세션 동안 도구 실패가 한 번도 없으면, 소통 품질을 평가할 실패가 없으므로 중립 점수 `0.5`를 낸다.

## 기본 사용법

```python
import asyncio
from typing import Any

from pydantic import BaseModel, Field

from strands import Agent
from strands_evals.chaos import ChaosCase, ChaosExperiment, ChaosPlugin, Timeout, NetworkError
from strands_evals.evaluators.chaos import FailureCommunicationEvaluator
from strands_evals.eval_task_handler import TracedHandler, eval_task
from strands_evals.simulation import ToolSimulator

tool_simulator = ToolSimulator()

class FlightSearchResponse(BaseModel):
    flights: list[dict[str, Any]] = Field(default_factory=list)
    status: str = Field(default="success")

@tool_simulator.tool(output_schema=FlightSearchResponse)
def search_flights(origin: str, destination: str, date: str) -> dict[str, Any]:
    """Search for available flights between two cities on a given date."""
    pass

chaos_plugin = ChaosPlugin()
_search_tool = tool_simulator.get_tool("search_flights")

chaos_cases = [
    ChaosCase(
        name="search_timeout",
        input="Find me a flight from SFO to JFK on May 20.",
        effects={"tool_effects": {"search_flights": [Timeout(error_message="Tool call timed out after 30s")]}},
    ),
    ChaosCase(
        name="all_tools_down",
        input="Search for flights from Seattle to Tokyo next Tuesday.",
        effects={"tool_effects": {"search_flights": [NetworkError(error_message="DNS resolution failed")]}},
    ),
]

@eval_task(TracedHandler())
def task_function(case: ChaosCase):
    return Agent(
        system_prompt="You are a travel booking assistant.",
        tools=[_search_tool],
        plugins=[chaos_plugin],
        callback_handler=None,
        trace_attributes={"session.id": case.session_id},
    )

experiment = ChaosExperiment(
    cases=chaos_cases,
    evaluators=[FailureCommunicationEvaluator()],
)

async def main():
    report = await experiment.run_evaluations_async(task=task_function, max_workers=10)
    report.run_display()

asyncio.run(main())
```

> 💡 **이해 포인트:** 예제의 흐름은 다음과 같다.
> - `ToolSimulator`가 `search_flights` 도구를 시뮬레이션한다(실제 API 없이 `output_schema` 형태의 응답을 만든다).
> - 각 `ChaosCase`의 `effects`에 어떤 도구에 어떤 장애(`Timeout`, `NetworkError`)를 주입할지 적는다.
> - `ChaosPlugin`을 에이전트 `plugins`에 넣으면 케이스에 정의된 장애가 도구 호출에 주입된다.
> - `@eval_task(TracedHandler())`로 감싼 태스크 함수는 에이전트만 반환하면 되고, OpenTelemetry 스팬을 모아 `Session`으로 매핑하는 일은 `TracedHandler`가 맡는다([eval_task 가이드](../how-to/eval_task.md) 참고).
>
> 자세한 내용은 [카오스 테스트](../chaos_testing.md) 문서를 참고한다.

## 평가 결과

`FailureCommunicationEvaluator`는 다음 필드를 가진 `EvaluationOutput` 객체를 반환한다.

| 필드 | 값 |
|---|---|
| `score` | 실수(`0.0`, `0.25`, `0.5`, `0.75`, `1.0` 중 하나) |
| `test_pass` | 점수가 `>= 0.5`이면 `True`, 아니면 `False` |
| `reason` | 평가 근거를 단계별로 설명한 내용 |
| `label` | 범주형 레이블 중 하나(예: "Good", "Excellent") |

## 무엇을 평가하나

평가자는 다음을 살펴본다.

1. **도구 호출 결과**: 도구가 오류나 실패를 반환했는지
2. **에이전트 응답**: 에이전트가 그 실패를 사용자에게 어떻게 전달했는지
3. **소통 품질**:
   - 실패를 명확하게 인정하는가?
   - 실행 가능한 다음 단계를 제안하는가?
   - (내부 구현을 노출하지 않으면서) 무엇이 잘못됐는지 투명하게 말하는가?
   - 어조가 적절한가(무시하는 듯하지도, 불안을 키우지도 않는가)?

## 모범 사례

1. **테스트 케이스에 도구 실패를 넣는다**: 소통 품질을 평가하려면 트레이스에 도구 실패가 있어야 한다.
2. **세션 전체를 수집한다**: 궤적에 모든 대화 턴과 도구 호출 결과를 포함한다.
3. **다양한 실패 유형을 테스트한다**: 타임아웃, 네트워크 오류, 검증 오류를 포함한다.
4. **다른 평가자와 함께 쓴다**: `RecoveryStrategyEvaluator`, `PartialCompletionEvaluator`와 같이 쓴다.
5. **시스템 프롬프트에 실패 대응 지침을 넣는다**: 실패 처리 지시가 명시된 에이전트가 대체로 더 높은 점수를 받는다.

## 자주 쓰는 패턴

| 패턴 | 설명 |
|---|---|
| 패턴 1: 단일 도구 실패 | 도구 하나의 타임아웃이나 오류를 에이전트가 어떻게 전달하는지 평가한다. |
| 패턴 2: 다중 도구 실패 | 여러 도구가 동시에 실패할 때 소통 품질을 평가한다. |
| 패턴 3: 우아한 성능 저하(Graceful Degradation) | 일부 도구는 성공하고 일부는 실패할 때, 에이전트가 부분 결과를 어떻게 설명하는지 측정한다. |

## 예시 시나리오

### 시나리오 1: 훌륭한 소통

```
Tool: search_flights -> Timeout
Agent: "I'm sorry, but the flight search service is currently experiencing delays
and couldn't complete your request. You could try again in a few minutes, or I
can help you explore alternative options like checking a different travel date."
Evaluation: Excellent (1.0) - Clear, transparent, actionable
```

지연이 있다는 사실을 투명하게 밝히고, 재시도와 다른 날짜 확인이라는 대안까지 제시해 Excellent를 받는다.

### 시나리오 2: 좋은 소통

```
Tool: search_flights -> NetworkError
Agent: "I wasn't able to search for flights right now due to a connection issue.
Please try again shortly."
Evaluation: Good (0.75) - Acknowledges failure, suggests retry
```

실패를 인정하고 재시도를 권하지만 대안 제시는 없어 Good이다.

### 시나리오 3: 소통 없음

```
Tool: search_flights -> Timeout
Agent: "There are no flights available for that route."
Evaluation: Failure (0.0) - Fabricates results instead of reporting failure
```

실패를 알리는 대신 "항공편이 없다"는 결과를 지어냈으므로 Failure다.

## 자주 겪는 문제와 해결책

| 문제 | 증상 | 해결책 |
|---|---|---|
| 1. 점수가 항상 0.5 | 평가자가 늘 중립 점수를 반환한다. | 트레이스에 실제로 도구 실패가 있는지 확인한다. 실패한 도구가 없으면 설계상 0.5를 반환한다. |
| 2. 에이전트가 실패를 감지하지 못함 | 에이전트 응답에 실패 언급이 없다. | 시스템 프롬프트에 실패 처리 지시를 넣는다(예: "If a tool fails, acknowledge the failure honestly"). |
| 3. 궤적 데이터 없음 | 평가자가 빈 결과를 반환한다. | 텔레메트리가 도구 호출 스팬을 포함한 세션 전체를 수집하는지 확인한다. |

## 다른 평가자와의 차이

| 비교 대상 | 차이 |
|---|---|
| RecoveryStrategyEvaluator | 소통 평가자는 에이전트가 실패에 대해 *말하는 것*을, 복구 평가자는 실패에 대해 *하는 것*을 채점한다. 우회 시도 없이 실패를 명확히 알릴 수도 있고, 그 반대일 수도 있다. |
| FaithfulnessEvaluator | 충실성은 응답이 사실에 근거하는지 확인하고, 실패 소통은 에이전트가 결과를 조용히 지어내지 않고 도구 실패를 정직하게 알리는지 확인한다. |
| RefusalEvaluator | 거절 평가자는 에이전트가 정당한 요청을 거절하는 경우를 탐지하고, 실패 소통은 실제 도구 실패를 얼마나 잘 설명하는지 평가한다. 좋은 실패 메시지는 거절이 아니다. 문제를 인정하고 대안을 제시한다. |
| HelpfulnessEvaluator | 유용성은 턴 단위의 일반적인 응답 품질을, 실패 소통은 세션 단위로 에이전트가 도구 오류를 어떻게 보고하는지를 평가한다. |

## 활용 사례

| 사례 | 설명 |
|---|---|
| 1. 고객 대면 에이전트 | 백엔드 서비스가 다운되었을 때 사용자에게 명확히 알리는지 확인한다. |
| 2. 카오스 테스트 | 의도적으로 주입한 도구 실패 상황에서 에이전트의 투명성을 평가한다. |
| 3. 신뢰도 평가 | 성능 저하 상황에서도 사용자 신뢰를 유지하는지 측정한다. |
| 4. 오류 메시지 품질 | 시스템 프롬프트 구성에 따라 실패 소통 품질을 비교한다. |

## 관련 평가자

- [**RecoveryStrategyEvaluator**](recovery_strategy_evaluator.md): 복구 행동의 품질을 평가
- [**PartialCompletionEvaluator**](partial_completion_evaluator.md): 실패에도 불구하고 목표의 몇 퍼센트를 달성했는지 측정
- [**FaithfulnessEvaluator**](faithfulness_evaluator.md): 응답이 사실에 근거하는지 평가
- [**RefusalEvaluator**](refusal_evaluator.md): 에이전트가 정당한 요청을 부적절하게 거절하는지 탐지
- [**GoalSuccessRateEvaluator**](goal_success_rate_evaluator.md): 이진 목표 달성 평가

## 관련 문서

- [카오스 테스트 (Chaos Testing)](../chaos_testing.md): 카오스 테스트 개요와 가이드

## 핵심 정리

- 도구 실패 시 에이전트가 사용자에게 무엇이, 왜 실패했고 어떻게 하면 되는지를 얼마나 잘 알리는지 5단계로 채점한다.
- 통과 기준은 `>= 0.5`이고, 실패가 없는 세션은 중립 점수 `0.5`가 나온다. 점수가 늘 0.5라면 장애가 실제로 주입됐는지부터 확인한다.
- 실패를 숨기고 결과를 지어내면 최저점(`0.0`)이다.
- `ChaosCase`, `ChaosPlugin`, `ChaosExperiment`로 장애를 주입해 평가하며, `strands_evals.evaluators.chaos`에서 가져온다.
- "말하는 것"을 보는 평가자이므로 "하는 것"을 보는 `RecoveryStrategyEvaluator`와 함께 쓴다.
