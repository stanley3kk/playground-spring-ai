# 멀티모달 정확성 평가자 (Multimodal Correctness Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/multimodal_correctness_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 에이전트 응답이 이미지 내용에 비추어 사실적으로 맞는지 확인한다. 사물, 개수, 색상, 위치, 읽을 수 있는 글자, 묘사된 행동의 오류를 잡는다.
- **평가 레벨**: `OUTPUT_LEVEL` — 케이스마다 응답 하나를 채점한다.
- **점수 방식**: 이진(Binary). 맞으면 `1.0`, 사실 오류가 하나라도 있으면 `0.0`이며, `1.0`일 때만 통과다.
- **기본 루브릭**: `CORRECTNESS_RUBRIC_V0`

`MultimodalCorrectnessEvaluator`는 에이전트 응답이 이미지 내용을 기준으로 사실적으로 정확한지 평가한다. 사물, 개수, 색상, 위치, 읽을 수 있는 텍스트, 묘사된 동작에서 생긴 오류를 잡아낸다.

> 💡 **이해 포인트:** [`MultimodalOutputEvaluator`](multimodal_output_evaluator.md)의 하위 클래스로, 기본 루브릭이 `CORRECTNESS_RUBRIC_V0`로 정해져 있다. 입력 처리 방식은 부모 클래스와 같다.

## 주요 기능

- **출력 레벨 평가**: 케이스마다 에이전트 응답 하나를 채점한다.
- **이진 채점**: 맞으면 `1.0`, 사실 오류가 하나라도 발견되면 `0.0`이다.
- **자동 참조 비교**: 케이스에 `expected_output`이 있으면 루브릭 뒤에 참조 접미사를 붙인다.
- **사실 확인 중심**: 이미지 묘사와 VQA 답변의 사실 오류를 잡도록 설계했다.

## 언제 사용하나

- 이미지 캡션, VQA 답변, 차트/문서 QA 응답의 사실 정확성을 검증할 때
- 정답이 알려진 벤치마크 작업에서 정확도를 정밀하게 측정할 때
- 작지만 중요한 오류(개수가 하나 틀림, 색상 오인, 글자를 잘못 읽음)를 잡아야 할 때

## 평가 레벨

이 평가자는 **OUTPUT_LEVEL**에서 동작하며, 케이스마다 에이전트 응답 하나를 채점한다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|---|---|---|---|---|
| `rubric` | 선택 | `str \| None` | `CORRECTNESS_RUBRIC_V0` | 사용자 정의 루브릭. 비워 두면 기본 루브릭을 쓴다. |
| `model` | 선택 | `Model \| str \| None` | `None` (기본 Bedrock 모델 사용) | 멀티모달 심판 모델. |
| `include_inputs` | 선택 | `bool` | `True` | 평가 프롬프트에 사용자 지시를 포함할지 여부. |
| `system_prompt` | 선택 | `str \| None` | `None` (내장 `MLLM_JUDGE_SYSTEM_PROMPT` 사용) | 심판 시스템 프롬프트. |
| `reference_suffix` | 선택 | `str \| None` | `None` (내장 기본 접미사 사용) | 참조 기반 채점 방식을 바꾸고 싶을 때 지정한다. |
| `uses_environment_state` | 선택 | `bool` | `False` | 평가 프롬프트에 환경 상태를 포함할지 여부. 켜면 출력과 함께 에이전트의 부수 효과도 평가할 수 있다. |

## 점수 체계

| 점수 | 레이블 | 의미 |
|-------|-------|---------|
| 1.0 | Correct | 사실 오류가 없다 |
| 0.0 | Incorrect | 사실 오류가 하나 이상 있다 |

점수가 `1.0`일 때만 통과다.

## 기본 사용법

### 참조 없이 (이미지 기준 사실 확인)

```python
import asyncio

from strands_evals import Case, Experiment
from strands_evals.evaluators import MultimodalCorrectnessEvaluator
from strands_evals.types import MultimodalInput
from strands_evals.types.evaluation_report import EvaluationReport


def task_function(case: Case) -> str:
    # 실제 멀티모달 에이전트 호출로 바꾼다.
    return "There are 3 people sitting on the red couch."


cases = [
    Case(
        name="scene-count",
        input=MultimodalInput(
            media="/path/to/living_room.jpg",
            instruction="How many people are on the couch and what color is it?",
        ),
    ),
]

experiment = Experiment(cases=cases, evaluators=[MultimodalCorrectnessEvaluator()])

async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

### 참조 기반 (알려진 정답과 비교)

```python
cases = [
    Case(
        name="chart-value",
        input=MultimodalInput(
            media="/path/to/revenue_chart.png",
            instruction="What is the Q3 revenue for Product A?",
        ),
        expected_output="$4.2M",
    ),
]

experiment = Experiment(cases=cases, evaluators=[MultimodalCorrectnessEvaluator()])

async def main():
    report = await experiment.run_evaluations_async(task_function)

asyncio.run(main())
```

`expected_output`을 설정하면 평가자가 참조 접미사를 자동으로 붙이므로, 심판이 응답을 참조 답안과 비교한다.

## 관련 평가자

- [**MultimodalOutputEvaluator**](multimodal_output_evaluator.md): 전체 파라미터 설명이 있는 부모 클래스
- [**MultimodalFaithfulnessEvaluator**](multimodal_faithfulness_evaluator.md): 환각(이미지로 확인할 수 없는 주장)을 잡는다
- [**CorrectnessEvaluator**](correctness_evaluator.md): 텍스트 전용 대응 평가자

## 핵심 정리

- 이미지 내용 기준으로 사물, 개수, 색상, 위치, 글자, 동작에 대한 사실 오류를 찾는 엄격한 이진 평가자다.
- 오류가 하나라도 있으면 `0.0`이고, `1.0`일 때만 통과한다.
- 기본 루브릭은 `CORRECTNESS_RUBRIC_V0`이며 인자 없이 바로 쓸 수 있다.
- `expected_output`을 주면 참조 답안과 비교하는 참조 기반 모드로 동작한다.
- "틀렸는가"를 보는 평가자이고, "이미지에 근거했는가"는 `MultimodalFaithfulnessEvaluator`가 맡는다.
