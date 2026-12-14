# 멀티모달 출력 평가자 (Multimodal Output Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/multimodal_output_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 이미지나 문서가 텍스트와 함께 주어지는 작업에서 에이전트가 낸 응답의 품질을, 사용자가 정의한 루브릭(Rubric, 채점 기준)으로 평가한다.
- **평가 레벨**: `OUTPUT_LEVEL` — 케이스(Case)마다 에이전트 응답 하나를 채점한다.
- **점수 방식**: `0.0`~`1.0` 사이 실수. 세분화 정도는 루브릭이 정한다(엄격한 이진, Likert-5, 사용자 정의).
- **판정 방식**: 멀티모달 LLM(MLLM)을 심판으로 쓰는 MLLM-as-a-Judge 방식이며, [`OutputEvaluator`](output_evaluator.md)를 확장해 멀티모달 입력을 지원한다.

`MultimodalOutputEvaluator`는 텍스트와 함께 이미지나 문서가 포함된 작업에서 에이전트 출력의 품질을 평가하는 평가자(Evaluator)다. MLLM을 심판(Judge)으로 사용하고, 사용자가 정의한 루브릭에 따라 응답을 평가한다. 텍스트 전용 평가자인 [`OutputEvaluator`](output_evaluator.md)에 멀티모달 입력 지원을 더한 형태다. 전체 예제는 [GitHub](https://github.com/strands-agents/harness-sdk/blob/main/site/docs/examples/evals-sdk/multimodal_output_evaluator.py)에서 볼 수 있다.

## 주요 기능

- **MLLM-as-a-Judge**: 멀티모달 심판 모델이 루브릭과 미디어를 함께 보고 응답을 평가한다.
- **데이터 기반 분기(Data-Driven Dispatch)**: 입력에 미디어가 있으면 Strands Harness SDK 콘텐츠 블록(Content Block)을 만들어 보내고, 없으면 일반 텍스트 프롬프트로 돌아간다.
- **자동 참조 비교**: 케이스에 `expected_output`이 있으면 루브릭 뒤에 참조용 접미사(Reference Suffix)를 붙인다.
- **다양한 미디어 소스**: 파일 경로, base64 문자열, data URL, HTTP(S) URL(표준 라이브러리로 자동 다운로드), 원시 바이트, PIL Image를 받는다.
- **내장 하위 클래스**: `MultimodalOverallQualityEvaluator`, `MultimodalCorrectnessEvaluator`, `MultimodalFaithfulnessEvaluator`, `MultimodalInstructionFollowingEvaluator`가 각자 내장 루브릭을 기본값으로 사용한다.
- **비동기 지원**: 동기, 비동기 평가를 모두 지원한다.

## 언제 사용하나

다음과 같은 경우에 `MultimodalOutputEvaluator`를 쓴다.

- 이미지나 문서 이해 능력을 평가할 때(VQA, 차트 QA, 문서 QA, 이미지 캡셔닝, OCR 유형 작업)
- 텍스트 응답이 그것이 묘사하는 시각 콘텐츠에 근거하는지 확인할 때
- 정확 일치(Exact-match) 단언으로는 표현할 수 없는 사용자 정의 루브릭으로 멀티모달 응답을 채점할 때
- 멀티모달 에이전트의 구성이나 프롬프트를 비교할 때
- 같은 작업에서 MLLM 심판과 텍스트 전용 LLM 심판을 비교 벤치마크할 때

> 💡 **이해 포인트:** VQA(Visual Question Answering)는 이미지를 보고 질문에 답하는 작업이다. "이 차트에서 3분기 매출은?" 같은 질문이 대표적이다.

## 평가 레벨

이 평가자는 **OUTPUT_LEVEL**에서 동작하며, 케이스마다 에이전트 응답 하나를 채점한다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|---|---|---|---|---|
| `rubric` | 필수 | `str` | — | 좋은 응답의 기준을 정의하는 평가 기준. "Score 1.0 if ..., 0.0 if ..." 같은 채점 지침을 담는 것이 좋다. 직접 작성하거나 아래 "내장 루브릭" 절의 루브릭을 재사용할 수 있다. |
| `model` | 선택 | `Model \| str \| None` | `None` (기본 Bedrock 모델 사용) | 멀티모달 심판 모델. 모델 ID 문자열이나 `Model` 인스턴스를 넘긴다. 기본 모델은 이미지 입력을 지원해야 한다. |
| `system_prompt` | 선택 | `str \| None` | `None` (내장 `MLLM_JUDGE_SYSTEM_PROMPT` 사용) | 심판 모델의 동작을 안내하는 사용자 정의 시스템 프롬프트. |
| `include_inputs` | 선택 | `bool` | `True` | 평가 프롬프트에 사용자 지시(instruction)를 포함할지 여부. `False`로 두면 응답만 따로 떼어 채점한다. |
| `reference_suffix` | 선택 | `str \| None` | `None` (내장 기본 접미사 사용) | 케이스에 `expected_output`이 있을 때 루브릭 뒤에 덧붙는 텍스트. 심판이 참조 답안을 어떻게 쓸지(엄격 채점, 관대한 채점 등)를 바꿀 수 있다. |
| `uses_environment_state` | 선택 | `bool` | `False` | 평가 프롬프트에 환경 상태(Environment State)를 포함할지 여부. 켜면 출력과 함께 에이전트가 일으킨 부수 효과(Side Effect)도 평가할 수 있다. |

## 데이터 기반 분기 (Data-driven dispatch)

평가자는 `case.input`의 형태를 보고 심판을 멀티모달 모델로 호출할지, 텍스트 전용 모델로 호출할지 결정한다.

- `case.input`이 비어 있지 않은 미디어를 가진 `MultimodalInput`이면, 프롬프트 작성기(Composer)가 콘텐츠 블록 리스트(미디어가 먼저, 그다음 평가 텍스트)를 반환하고 심판을 MLLM으로 호출한다.
- 그 밖의 경우(일반 문자열이거나 `media`가 비어 있는 `MultimodalInput` 등)에는 작성기가 일반 텍스트 프롬프트를 반환하고, 심판은 `OutputEvaluator`와 똑같이 동작한다.

따라서 별도 플래그를 설정하지 않아도 같은 평가자 하나로 멀티모달 케이스와 텍스트 전용 케이스가 섞인 실험(Experiment)을 채점할 수 있다.

## `MultimodalInput`

`MultimodalInput`은 멀티모달 케이스에 쓰는 Pydantic 모델이다. 필드는 세 개다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `media` | `ImageData \| list[ImageData] \| str` | 하나 이상의 이미지 소스. 일반 문자열을 넘기면 `ImageData(source=...)` 하나를 넘긴 것으로 간주하는 축약형이다. |
| `instruction` | `str` | 미디어에 대한 사용자의 질문이나 요청. |
| `context` | `str \| None` | 심판에게 함께 보여 줄 추가 맥락(선택). |

`MultimodalInput`은 `Experiment.to_dict` / `from_dict`로 저장하고 다시 불러와도 그대로 복원된다. 저장한 실험을 다시 불러오면, 원시 dict가 프롬프트 작성기 단계에서 `MultimodalInput`으로 다시 변환된다.

## `ImageData`

`ImageData`는 여러 형태의 이미지 소스를 정규화해서, 심판이 올바른 형식의 원시 바이트를 받도록 한다. `source` 필드에 넣을 수 있는 형태는 다음과 같다.

| 소스 | 예시 |
|--------|---------|
| 로컬 파일 경로 | `"/path/to/chart.png"` 또는 `pathlib.Path(...)` |
| Base64 문자열 | `"iVBORw0KGgo..."` |
| Data URL | `"data:image/png;base64,iVBORw0KGgo..."` |
| HTTP(S) URL | `"https://example.com/image.jpg"` |
| 원시 바이트 | `b"\x89PNG..."` |
| PIL Image | `PIL.Image.Image` 인스턴스 (`Pillow` 필요) |

HTTP(S) URL은 표준 라이브러리의 `urllib.request`로 자동 다운로드하므로 추가 의존성이 필요 없다. `format` 필드(`"jpeg"`, `"png"`, `"gif"`, `"webp"`)를 생략하면 확장자나 data URL에서 자동으로 감지한다. S3 URI와 boto3를 이용한 자동 다운로드는 지원하지 않는다. S3 객체는 `ImageData`를 만들기 전에 바이트나 로컬 파일로 미리 내려받아 두어야 한다.

## 내장 루브릭 (Built-in rubrics)

`strands_evals.evaluators.prompt_templates.multimodal`에서 다음 루브릭 상수를 가져다 쓸 수 있다.

| 상수 | 척도 | 평가 내용 |
|---|---|---|
| `OVERALL_QUALITY_RUBRIC_V0` | Likert-5 (`0.0`, `0.25`, `0.5`, `0.75`, `1.0`) | 시각적 정확성, 지시 준수, 완전성, 일관성을 종합 평가 |
| `CORRECTNESS_RUBRIC_V0` | 엄격한 이진 (`1.0` / `0.0`) | 이미지 기준 사실 확인(Fact-check) |
| `FAITHFULNESS_RUBRIC_V0` | 엄격한 이진 | 이미지에 근거하지 않은 환각(Hallucination) 탐지 |
| `INSTRUCTION_FOLLOWING_RUBRIC_V0` | 엄격한 이진 | 개수, 형식, 범위, 순서, 완전성, 스타일 제약 준수 여부 |

각 내장 루브릭은 이름이 대응하는 하위 클래스의 기본값이다(아래 "관련 평가자" 참고).

## 점수 체계

점수는 `0.0`~`1.0` 사이 실수이고, 세분화 정도는 루브릭이 결정한다.

| 루브릭 유형 | 가능한 점수 | 통과 기준 |
|---|---|---|
| 엄격한 이진 (`CORRECTNESS_RUBRIC_V0`, `FAITHFULNESS_RUBRIC_V0`, `INSTRUCTION_FOLLOWING_RUBRIC_V0`) | 성공 시 `1.0`, 하나라도 위반하면 `0.0` | 점수가 `1.0`일 때만 통과 |
| Likert-5 (`OVERALL_QUALITY_RUBRIC_V0`) | `0.0`, `0.25`, `0.5`, `0.75`, `1.0` | 보통 `>= 0.75`이면 통과 |
| 사용자 정의 루브릭 | 루브릭 텍스트에서 정한 대로 | 통과 기준을 루브릭 안에 직접 명시(예: "Score 1.0 if ...") |

## 기본 사용법

### 참조 없는 평가 (Reference-free)

```python
import asyncio

from strands_evals import Case, Experiment
from strands_evals.evaluators import MultimodalOutputEvaluator
from strands_evals.evaluators.prompt_templates.multimodal import OVERALL_QUALITY_RUBRIC_V0
from strands_evals.types import ImageData, MultimodalInput
from strands_evals.types.evaluation_report import EvaluationReport


def task_function(case: Case) -> str:
    # 실제로는 멀티모달 에이전트를 호출하도록 바꾼다. 여기서는 설명을 위해
    # 평가자가 채점할 고정 응답을 반환한다.
    return "The chart is a bar chart showing quarterly revenue for three product lines in 2024."


cases = [
    Case(
        name="chart-overview",
        input=MultimodalInput(
            media="/path/to/your/chart.png",
            instruction="What kind of chart is shown and what does it represent?",
        ),
    ),
]

evaluator = MultimodalOutputEvaluator(rubric=OVERALL_QUALITY_RUBRIC_V0)
experiment = Experiment(cases=cases, evaluators=[evaluator])

async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

### 참조 기반 평가 (Reference-based)

케이스에 `expected_output`을 설정하면 평가자가 참조 기반 모드로 바뀐다. 설정된 `reference_suffix`가 루브릭 뒤에 붙어, 심판이 응답을 참조 답안과 비교한다.

```python
from strands_evals import Case, Experiment
from strands_evals.evaluators import MultimodalOutputEvaluator
from strands_evals.evaluators.prompt_templates.multimodal import CORRECTNESS_RUBRIC_V0
from strands_evals.types import ImageData, MultimodalInput

# 위 참조 없는 예제에서 정의한 task_function을 재사용한다.

cases = [
    Case(
        name="chart-value",
        input=MultimodalInput(
            media=ImageData(source="/path/to/revenue_chart.png"),
            instruction="What is the Q3 revenue for Product A?",
        ),
        expected_output="$4.2M",
    ),
]

evaluator = MultimodalOutputEvaluator(rubric=CORRECTNESS_RUBRIC_V0)
experiment = Experiment(cases=cases, evaluators=[evaluator])

async def main():
    report = await experiment.run_evaluations_async(task_function)

asyncio.run(main())
```

### 케이스 하나에 이미지 여러 장

여러 이미지를 함께 보고 추론하는 응답을 평가하려면 `ImageData` 리스트(또는 소스 문자열 리스트)를 넘긴다.

```python
Case(
    name="before-after",
    input=MultimodalInput(
        media=[
            ImageData(source="/path/to/before.jpg"),
            ImageData(source="/path/to/after.jpg"),
        ],
        instruction="What changed between the two photos?",
        context="Both photos were taken at the same location one year apart.",
    ),
)
```

## 평가 결과

`OutputEvaluator`와 마찬가지로 `MultimodalOutputEvaluator`는 다음 필드를 가진 `EvaluationOutput` 객체를 반환한다.

| 필드 | 설명 |
|---|---|
| `score` | `0.0`~`1.0` 사이 실수 (위 "점수 체계" 참고) |
| `test_pass` | 테스트 통과 여부(불리언) |
| `reason` | 심판이 그 점수를 준 이유 |
| `label` | 결과를 분류하는 레이블(선택) |

## 모범 사례

1. **멀티모달을 지원하는 심판을 쓴다**: 기본 Bedrock 모델은 이미지 입력을 지원해야 한다. `model`을 바꾼다면 그 모델 ID가 이미지 콘텐츠 블록을 받는지 확인한다.
2. **이미지 해상도를 적당히 유지한다**: 이미지가 지나치게 크면 판정 품질은 나아지지 않고 지연 시간과 비용만 늘어난다. 작업에 필요한 최소 해상도로 줄인다.
3. **이미지를 가리키는 루브릭을 쓴다**: "based on what is visible in the image" 같은 표현을 넣으면 심판이 자기 사전 지식이 아니라 미디어에 근거해 판단한다.
4. **정답이 있는 작업에는 참조 모드를 쓴다**: 정답이 알려진 차트 QA, VQA 벤치마크는 `expected_output`과 참조 접미사를 쓰면 효과가 좋다.
5. **내장 루브릭으로 시작한다**: 네 가지 내장 루브릭은 Strands Evals가 제공하는 기본값이다. 내 데이터에서 부족한 부분이 보일 때 그때 수정한다.

## 관련 평가자

- [**MultimodalOverallQualityEvaluator**](multimodal_overall_quality_evaluator.md): Likert-5 품질 채점
- [**MultimodalCorrectnessEvaluator**](multimodal_correctness_evaluator.md): 엄격한 이진 사실 정확성
- [**MultimodalFaithfulnessEvaluator**](multimodal_faithfulness_evaluator.md): 이미지 기준 엄격한 이진 환각 탐지
- [**MultimodalInstructionFollowingEvaluator**](multimodal_instruction_following_evaluator.md): 엄격한 이진 지시 준수
- [**OutputEvaluator**](output_evaluator.md): 같은 `evaluate()` 계약을 가진 텍스트 전용 부모 클래스

## 핵심 정리

- `MultimodalOutputEvaluator`는 `OutputEvaluator`에 이미지/문서 입력을 더한 MLLM-as-a-Judge 평가자이며, `rubric`만 필수다.
- `case.input`이 미디어를 가진 `MultimodalInput`이면 멀티모달로, 아니면 텍스트 전용으로 자동 분기하므로 혼합 실험도 평가자 하나로 처리한다.
- `ImageData`는 파일 경로, base64, data URL, HTTP(S) URL, 바이트, PIL Image를 받지만 S3 URI는 직접 받지 않는다.
- 내장 루브릭 4종(Likert-5 1종, 엄격한 이진 3종)이 있고, 각각 대응하는 하위 클래스의 기본값이다.
- `expected_output`을 넣으면 `reference_suffix`가 루브릭에 붙어 참조 기반 평가로 바뀐다.
