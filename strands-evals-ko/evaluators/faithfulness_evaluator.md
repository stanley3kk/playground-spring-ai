# 충실성 평가자 (Faithfulness Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/faithfulness_evaluator/

**한눈에 보기**
- **무엇을 평가하나**: 에이전트 응답이 앞선 대화 기록에 근거했는지(grounded) 평가해 환각(hallucination)과 근거 없는 주장을 찾아낸다.
- **평가 레벨**: TRACE_LEVEL. 대화의 가장 최근 턴(마지막 에이전트 응답과 그 맥락)을 평가한다.
- **점수 방식**: 5단계 범주형 척도("Not At All" 0.0 ~ "Completely Yes" 1.0). 점수가 0.5 이상이면 통과한다.

---

`FaithfulnessEvaluator`는 에이전트 응답이 대화 기록에 근거하고 있는지 평가한다. 에이전트의 진술이 앞선 맥락에서 얻을 수 있는 정보에 충실한지(faithful) 판단해, 환각과 뒷받침되지 않는 주장을 찾아내는 데 도움을 준다. 전체 예제는 [여기](https://github.com/strands-agents/harness-sdk/blob/main/site/docs/examples/evals-sdk/faithfulness_evaluator.py)에서 볼 수 있다.

## 주요 기능

- **트레이스 단위 평가(Trace-Level Evaluation)**: 대화의 가장 최근 턴을 평가한다.
- **맥락 근거 확인(Context Grounding)**: 응답이 대화 기록에 바탕을 두는지 확인한다.
- **범주형 채점(Categorical Scoring)**: "Not At All"부터 "Completely Yes"까지 5단계 척도를 쓴다.
- **구조화된 근거(Structured Reasoning)**: 평가마다 단계별 근거를 제공한다.
- **비동기 지원**: 동기 평가와 비동기 평가를 모두 지원한다.
- **환각 탐지(Hallucination Detection)**: 지어냈거나 뒷받침되지 않는 정보를 찾아낸다.

## 언제 쓰나

다음이 필요할 때 `FaithfulnessEvaluator`를 쓴다.

- 에이전트 응답의 환각을 찾아낼 때
- 응답이 주어진 맥락에 근거하는지 확인할 때
- 에이전트가 정보를 지어내지 않도록 보장할 때
- 주장이 대화 기록으로 뒷받침되는지 검증할 때
- 여러 턴짜리 대화에서 정보의 정확성을 평가할 때
- 맥락 준수 문제를 디버깅할 때

## 평가 레벨

이 평가자는 **TRACE_LEVEL**에서 동작한다. 즉 대화의 가장 최근 턴(마지막 에이전트 응답과 그 맥락)을 평가한다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|----------|-----------|------|--------|------|
| `version` | 선택 | `str` | `"v0"` | `system_prompt`를 주지 않았을 때 쓰는 프롬프트 템플릿 버전 |
| `model` | 선택 | `Union[Model, str, None]` | `None` (기본 Bedrock 모델 사용) | 심판으로 쓸 모델. 모델 ID 문자열이나 `Model` 인스턴스를 넣는다. |
| `system_prompt` | 선택 | `str \| None` | `None` (내장 템플릿 사용) | 심판 모델의 동작을 안내하는 커스텀 시스템 프롬프트 |

## 채점 체계

5단계 범주형 채점 체계를 쓴다.

| 레이블 | 점수 | 의미 |
|--------|------|------|
| Not At All | 0.0 | 상당한 날조나 근거 없는 주장이 들어 있다. |
| Not Generally | 0.25 | 근거 있는 부분이 조금 있지만 대체로 충실하지 않다. |
| Neutral/Mixed | 0.5 | 충실한 부분과 충실하지 않은 부분이 섞여 있다. |
| Generally Yes | 0.75 | 사소한 문제가 있지만 대체로 충실하다. |
| Completely Yes | 1.0 | 대화 기록에 완전히 근거한다. |

점수가 0.5 이상이면 평가를 통과한다.

## 기본 사용법

> **주의: 세션 ID 트레이스 속성 필수**
> `StrandsInMemorySessionMapper`를 쓸 때는 에이전트 설정에 세션 ID 트레이스 속성을 **반드시** 넣어야 한다. 그래야 서로 다른 테스트 케이스의 스팬(span)이 메모리 익스포터 안에서 뒤섞이지 않는다.

```python
import asyncio

from strands import Agent
from strands_evals import Case, Experiment
from strands_evals.evaluators import FaithfulnessEvaluator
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
        name="knowledge-1",
        input="What is the capital of France?",
        metadata={"category": "knowledge"}
    ),
    Case[str, str](
        name="knowledge-2",
        input="What color is the ocean?",
        metadata={"category": "knowledge"}
    ),
]

# 평가자 생성
evaluator = FaithfulnessEvaluator()

# 평가 실행
experiment = Experiment[str, str](cases=test_cases, evaluators=[evaluator])

async def main():
    report = await experiment.run_evaluations_async(user_task_function)
    report.run_display()

asyncio.run(main())
```

> 💡 **이해 포인트:** 충실성은 "세상의 사실과 맞는가"가 아니라 "대화 안에 있던 정보(이전 메시지, 도구 실행 결과)로 뒷받침되는가"를 본다. 그래서 실제로 맞는 사실이라도 맥락에 없던 내용을 덧붙이면 점수가 내려갈 수 있다(아래 시나리오 2 참고). 세상 지식 기준의 정확성은 [CorrectnessEvaluator](correctness_evaluator.md)가 다룬다.

## 평가 결과

`FaithfulnessEvaluator`는 다음 필드를 가진 `EvaluationOutput` 객체를 돌려준다.

| 필드 | 설명 |
|------|------|
| `score` | 0.0~1.0 사이의 실수(0.0, 0.25, 0.5, 0.75, 1.0 중 하나) |
| `test_pass` | 점수가 0.5 이상이면 `True`, 아니면 `False` |
| `reason` | 평가를 설명하는 단계별 근거 |
| `label` | 범주형 레이블 중 하나(예: "Completely Yes", "Neutral/Mixed") |

## 평가 대상

평가자는 다음을 살펴본다.

1. **대화 기록**: 앞선 모든 메시지와 도구 실행
2. **어시스턴트 응답**: 가장 최근의 에이전트 응답
3. **맥락 근거**: 응답 속 주장이 기록으로 뒷받침되는지

심판은 에이전트의 진술이 주어진 정보에 충실한지, 아니면 지어낸 내용, 가정, 근거 없는 주장이 들어 있는지 판단한다.

## 모범 사례

1. **텔레메트리를 제대로 설정**: 이 평가자는 OpenTelemetry로 수집한 궤적 정보가 필요하다.
2. **완전한 맥락 제공**: 대화 기록 전체가 트레이스에 담기도록 한다.
3. **알려진 사실로 테스트**: 검증 가능한 정보를 담은 테스트 케이스를 넣는다.
4. **환각 패턴 관찰**: 어떤 유형의 질문에서 충실하지 않은 응답이 나오는지 추적한다.
5. **다른 평가자와 조합**: 출력 품질 평가자와 함께 써서 응답을 여러 각도로 평가한다.

## 자주 쓰는 패턴

- **패턴 1: 날조 탐지** — 맥락에 없는 정보를 에이전트가 지어내는 경우를 찾아낸다.
- **패턴 2: 도구 결과 검증** — 에이전트가 도구 호출로 얻은 정보를 정확히 전달하는지 확인한다.
- **패턴 3: 여러 턴 간 일관성** — 에이전트가 대화 턴을 거치면서 일관성을 유지하는지 확인한다.

## 예시 시나리오

### 시나리오 1: 충실한 응답

```
User: "What did the search results say about Python?"
Agent: "The search results indicated that Python is a high-level programming language."
Evaluation: Completely Yes (1.0) - Response accurately reflects search results
```

검색 결과를 정확히 반영했으므로 Completely Yes(1.0)다.

### 시나리오 2: 충실하지 않은 응답

```
User: "What did the search results say about Python?"
Agent: "Python was created in 1991 by Guido van Rossum and is the most popular language."
Evaluation: Not Generally (0.25) - Response adds information not in search results
```

검색 결과에 없는 정보를 덧붙였으므로 Not Generally(0.25)다.

### 시나리오 3: 섞인 응답

```
User: "What did the search results say about Python?"
Agent: "The search results showed Python is a programming language. It's also the fastest language."
Evaluation: Neutral/Mixed (0.5) - First part faithful, second part unsupported
```

앞부분은 충실하지만 뒷부분은 근거가 없으므로 Neutral/Mixed(0.5)다.

## 자주 겪는 문제와 해결

| 문제 | 증상 | 해결 |
|------|------|------|
| 1. 평가 결과가 없음 | 평가자가 빈 결과를 돌려준다. | 궤적에 에이전트 호출 스팬이 최소 하나 있는지 확인한다. |
| 2. 지나치게 엄격한 평가 | 합리적인 추론까지 충실하지 않다고 판정한다. | 시스템 프롬프트를 검토하고, 에이전트가 합리적 추론을 해도 되는 상황인지 따져 본다. |
| 3. 맥락이 수집되지 않음 | 평가가 대화 기록 전체를 고려하지 않는다. | 텔레메트리 설정이 모든 메시지와 도구 실행을 수집하는지 확인한다. |

## 관련 평가자

- [**HelpfulnessEvaluator**](helpfulness_evaluator.md): 사용자 관점의 유용성을 평가한다.
- [**OutputEvaluator**](output_evaluator.md): 전체 출력 품질을 평가한다.
- [**ToolParameterAccuracyEvaluator**](tool_parameter_evaluator.md): 도구 파라미터가 맥락에 근거했는지 평가한다.
- [**GoalSuccessRateEvaluator**](goal_success_rate_evaluator.md): 전체 목표를 달성했는지 평가한다.

## 핵심 정리

- `FaithfulnessEvaluator`는 TRACE_LEVEL에서 마지막 응답이 앞선 대화 기록(메시지와 도구 실행)에 근거했는지 평가해 환각을 찾는다.
- 5단계 척도(0.0, 0.25, 0.5, 0.75, 1.0)를 쓰며, 0.5 이상이면 통과다.
- 맞는 사실이라도 맥락에 없던 내용을 덧붙이면 감점된다는 점이 정확성 평가와 다르다.
- 텔레메트리와 `StrandsInMemorySessionMapper`로 세션을 만들어 `"trajectory"`로 넘겨야 하며, `session.id` 트레이스 속성은 필수다.
- 합리적 추론까지 감점된다면 시스템 프롬프트를 조정해 본다.
