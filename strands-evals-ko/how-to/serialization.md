# 직렬화 (Serialization)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/how-to/serialization/

**한눈에 보기**

- Strands Evals는 실험(Experiment)과 리포트(EvaluationReport)를 JSON으로 저장·불러오기 할 수 있다.
- `Experiment.to_file` / `Experiment.from_file`, `to_dict` / `from_dict`로 파일·딕셔너리 변환을 한다.
- 커스텀 평가자는 불러올 때 `custom_evaluators`로 클래스를 넘겨야 복원된다.
- 리포트는 `report.to_file`로 통째로 저장하거나 필요한 필드만 골라 JSON으로 쓸 수 있다.

---

Strands Evals는 실험과 리포트를 JSON으로 직렬화하는 기능을 제공한다. 이를 이용해 평가 작업을 저장하고, 불러오고, 버전 관리하고, 공유할 수 있다.

## 실험 저장하기

```python
from strands_evals import Experiment

# 파일로 저장
experiment.to_file("my_experiment.json")
experiment.to_file("my_experiment")  # .json이 자동으로 붙는다

# 상대 경로
experiment.to_file("experiments/baseline.json")

# 절대 경로
experiment.to_file("/path/to/experiments/baseline.json")
```

## 실험 불러오기

```python
# 파일에서 불러오기
experiment = Experiment.from_file("my_experiment.json")

print(f"Loaded {len(experiment.cases)} cases")
print(f"Evaluators: {[e.get_type_name() for e in experiment.evaluators]}")
```

## 커스텀 평가자

커스텀 평가자(Evaluator) 클래스를 쓴 실험은 불러올 때 그 클래스를 함께 넘긴다.

```python
from strands_evals.evaluators import Evaluator
from strands_evals.types.evaluation import EvaluationOutput

class CustomEvaluator(Evaluator):
    def evaluate(self, evaluation_case):
        # 커스텀 로직: 반드시 list[EvaluationOutput]을 반환해야 한다
        return [EvaluationOutput(score=1.0, test_pass=True, reason="...")]

# 커스텀 평가자와 함께 저장
experiment = Experiment(
    cases=cases,
    evaluators=[CustomEvaluator()]
)
experiment.to_file("custom.json")

# 커스텀 평가자 클래스를 넘겨서 불러오기
loaded = Experiment.from_file(
    "custom.json",
    custom_evaluators=[CustomEvaluator]
)
```

> 💡 **이해 포인트:** JSON 파일에는 평가자의 타입 이름과 설정만 들어가고 파이썬 코드는 들어가지 않는다. 그래서 SDK가 기본으로 모르는 클래스는 `custom_evaluators`로 알려 줘야 역직렬화할 수 있다. 인스턴스가 아니라 클래스 자체(`CustomEvaluator`)를 넘긴다는 점에 주의한다.

## 딕셔너리 변환

```python
# 딕셔너리로 변환
experiment_dict = experiment.to_dict()

# 딕셔너리에서 생성
experiment = Experiment.from_dict(experiment_dict)

# 커스텀 평가자와 함께
experiment = Experiment.from_dict(
    experiment_dict,
    custom_evaluators=[CustomEvaluator]
)
```

## 리포트 저장하기

`run_evaluations`는 하나의 `EvaluationReport`를 반환한다. 실험에 평가자가 여러 개면 `report.cases`의 각 행에 그 행을 만든 평가자 이름이 `evaluator` 키로 들어간다. 평가자별로 걸러야 할 때 이 키를 쓰면 된다.

```python
import asyncio

# 평가 실행
async def main():
    report = await experiment.run_evaluations_async(task_function)

    # 전체 리포트를 바로 저장한다 (JSON으로 쓰며, .json이 없으면 붙인다)
    report.to_file("report")

    # 또는 원하는 JSON 페이로드를 직접 만든다
    import json

    report_data = {
        "overall_score": report.overall_score,
        "scores": report.scores,
        "test_passes": report.test_passes,
        "reasons": report.reasons,
        "cases": report.cases,
    }

    with open("report_summary.json", "w") as f:
        json.dump(report_data, f, indent=2)

asyncio.run(main())
```

예시에서 사용한 리포트 필드는 다음과 같다.

| 필드 | 내용 |
| --- | --- |
| `overall_score` | 전체 점수 |
| `scores` | 점수 목록 |
| `test_passes` | 통과 여부 목록 |
| `reasons` | 판정 이유 목록 |
| `cases` | 케이스별 행(각 행에 `evaluator` 키 포함) |

## 버전 관리 전략

### 타임스탬프 버전

```python
from datetime import datetime

timestamp = datetime.now().strftime("%Y%m%d_%H%M%S")
experiment.to_file(f"experiment_{timestamp}.json")
```

### 시맨틱 버전

```python
experiment.to_file("experiment_v1.json")
experiment.to_file("experiment_v2.json")
```

## 파일 정리하기

### 디렉터리 구조

```
experiments/
├── baseline/
│   ├── experiment.json
│   └── reports/
├── iteration_1/
│   ├── experiment.json
│   └── reports/
└── final/
    ├── experiment.json
    └── reports/
```

### 구조에 맞춰 저장하기

```python
from pathlib import Path

base_dir = Path("experiments/iteration_1")
base_dir.mkdir(parents=True, exist_ok=True)

# 실험 저장
experiment.to_file(base_dir / "experiment.json")

# 리포트 저장
reports_dir = base_dir / "reports"
reports_dir.mkdir(exist_ok=True)
```

## 실험과 리포트 함께 저장하기

```python
import asyncio
from pathlib import Path

def save_with_report(experiment, report, base_name):
    base_path = Path(f"evaluations/{base_name}")
    base_path.mkdir(parents=True, exist_ok=True)

    # 실험 정의와 리포트를 나란히 저장한다
    experiment.to_file(str(base_path / "experiment.json"))
    report.to_file(str(base_path / "report.json"))

# 사용 예
async def main():
    report = await experiment.run_evaluations_async(task_function)
    save_with_report(experiment, report, "baseline_20250115")

asyncio.run(main())
```

## 오류 처리

```python
from pathlib import Path

def safe_load(path, custom_evaluators=None):
    try:
        file_path = Path(path)
        
        if not file_path.exists():
            raise FileNotFoundError(f"File not found: {path}")
        
        if file_path.suffix != ".json":
            raise ValueError(f"Expected .json file, got: {file_path.suffix}")
        
        experiment = Experiment.from_file(path, custom_evaluators=custom_evaluators)
        print(f"Loaded {len(experiment.cases)} cases")
        return experiment

    except Exception as e:
        print(f"Failed to load: {e}")
        return None
```

파일 존재 여부와 확장자를 먼저 확인한 뒤 불러오고, 실패하면 메시지를 출력하고 `None`을 반환하는 패턴이다.

## 모범 사례

### 1. 일관된 이름 사용

```python
# 좋음
experiment.to_file("customer_service_baseline_v1.json")

# 덜 유용함
experiment.to_file("test.json")
```

### 2. 불러온 뒤 검증하기

```python
experiment = Experiment.from_file("experiment.json")

assert len(experiment.cases) > 0, "No cases loaded"
assert len(experiment.evaluators) > 0, "No evaluators loaded"
```

### 3. 메타데이터 포함하기

```python
experiment_data = experiment.to_dict()
experiment_data["metadata"] = {
    "created_date": datetime.now().isoformat(),
    "description": "Baseline evaluation",
    "version": "1.0"
}

with open("experiment.json", "w") as f:
    json.dump(experiment_data, f, indent=2)
```

## 관련 문서

- [실험 관리(Experiment Management)](experiment_management.md): 실험 정리
- [실험 생성기(Experiment Generator)](../experiment_generator.md): 실험 생성
- [퀵스타트 가이드(Quickstart Guide)](../quickstart.md): Strands Evals 시작하기

## 핵심 정리

- `to_file`/`from_file`로 실험을 JSON 파일로 저장·불러오며, 확장자가 없으면 `.json`이 자동으로 붙는다.
- `to_dict`/`from_dict`로 딕셔너리와 상호 변환할 수 있다.
- 커스텀 평가자는 불러올 때 `custom_evaluators=[클래스]`로 넘겨야 복원된다.
- 리포트는 `report.to_file`로 저장하며, 평가자가 여럿이면 `report.cases`의 `evaluator` 키로 구분한다.
- 타임스탬프·시맨틱 버전과 디렉터리 구조로 실험과 리포트를 함께 관리하고, 불러온 뒤에는 케이스·평가자 수를 검증한다.
