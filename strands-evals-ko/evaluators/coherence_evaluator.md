# 일관성 평가자 (Coherence Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/coherence_evaluator/

**한눈에 보기**
- **무엇을 평가하나**: 에이전트 응답이 논리적으로 앞뒤가 맞는지(coherence), 자연스럽게 흘러가는지, 생각을 잘 정리해 제시하는지 평가한다.
- **평가 레벨**: TRACE_LEVEL. 대화의 가장 최근 턴을 평가한다.
- **점수 방식**: LLM 심판의 5단계 루브릭("Not At All" 0.0 ~ "Completely Yes" 1.0). 점수가 0.5 이상이면 통과한다.

---

`CoherenceEvaluator`는 에이전트 응답이 논리적 일관성을 유지하는지, 자연스럽게 이어지는지, 생각을 잘 정리된 방식으로 제시하는지 평가한다. 5단계 채점 루브릭을 갖춘 LLM 심판(LLM-as-judge) 방식을 쓴다.

## 주요 기능

- **트레이스 단위 평가(Trace-Level Evaluation)**: 대화의 가장 최근 턴을 평가한다.
- **5단계 채점(Five-Level Scoring)**: "Not At All"부터 "Completely Yes"까지 세분화된 척도를 쓴다.
- **맥락 인식(Context-Aware)**: 일관성을 평가할 때 대화 기록을 고려한다.
- **구조화된 근거(Structured Reasoning)**: 평가마다 단계별 근거를 제공한다.

## 언제 쓰나

다음이 필요할 때 `CoherenceEvaluator`를 쓴다.

- 에이전트 응답의 논리적 일관성을 평가할 때
- 모순이나 추론의 빈틈을 찾아낼 때
- 응답이 자연스럽게 흘러가는지 평가할 때
- 여러 단계 추론의 품질을 측정할 때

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
| Not At All | 0.0 | 응답이 완전히 일관성이 없거나 모순된다. |
| Not Generally | 0.25 | 논리적 빈틈이나 불일치가 상당하다. |
| Neutral/Mixed | 0.5 | 일관된 부분과 일관되지 않은 부분이 섞여 있다. |
| Generally Yes | 0.75 | 사소한 추론 문제가 있지만 대체로 일관된다. |
| Completely Yes | 1.0 | 완전히 일관되고 논리적으로 모순이 없다. |

점수가 0.5 이상이면 평가를 통과한다.

## 기본 사용법

> **주의: 세션 ID 트레이스 속성 필수**
> `StrandsInMemorySessionMapper`를 쓸 때는 에이전트 설정에 세션 ID 트레이스 속성을 **반드시** 넣어야 한다. 그래야 서로 다른 테스트 케이스의 스팬(span)이 메모리 익스포터 안에서 뒤섞이지 않는다.

```python
import asyncio

from strands import Agent
from strands_evals import Case, Experiment
from strands_evals.evaluators import CoherenceEvaluator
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
    Case(name="reasoning", input="Explain why the sky is blue in simple terms.")
]

experiment = Experiment(cases=cases, evaluators=[CoherenceEvaluator()])
async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

예제는 "하늘이 왜 파란지 쉽게 설명해 달라"는 추론형 질문으로, 설명이 논리적으로 이어지는지 평가한다. 태스크 함수는 텔레메트리 스팬을 세션으로 매핑해 `"trajectory"` 키로 돌려준다.

> 💡 **이해 포인트:** 일관성은 내용이 사실인지(정확성)나 질문에 맞는지(관련성)와는 별개다. 응답 안에서 앞의 주장과 뒤의 주장이 충돌하지 않는지, 추론 단계가 건너뛰지 않고 이어지는지를 본다.

## 관련 평가자

- [**ConcisenessEvaluator**](conciseness_evaluator.md): 응답의 간결함을 평가한다.
- [**ResponseRelevanceEvaluator**](response_relevance_evaluator.md): 사용자 질문과의 관련성을 평가한다.
- [**HelpfulnessEvaluator**](helpfulness_evaluator.md): 사용자 관점의 유용성을 평가한다.

## 핵심 정리

- `CoherenceEvaluator`는 TRACE_LEVEL에서 마지막 응답의 논리적 일관성, 흐름, 구성을 평가한다.
- 5단계 척도(0.0, 0.25, 0.5, 0.75, 1.0)를 쓰며, 0.5 이상이면 통과다.
- 파라미터는 모두 선택이며(`model`, `system_prompt`, `include_inputs`, `version`), 기본값만으로 `CoherenceEvaluator()`처럼 바로 쓸 수 있다.
- 텔레메트리 세션을 `"trajectory"`로 넘겨야 하고 `session.id` 트레이스 속성이 필수다.
