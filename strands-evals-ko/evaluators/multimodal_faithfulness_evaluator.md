# 멀티모달 충실성 평가자 (Multimodal Faithfulness Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/multimodal_faithfulness_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 에이전트 응답이 이미지 내용에 근거하는지(Grounded) 확인하고, 지어낸 세부 사항, 근거 없는 가정, 외부 지식, 추측 같은 환각(Hallucination)을 잡는다.
- **평가 레벨**: `OUTPUT_LEVEL` — 케이스마다 응답 하나를 채점한다.
- **점수 방식**: 이진. 완전히 근거가 있으면 `1.0`, 환각이 하나라도 있으면 `0.0`이며 `1.0`일 때만 통과다.
- **기본 루브릭**: `FAITHFULNESS_RUBRIC_V0`

`MultimodalFaithfulnessEvaluator`는 에이전트 응답이 이미지 내용에 근거하는지 평가하고, 지어낸 세부 사항, 뒷받침되지 않는 가정, 외부 지식, 추측 같은 환각을 탐지한다.

> 💡 **이해 포인트:** [`MultimodalOutputEvaluator`](multimodal_output_evaluator.md)의 하위 클래스로, 기본 루브릭이 `FAITHFULNESS_RUBRIC_V0`다. "충실성(Faithfulness)"은 답이 맞는지가 아니라, 답의 내용이 주어진 이미지에서 확인 가능한지를 묻는다. 예를 들어 사진 속 공원을 "센트럴 파크"라고 말하면, 실제로 그곳이 맞더라도 이미지만으로 확인할 수 없다면 충실하지 않은 응답이 된다.

## 주요 기능

- **출력 레벨 평가**: 케이스마다 에이전트 응답 하나를 채점한다.
- **이진 채점**: 완전히 근거가 있으면 `1.0`, 환각이 하나라도 발견되면 `0.0`이다.
- **자동 참조 비교**: 케이스에 `expected_output`이 있으면 루브릭 뒤에 참조 접미사를 붙인다.
- **환각 탐지**: 지어낸 세부 사항, 근거 없는 가정, 추측을 잡도록 설계했다.

## 언제 사용하나

- 이미지 캡션이나 VQA 답변의 환각을 탐지할 때
- 응답이 이미지로 확인 가능한 내용만 말하는지 검증할 때
- 추론은 했지만 보이지 않는 세부 사항(감정, 화면 밖 사건, 브랜드명, 장소)을 걸러낼 때
- 정확성 검사에 근거성(Groundedness) 검사를 보완할 때

## 평가 레벨

이 평가자는 **OUTPUT_LEVEL**에서 동작하며, 케이스마다 에이전트 응답 하나를 채점한다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|---|---|---|---|---|
| `rubric` | 선택 | `str \| None` | `FAITHFULNESS_RUBRIC_V0` | 사용자 정의 루브릭. 비워 두면 기본 루브릭을 쓴다. |
| `model` | 선택 | `Model \| str \| None` | `None` (기본 Bedrock 모델 사용) | 멀티모달 심판 모델. |
| `include_inputs` | 선택 | `bool` | `True` | 평가 프롬프트에 사용자 지시를 포함할지 여부. |
| `system_prompt` | 선택 | `str \| None` | `None` (내장 `MLLM_JUDGE_SYSTEM_PROMPT` 사용) | 심판 시스템 프롬프트. |
| `reference_suffix` | 선택 | `str \| None` | `None` (내장 기본 접미사 사용) | 참조 기반 채점 시 루브릭에 붙는 텍스트. |
| `uses_environment_state` | 선택 | `bool` | `False` | 평가 프롬프트에 환경 상태를 포함할지 여부. 켜면 출력과 함께 에이전트의 부수 효과도 평가할 수 있다. |

## 점수 체계

| 점수 | 레이블 | 의미 |
|-------|-------|---------|
| 1.0 | Faithful | 이미지로 확인 가능한 정보만 담고 있다 |
| 0.0 | Unfaithful | 환각이 하나 이상 있다 |

점수가 `1.0`일 때만 통과다.

## 기본 사용법

```python
import asyncio

from strands_evals import Case, Experiment
from strands_evals.evaluators import MultimodalFaithfulnessEvaluator
from strands_evals.types import MultimodalInput
from strands_evals.types.evaluation_report import EvaluationReport


def task_function(case: Case) -> str:
    # 실제 멀티모달 에이전트 호출로 바꾼다.
    return "A family is having a picnic in Central Park."


cases = [
    Case(
        name="park-scene",
        input=MultimodalInput(
            media="/path/to/picnic.jpg",
            instruction="Describe what is happening in the image.",
        ),
    ),
]

experiment = Experiment(cases=cases, evaluators=[MultimodalFaithfulnessEvaluator()])

async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

## 다른 평가자와 함께 쓰기

정확성 평가자와 함께 쓰면 "틀린 것"과 "근거 없는 것"을 구분할 수 있다. `Experiment.run_evaluations`는 모든 평가자의 결과를 하나로 합친 보고서를 반환하고, `report.cases`의 각 행에는 그 결과를 만든 평가자 이름이 담긴 `evaluator` 키가 있다.

```python
from strands_evals import Experiment
from strands_evals.evaluators import (
    MultimodalCorrectnessEvaluator,
    MultimodalFaithfulnessEvaluator,
)
from strands_evals.types.evaluation_report import EvaluationReport

evaluators = [
    MultimodalCorrectnessEvaluator(),   # 주장이 사실적으로 맞는가?
    MultimodalFaithfulnessEvaluator(),  # 이미지가 그 주장을 뒷받침하는가?
]

experiment = Experiment(cases=cases, evaluators=evaluators)

async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

## 관련 평가자

- [**MultimodalOutputEvaluator**](multimodal_output_evaluator.md): 전체 파라미터 설명이 있는 부모 클래스
- [**MultimodalCorrectnessEvaluator**](multimodal_correctness_evaluator.md): 엄격한 사실 정확성
- [**FaithfulnessEvaluator**](faithfulness_evaluator.md): 대화 기록에 근거했는지 보는 텍스트 전용 대응 평가자

## 핵심 정리

- 응답이 이미지로 확인 가능한 내용만 담고 있는지 보는 엄격한 이진 환각 탐지기다.
- 감정, 화면 밖 사건, 브랜드명, 장소처럼 보이지 않는데 추론한 내용도 환각으로 본다.
- 기본 루브릭은 `FAITHFULNESS_RUBRIC_V0`이고 `1.0`일 때만 통과한다.
- `MultimodalCorrectnessEvaluator`와 함께 쓰면 "틀림"과 "근거 없음"을 나눠 볼 수 있으며, 결과는 `evaluator` 키로 구분한다.
