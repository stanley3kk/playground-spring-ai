# 멀티모달 종합 품질 평가자 (Multimodal Overall Quality Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/multimodal_overall_quality_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 이미지 작업에 대한 에이전트 응답의 종합 품질을 시각적 정확성, 지시 준수, 완전성, 일관성/유용성 네 가지 차원으로 평가한다.
- **평가 레벨**: `OUTPUT_LEVEL` — 케이스마다 응답 하나를 채점한다.
- **점수 방식**: Likert-5 척도(`0.0`, `0.25`, `0.5`, `0.75`, `1.0`) 단일 점수. 보통 `>= 0.75`이면 통과다.
- **기본 루브릭**: `OVERALL_QUALITY_RUBRIC_V0`

`MultimodalOverallQualityEvaluator`는 에이전트 응답의 전반적인 품질을 네 가지 차원, 즉 시각적 정확성(Visual Accuracy), 지시 준수(Instruction Adherence), 완전성(Completeness), 일관성/유용성(Coherence/Helpfulness)에 걸쳐 평가하고 Likert-5 점수 하나로 낸다.

> 💡 **이해 포인트:** 이 평가자는 [`MultimodalOutputEvaluator`](multimodal_output_evaluator.md)의 하위 클래스로, `rubric` 기본값이 `OVERALL_QUALITY_RUBRIC_V0`로 정해져 있을 뿐 나머지 동작(데이터 기반 분기, `MultimodalInput`, `ImageData` 처리 등)은 부모 클래스와 같다.

## 주요 기능

- **출력 레벨 평가**: 케이스마다 에이전트 응답 하나를 채점한다.
- **Likert-5 채점**: 점수는 `0.0`, `0.25`, `0.5`, `0.75`, `1.0` 중 하나다.
- **자동 참조 비교**: 케이스에 `expected_output`이 있으면 루브릭 뒤에 참조 접미사를 붙인다.
- **4차원 루브릭**: 시각적 정확성, 지시 준수, 완전성, 일관성을 한꺼번에 평가한다.

## 언제 사용하나

- 이미지-텍스트 응답에 대해 해석하기 쉬운 품질 점수 하나가 필요할 때
- 모델이나 프롬프트 버전에 따른 전반적 품질 추이를 추적할 때
- 이진 판정으로는 너무 거친, 열린 형태의 멀티모달 응답을 채점할 때

## 평가 레벨

이 평가자는 **OUTPUT_LEVEL**에서 동작하며, 케이스마다 에이전트 응답 하나를 채점한다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|---|---|---|---|---|
| `rubric` | 선택 | `str \| None` | `OVERALL_QUALITY_RUBRIC_V0` | 사용자 정의 루브릭. 비워 두면 기본 루브릭을 쓴다. |
| `model` | 선택 | `Model \| str \| None` | `None` (기본 Bedrock 모델 사용) | 멀티모달 심판 모델. |
| `include_inputs` | 선택 | `bool` | `True` | 평가 프롬프트에 사용자 지시를 포함할지 여부. |
| `system_prompt` | 선택 | `str \| None` | `None` (내장 `MLLM_JUDGE_SYSTEM_PROMPT` 사용) | 심판 시스템 프롬프트. |
| `reference_suffix` | 선택 | `str \| None` | 종합 품질 전용 접미사(문자 그대로 일치가 아니라 사실 내용을 기준으로 채점) | 내장 기본값보다 엄격하거나 느슨한 참조 처리가 필요할 때만 바꾼다. |
| `uses_environment_state` | 선택 | `bool` | `False` | 평가 프롬프트에 환경 상태를 포함할지 여부. 켜면 출력과 함께 에이전트의 부수 효과도 평가할 수 있다. |

## 점수 체계

| 점수 | 레이블 | 의미 |
|-------|-------|---------|
| 1.0 | Excellent | 정확하고 완전하며 지시에 직접 답한다 |
| 0.75 | Good | 대체로 정확하지만 사소한 부정확함이 있다 |
| 0.5 | Average | 부분적으로 맞지만 중요한 세부 사항을 놓치거나 사소한 오류가 있다 |
| 0.25 | Poor | 여러 부정확함이나 상당한 누락이 있는 약한 응답이다 |
| 0.0 | Very Poor | 사실과 다르고, 주제를 벗어나며, 도움이 되지 않는다 |

보통 점수가 `>= 0.75`이면 통과로 본다.

## 기본 사용법

```python
import asyncio

from strands_evals import Case, Experiment
from strands_evals.evaluators import MultimodalOverallQualityEvaluator
from strands_evals.types import MultimodalInput
from strands_evals.types.evaluation_report import EvaluationReport


def task_function(case: Case) -> str:
    # 실제 멀티모달 에이전트 호출로 바꾼다.
    return "The chart is a bar chart of quarterly revenue for products A, B, and C."


cases = [
    Case(
        name="chart-overview",
        input=MultimodalInput(
            media="/path/to/revenue_chart.png",
            instruction="What kind of chart is shown and what does it represent?",
        ),
    ),
]

experiment = Experiment(cases=cases, evaluators=[MultimodalOverallQualityEvaluator()])

async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

## 관련 평가자

- [**MultimodalOutputEvaluator**](multimodal_output_evaluator.md): 전체 파라미터 설명이 있는 부모 클래스
- [**MultimodalCorrectnessEvaluator**](multimodal_correctness_evaluator.md): 엄격한 이진 사실 정확성
- [**MultimodalFaithfulnessEvaluator**](multimodal_faithfulness_evaluator.md): 엄격한 이진 환각 탐지
- [**MultimodalInstructionFollowingEvaluator**](multimodal_instruction_following_evaluator.md): 엄격한 이진 지시 준수

## 핵심 정리

- 시각적 정확성, 지시 준수, 완전성, 일관성을 묶어 Likert-5 점수 하나로 내는 평가자다.
- `rubric`을 비워 두면 `OVERALL_QUALITY_RUBRIC_V0`를 쓰므로 인자 없이 `MultimodalOverallQualityEvaluator()`로 바로 쓸 수 있다.
- 통과 기준은 보통 `>= 0.75`(Good 이상)다.
- 기본 `reference_suffix`는 문자 그대로 일치가 아니라 사실 내용을 기준으로 참조 답안과 비교한다.
- 이진 판정이 너무 거친 열린 응답이나 버전별 품질 추이 추적에 알맞다.
