# 결과 캐싱 (Result Caching)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/how-to/result_caching/

**한눈에 보기**

- `EvaluationDataStore`는 태스크 실행 결과를 캐시해, 에이전트를 다시 호출하지 않고 같은 데이터로 평가자만 다시 돌릴 수 있게 한다.
- 에이전트 호출이 비싸거나 느리거나 비결정적일 때 쓴다. 에이전트는 한 번만 돌리고 평가자를 반복 개선한다.
- 캐시 키는 `case.name`이므로 모든 케이스 이름이 고유하고 `None`이 아니어야 한다.
- 기본 제공 `LocalFileTaskResultStore`는 케이스당 JSON 파일 하나를 저장하며, `load`/`save` 두 메서드만 구현하면 커스텀 저장소도 만들 수 있다.

---

`EvaluationDataStore`는 태스크 실행 결과를 캐시해서, 에이전트를 다시 호출하지 않고 같은 데이터에 대해 평가자(Evaluator)를 재실행할 수 있게 해 준다. 에이전트 호출이 비싸거나, 느리거나, 결과가 매번 달라지는(non-deterministic) 경우에 유용하다. 에이전트를 한 번 실행해 결과를 캐시한 뒤 평가자를 여러 번 고쳐 가며 돌리면 된다.

## 퀵스타트

```python
import asyncio

from strands_evals import Case, Experiment, LocalFileTaskResultStore
from strands_evals.evaluators import OutputEvaluator

store = LocalFileTaskResultStore("./cached_results")

cases = [
    Case(name="q1", input="What is the capital of France?"),
    Case(name="q2", input="What is 2 + 2?"),
]

experiment = Experiment(cases=cases, evaluators=[OutputEvaluator(rubric="Score 1.0 if correct.")])

async def main():
    # 첫 실행: 태스크를 실행하고 결과를 캐시한다
    report = await experiment.run_evaluations_async(my_task, evaluation_data_store=store)

    # 두 번째 실행: 캐시된 결과를 불러오고 태스크 실행을 건너뛴다
    report = await experiment.run_evaluations_async(my_task, evaluation_data_store=store)

asyncio.run(main())
```

## 동작 방식

`run_evaluations`에 `evaluation_data_store`를 넘기면 다음 순서로 동작한다.

1. 케이스마다 `case.name`을 키로 저장소에 캐시된 결과가 있는지 확인한다.
2. 있으면 캐시된 `EvaluationData`를 그대로 쓰고, 태스크 함수는 호출하지 않는다.
3. 없으면 태스크를 정상적으로 실행하고 그 결과를 저장소에 저장한다.
4. 그다음 평가자가 (캐시된 것이든 새로 만든 것이든) `EvaluationData`에 대해 실행된다.

> **주의:** 결과 저장소를 사용할 때는 모든 케이스가 고유하고 `None`이 아닌 이름을 가져야 한다. 실험(Experiment)은 실행 전에 이를 검증한다.

> 💡 **이해 포인트:** 캐시 키가 케이스 이름뿐이므로, 에이전트 코드나 케이스 입력을 바꿨는데 이름이 같으면 예전 캐시가 그대로 쓰인다. 에이전트를 바꿔 다시 실행하고 싶다면 캐시 디렉터리를 비우거나 다른 디렉터리를 지정해야 한다.

## LocalFileTaskResultStore

기본 제공되는 `LocalFileTaskResultStore`는 디렉터리 안에 케이스당 JSON 파일 하나를 저장한다.

```python
from strands_evals import LocalFileTaskResultStore

store = LocalFileTaskResultStore("./my_cache")
# 생성되는 파일: ./my_cache/q1.json, ./my_cache/q2.json 등
```

각 파일에는 전체 `EvaluationData`(input, output, trajectory, 환경 상태 등)가 JSON으로 직렬화되어 들어 있다.

## 커스텀 저장소

어떤 스토리지 백엔드든 `EvaluationDataStore` 프로토콜을 구현하면 된다.

```python
from strands_evals.evaluation_data_store import EvaluationDataStore
from strands_evals.types.evaluation import EvaluationData

class S3ResultStore:
    def __init__(self, bucket: str, prefix: str):
        self.bucket = bucket
        self.prefix = prefix

    def load(self, case_name: str) -> EvaluationData | None:
        # S3에서 가져오고, 없으면 None을 반환한다
        ...

    def save(self, case_name: str, result: EvaluationData) -> None:
        # S3에 업로드한다
        ...
```

프로토콜이 요구하는 메서드는 두 개뿐이다.

| 메서드 | 시그니처 | 역할 |
| --- | --- | --- |
| `load` | `load(case_name) -> EvaluationData \| None` | 캐시된 결과를 반환하고, 없으면 `None` |
| `save` | `save(case_name, result) -> None` | 결과를 저장 |

> 💡 **이해 포인트:** 예시의 `S3ResultStore`는 `EvaluationDataStore`를 상속하지 않는다. 프로토콜(구조적 타이핑)이라서 두 메서드의 형태만 맞으면 된다.

## 관련 문서

- [태스크 데코레이터(Task Decorator)](eval_task.md): 태스크 함수 반복 코드 줄이기
- [실험 관리(Experiment Management)](experiment_management.md): 실험 저장과 불러오기
- [직렬화(Serialization)](serialization.md): 실험 직렬화 형식

## 핵심 정리

- `evaluation_data_store`를 넘기면 태스크 결과를 캐시해 평가자만 반복 실행할 수 있다.
- 캐시 키는 `case.name`이며, 모든 케이스 이름이 고유하고 `None`이 아니어야 한다(실행 전에 검증).
- 캐시가 있으면 태스크 함수는 호출되지 않고, 없으면 실행 후 저장한다.
- `LocalFileTaskResultStore`는 케이스당 JSON 파일 하나에 전체 `EvaluationData`를 저장한다.
- `load`/`save` 두 메서드만 구현하면 S3 같은 커스텀 저장소를 붙일 수 있다.
