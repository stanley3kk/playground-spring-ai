# 도구 파라미터 정확도 평가자 (Tool Parameter Accuracy Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/tool_parameter_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 도구 호출 파라미터가 앞선 대화 맥락의 정보를 충실하게 썼는지, 환각(Hallucination)이나 잘못된 추론으로 만든 값은 없는지 평가한다.
- **평가 레벨**: `TOOL_LEVEL` — 도구 호출 하나하나를 따로 평가한다.
- **점수 방식**: 이진. Yes(`1.0`) / No(`0.0`)이며 `1.0`일 때 통과다.
- **판정 방식**: LLM 심판이 각 파라미터 값을 대화 기록 속 정보로 거슬러 올라가 확인할 수 있는지 판단한다.

`ToolParameterAccuracyEvaluator`는 도구 호출 파라미터가 앞선 대화 맥락의 정보를 충실하게 사용했는지 평가하는 특화 평가자다. 도구 호출마다 개별적으로 평가해서, 파라미터가 환각이나 잘못된 추론이 아니라 실제로 주어진 정보에 근거하는지 확인한다. 전체 예제는 [GitHub](https://github.com/strands-agents/harness-sdk/blob/main/site/docs/examples/evals-sdk/tool_parameter_accuracy_evaluator.py)에서 볼 수 있다.

> 💡 **이해 포인트:** 원본 파일 이름은 `tool_parameter_evaluator`지만 클래스 이름은 `ToolParameterAccuracyEvaluator`다. 예를 들어 사용자가 "2초 쉬어"라고 했는데 에이전트가 `sleep(5)`를 호출하면, 도구 선택은 맞아도 파라미터가 맥락과 맞지 않으므로 이 평가자에서 No가 나온다.

## 주요 기능

- **도구 레벨 평가**: 도구 호출마다 독립적으로 평가한다.
- **맥락 충실성**: 파라미터가 대화 기록에서 도출되었는지 확인한다.
- **이진 채점**: 통과/실패가 명확한 Yes/No 평가.
- **구조화된 추론**: 평가마다 단계별 근거를 제시한다.
- **비동기 지원**: 동기, 비동기 평가를 모두 지원한다.
- **다중 평가 결과**: 도구 호출마다 평가 결과를 하나씩 반환한다.

## 언제 사용하나

- 도구 파라미터가 실제 대화 맥락에 근거하는지 검증할 때
- 환각되거나 지어낸 파라미터 값을 탐지할 때
- 에이전트가 주어진 정보를 넘어서 가정하지 않는지 확인할 때
- 도구 호출에 필요한 정보를 올바르게 추출하는지 검증할 때
- 잘못된 파라미터 사용 문제를 디버깅할 때
- 도구 기반 워크플로의 데이터 무결성을 보장할 때

## 평가 레벨

이 평가자는 **TOOL_LEVEL**에서 동작한다. 즉 궤적 안의 도구 호출 하나하나를 따로 평가한다. 에이전트가 도구를 3번 호출하면 평가 결과도 3개를 받는다.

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
| Yes | 1.0 | 파라미터가 맥락의 정보를 충실하게 사용한다 |
| No | 0.0 | 파라미터에 환각되었거나, 지어냈거나, 잘못 추론한 값이 있다 |

## 기본 사용법

> **주의: 세션 ID 트레이스 속성 필수**
> `StrandsInMemorySessionMapper`를 쓸 때는 에이전트 설정에 세션 ID 트레이스 속성을 **반드시** 넣어야 한다. 그래야 서로 다른 테스트 케이스의 스팬이 메모리 익스포터 안에서 섞이지 않는다.

```python
import asyncio

from strands import Agent
from strands.vended_tools import sleep
from strands_evals import Case, Experiment
from strands_evals.evaluators import ToolParameterAccuracyEvaluator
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
        tools=[sleep],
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
        name="short-pause",
        input="Pause for 2 seconds using the sleep tool.",
        metadata={"category": "timing", "difficulty": "easy"}
    ),
]

# 평가자 생성
evaluator = ToolParameterAccuracyEvaluator()

# 평가 실행
experiment = Experiment[str, str](cases=test_cases, evaluators=[evaluator])

async def main():
    report = await experiment.run_evaluations_async(user_task_function)
    report.run_display()

asyncio.run(main())
```

## 평가 결과

`ToolParameterAccuracyEvaluator`는 도구 호출마다 하나씩, `EvaluationOutput` 객체 **리스트**를 반환한다. 각 객체의 필드는 다음과 같다.

| 필드 | 값 |
|---|---|
| `score` | `1.0` (Yes) 또는 `0.0` (No) |
| `test_pass` | 점수가 1.0이면 `True`, 아니면 `False` |
| `reason` | 평가 근거를 단계별로 설명한 내용 |
| `label` | "Yes" 또는 "No" |

## 무엇을 평가하나

평가자는 다음을 살펴본다.

1. **사용 가능한 도구**: 에이전트가 쓸 수 있었던 도구
2. **이전 대화 기록**: 그 시점까지의 모든 메시지와 도구 실행
3. **대상 도구 호출**: 평가 대상인 특정 도구 호출
   - 도구 이름
   - 모든 파라미터 값

심판은 각 파라미터 값을 대화 기록 속 정보로 거슬러 올라가 확인할 수 있는지 판단한다.

## 모범 사례

1. **텔레메트리를 제대로 설정한다**: 이 평가자는 OpenTelemetry로 수집한 궤적 정보가 필요하다.
2. **경계 사례를 테스트한다**: 정보가 빠졌거나 모호한 경우처럼 파라미터 정확도를 시험하는 케이스를 넣는다.
3. **다른 평가자와 함께 쓴다**: 도구 선택 평가자, 출력 평가자와 같이 써서 선택, 파라미터, 출력 품질을 한꺼번에 다룬다.
4. **추론 내용을 검토한다**: 평가 결과의 `reason`을 항상 읽어 본다.
5. **알맞은 모델을 쓴다**: 평가에는 더 강력한 모델을 쓰는 것을 고려한다.

## 자주 겪는 문제와 해결책

| 문제 | 증상 | 해결책 |
|---|---|---|
| 1. 평가 결과가 없음 | 빈 리스트나 결과 없음을 반환한다. | 궤적이 제대로 수집되었고 도구 호출이 들어 있는지 확인한다. |
| 2. 거짓 음성(False Negative) | 올바른 파라미터를 부정확하다고 판정한다. | 대화 기록이 완전하고 맥락이 분명한지 확인한다. |
| 3. 결과가 일정하지 않음 | 같은 테스트 케이스인데 평가 결과가 달라진다. | LLM의 비결정성 때문에 예상되는 현상이다. 여러 번 실행해 결과를 집계한다. |

## 관련 평가자

- [**ToolSelectionAccuracyEvaluator**](tool_selection_evaluator.md): 올바른 도구를 선택했는지 평가
- [**TrajectoryEvaluator**](trajectory_evaluator.md): 도구 호출의 전체 순서를 평가
- [**FaithfulnessEvaluator**](faithfulness_evaluator.md): 응답이 맥락에 근거하는지 평가
- [**OutputEvaluator**](output_evaluator.md): 최종 출력의 품질을 평가

## 핵심 정리

- `ToolParameterAccuracyEvaluator`는 도구 호출 파라미터가 대화 맥락에 근거하는지, 지어낸 값은 없는지를 Yes/No로 판정한다.
- 도구 레벨 평가자라서 도구 호출마다 `EvaluationOutput`을 하나씩, 리스트로 반환한다.
- 심판은 각 파라미터 값을 대화 기록 속 정보로 추적할 수 있는지를 기준으로 본다.
- LLM 판정은 비결정적이므로, 결과가 흔들리면 여러 번 실행해 집계한다.
- 도구 "선택"은 `ToolSelectionAccuracyEvaluator`가 보므로 함께 쓰면 도구 사용 전체를 평가할 수 있다.
