# 멀티모달 지시 준수 평가자 (Multimodal Instruction Following Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/multimodal_instruction_following_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 이미지 작업에서 에이전트 응답이 사용자 지시의 명시적 제약(개수, 형식, 범위, 순서, 완전성, 스타일)을 지켰는지 평가한다. 사실 정확성과는 따로 본다.
- **평가 레벨**: `OUTPUT_LEVEL` — 케이스마다 응답 하나를 채점한다.
- **점수 방식**: 이진. 제약을 모두 지키면 `1.0`, 하나라도 어기면 `0.0`이며 `1.0`일 때만 통과다.
- **기본 루브릭**: `INSTRUCTION_FOLLOWING_RUBRIC_V0`

`MultimodalInstructionFollowingEvaluator`는 에이전트 응답이 사용자 지시에 담긴 명시적 제약(개수, 형식, 범위, 순서, 완전성, 스타일)을 충족하는지 평가한다. 사실 정확성과는 독립적으로 판단한다.

> 💡 **이해 포인트:** [`MultimodalOutputEvaluator`](multimodal_output_evaluator.md)의 하위 클래스로, 기본 루브릭이 `INSTRUCTION_FOLLOWING_RUBRIC_V0`다. "정확히 세 개를 글머리 기호로"라는 지시에 세 개를 글머리 기호로 답했다면, 그 세 개가 실제로 이미지에 있는지와 상관없이 이 평가자에서는 통과할 수 있다. 내용의 진위는 정확성/충실성 평가자가 맡는다.

## 주요 기능

- **출력 레벨 평가**: 케이스마다 에이전트 응답 하나를 채점한다.
- **이진 채점**: 제약을 모두 충족하면 `1.0`, 하나라도 어기면 `0.0`이다.
- **제약 중심**: 전반적인 정확성이나 품질이 아니라 지시 사항 준수 여부를 평가한다.
- **이미지 인식**: 이미지를 가리키는 제약(예: "배경만 묘사하라")도 검증한다.

## 언제 사용하나

- 응답이 형식 제약(글머리 기호 목록 vs 번호 목록, 문단, JSON)을 지키는지 확인할 때
- 개수 제약("정확히 N 문장", "한 문단으로")을 확인할 때
- 범위 제약("전경만 묘사하라", "사람은 언급하지 마라")을 평가할 때
- 순서 제약("왼쪽에서 오른쪽으로", "큰 것부터 작은 것 순으로")을 검증할 때
- 사실 정확성과 따로 지시 준수만 평가하고 싶을 때

## 평가 레벨

이 평가자는 **OUTPUT_LEVEL**에서 동작하며, 케이스마다 에이전트 응답 하나를 채점한다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|---|---|---|---|---|
| `rubric` | 선택 | `str \| None` | `INSTRUCTION_FOLLOWING_RUBRIC_V0` | 사용자 정의 루브릭. 비워 두면 기본 루브릭을 쓴다. |
| `model` | 선택 | `Model \| str \| None` | `None` (기본 Bedrock 모델 사용) | 멀티모달 심판 모델. |
| `include_inputs` | 선택 | `bool` | `True` | 평가 프롬프트에 사용자 지시를 포함할지 여부. |
| `system_prompt` | 선택 | `str \| None` | `None` (내장 `MLLM_JUDGE_SYSTEM_PROMPT` 사용) | 심판 시스템 프롬프트. |
| `reference_suffix` | 선택 | `str \| None` | `None` (내장 기본 접미사 사용) | 참조 기반 채점 시 루브릭에 붙는 텍스트. |
| `uses_environment_state` | 선택 | `bool` | `False` | 평가 프롬프트에 환경 상태를 포함할지 여부. 켜면 출력과 함께 에이전트의 부수 효과도 평가할 수 있다. |

## 점수 체계

| 점수 | 레이블 | 의미 |
|-------|-------|---------|
| 1.0 | Following | 명시적 제약을 모두 충족한다 |
| 0.0 | Not Following | 제약을 하나 이상 어겼다 |

점수가 `1.0`일 때만 통과다.

## 기본 사용법

```python
import asyncio

from strands_evals import Case, Experiment
from strands_evals.evaluators import MultimodalInstructionFollowingEvaluator
from strands_evals.types import MultimodalInput
from strands_evals.types.evaluation_report import EvaluationReport


def task_function(case: Case) -> str:
    # 실제 멀티모달 에이전트 호출로 바꾼다.
    return "- tree\n- bench\n- lamppost"


cases = [
    Case(
        name="bullet-format",
        input=MultimodalInput(
            media="/path/to/park.jpg",
            instruction="List exactly three objects visible in the background as bullet points.",
        ),
    ),
]

experiment = Experiment(
    cases=cases,
    evaluators=[MultimodalInstructionFollowingEvaluator()],
)

async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

## 다른 평가자와 함께 쓰기

정확성, 충실성 평가자와 함께 쓰면 서로 다른 실패 유형을 따로따로 평가할 수 있다. `Experiment.run_evaluations`는 모든 평가자의 결과를 하나로 합친 보고서를 반환하고, `report.cases`의 각 행에는 그 결과를 만든 평가자 이름이 담긴 `evaluator` 키가 있다.

```python
from strands_evals import Experiment
from strands_evals.evaluators import (
    MultimodalCorrectnessEvaluator,
    MultimodalFaithfulnessEvaluator,
    MultimodalInstructionFollowingEvaluator,
)
from strands_evals.types.evaluation_report import EvaluationReport

evaluators = [
    MultimodalInstructionFollowingEvaluator(),  # 지시의 제약을 지켰는가?
    MultimodalCorrectnessEvaluator(),           # 나열한 사물이 맞는가?
    MultimodalFaithfulnessEvaluator(),          # 실제로 이미지에 있는가?
]

experiment = Experiment(cases=cases, evaluators=evaluators)

async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

## 관련 평가자

- [**MultimodalOutputEvaluator**](multimodal_output_evaluator.md): 전체 파라미터 설명이 있는 부모 클래스
- [**InstructionFollowingEvaluator**](instruction_following_evaluator.md): 텍스트 전용 대응 평가자

## 핵심 정리

- 개수, 형식, 범위, 순서, 완전성, 스타일 같은 명시적 제약 준수만 보는 엄격한 이진 평가자다.
- 사실 정확성과는 독립적이므로, 내용이 틀려도 제약을 지켰다면 통과할 수 있다.
- "배경만 묘사하라"처럼 이미지를 가리키는 제약도 검증한다.
- 정확성, 충실성 평가자와 함께 쓰면 실패 원인을 유형별로 나눠 볼 수 있다.
