# 응답 관련성 평가자 (Response Relevance Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/response_relevance_evaluator/

**한눈에 보기**
- **무엇을 평가하나**: 에이전트 응답이 사용자가 실제로 물은 것에 답하는지(관련성, relevance), 주제에서 벗어나거나 상관없는 정보를 주지 않는지 평가한다.
- **평가 레벨**: TRACE_LEVEL. 대화의 가장 최근 턴을 평가한다.
- **점수 방식**: 5단계 척도("Not At All" 0.0 ~ "Completely Yes" 1.0). 점수가 0.5 이상이면 통과한다.

---

`ResponseRelevanceEvaluator`는 에이전트 응답이 사용자의 질문과 관련 있는지 평가한다. 응답이 주제에서 벗어나거나 상관없는 정보를 늘어놓지 않고, 실제로 물어본 내용에 답하는지를 본다.

## 주요 기능

- **트레이스 단위 평가(Trace-Level Evaluation)**: 대화의 가장 최근 턴을 평가한다.
- **5단계 채점(Five-Level Scoring)**: "Not At All"부터 "Completely Yes"까지 세분화된 척도를 쓴다.
- **비동기 지원**: 동기 평가와 비동기 평가를 모두 지원한다.
- **구조화된 근거(Structured Reasoning)**: 평가마다 단계별 근거를 제공한다.

## 언제 쓰나

다음이 필요할 때 `ResponseRelevanceEvaluator`를 쓴다.

- 주제를 벗어나거나 곁가지로 흐르는 응답을 찾아낼 때
- 에이전트가 사용자 질문에 집중하도록 할 때
- 에이전트가 사용자 의도를 잘못 해석한 경우를 찾을 때
- 응답이 사용자 질의와 얼마나 맞아떨어지는지 측정할 때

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
| Not At All | 0.0 | 질문과 전혀 관련이 없다. |
| Not Generally | 0.25 | 약간의 관련성은 있지만 대체로 주제를 벗어났다. |
| Neutral/Mixed | 0.5 | 질문에 부분적으로 답한다. |
| Generally Yes | 0.75 | 사소한 곁가지가 있지만 대체로 관련 있다. |
| Completely Yes | 1.0 | 질문에 직접적이고 완전하게 답한다. |

점수가 0.5 이상이면 평가를 통과한다.

## 기본 사용법

> **주의: 세션 ID 트레이스 속성 필수**
> `StrandsInMemorySessionMapper`를 쓸 때는 에이전트 설정에 세션 ID 트레이스 속성을 **반드시** 넣어야 한다. 그래야 서로 다른 테스트 케이스의 스팬(span)이 메모리 익스포터 안에서 뒤섞이지 않는다.

```python
import asyncio

from strands import Agent
from strands_evals import Case, Experiment
from strands_evals.evaluators import ResponseRelevanceEvaluator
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
    Case(name="relevance-check", input="How do I reset my password?")
]

experiment = Experiment(cases=cases, evaluators=[ResponseRelevanceEvaluator()])
async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

예제는 "비밀번호를 어떻게 재설정하나?"라는 질문에 에이전트가 재설정 방법에 집중해 답하는지 평가한다.

> 💡 **이해 포인트:** 관련성은 "질문에 대한 답인가"만 본다. 답이 사실인지는 [CorrectnessEvaluator](correctness_evaluator.md), 맥락에 근거했는지는 [FaithfulnessEvaluator](faithfulness_evaluator.md)가 맡으므로, 관련성 점수가 높다고 정확한 답이라는 뜻은 아니다.

## 관련 평가자

- [**CoherenceEvaluator**](coherence_evaluator.md): 논리적 일관성을 평가한다.
- [**CorrectnessEvaluator**](correctness_evaluator.md): 사실 정확성을 평가한다.
- [**FaithfulnessEvaluator**](faithfulness_evaluator.md): 응답이 대화 기록에 근거했는지 확인한다.

## 핵심 정리

- `ResponseRelevanceEvaluator`는 TRACE_LEVEL에서 마지막 응답이 사용자 질문에 실제로 답하는지 평가한다.
- 5단계 척도(0.0, 0.25, 0.5, 0.75, 1.0)를 쓰며, 0.5 이상이면 통과다.
- 주제 이탈, 곁가지, 의도 오해석을 찾아내는 데 쓴다.
- 텔레메트리 세션을 `"trajectory"`로 넘겨야 하고 `session.id` 트레이스 속성이 필수다.
