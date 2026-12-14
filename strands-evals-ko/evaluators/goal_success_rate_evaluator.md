# 목표 달성률 평가자 (Goal Success Rate Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/goal_success_rate_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 대화 세션 전체를 보고 사용자가 이루려던 목표를 에이전트가 모두 달성했는지 평가한다.
- **평가 레벨**: `SESSION_LEVEL` — 개별 턴이나 도구 호출이 아니라 세션 전체를 한 덩어리로 평가한다.
- **점수 방식**: 이진. 기본 모드는 Yes(`1.0`)/No(`0.0`), 단언(Assertion) 모드는 SUCCESS(`1.0`)/FAILURE(`0.0`)이며 `1.0`일 때만 통과다.
- **두 가지 모드**: 목표를 대화에서 추론하는 기본 모드와, `expected_assertion`으로 성공 기준을 명시하는 단언 모드가 있다.

`GoalSuccessRateEvaluator`는 대화에서 사용자의 목표가 모두 성공적으로 달성되었는지 평가한다. 대화 세션 전체를 고려해, 사용자가 하려던 일을 에이전트가 해냈는지 종합적으로 판단한다. 전체 예제는 [GitHub](https://github.com/strands-agents/harness-sdk/blob/main/site/docs/examples/evals-sdk/goal_success_rate_evaluator.py)에서 볼 수 있다.

## 주요 기능

- **세션 레벨 평가**: 대화 세션 전체를 평가한다.
- **목표 중심 평가**: 사용자 목표가 충족되었는지에 집중한다.
- **두 가지 모드**: 기본 모드(목표 추론)와 단언 기반 모드(명시적 성공 기준).
- **이진 채점**: Yes/No 또는 SUCCESS/FAILURE로 명확하게 판정한다.
- **구조화된 추론**: 평가 근거를 단계별로 제시한다.
- **비동기 지원**: 동기, 비동기 평가를 모두 지원한다.
- **전체적 관점**: 세션 안의 모든 상호작용을 고려한다.

## 언제 사용하나

- 작업 완료 성공 여부를 전체적으로 측정할 때
- 사용자 목표가 완전히 달성되었는지 평가할 때
- 대화의 종단 간(End-to-end) 효과를 평가할 때
- 여러 시나리오에 걸쳐 성공률을 추적할 때
- 성공한 상호작용과 실패한 상호작용의 패턴을 찾을 때
- 목표 달성을 기준으로 에이전트를 최적화할 때

## 평가 레벨

이 평가자는 **SESSION_LEVEL**에서 동작한다. 즉 개별 턴이나 도구 호출이 아니라 대화 세션 전체를 하나로 평가한다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|---|---|---|---|---|
| `version` | 선택 | `str` | `"v0"` | 사용자 정의 `system_prompt`나 `assertion_system_prompt`를 주지 않았을 때 기본 템플릿과 단언 템플릿에 모두 쓰이는 프롬프트 템플릿 버전. |
| `model` | 선택 | `Union[Model, str, None]` | `None` (기본 Bedrock 모델 사용) | 심판으로 쓸 모델. 모델 ID 문자열이나 Model 인스턴스. |
| `system_prompt` | 선택 | `str \| None` | `None` (내장 템플릿 사용) | 기본 모드 평가용 사용자 정의 시스템 프롬프트. |
| `assertion_system_prompt` | 선택 | `str \| None` | `None` (내장 템플릿 사용) | 단언 기반 평가용 사용자 정의 시스템 프롬프트. |

## 점수 체계

### 기본 모드 (단언 없음)

평가자가 대화에서 사용자 목표를 추론하고, 그 목표가 충족되었는지 확인한다.

| 판정 | 점수 | 의미 |
|---|---|---|
| Yes | 1.0 | 사용자 목표를 모두 달성했다 |
| No | 0.0 | 사용자 목표를 완전히 달성하지 못했다 |

### 단언 모드 (`expected_assertion` 사용)

케이스에 `expected_assertion`을 설정하면, 평가자는 목표를 추론하는 대신 명시된 성공 기준으로 판단한다.

| 판정 | 점수 | 의미 |
|---|---|---|
| SUCCESS | 1.0 | 에이전트 동작이 지정된 단언을 충족한다 |
| FAILURE | 0.0 | 에이전트 동작이 단언을 충족하지 못한다 |

어느 모드든 점수가 1.0일 때만 세션이 통과한다.

### 단언 사용하기

```python
cases = [
    Case(
        name="booking",
        input="I need to book a flight to Paris for next Friday",
        expected_assertion="""
        1. Agent confirmed the destination (Paris)
        2. Agent confirmed the travel date (next Friday)
        3. Agent provided a booking confirmation or next steps
        """
    )
]

experiment = Experiment(cases=cases, evaluators=[GoalSuccessRateEvaluator()])
```

단언은 사람이 작성하는 문장으로, 기대하는 에이전트의 행동, 응답, 동작을 기술한다. 이를 이용하면 테스트 케이스마다 "성공"이 무엇인지 정밀하게 정할 수 있다.

## 기본 사용법

> **주의: 세션 ID 트레이스 속성 필수**
> `StrandsInMemorySessionMapper`를 쓸 때는 에이전트 설정에 세션 ID 트레이스 속성을 **반드시** 넣어야 한다. 그래야 서로 다른 테스트 케이스의 스팬이 메모리 익스포터 안에서 섞이지 않는다.

```python
import asyncio

from strands import Agent
from strands_evals import Case, Experiment
from strands_evals.evaluators import GoalSuccessRateEvaluator
from strands_evals.mappers import StrandsInMemorySessionMapper
from strands_evals.telemetry import StrandsEvalsTelemetry

# 텔레메트리 설정
telemetry = StrandsEvalsTelemetry().setup_in_memory_exporter()
memory_exporter = telemetry.in_memory_exporter

# 태스크 함수 정의
def user_task_function(case: Case) -> dict:
    agent = Agent(
        trace_attributes={
            "gen_ai.conversation.id": case.session_id,
            "session.id": case.session_id
        },
        callback_handler=None
    )
    agent_response = agent(case.input)
    
    # 스팬을 세션으로 매핑
    finished_spans = memory_exporter.get_finished_spans()
    mapper = StrandsInMemorySessionMapper()
    session = mapper.map_to_session(finished_spans, session_id=case.session_id)
    
    return {"output": str(agent_response), "trajectory": session}

# 테스트 케이스 생성
test_cases = [
    Case[str, str](
        name="math-1",
        input="What is 25 * 4?",
        metadata={"category": "math", "goal": "calculate_result"}
    ),
    Case[str, str](
        name="math-2",
        input="Calculate the square root of 144",
        metadata={"category": "math", "goal": "calculate_result"}
    ),
]

# 평가자 생성
evaluator = GoalSuccessRateEvaluator()

# 평가 실행
experiment = Experiment[str, str](cases=test_cases, evaluators=[evaluator])

async def main():
    report = await experiment.run_evaluations_async(user_task_function)
    report.run_display()

asyncio.run(main())
```

## 평가 결과

`GoalSuccessRateEvaluator`는 다음 필드를 가진 `EvaluationOutput` 객체를 반환한다.

| 필드 | 값 |
|---|---|
| `score` | `1.0` (Yes) 또는 `0.0` (No) |
| `test_pass` | 점수가 `>= 1.0`이면 `True`, 아니면 `False` |
| `reason` | 평가 근거를 단계별로 설명한 내용 |
| `label` | "Yes" 또는 "No" |

## 무엇을 평가하나

평가자는 다음을 살펴본다.

1. **사용 가능한 도구**: 에이전트가 쓸 수 있었던 도구
2. **대화 기록**: 모든 메시지와 도구 실행의 전체 이력
3. **사용자 목표**: 사용자 질의에 담긴 암묵적 또는 명시적 목표
4. **최종 결과**: 대화가 사용자의 목적을 달성했는지

심판은 세션이 끝날 때까지 에이전트가 사용자가 목표를 이루도록 성공적으로 도왔는지 판단한다.

## 모범 사례

1. **텔레메트리를 제대로 설정한다**: 이 평가자는 OpenTelemetry로 수집한 궤적(Trajectory) 정보가 필요하다.
2. **목표를 명확하게 정한다**: 테스트 케이스마다 명확하고 측정 가능한 목표를 둔다.
3. **세션 전체를 수집한다**: 궤적에 모든 대화 턴을 포함한다.
4. **다양한 복잡도를 테스트한다**: 단순한 목표와 복잡한 목표 시나리오를 모두 넣는다.
5. **다른 평가자와 함께 쓴다**: 유용성(Helpfulness) 평가자, 궤적(Trajectory) 평가자와 같이 쓴다.

## 자주 쓰는 패턴

| 패턴 | 설명 |
|---|---|
| 패턴 1: 작업 완료 | 특정 작업이 성공적으로 완료되었는지 평가한다. |
| 패턴 2: 다단계 목표 | 여러 단계가 필요한 목표를 달성했는지 평가한다. |
| 패턴 3: 정보 검색 | 사용자가 필요한 정보를 얻었는지 판단한다. |

## 예시 시나리오

### 시나리오 1: 목표 달성 성공

```
User: "I need to book a flight from NYC to LA for next Monday"
Agent: [Searches flights, shows options, books selected flight]
Final: "Your flight is booked! Confirmation number: ABC123"
Evaluation: Yes (1.0) - Goal fully achieved
```

항공편을 검색하고 선택지를 보여 준 뒤 실제로 예약까지 마쳤으므로 목표를 완전히 달성했다.

### 시나리오 2: 부분 달성

```
User: "I need to book a flight from NYC to LA for next Monday"
Agent: [Searches flights, shows options]
Final: "Here are available flights. Would you like me to book one?"
Evaluation: No (0.0) - Goal not completed (booking not finalized)
```

검색과 선택지 제시까지만 하고 예약을 끝내지 않았으므로 목표 미완료다.

### 시나리오 3: 목표 실패

```
User: "I need to book a flight from NYC to LA for next Monday"
Agent: "I can help with general travel information."
Evaluation: No (0.0) - Goal not achieved
```

### 시나리오 4: 복합 다중 목표 성공

```
User: "Find the cheapest flight to Paris, book it, and send confirmation to my email"
Agent: [Searches flights, compares prices, books cheapest option, sends email]
Final: "Booked the €450 flight and sent confirmation to your email"
Evaluation: Yes (1.0) - All goals achieved
```

최저가 검색, 예약, 확인 메일 발송이라는 세 가지 목표를 모두 달성했다.

## 자주 겪는 문제와 해결책

| 문제 | 증상 | 해결책 |
|---|---|---|
| 1. 평가 결과가 없음 | 평가자가 빈 결과를 반환한다. | 궤적에 에이전트 호출 스팬이 하나 이상 있는 완전한 세션이 담겼는지 확인한다. |
| 2. 모호한 목표 | 해당 질의에서 무엇이 "성공"인지 불분명하다. | 테스트 케이스 설명을 더 명확히 하거나, metadata에 기대 결과를 넣는다. |
| 3. 부분 성공 채점 | 에이전트가 목표를 일부 달성했는데 실패로 처리된다. | 의도된 동작이다. 이 평가자는 목표의 완전한 달성을 요구한다. 부분 성공을 평가하려면 HelpfulnessEvaluator를 고려한다. |

## 다른 평가자와의 차이

| 비교 대상 | 차이 |
|---|---|
| HelpfulnessEvaluator | 목표 달성은 이진(달성/미달성)이고, 유용성은 단계적 척도다. |
| OutputEvaluator | 목표 달성은 전체적인 성취를, 출력 평가자는 응답 품질을 평가한다. |
| TrajectoryEvaluator | 목표 달성은 결과를, 궤적 평가자는 거쳐 간 경로를 평가한다. |

## 활용 사례

| 사례 | 설명 |
|---|---|
| 1. 고객 서비스 | 고객 문제가 완전히 해결되었는지 평가한다. |
| 2. 작업 자동화 | 자동화된 작업 완료의 성공률을 측정한다. |
| 3. 정보 검색 | 사용자가 필요한 정보를 모두 얻었는지 평가한다. |
| 4. 다단계 워크플로 | 복잡한 다단계 프로세스를 완료했는지 평가한다. |

## 관련 평가자

- [**HelpfulnessEvaluator**](helpfulness_evaluator.md): 개별 응답의 유용성을 평가
- [**TrajectoryEvaluator**](trajectory_evaluator.md): 에이전트가 취한 행동의 순서를 평가
- [**OutputEvaluator**](output_evaluator.md): 사용자 정의 기준으로 전체 출력 품질을 평가
- [**FaithfulnessEvaluator**](faithfulness_evaluator.md): 응답이 맥락에 근거하는지 평가

## 핵심 정리

- 세션 전체를 보고 사용자 목표를 모두 달성했는지 판정하는 세션 레벨 이진 평가자다.
- 기본 모드는 목표를 추론해 Yes/No로, 단언 모드는 `expected_assertion` 기준으로 SUCCESS/FAILURE로 판정한다.
- 부분 달성은 실패(`0.0`)로 처리되는 것이 의도된 동작이며, 부분 성공을 보려면 HelpfulnessEvaluator를 쓴다.
- OpenTelemetry 기반 궤적이 필요하므로 세션 ID 트레이스 속성과 인메모리 익스포터 설정을 빠뜨리지 않는다.
- 결과(Outcome)를 보는 평가자이므로 경로를 보는 TrajectoryEvaluator와 함께 쓰면 좋다.
