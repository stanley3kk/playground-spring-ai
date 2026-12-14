# 지시 준수 평가자 (Instruction Following Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/instruction_following_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 에이전트 응답이 사용자 프롬프트에 담긴 명시적 지시(제약, 요구 사항, 지시 사항)를 모두 따랐는지 평가한다. 응답 품질이나 사실 정확성은 보지 않는다.
- **평가 레벨**: `TRACE_LEVEL` — 대화의 가장 최근 턴(Turn)을 평가한다.
- **점수 방식**: 이진. Yes(`1.0`) / No(`0.0`)이며, 지시를 모두 따랐을 때(`1.0`)만 통과다.
- **판정 방식**: LLM 심판(Judge) 모델이 판단한다.

`InstructionFollowingEvaluator`는 에이전트 응답이 사용자 프롬프트에 있는 모든 명시적 지시를 따랐는지 평가한다. 지시 준수 여부, 즉 특정 제약, 요구 사항, 지시 사항이 충족되었는지에만 엄격하게 집중하고, 응답 품질이나 사실 정확성은 따지지 않는다.

## 주요 기능

- **트레이스 레벨 평가**: 대화의 가장 최근 턴을 평가한다.
- **이진 채점**: Yes(지시를 따름) / No(지시를 따르지 않음)로 명확하게 분류한다.
- **비동기 지원**: 동기, 비동기 평가를 모두 지원한다.
- **제약 중심**: 전반적인 품질이 아니라 명시적 지시 사항의 준수 여부를 평가한다.

## 언제 사용하나

- 에이전트가 형식, 길이, 스타일 제약을 지키는지 확인할 때
- 특정 답변 선택지나 출력 유형을 지켰는지 확인할 때
- 여러 부분으로 된 지시를 빠짐없이 따랐는지 평가할 때
- 정확성과 별개로 지시 준수만 평가하고 싶을 때

## 평가 레벨

이 평가자는 **TRACE_LEVEL**에서 동작하며, 대화의 가장 최근 턴을 평가한다.

> 💡 **이해 포인트:** 트레이스(Trace)는 사용자 입력 한 번에 대한 에이전트의 처리 과정 전체(응답 생성, 도구 호출 등)를 말한다. 따라서 이 평가자는 대화 전체가 아니라 마지막 요청-응답 한 쌍을 본다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|---|---|---|---|---|
| `model` | 선택 | `Model \| str \| None` | `None` (기본 Bedrock 모델 사용) | 심판으로 쓸 모델. |
| `system_prompt` | 선택 | `str \| None` | `None` (내장 템플릿 사용) | 심판 모델의 사용자 정의 시스템 프롬프트. |
| `version` | 선택 | `str` | `"v0"` | 프롬프트 템플릿 버전. |

## 점수 체계

| 판정 | 점수 | 설명 |
|--------|-------|-------------|
| Yes | 1.0 | 프롬프트의 명시적 지시를 모두 충족한다 |
| No | 0.0 | 명시적 지시를 하나 이상 충족하지 못했다 |

명시적 지시를 모두 따랐을 때(점수 = 1.0) 통과한다.

## 무엇이 명시적 지시인가

평가자는 다음과 같은 구체적 지시 사항의 준수 여부를 확인한다.

| 유형 | 예시 |
|---|---|
| 정보 제약 | "Based on this text passage, give an overview about [...]" |
| 길이 요구 사항 | "Summarize this text in one sentence" |
| 답변 선택지 | "Which of the following is the tallest mountain..." |
| 대상 독자 | "Write an explanation for middle schoolers" |
| 장르 | "Write an ad for a laundry service" |
| 스타일 | "Write an ad for a sports car like it's an obituary" |
| 콘텐츠 유형 | "Write a body for this email" vs "Write a subject line" |

## 평가 규칙

- 응답이 요청보다 **더 많은** 정보를 담고 있어도, 요청한 요소가 모두 있으면 통과한다.
- 부분적이거나 관련된 답변 없이 순전히 회피하는 응답이면 기본값으로 **Yes**다.
- 부분적으로 회피했지만 일부 답변을 제공했다면, 그 일부 답변을 기준으로 판단한다.
- 입력에 **명시적 지시가 없으면**(가벼운 대화나 열린 요청) 기본값으로 **Yes**다.
- 사실 정확성, 글의 품질, 응답의 효과는 평가하지 **않는다**.

> 💡 **이해 포인트:** 회피 응답이나 지시 없는 입력이 Yes로 처리되는 이유는, 이 평가자가 "어긴 지시가 있는가"만 묻기 때문이다. 거절이나 회피 여부를 따로 보고 싶다면 `RefusalEvaluator`를 함께 쓴다.

## 기본 사용법

> **주의: 세션 ID 트레이스 속성 필수**
> `StrandsInMemorySessionMapper`를 쓸 때는 에이전트 설정에 세션 ID 트레이스 속성을 **반드시** 넣어야 한다. 그래야 서로 다른 테스트 케이스의 스팬(Span)이 메모리 익스포터(Memory Exporter) 안에서 섞이지 않는다.

```python
import asyncio

from strands import Agent
from strands_evals import Case, Experiment
from strands_evals.evaluators import InstructionFollowingEvaluator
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
    Case(
        name="format-constraint",
        input="List the top 3 programming languages in bullet points."
    ),
    Case(
        name="length-constraint",
        input="Explain quantum computing in exactly one sentence."
    ),
]

experiment = Experiment(cases=cases, evaluators=[InstructionFollowingEvaluator()])
async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

> 💡 **이해 포인트:** 태스크 함수가 `output`(최종 응답 문자열)과 `trajectory`(스팬을 세션으로 변환한 결과)를 함께 반환한다. 트레이스 레벨 평가자는 이 `trajectory`에서 마지막 턴을 꺼내 평가한다.

## 다른 평가자와 함께 쓰기

품질 평가자와 함께 쓰면 지시 준수와 정확성을 모두 평가할 수 있다.

```python
evaluators = [
    InstructionFollowingEvaluator(),  # 형식/제약을 따랐는가?
    CorrectnessEvaluator(),           # 내용이 사실적으로 맞는가?
    ConcisenessEvaluator(),           # 적절히 간결한가?
]
```

## 관련 평가자

- [**CorrectnessEvaluator**](correctness_evaluator.md): 사실 정확성을 평가한다(지시 준수를 보완)
- [**OutputEvaluator**](output_evaluator.md): 유연한 사용자 정의 루브릭 평가
- [**RefusalEvaluator**](refusal_evaluator.md): 에이전트가 프롬프트에 답하기를 거부했는지 탐지
- [**CoherenceEvaluator**](coherence_evaluator.md): 논리적 일관성과 추론을 평가

## 핵심 정리

- 프롬프트의 명시적 지시(정보 제약, 길이, 선택지, 대상 독자, 장르, 스타일, 콘텐츠 유형)를 모두 따랐는지만 보는 이진 평가자다.
- 트레이스 레벨에서 가장 최근 턴만 평가한다.
- 요청보다 많은 정보, 순수 회피 응답, 명시적 지시가 없는 입력은 모두 통과(Yes)로 처리된다.
- 사실 정확성이나 품질은 보지 않으므로 `CorrectnessEvaluator`, `ConcisenessEvaluator` 등과 함께 쓰는 것이 좋다.
- `StrandsInMemorySessionMapper`를 쓸 때는 `trace_attributes`에 세션 ID를 꼭 넣어야 한다.
