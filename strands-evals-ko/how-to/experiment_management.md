# 실험 관리 (Experiment Management)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/how-to/experiment_management/

**한눈에 보기**

- Strands Evals는 테스트 케이스(Case)를 `Experiment` 객체로 묶어 관리한다.
- 케이스에 `metadata`를 달아 필터링·분류하고, 일관된 이름 규칙을 쓴다.
- 여러 실험을 dict로 모아 실행하거나, 케이스를 합치거나, `EvaluationReport.flatten`으로 리포트를 합칠 수 있다.
- `Experiment.cases`는 읽을 때 깊은 복사본을 돌려주므로 케이스 추가는 setter로 리스트를 통째로 바꿔야 한다.

---

Strands Evals는 테스트 케이스를 `Experiment` 객체로 구성한다. 이 문서는 실험과 테스트 케이스를 관리하는 실용적인 패턴을 다룬다.

## 테스트 케이스 정리하기

### 메타데이터로 분류하기

```python
from strands_evals import Case

# 필터링과 분류를 위해 메타데이터를 추가한다
cases = [
    Case(
        name="easy-math",
        input="What is 2 + 2?",
        metadata={
            "category": "math",
            "difficulty": "easy",
            "tags": ["arithmetic"]
        }
    ),
    Case(
        name="hard-math",
        input="Solve x^2 + 5x + 6 = 0",
        metadata={
            "category": "math",
            "difficulty": "hard",
            "tags": ["algebra"]
        }
    )
]

# 메타데이터로 필터링한다 (Case.metadata의 기본값은 None이므로 `or {}`로 방어한다)
easy_cases = [c for c in cases if (c.metadata or {}).get("difficulty") == "easy"]
```

### 이름 규칙

```python
# 패턴: {category}-{subcategory}-{number}
Case(name="knowledge-geography-001", input="..."),
Case(name="math-arithmetic-001", input="..."),
```

## 여러 실험 관리하기

### 실험 컬렉션

```python
import asyncio

from strands_evals import Experiment

experiments = {
    "baseline": Experiment(cases=baseline_cases, evaluators=[...]),
    "with_tools": Experiment(cases=tool_cases, evaluators=[...]),
    "edge_cases": Experiment(cases=edge_cases, evaluators=[...])
}

# 모두 실행한다
async def main():
    for name, exp in experiments.items():
        print(f"Running {name}...")
        report = await exp.run_evaluations_async(task_function)

asyncio.run(main())
```

### 실험 합치기

```python
# 여러 실험의 케이스를 합친다
combined = Experiment(
    cases=exp1.cases + exp2.cases + exp3.cases,
    evaluators=[OutputEvaluator()]
)
```

### 서로 다른 실험의 리포트 합치기

실험에 평가자(Evaluator)가 여러 개 있어도 `run_evaluations`는 하나의 `EvaluationReport`를 반환한다. `report.cases`의 각 행에는 그 행을 만든 평가자 이름이 `evaluator` 키로 들어 있다.

별도로 실행한 여러 실험의 리포트를 하나의 표로 합치고 싶다면 `EvaluationReport.flatten`을 쓴다.

```python
import asyncio

async def main():
    report_a = await experiment_a.run_evaluations_async(task_function)
    report_b = await experiment_b.run_evaluations_async(task_function)

    from strands_evals.types.evaluation_report import EvaluationReport
    combined = EvaluationReport.flatten([report_a, report_b])
    combined.run_display()  # 두 실행의 모든 케이스를 한 표에 보여 준다

asyncio.run(main())
```

## 실험 수정하기

### 케이스 추가

`Experiment.cases`는 읽을 때 깊은 복사본(deep copy)을 반환한다. 그래서 프로퍼티에 대고 `.append` / `.extend`를 호출하면 아무 오류 없이 변경이 버려진다. setter로 리스트를 통째로 교체해야 한다.

```python
# 케이스 하나 추가
experiment.cases = experiment.cases + [new_case]

# 여러 개 추가
experiment.cases = experiment.cases + additional_cases
```

> 💡 **이해 포인트:** `experiment.cases.append(x)`는 복사본에 추가하고 끝나므로 원본 실험에는 반영되지 않는다. 오류가 나지 않아 실수하기 쉬운 부분이다.

### 평가자 교체

```python
from strands_evals.evaluators import HelpfulnessEvaluator

# 평가자를 교체한다
experiment.evaluators = [
    OutputEvaluator(),
    HelpfulnessEvaluator()
]
```

## 세션 ID

각 케이스는 고유한 세션 ID를 자동으로 받는다.

```python
case = Case(input="test")
print(case.session_id)  # 자동 생성된 UUID

# 직접 지정할 수도 있다
case = Case(input="test", session_id="custom-123")
```

## 모범 사례

### 1. 설명적인 이름 사용

```python
# 좋음
Case(name="customer-service-refund-request", input="...")

# 덜 유용함
Case(name="test1", input="...")
```

### 2. 풍부한 메타데이터 포함

```python
Case(
    name="complex-query",
    input="...",
    metadata={
        "category": "customer_service",
        "difficulty": "medium",
        "expected_tools": ["search_orders"],
        "created_date": "2025-01-15"
    }
)
```

### 3. 실험 버전 관리

```python
experiment.to_file("experiment_v1.json")
experiment.to_file("experiment_v2.json")

# 또는 타임스탬프 사용
from datetime import datetime
timestamp = datetime.now().strftime("%Y%m%d_%H%M%S")
experiment.to_file(f"experiment_{timestamp}.json")
```

## 관련 문서

- [직렬화(Serialization)](serialization.md): 실험 저장과 불러오기
- [실험 생성기(Experiment Generator)](../experiment_generator.md): 실험 자동 생성
- [퀵스타트 가이드(Quickstart Guide)](../quickstart.md): 실험 시작하기

## 핵심 정리

- 케이스에 `metadata`를 달고 `(c.metadata or {})`로 안전하게 필터링한다.
- 여러 실험은 dict로 모아 실행하고, 케이스는 리스트 덧셈으로 합칠 수 있다.
- `run_evaluations`는 평가자가 여럿이어도 리포트 하나를 반환하며, 행마다 `evaluator` 키가 붙는다. 실험 간 리포트는 `EvaluationReport.flatten`으로 합친다.
- `experiment.cases`는 깊은 복사본이므로 `experiment.cases = experiment.cases + [...]`처럼 setter로 교체한다.
- 케이스마다 UUID 세션 ID가 자동 생성되며, `session_id`로 직접 지정할 수도 있다.
