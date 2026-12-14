# 도구 선택 정확도 평가자 (Tool Selection Accuracy Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/tool_selection_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 대화의 특정 시점에서 에이전트의 도구 호출이 타당했는지, 즉 맥락과 사용 가능한 도구를 고려할 때 알맞은 도구를 알맞은 때에 골랐는지 평가한다.
- **평가 레벨**: `TOOL_LEVEL` — 도구 호출 하나하나를 따로 평가한다. 도구를 3번 호출하면 결과도 3개다.
- **점수 방식**: 이진. Yes(`1.0`) / No(`0.0`)이며 `1.0`일 때 통과다.
- **판정 방식**: LLM 심판이 사용 가능한 도구, 이전 대화 기록, 대상 도구 호출을 보고 판단한다.

`ToolSelectionAccuracyEvaluator`는 대화의 특정 지점에서 이루어진 도구 호출이 정당한지 평가한다. 대화 맥락과 사용 가능한 도구를 바탕으로, 에이전트가 알맞은 때에 알맞은 도구를 골랐는지 판단한다. 전체 예제는 [GitHub](https://github.com/strands-agents/harness-sdk/blob/main/site/docs/examples/evals-sdk/tool_selection_accuracy_evaluator.py)에서 볼 수 있다.

> 💡 **이해 포인트:** 원본 파일 이름은 `tool_selection_evaluator`지만 클래스 이름은 `ToolSelectionAccuracyEvaluator`다. 코드에서는 클래스 이름을 써야 한다.

## 주요 기능

- **도구 레벨 평가**: 도구 호출마다 독립적으로 평가한다.
- **맥락 기반 타당성**: 대화 상태를 고려할 때 도구 선택이 적절한지 확인한다.
- **이진 채점**: 통과/실패가 명확한 Yes/No 평가.
- **구조화된 추론**: 평가마다 단계별 근거를 제시한다.
- **비동기 지원**: 동기, 비동기 평가를 모두 지원한다.
- **다중 평가 결과**: 도구 호출마다 평가 결과를 하나씩 반환한다.

## 언제 사용하나

- 에이전트가 주어진 작업에 적절한 도구를 고르는지 검증할 때
- 불필요하거나 너무 이른 도구 호출을 찾아낼 때
- 필요한 도구 호출을 건너뛰지 않는지 확인할 때
- 여러 도구가 있는 시나리오에서 도구 선택 로직을 검증할 때
- 잘못된 도구 선택 문제를 디버깅할 때
- 도구 선택 전략을 최적화할 때

## 평가 레벨

이 평가자는 **TOOL_LEVEL**에서 동작한다. 즉 궤적(Trajectory) 안의 도구 호출 하나하나를 따로 평가한다. 에이전트가 도구를 3번 호출하면 평가 결과도 3개를 받는다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|---|---|---|---|---|
| `version` | 선택 | `str` | `"v0"` | `system_prompt`를 주지 않았을 때 쓰는 프롬프트 템플릿 버전. |
| `model` | 선택 | `Union[Model, str, None]` | `None` (기본 Bedrock 모델 사용) | 심판으로 쓸 모델. 모델 ID 문자열이나 Model 인스턴스. |
| `system_prompt` | 선택 | `str \| None` | `None` (내장 템플릿 사용) | 심판 모델의 동작을 안내하는 사용자 정의 시스템 프롬프트. |

## 점수 체계

이진 채점 방식을 쓴다.

| 판정 | 점수 | 의미 |
|---|---|---|
| Yes | 1.0 | 도구 선택이 정당하고 적절하다 |
| No | 0.0 | 도구 선택이 정당하지 않거나, 너무 이르거나, 부적절하다 |

## 기본 사용법

> **주의: 세션 ID 트레이스 속성 필수**
> `StrandsInMemorySessionMapper`를 쓸 때는 에이전트 설정에 세션 ID 트레이스 속성을 **반드시** 넣어야 한다. 그래야 서로 다른 테스트 케이스의 스팬이 메모리 익스포터 안에서 섞이지 않는다.

```python
import asyncio

from strands import Agent, tool
from strands_evals import Case, Experiment
from strands_evals.evaluators import ToolSelectionAccuracyEvaluator
from strands_evals.mappers import StrandsInMemorySessionMapper
from strands_evals.telemetry import StrandsEvalsTelemetry

# 텔레메트리 설정
telemetry = StrandsEvalsTelemetry().setup_in_memory_exporter()
memory_exporter = telemetry.in_memory_exporter

@tool
def search_database(query: str) -> str:
    """Search the database for information."""
    return f"Results for: {query}"

@tool
def send_email(to: str, subject: str, body: str) -> str:
    """Send an email to a recipient."""
    return f"Email sent to {to}"

# 태스크 함수 정의
def user_task_function(case: Case) -> dict:
    agent = Agent(
        trace_attributes={
            "gen_ai.conversation.id": case.session_id,
            "session.id": case.session_id
        },
        tools=[search_database, send_email],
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
        name="search-query",
        input="Find information about Python programming",
        metadata={"category": "search", "expected_tool": "search_database"}
    ),
    Case[str, str](
        name="email-request",
        input="Send an email to john@example.com about the meeting",
        metadata={"category": "email", "expected_tool": "send_email"}
    ),
]

# 평가자 생성
evaluator = ToolSelectionAccuracyEvaluator()

# 평가 실행
experiment = Experiment[str, str](cases=test_cases, evaluators=[evaluator])

async def main():
    report = await experiment.run_evaluations_async(user_task_function)
    report.run_display()

asyncio.run(main())
```

## 평가 결과

`ToolSelectionAccuracyEvaluator`는 도구 호출마다 하나씩, `EvaluationOutput` 객체 **리스트**를 반환한다. 각 객체의 필드는 다음과 같다.

| 필드 | 값 |
|---|---|
| `score` | `1.0` (Yes) 또는 `0.0` (No) |
| `test_pass` | 점수가 1.0이면 `True`, 아니면 `False` |
| `reason` | 평가 근거를 단계별로 설명한 내용 |
| `label` | "Yes" 또는 "No" |

## 무엇을 평가하나

평가자는 다음을 살펴본다.

1. **사용 가능한 도구**: 에이전트가 쓸 수 있었던 모든 도구
2. **이전 대화 기록**: 그 시점까지의 모든 메시지와 도구 실행
3. **대상 도구 호출**: 평가 대상인 특정 도구 호출
   - 도구 이름
   - 도구 인자
   - 호출 시점

심판은 맥락을 고려할 때 도구 선택이 적절했는지, 그리고 호출 시점이 올바랐는지 판단한다.

## 모범 사례

1. **텔레메트리를 제대로 설정한다**: 이 평가자는 OpenTelemetry로 수집한 궤적 정보가 필요하다.
2. **도구 설명을 명확히 쓴다**: 도구 이름과 문서(docstring)를 명확하고 서술적으로 작성한다.
3. **여러 시나리오를 테스트한다**: 도구 선택이 뻔한 케이스와 모호한 케이스를 모두 넣는다.
4. **파라미터 평가자와 함께 쓴다**: `ToolParameterAccuracyEvaluator`와 같이 쓰면 도구 사용을 빠짐없이 평가할 수 있다.
5. **추론 내용을 검토한다**: 선택 판단을 이해하려면 항상 `reason`을 읽어 본다.

## 자주 쓰는 패턴

| 패턴 | 설명 |
|---|---|
| 패턴 1: 도구 선택 검증 | 여러 선택지 중 가장 적절한 도구를 고르는지 확인한다. |
| 패턴 2: 너무 이른 도구 호출 탐지 | 필요한 정보를 모으기 전에 도구를 호출하는 경우를 찾는다. |
| 패턴 3: 빠진 도구 호출 식별 | 도구를 썼어야 하는데 쓰지 않은 경우를 찾는다. |

## 자주 겪는 문제와 해결책

| 문제 | 증상 | 해결책 |
|---|---|---|
| 1. 평가 결과가 없음 | 빈 리스트나 결과 없음을 반환한다. | 궤적이 제대로 수집되었고 도구 호출이 들어 있는지 확인한다. |
| 2. 모호한 도구 선택 | 한 작업에 여러 도구가 모두 적절할 수 있다. | 도구 설명과 시스템 프롬프트를 다듬어 각 도구의 목적을 분명히 한다. |
| 3. 맥락에 따른 선택 | 도구 선택의 적절성이 대화 기록에 따라 달라진다. | 트레이스에 대화 기록 전체가 담기도록 한다. |

## 관련 평가자

- [**ToolParameterAccuracyEvaluator**](tool_parameter_evaluator.md): 도구 파라미터가 올바른지 평가
- [**TrajectoryEvaluator**](trajectory_evaluator.md): 도구 호출의 전체 순서를 평가
- [**OutputEvaluator**](output_evaluator.md): 최종 출력의 품질을 평가
- [**GoalSuccessRateEvaluator**](goal_success_rate_evaluator.md): 전체 목표 달성 여부를 평가

## 핵심 정리

- `ToolSelectionAccuracyEvaluator`는 각 도구 호출이 그 시점의 맥락에서 정당했는지(알맞은 도구, 알맞은 시점)를 Yes/No로 판정한다.
- 도구 레벨 평가자라서 도구 호출 수만큼 `EvaluationOutput` 리스트를 반환한다.
- 불필요한 호출, 너무 이른 호출, 빠진 호출을 찾는 데 쓴다.
- 궤적이 필요하므로 텔레메트리와 세션 ID 트레이스 속성 설정이 필수다.
- 파라미터 정확성은 `ToolParameterAccuracyEvaluator`가 따로 보므로 둘을 함께 쓴다.
