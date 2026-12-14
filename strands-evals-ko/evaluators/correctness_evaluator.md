# 정확성 평가자 (Correctness Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/correctness_evaluator/

**한눈에 보기**
- **무엇을 평가하나**: 에이전트 응답이 사실에 맞는지(factually correct) 평가한다. 대화 맥락만으로 판단하는 기본 모드와, 기대 답안과 비교하는 참조 모드가 있다.
- **평가 레벨**: TRACE_LEVEL. 대화의 가장 최근 턴을 평가한다.
- **점수 방식**: 기본 모드는 3단계(1.0/0.5/0.0, 1.0일 때만 통과), 참조 모드는 이진(CORRECT 1.0 / INCORRECT 0.0). 케이스에 `expected_assertion`이 있으면 자동으로 참조 모드가 된다.

---

`CorrectnessEvaluator`는 에이전트 응답이 사실에 맞는지 평가한다. 두 가지 모드를 지원한다. 대화 맥락만 보고 정확성을 평가하는 기본 모드(basic mode)와, 응답을 기대 답안과 비교하는 참조 모드(reference mode)다.

## 주요 기능

- **이중 모드(Dual Mode)**: 기본 모드(3단계)와 참조 기반 모드(이진) 평가
- **트레이스 단위 평가**: 대화의 가장 최근 턴을 평가한다.
- **자동 모드 선택(Automatic Mode Selection)**: 케이스에 `expected_assertion`이 있으면 참조 모드로 바뀐다.
- **구조화된 근거**: 평가마다 단계별 근거를 제공한다.

## 언제 쓰나

다음이 필요할 때 `CorrectnessEvaluator`를 쓴다.

- 에이전트 응답의 사실 정확성을 검증할 때
- 에이전트 출력을 이미 알고 있는 정답과 비교할 때
- 지식 기반 Q&A 시나리오에서 정확성을 평가할 때
- 에이전트가 정확한 정보를 주는지 검증할 때

## 평가 레벨

이 평가자는 **TRACE_LEVEL**에서 동작하며, 대화의 가장 최근 턴을 평가한다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|----------|-----------|------|--------|------|
| `model` | 선택 | `Union[Model, str, None]` | `None` (기본 Bedrock 모델 사용) | 심판으로 쓸 모델 |
| `system_prompt` | 선택 | `str \| None` | `None` (기본 모드용 내장 템플릿 사용) | 기본 모드 평가에 쓸 커스텀 시스템 프롬프트 |
| `reference_system_prompt` | 선택 | `str \| None` | `None` (참조 모드용 내장 템플릿 사용) | 참조 기반 평가에 쓸 커스텀 시스템 프롬프트 |
| `version` | 선택 | `str` | `"v0"` | 프롬프트 템플릿 버전 |

> 💡 **이해 포인트:** 모드가 둘이라 시스템 프롬프트도 둘이다. 기본 모드의 심판 지시를 바꾸려면 `system_prompt`를, 참조 모드의 심판 지시를 바꾸려면 `reference_system_prompt`를 쓴다.

## 채점 체계

### 기본 모드 (참조 없음)

| 레이블 | 점수 | 의미 |
|--------|------|------|
| Perfectly Correct | 1.0 | 응답이 완전히 정확하다. |
| Partially Correct | 0.5 | 맞는 정보와 틀린 정보가 섞여 있다. |
| Incorrect | 0.0 | 응답이 사실과 다르다. |

점수가 `1.0`일 때만 통과한다.

### 참조 모드 (`expected_assertion` 사용)

| 레이블 | 점수 | 의미 |
|--------|------|------|
| CORRECT | 1.0 | 응답이 기대 답안과 일치한다. |
| INCORRECT | 0.0 | 응답이 기대 답안과 일치하지 않는다. |

## 기본 사용법

> **주의: 세션 ID 트레이스 속성 필수**
> `StrandsInMemorySessionMapper`를 쓸 때는 에이전트 설정에 세션 ID 트레이스 속성을 **반드시** 넣어야 한다. 그래야 서로 다른 테스트 케이스의 스팬(span)이 메모리 익스포터 안에서 뒤섞이지 않는다.

### 참조 없이 사용 (3단계 채점)

```python
import asyncio

from strands import Agent
from strands_evals import Case, Experiment
from strands_evals.evaluators import CorrectnessEvaluator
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
    Case(name="capital", input="What is the capital of France?")
]

experiment = Experiment(cases=cases, evaluators=[CorrectnessEvaluator()])

async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

### 참조와 함께 사용 (이진 채점)

```python
from strands_evals import Case, Experiment
from strands_evals.evaluators import CorrectnessEvaluator

# 위 기본 모드 예제에서 정의한 task_function을 그대로 쓴다.

cases = [
    Case(
        name="capital",
        input="What is the capital of France?",
        expected_assertion="The capital of France is Paris."
    )
]

experiment = Experiment(cases=cases, evaluators=[CorrectnessEvaluator()])

async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

케이스에 `expected_assertion`을 지정하면 평가자가 자동으로 참조 모드로 바뀌어 CORRECT/INCORRECT 이진 채점을 한다. 평가자 생성 코드(`CorrectnessEvaluator()`)는 두 예제에서 똑같고, 달라지는 것은 케이스뿐이다.

## 관련 평가자

- [**OutputEvaluator**](output_evaluator.md): 유연한 커스텀 루브릭 평가
- [**FaithfulnessEvaluator**](faithfulness_evaluator.md): 응답이 대화 기록에 근거했는지 확인한다.
- [**ResponseRelevanceEvaluator**](response_relevance_evaluator.md): 사용자 질문과의 관련성을 평가한다.

## 핵심 정리

- `CorrectnessEvaluator`는 TRACE_LEVEL에서 마지막 응답의 사실 정확성을 평가한다.
- 기본 모드는 Perfectly Correct(1.0) / Partially Correct(0.5) / Incorrect(0.0) 3단계이고, 1.0일 때만 통과한다.
- 케이스에 `expected_assertion`을 넣으면 자동으로 참조 모드가 되어 CORRECT(1.0) / INCORRECT(0.0)로 채점한다.
- 모드별 프롬프트는 `system_prompt`(기본 모드)와 `reference_system_prompt`(참조 모드)로 따로 바꾼다.
- 다른 TRACE_LEVEL 평가자처럼 텔레메트리 세션을 `"trajectory"`로 넘겨야 하고 `session.id` 트레이스 속성이 필수다.
