# 태스크 데코레이터 (Task Decorator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/how-to/eval_task/

**한눈에 보기**

- `@eval_task` 데코레이터를 붙이면 평가용 태스크 함수(task function)에 필요한 텔레메트리 설정, 세션 매핑, 결과 정규화를 직접 작성하지 않아도 된다.
- 함수는 `Agent`, `str`, `dict` 중 하나를 반환하면 되고, 인자를 받지 않거나 `Case` 하나를 받을 수 있다.
- 궤적(trajectory)이 필요한 평가자에는 `TracedHandler`를 넘겨 OpenTelemetry 스팬을 자동으로 `Session`으로 바꾼다.
- `EvalTaskHandler`를 상속해 실행 전후 동작을 직접 정의할 수도 있다.

---

텔레메트리 연결, 세션 매핑, 결과 정규화 코드를 직접 짜지 않고도 평가 태스크 함수를 만들 수 있다. 함수에 `@eval_task`를 붙이면 이런 반복 코드(boilerplate)를 데코레이터가 대신 처리한다.

## 기본 사용법

가장 단순한 형태는 `Agent`를 반환하는 것이다. 데코레이터가 반환된 에이전트를 `case.input`으로 자동 호출한다.

```python
from strands import Agent
from strands_evals import eval_task, Case, Experiment
from strands_evals.evaluators import OutputEvaluator

@eval_task()
def my_task():
    return Agent(model="global.anthropic.claude-sonnet-5", callback_handler=None)

cases = [Case(name="greeting", input="Hello!")]
evaluator = OutputEvaluator(rubric="Score 1.0 if friendly. Score 0.0 otherwise.")
experiment = Experiment(cases=cases, evaluators=[evaluator])
report = experiment.run_evaluations(my_task)
```

## 동작 방식

데코레이터는 함수를 감싸서 `Experiment.run_evaluations`가 올바른 형식의 태스크 호출 가능 객체(callable)를 받도록 만든다. 데코레이터를 붙인 함수는 다음 형태를 지원한다.

| 형태 | 동작 |
| --- | --- |
| **인자 없음** | 케이스마다 한 번씩 함수를 호출하고, 반환된 `Agent`를 `case.input`으로 실행한다 |
| **`Case` 인자 하나** | 케이스별로 도구, 시스템 프롬프트 등을 다르게 구성할 수 있다 |
| **`Agent` 반환** | `case.input`으로 자동 호출된다 |
| **`str` 반환** | 그 문자열이 그대로 출력(output)으로 쓰인다 |
| **`dict` 반환** | 그대로 전달된다(최소한 `"output"` 키가 있어야 한다) |

> 💡 **이해 포인트:** 입력 방식(인자 없음 / `Case` 인자)과 반환 방식(`Agent` / `str` / `dict`)은 서로 독립적으로 조합할 수 있는 두 축이다. 예를 들어 `Case`를 받아 `Agent`를 반환하는 함수도 가능하다.

## 케이스별 커스터마이징

`Case` 파라미터를 받으면 테스트 케이스마다 에이전트 동작을 바꿀 수 있다.

```python
from strands.vended_tools import notebook

@eval_task()
def my_task(case):
    tools = [notebook] if (case.metadata or {}).get("use_notebook") else []
    return Agent(tools=tools, callback_handler=None)

cases = [
    Case(
        name="notes",
        input='Create a notebook named "ideas" with three project ideas.',
        metadata={"use_notebook": True},
    ),
    Case(name="chat", input="Tell me a joke", metadata={"use_notebook": False}),
]
```

위 예시에서는 케이스의 `metadata`에 `use_notebook`이 `True`일 때만 `notebook` 도구를 붙인다. `Case.metadata`는 기본값이 `None`일 수 있어 `(case.metadata or {})`로 방어한다.

## TracedHandler로 트레이스 수집하기

궤적 데이터가 필요한 평가자(`HelpfulnessEvaluator`, `CorrectnessEvaluator` 등)를 쓰려면 `TracedHandler`를 사용한다. 이 핸들러는 OpenTelemetry 스팬(span)을 자동으로 수집해 `Session`으로 매핑한다.

```python
from strands_evals import eval_task, TracedHandler
from strands_evals.evaluators import HelpfulnessEvaluator, CorrectnessEvaluator

@eval_task(TracedHandler())
def my_task():
    return Agent(callback_handler=None)

experiment = Experiment(
    cases=cases,
    evaluators=[HelpfulnessEvaluator(), CorrectnessEvaluator()]
)
report = experiment.run_evaluations(my_task)
```

`TracedHandler`가 처리하는 일은 다음과 같다.

- 각 케이스 실행 전에 스팬 익스포터(span exporter)를 비운다
- 태스크 실행 후 완료된 스팬을 수집한다
- `StrandsInMemorySessionMapper`로 스팬을 `Session`에 매핑한다
- 결과 dict에 그 세션을 `trajectory`로 추가한다

> **주의:** `TracedHandler`는 하나의 스팬 익스포터를 여러 호출에서 공유한다. 순차 실행(`run_evaluations`)이나 `run_evaluations_async(max_workers=1)`과 함께 써야 한다. 동시 실행을 하려면 워커마다 별도의 `TracedHandler` 인스턴스가 필요하다.

> 💡 **이해 포인트:** 익스포터를 공유한 채 여러 케이스를 동시에 돌리면, 한 케이스가 익스포터를 비우거나 스팬을 가져갈 때 다른 케이스의 스팬이 섞이거나 사라질 수 있다. 그래서 동시성 제약이 있다.

## 커스텀 핸들러

`EvalTaskHandler`를 상속하면 직접 핸들러를 만들 수 있다.

```python
from strands_evals import EvalTaskHandler

class MyHandler(EvalTaskHandler):
    def before(self, case):
        print(f"Running case: {case.name}")

    def after(self, case, result):
        processed = super().after(case, result)
        processed["metadata"] = {"custom": True}
        return processed

@eval_task(MyHandler())
def my_task():
    return Agent(callback_handler=None)
```

- `before(case)`: 케이스 실행 전에 호출된다.
- `after(case, result)`: 실행 후 결과를 받아 가공한다. 위 예시는 `super().after()`로 기본 정규화를 먼저 거친 뒤 `metadata`를 추가한다.

## 비교: 데코레이터 사용 전과 후

데코레이터 없이 작성하면 다음과 같다.

```python
from strands import Agent
from strands_evals.telemetry import StrandsEvalsTelemetry
from strands_evals.mappers import StrandsInMemorySessionMapper

telemetry = StrandsEvalsTelemetry().setup_in_memory_exporter()

def task_function(case):
    telemetry.in_memory_exporter.clear()
    agent = Agent(
        trace_attributes={"session.id": case.session_id},
        callback_handler=None
    )
    response = agent(case.input)
    spans = telemetry.in_memory_exporter.get_finished_spans()
    mapper = StrandsInMemorySessionMapper()
    session = mapper.map_to_session(spans, session_id=case.session_id)
    return {"output": str(response), "trajectory": session}
```

데코레이터를 쓰면 다음과 같이 줄어든다.

```python
@eval_task(TracedHandler())
def task_function():
    return Agent(callback_handler=None)
```

## 관련 문서

- [시작하기(Getting Started)](../quickstart.md): 퀵스타트 가이드
- [평가자 개요(Evaluators Overview)](../evaluators/index.md): 사용 가능한 평가자
- [원격 트레이스 프로바이더(Remote Trace Providers)](trace_providers.md): 프로덕션 백엔드의 트레이스 평가

## 핵심 정리

- `@eval_task`는 텔레메트리·세션 매핑·결과 정규화 반복 코드를 없애 주는 데코레이터다.
- 함수는 인자 없음 또는 `Case` 인자를 받을 수 있고, `Agent`/`str`/`dict`(`"output"` 키 필수)를 반환한다.
- 궤적 기반 평가자에는 `@eval_task(TracedHandler())`를 써서 스팬을 `Session`으로 바꿔 `trajectory`에 넣는다.
- `TracedHandler`는 익스포터를 공유하므로 순차 실행 또는 `max_workers=1`에서 쓰고, 동시 실행 시 워커별 인스턴스가 필요하다.
- `EvalTaskHandler`를 상속해 `before`/`after` 훅을 직접 정의할 수 있다.
