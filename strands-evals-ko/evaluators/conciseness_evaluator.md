# 간결성 평가자 (Conciseness Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/conciseness_evaluator/

**한눈에 보기**
- **무엇을 평가하나**: 에이전트 응답이 불필요하게 장황하지 않고 정보를 효율적으로 전달하는지(conciseness) 평가한다.
- **평가 레벨**: TRACE_LEVEL. 대화의 가장 최근 턴을 평가한다.
- **점수 방식**: 3단계 루브릭(Not Concise 0.0 / Partially Concise 0.5 / Perfectly Concise 1.0). 점수가 0.5 이상이면 통과한다.

---

`ConcisenessEvaluator`는 에이전트 응답이 얼마나 간결한지 평가한다. 응답이 불필요한 장황함 없이 정보를 효율적으로 전달하는지를 3단계 채점 루브릭으로 판단한다.

## 주요 기능

- **트레이스 단위 평가(Trace-Level Evaluation)**: 대화의 가장 최근 턴을 평가한다.
- **3단계 채점(Three-Level Scoring)**: Not Concise, Partially Concise, Perfectly Concise의 단순한 척도를 쓴다.
- **비동기 지원**: 동기 평가와 비동기 평가를 모두 지원한다.
- **구조화된 근거(Structured Reasoning)**: 평가마다 단계별 근거를 제공한다.

## 언제 쓰나

다음이 필요할 때 `ConcisenessEvaluator`를 쓴다.

- 에이전트가 쓸데없이 장황한 응답을 만들지 않도록 할 때
- 사용자 경험을 위해 응답 길이를 최적화할 때
- 에이전트 출력에서 군더더기나 채우기용 내용(filler)을 찾아낼 때
- 에이전트 설정별 장황함 정도를 비교할 때

## 평가 레벨

이 평가자는 **TRACE_LEVEL**에서 동작하며, 대화의 가장 최근 턴을 평가한다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|----------|-----------|------|--------|------|
| `model` | 선택 | `Union[Model, str, None]` | `None` (기본 Bedrock 모델 사용) | 심판으로 쓸 모델 |
| `system_prompt` | 선택 | `str \| None` | `None` (내장 템플릿 사용) | 심판 모델용 커스텀 시스템 프롬프트 |
| `include_inputs` | 선택 | `bool` | `True` | 입력 프롬프트를 평가 컨텍스트에 포함할지 여부 |
| `version` | 선택 | `str` | `"v0"` | 프롬프트 템플릿 버전 |

## 채점 체계

| 등급 | 점수 | 설명 |
|------|------|------|
| Not Concise | 0.0 | 지나치게 장황하거나 군더더기가 많다. |
| Partially Concise | 0.5 | 더 짧을 수 있지만 심하게 장황하지는 않다. |
| Perfectly Concise | 1.0 | 정보를 효율적으로 전달한다. |

점수가 0.5 이상이면 평가를 통과한다.

## 기본 사용법

> **주의: 세션 ID 트레이스 속성 필수**
> `StrandsInMemorySessionMapper`를 쓸 때는 에이전트 설정에 세션 ID 트레이스 속성을 **반드시** 넣어야 한다. 그래야 서로 다른 테스트 케이스의 스팬(span)이 메모리 익스포터 안에서 뒤섞이지 않는다.

```python
import asyncio

from strands import Agent
from strands_evals import Case, Experiment
from strands_evals.evaluators import ConcisenessEvaluator
from strands_evals.mappers import StrandsInMemorySessionMapper
from strands_evals.telemetry import StrandsEvalsTelemetry

telemetry = StrandsEvalsTelemetry().setup_in_memory_exporter()

def task_function(case: Case) -> dict:
    agent = Agent(
        trace_attributes={"session.id": case.session_id},
        callback_handler=None
    )
    response = agent(case.input)
    spans = telemetry.in_memory_exporter.get_finished_spans()
    mapper = StrandsInMemorySessionMapper()
    session = mapper.map_to_session(spans, session_id=case.session_id)
    return {"output": str(response), "trajectory": session}

cases = [
    Case(name="brief-answer", input="What is 2 + 2?")
]

experiment = Experiment(cases=cases, evaluators=[ConcisenessEvaluator()])
async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

예제는 "2 + 2는?"처럼 짧은 답이 기대되는 질문으로, 에이전트가 군더더기 없이 답하는지 평가한다.

> 💡 **이해 포인트:** 간결성은 "짧을수록 좋다"가 아니라 "전달해야 할 정보에 비해 불필요한 말이 없는가"를 본다. 그래서 유용성 평가자에서 높은 점수를 받는 자세한 응답과는 서로 긴장 관계가 될 수 있으므로, 두 평가자를 함께 써서 균형을 확인하는 것이 좋다.

## 관련 평가자

- [**CoherenceEvaluator**](coherence_evaluator.md): 논리적 일관성을 평가한다.
- [**ResponseRelevanceEvaluator**](response_relevance_evaluator.md): 사용자 질문과의 관련성을 평가한다.
- [**HelpfulnessEvaluator**](helpfulness_evaluator.md): 사용자 관점의 유용성을 평가한다.

## 핵심 정리

- `ConcisenessEvaluator`는 TRACE_LEVEL에서 마지막 응답이 불필요하게 장황하지 않은지 평가한다.
- 3단계 척도(Not Concise 0.0, Partially Concise 0.5, Perfectly Concise 1.0)를 쓰며, 0.5 이상이면 통과다.
- 파라미터는 모두 선택이며 `ConcisenessEvaluator()`처럼 기본값으로 바로 쓸 수 있다.
- 텔레메트리 세션을 `"trajectory"`로 넘겨야 하고 `session.id` 트레이스 속성이 필수다.
