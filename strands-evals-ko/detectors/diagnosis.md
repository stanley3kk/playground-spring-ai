# 세션 진단 (Session Diagnosis)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/detectors/diagnosis/

**한눈에 보기**

- `diagnose_session`은 실패 탐지 → 근본 원인 분석을 한 번의 호출로 실행하고 `DiagnosisResult`를 돌려준다.
- `.recommendations` 프로퍼티로 모든 근본 원인에서 중복을 제거한 수정 권고를 얻는다.
- `Experiment`에 `DiagnosisConfig`를 넘기면 평가 중 실패한 케이스를 자동으로 진단한다.
- 트리거는 `ON_FAILURE`(기본, 실패 케이스만)와 `ALWAYS`(모든 케이스) 두 가지다.
- 진단하려면 태스크 함수가 궤적(trajectory)으로 `Session` 객체를 반환해야 한다.

---

`diagnose_session`은 탐지와 분석 파이프라인 전체를 한 번의 호출로 실행한다. 실패를 탐지하고, 찾은 실패에 근본 원인 분석을 수행한 뒤, 중복 제거된 수정 권고가 포함된 `DiagnosisResult`를 반환한다. 또한 `DiagnosisConfig`를 통해 `Experiment` 클래스에 바로 통합돼, 실패한 평가 케이스를 자동으로 진단할 수 있다.

## 주요 기능

- **단일 호출 파이프라인**: `detect_failures`와 `analyze_root_cause`를 순서대로 실행한다
- **중복 제거된 권고**: `.recommendations` 프로퍼티가 모든 근본 원인에 걸쳐 고유한 수정 제안만 돌려준다
- **실험 통합**: `DiagnosisConfig`로 `Experiment`에 연결해 자동 진단한다
- **설정 가능한 트리거**: 모든 케이스에서 진단(`DiagnosisTrigger.ALWAYS`)하거나 실패한 케이스에서만 진단(`DiagnosisTrigger.ON_FAILURE`)한다

## 언제 쓰는가

다음이 필요할 때 `diagnose_session`을 쓴다.

- 개별 탐지기 호출을 직접 관리하지 않고 **전체 파이프라인 실행**
- 실패 케이스를 자동으로 디버깅하도록 **실험에 진단 통합**
- 실패, 근본 원인, 권고를 담은 **하나의 결과 객체** 얻기

더 세밀한 제어가 필요하면 개별 탐지기(`detect_failures`, `analyze_root_cause`)를 쓴다. 예를 들어 여러 신뢰도 임곗값으로 실패 탐지를 먼저 돌려 본 뒤 RCA로 넘어갈지 결정하고 싶을 때가 그렇다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|----------|-----------|------|--------|------|
| `session` | 필수 | `Session` | – | 진단할 트레이스와 스팬을 담은 Session 객체 |
| `model` | 선택 | `Model \| str \| None` | `None` (Bedrock의 Claude Sonnet 사용) | 실패 탐지와 근본 원인 분석 모두에 쓸 모델 |
| `confidence_threshold` | 선택 | `ConfidenceLevel` | `ConfidenceLevel.LOW` | 실패 탐지의 최소 신뢰도 |

## 기본 사용법

```python
from strands_evals.detectors import diagnose_session

result = diagnose_session(session)

# 찾은 실패
print(f"Failures: {len(result.failures)}")
for f in result.failures:
    print(f"  [{f.category[0]}] at span {f.span_id}")

# 근본 원인
print(f"\nRoot causes: {len(result.root_causes)}")
for rc in result.root_causes:
    print(f"  {rc.causality} at {rc.location}: {rc.root_cause_explanation}")

# 중복 제거된 권고
print("\nRecommendations:")
for rec in result.recommendations:
    print(f"  - {rec}")
```

## 출력 구조

`diagnose_session`은 `DiagnosisResult`를 반환한다.

```python
class DiagnosisResult(BaseModel):
    session_id: str
    failures: list[FailureItem]
    root_causes: list[RCAItem]

    @property
    def recommendations(self) -> list[str]:
        """모든 근본 원인에서 뽑아 중복을 제거한 수정 권고."""
```

실패가 하나도 탐지되지 않으면 `root_causes`는 비어 있고 `recommendations`는 빈 리스트를 반환한다.

> 💡 **이해 포인트:** `FailureItem`은 [실패 탐지](failure_detection.md)의 출력 항목, `RCAItem`은 [근본 원인 분석](root_cause_analysis.md)의 출력 항목과 같은 타입이다. 즉 `DiagnosisResult`는 두 탐지기의 결과를 한 객체에 모아 둔 것이다.

## 실험과 통합하기

진단을 `Experiment` 클래스에 연결하면 평가 도중 케이스를 자동으로 진단한다. 실험에 `DiagnosisConfig`를 넘기면 된다.

### DiagnosisConfig

```python
from strands_evals import DiagnosisConfig
from strands_evals.detectors import ConfidenceLevel, DiagnosisTrigger

class DiagnosisConfig(BaseModel):
    trigger: DiagnosisTrigger = DiagnosisTrigger.ON_FAILURE
    model: Model | str | None = None
    confidence_threshold: ConfidenceLevel = ConfidenceLevel.MEDIUM
```

| 파라미터 | 기본값 | 설명 |
|----------|--------|------|
| `trigger` | `DiagnosisTrigger.ON_FAILURE` | 진단을 실행할 시점. `ON_FAILURE`는 평가기가 하나 이상 실패했을 때만, `ALWAYS`는 모든 케이스에서 실행한다 |
| `model` | `None` | 탐지기에 쓸 모델. `None`이면 기본 모델을 쓴다 |
| `confidence_threshold` | `ConfidenceLevel.MEDIUM` | 실패 탐지의 최소 신뢰도 |

> **참고:** 함수 `diagnose_session`의 `confidence_threshold` 기본값은 `ConfidenceLevel.LOW`지만, `DiagnosisConfig`의 기본값은 `ConfidenceLevel.MEDIUM`이다. 두 기본값이 다르다는 점에 주의한다.

### 예제: 실패 케이스 진단하기

```python
import asyncio

from strands import Agent
from strands_evals import Case, Experiment, DiagnosisConfig, eval_task, TracedHandler
from strands_evals.detectors import ConfidenceLevel, DiagnosisTrigger
from strands_evals.evaluators import GoalSuccessRateEvaluator

@eval_task(TracedHandler())
def my_agent_task():
    return Agent(
        system_prompt="You are a helpful travel booking assistant.",
        callback_handler=None,
    )

cases = [
    Case(
        name="booking-1",
        input="Book me a flight from NYC to London for next Friday.",
        metadata={"task_description": "Flight booked with confirmation number"},
    ),
    Case(
        name="booking-2",
        input="I need to cancel my reservation ABC123.",
        metadata={"task_description": "Reservation cancelled successfully"},
    ),
]

experiment = Experiment(
    cases=cases,
    evaluators=[GoalSuccessRateEvaluator()],
    diagnosis_config=DiagnosisConfig(
        trigger=DiagnosisTrigger.ON_FAILURE,
        confidence_threshold=ConfidenceLevel.MEDIUM,
    ),
)

async def main():
    report = await experiment.run_evaluations_async(my_agent_task, max_workers=1)
    report.run_display()
    return report

report = asyncio.run(main())
```

### 권고 보기

평가 리포트에 권고를 함께 표시한다.

```python
# 권고 열을 포함해 표시한다
report.display(include_recommendations=True)
```

또는 코드로 직접 접근한다.

```python
for i, rec in enumerate(report.recommendations):
    if rec is not None:
        case_name = report.cases[i].get("name", f"case_{i}")
        passed = report.test_passes[i]
        print(f"[{'PASS' if passed else 'FAIL'}] {case_name}")
        print(f"  Recommendation: {rec}")
```

### 전체 진단 데이터 접근하기

케이스마다 전체 진단 딕셔너리(실패 + 근본 원인)를 얻을 수 있다.

```python
for i, diagnosis in enumerate(report.diagnoses):
    if diagnosis is not None:
        case_name = report.cases[i].get("name", f"case_{i}")
        n_failures = len(diagnosis.get("failures", []))
        n_rca = len(diagnosis.get("root_causes", []))
        print(f"{case_name}: {n_failures} failures, {n_rca} root causes")

        for rc in diagnosis.get("root_causes", []):
            print(f"  [{rc['fix_type']}] {rc['fix_recommendation']}")
```

> 💡 **이해 포인트:** 리포트의 `recommendations`와 `diagnoses`는 케이스 순서와 인덱스가 맞춰진 리스트이며, 진단이 실행되지 않은 케이스는 `None`이다. 그래서 예제마다 `is not None` 검사를 먼저 한다. 또 `report.diagnoses`의 원소는 `DiagnosisResult` 객체가 아니라 딕셔너리이므로 `diagnosis.get(...)`, `rc['fix_type']`처럼 키로 접근한다.

### 트리거 모드

**`DiagnosisTrigger.ON_FAILURE` (기본값)**: 해당 케이스에서 평가기 중 하나 이상이 `test_pass=False`를 반환했을 때만 진단을 실행한다. 통과한 케이스를 진단하는 데 LLM 호출을 쓰지 않으므로 가장 효율적이다.

```python
DiagnosisConfig(trigger=DiagnosisTrigger.ON_FAILURE)
```

**`DiagnosisTrigger.ALWAYS`**: 평가 결과와 상관없이 모든 케이스에서 진단을 실행한다. 깊이 있는 분석을 하거나, 통과한 케이스에 숨어 있는 문제(예: 에이전트가 성공은 했지만 최적이 아닌 경로를 거친 경우)를 찾고 싶을 때 유용하다.

```python
DiagnosisConfig(trigger=DiagnosisTrigger.ALWAYS)
```

### 요구 사항

진단을 하려면 태스크 함수가 궤적(trajectory)으로 `Session` 객체를 반환해야 한다. 즉 다음 중 하나를 써야 한다.

- `@eval_task(TracedHandler())` 데코레이터(권장)
- 스팬을 모아 `StrandsInMemorySessionMapper`로 `Session`에 매핑하는 수동 태스크 함수
- `Session` 객체를 반환하는 트레이스 제공자

궤적이 `Session`이 아니면(예: 도구 이름을 나열한 일반 리스트) 해당 케이스의 진단은 아무 알림 없이 건너뛴다.

> 💡 **이해 포인트:** "아무 알림 없이 건너뛴다"는 점이 중요하다. 진단 결과가 비어 있는데 원인을 모르겠다면, 먼저 태스크가 `Session`을 반환하는지 확인한다.

## 예제: 전체 워크플로

다음 예제는 진단을 켠 상태로 평가를 실행하고 결과를 분석하는 전체 흐름을 보여 준다.

```python
import asyncio

from strands import Agent
from strands_evals import Case, Experiment, DiagnosisConfig, eval_task, TracedHandler
from strands_evals.detectors import ConfidenceLevel, DiagnosisTrigger
from strands_evals.evaluators import OutputEvaluator, GoalSuccessRateEvaluator
from strands.vended_tools import notebook

@eval_task(TracedHandler())
def notes_agent():
    return Agent(
        tools=[notebook],
        system_prompt="Use the notebook tool to organize the user's notes.",
        callback_handler=None,
    )

cases = [
    Case(
        name="basic-notes",
        input='Create a notebook named "ideas" and add three project ideas.',
        expected_output="Three ideas were added to the ideas notebook.",
        metadata={"task_description": "Notebook updated successfully"},
    ),
]

experiment = Experiment(
    cases=cases,
    evaluators=[
        OutputEvaluator(rubric="Score 1.0 if the answer is numerically correct. Score 0.0 otherwise."),
        GoalSuccessRateEvaluator(),
    ],
    diagnosis_config=DiagnosisConfig(
        trigger=DiagnosisTrigger.ON_FAILURE,
        confidence_threshold=ConfidenceLevel.MEDIUM,
    ),
)

async def main():
    report = await experiment.run_evaluations_async(notes_agent, max_workers=1)

    # 실험은 모든 평가기에 걸친 하나의 통합 리포트를 반환한다.
    # `report.cases`의 각 행에는 결과를 만든 평가기 이름이 `evaluator` 키로 들어 있다.
    report.display(include_recommendations=True)

asyncio.run(main())
```

## 모범 사례

1. **`DiagnosisTrigger.ON_FAILURE`로 시작**해 LLM 비용을 최소화한다. 실제로 실패한 케이스만 진단한다
2. 진단에는 **`ConfidenceLevel.MEDIUM`을 써서** 신호와 잡음의 균형을 맞춘다
3. **`@eval_task` 데코레이터와 `TracedHandler`를 함께 써서** `Session` 객체를 자동으로 수집한다
4. **케이스 전반의 권고를 묶어 보면서** 체계적인 문제와 일회성 문제를 구분한다
5. **`DiagnosisTrigger.ALWAYS`는 아껴 쓴다**: 깊은 분석에는 유용하지만 케이스당 LLM 비용이 두 배가 된다

## 관련 문서

- [실패 탐지](failure_detection.md): 단독 실패 탐지
- [근본 원인 분석](root_cause_analysis.md): 단독 근본 원인 분석
- [탐지기 개요](index.md): 탐지기 전반 안내
- [태스크 데코레이터](../how-to/eval_task.md): `@eval_task`로 태스크 함수를 간단하게 만든다
- [원격 트레이스 제공자](../how-to/trace_providers.md): 운영 백엔드에서 트레이스를 가져온다

## 핵심 정리

- `diagnose_session(session)`은 `detect_failures` → `analyze_root_cause`를 순서대로 실행해 `DiagnosisResult`(`failures`, `root_causes`, `recommendations`)를 돌려준다.
- `Experiment(..., diagnosis_config=DiagnosisConfig(...))`로 평가와 진단을 한 번에 돌리고, `report.display(include_recommendations=True)`로 권고를 본다.
- `DiagnosisConfig` 기본값은 `trigger=ON_FAILURE`, `confidence_threshold=MEDIUM`이다.
- `ON_FAILURE`는 평가기 하나라도 `test_pass=False`일 때만 진단하므로 비용 효율적이고, `ALWAYS`는 통과 케이스의 잠재 문제까지 찾지만 비용이 든다.
- 태스크가 `Session`을 반환하지 않으면 진단은 조용히 건너뛰므로 `@eval_task(TracedHandler())`를 쓰는 것이 안전하다.
