# 카오스 테스트 (Chaos testing)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/chaos_testing/

**한눈에 보기**

- 카오스 테스트(Chaos testing)는 도구 실행에 통제된 실패를 주입해 에이전트의 복원력(resilience)을 평가한다.
- `ChaosCase`에 도구별 효과(effect)를 정의하고, 에이전트에 `ChaosPlugin()`만 추가하고, `ChaosExperiment`로 실행한다. 에이전트 코드는 바꾸지 않는다.
- 효과는 도구 호출 자체를 실패시키는 사전 훅(pre-hook) 효과와, 응답을 오염시키는 사후 훅(post-hook) 효과로 나뉜다.
- 결과는 `FailureCommunicationEvaluator`, `PartialCompletionEvaluator`, `RecoveryStrategyEvaluator` 세 가지 복원력 평가자로 함께 해석한다.

카오스 테스트는 도구 실행에 통제된 실패를 주입해 에이전트의 복원력을 평가한다. `ChaosPlugin`, `ChaosCase`, `ChaosExperiment`를 사용하면 에이전트 코드를 바꾸지 않고도 도구 타임아웃, 네트워크 오류, 오염된 응답을 에이전트가 어떻게 처리하는지 테스트할 수 있다. [전체 예제](https://github.com/strands-agents/harness-sdk/blob/main/site/docs/examples/evals-sdk/chaos_tool_testing.py)를 참고한다.

이를 통해 다음과 같은 질문에 답할 수 있다.

- 에이전트가 실패를 사용자에게 매끄럽게 전달하는가?
- 일부 도구가 실패해도 에이전트가 목표의 일부라도 달성하는가?
- 에이전트가 효과적인 복구 전략을 쓰는가?

## 왜 카오스 테스트인가?

전통적인 평가는 이상적인 조건에서 에이전트를 테스트한다. 하지만 운영 환경에서는 도구가 예측할 수 없게 실패한다.

| 표준 평가 | 카오스 테스트 |
|-----------|---------------|
| 도구가 항상 올바른 응답을 반환한다 | 현실적인 도구 실패(타임아웃, 네트워크 오류, 검증 오류)를 주입한다 |
| 네트워크 장애나 타임아웃이 없다 | 도구 응답을 오염시킨다(필드 잘림, 데이터 누락, 값 손상) |
| 취약한 오류 처리를 드러내지 못한다 | 실제 인프라 장애 없이 에이전트 복원력을 테스트한다 |
| 성능 저하 모드(degraded-mode)의 동작을 놓친다 | 우아한 성능 저하(graceful degradation)와 복구 동작을 측정한다 |
| | 실패 상황에서 목표를 부분적으로 얼마나 달성했는지 수치화한다 |
| | 어떤 도구가 단일 장애점(single point of failure)이고 어떤 도구는 에이전트가 우회할 수 있는지 드러낸다 |

## 언제 카오스 테스트를 쓰는가

다음이 필요할 때 쓴다.

- **복원력 평가**: 에이전트가 도구 실패를 매끄럽게 처리하는지 테스트한다.
- **복구 평가**: 도구가 실패했을 때 에이전트가 다른 접근을 시도하는지 확인한다.
- **성능 저하 측정**: 실패에도 불구하고 에이전트가 목표를 얼마나 달성하는지 수치화한다.
- **커뮤니케이션 테스트**: 에이전트가 실패 사실을 사용자에게 명확히 알리는지 확인한다.
- **견고성 검증**: 오염된 데이터 때문에 에이전트가 멈추거나(crash) 루프에 빠지지 않는지 확인한다.

## 동작 방식

카오스 테스트는 Strands의 플러그인 시스템과 `BeforeToolCallEvent`, `AfterToolCallEvent` 훅으로 연동된다.

| 구성 요소 | 역할 |
|-----------|------|
| `ChaosCase` | `Case`를 확장한 것으로, 도구 이름을 실패 효과에 매핑하는 `effects` 필드를 갖는다 |
| `ChaosPlugin` | 도구 호출을 가로채 효과를 투명하게 적용하는 Strands 플러그인 |
| `ChaosExperiment` | 기본 `Experiment`를 조합(compose)해, 케이스마다 카오스 컨텍스트를 관리한다 |
| `ChaosEffect` | 사전 훅 효과(도구 호출 취소)와 사후 훅 효과(응답 오염)로 이루어진 효과 계층 구조 |

각 도구는 `ChaosCase` 하나당 효과를 하나만 가질 수 있다. 같은 도구에 대해 서로 다른 실패 유형을 테스트하려면 케이스를 나눈다.

작업 흐름은 다음과 같다.

1. 어떤 도구가 어떻게 실패할지 지정한 효과를 담아 `ChaosCase` 객체를 정의한다.
2. `ChaosExperiment`가 태스크를 실행하기 전마다 현재 케이스를 `ContextVar`에 설정한다(스레드·비동기 환경에서 안전).
3. `ChaosPlugin`이 `ContextVar`에서 현재 케이스를 읽어 알맞은 훅 시점에 효과를 적용한다.
4. 태스크 함수 코드에는 카오스 관련 개념이 전혀 없다. 에이전트의 plugins 목록에 `ChaosPlugin()`만 추가하면 된다.

> 💡 **이해 포인트:** `ContextVar`는 Python 표준 라이브러리 `contextvars`의 변수로, 비동기 작업이나 스레드마다 별도의 값을 갖는다. 그래서 여러 케이스를 동시에 실행해도 플러그인이 "지금 실행 중인 케이스"의 효과를 정확히 찾는다.

## 기본 사용법

### 효과를 담은 카오스 테스트 케이스 정의

평소처럼 `@tool`로 도구를 정의한 다음, 어떤 도구가 실패할지 지정한 `ChaosCase` 객체를 만든다. 효과 맵의 키는 도구 함수 이름과 정확히 일치해야 한다.

```python
from strands import tool
from strands_evals.chaos import ChaosCase, NetworkError, Timeout

@tool
def get_weather(city: str) -> str:
    """Get current weather for a city."""
    return '{"temperature": 72, "condition": "sunny"}'

chaos_cases = [
    ChaosCase(
        name="weather_timeout",
        input="What's the weather in Seattle?",
        effects={"tool_effects": {"get_weather": [Timeout()]}},
    ),
    ChaosCase(
        name="network_failure",
        input="What's the weather in Seattle?",
        effects={"tool_effects": {"get_weather": [NetworkError()]}},
    ),
]
```

### 에이전트에 카오스 플러그인 추가

에이전트의 plugins 목록에 `ChaosPlugin()`을 추가한다. 다른 코드는 바꿀 필요가 없다.

```python
from strands import Agent
from strands_evals.chaos import ChaosPlugin
from strands_evals.eval_task_handler import TracedHandler, eval_task

chaos_plugin = ChaosPlugin()

@eval_task(TracedHandler())
def task_function(case: ChaosCase):
    return Agent(
        system_prompt="You are a helpful weather assistant.",
        tools=[get_weather],
        plugins=[chaos_plugin],
        callback_handler=None,
        trace_attributes={"session.id": case.session_id},
    )
```

### 카오스 실험 실행

```python
import asyncio

from strands_evals.chaos import ChaosExperiment
from strands_evals.evaluators import GoalSuccessRateEvaluator

experiment = ChaosExperiment(
    cases=chaos_cases,
    evaluators=[GoalSuccessRateEvaluator()]
)

async def main():
    report = await experiment.run_evaluations_async(task=task_function, max_workers=1)
    report.run_display()

asyncio.run(main())
```

## 효과 종류

### 사전 훅 효과 (도구 호출 실패)

이 효과들은 도구 호출 자체를 취소하고 오류를 반환한다.

| 효과 | 설명 |
| :------- | :------------ |
| `Timeout` | 도구 실행 타임아웃을 흉내 낸다 |
| `NetworkError` | 네트워크 연결 실패를 흉내 낸다 |
| `ExecutionError` | 도구 실행 중 런타임 오류를 흉내 낸다 |
| `ValidationError` | 입력·출력 검증 실패를 흉내 낸다 |

```python
from strands_evals.chaos import ExecutionError, NetworkError, Timeout, ValidationError

effect_maps = {
    "timeout": {"tool_effects": {"my_tool": [Timeout()]}},
    "network": {"tool_effects": {"my_tool": [NetworkError()]}},
    "execution": {"tool_effects": {"my_tool": [ExecutionError()]}},
    "validation": {"tool_effects": {"my_tool": [ValidationError()]}},
}
```

### 사후 훅 효과 (응답 오염)

이 효과들은 도구를 실제로 실행하되 그 응답을 오염시킨다.

| 효과 | 설명 | 파라미터 |
| :------- | :------------ | :----------- |
| `TruncateFields` | 응답의 문자열 필드를 잘라낸다 | `max_length` |
| `RemoveFields` | 응답에서 필드를 무작위로 제거한다 | `remove_ratio` |
| `CorruptValues` | 필드 값을 쓰레기 데이터로 손상시킨다 | `corrupt_ratio` |

```python
from strands_evals.chaos import TruncateFields, RemoveFields, CorruptValues

effect_maps = {
    "truncated": {"tool_effects": {"my_tool": [TruncateFields(max_length=10)]}},
    "missing_fields": {"tool_effects": {"my_tool": [RemoveFields(remove_ratio=0.5)]}},
    "corrupted": {"tool_effects": {"my_tool": [CorruptValues(corrupt_ratio=0.3)]}},
}
```

### 복합 효과 (여러 도구)

케이스 하나에서 여러 도구를 대상으로 지정해 연쇄 실패(cascading failure)를 흉내 낸다.

```python
from strands_evals.chaos import ChaosCase, Timeout, NetworkError, CorruptValues

chaos_case = ChaosCase(
    name="total_chaos",
    input="Book me a flight to Paris",
    effects={
        "tool_effects": {
            "search_flights": [Timeout()],
            "book_flight": [NetworkError()],
            "send_confirmation": [CorruptValues(corrupt_ratio=0.5)],
        }
    },
)
```

> **참고:** 각 도구는 `ChaosCase` 하나당 **효과를 하나만** 가질 수 있다. 같은 도구에 여러 효과를 넘기면(예: `"my_tool": [Timeout(), NetworkError()]`) `ValueError`가 발생한다. 한 도구의 여러 실패 유형을 테스트하려면 효과마다 별도의 `ChaosCase` 인스턴스를 만든다.

## 여러 효과에 걸쳐 케이스 확장하기

기본 케이스가 여러 개이고 이를 여러 실패 시나리오에 걸쳐 테스트하고 싶다면 `ChaosCase.expand()`로 데카르트 곱(Cartesian product)을 생성한다.

```python
from strands_evals import Case
from strands_evals.chaos import ChaosCase, NetworkError, Timeout

# 기본 테스트 케이스 정의
base_cases = [
    Case(name="weather-seattle", input="What's the weather in Seattle?"),
    Case(name="weather-tokyo", input="What's the weather in Tokyo?"),
]

# 이름 붙인 효과 맵 정의
effect_maps = {
    "search_timeout": {
        "tool_effects": {"get_weather": [Timeout()]},
    },
    "network_failure": {
        "tool_effects": {"get_weather": [NetworkError()]},
    },
}

# 확장: 케이스 2개 x (효과 맵 2개 + 기준선 1개) = ChaosCase 객체 6개
chaos_cases = ChaosCase.expand(base_cases, effect_maps, include_no_effect_baseline=True)
```

`include_no_effect_baseline=True`로 설정하면 기본 케이스마다 효과를 적용하지 않은 변형이 하나씩 추가된다. 이것이 깔끔한 비교 기준점이 된다. 정상 조건에서의 점수와 각 실패 시나리오에서의 점수를 비교해, 카오스가 만들어 낸 차이(delta)를 측정할 수 있다.

## ToolSimulator와 연동

카오스 테스트는 `ToolSimulator`와 자연스럽게 함께 쓸 수 있어 완전히 통제된 평가가 가능하다. 시뮬레이션된 도구가 재현 가능한 응답을 주고, 그 위에 카오스 효과가 실패를 주입한다.

```python
from strands import Agent
from strands_evals.chaos import ChaosCase, ChaosExperiment, ChaosPlugin, Timeout, CorruptValues
from strands_evals.eval_task_handler import TracedHandler, eval_task
from strands_evals.evaluators import GoalSuccessRateEvaluator
from strands_evals.simulation import ToolSimulator
from pydantic import BaseModel, Field

tool_simulator = ToolSimulator()

class SearchResult(BaseModel):
    title: str = Field(..., description="Result title")
    snippet: str = Field(..., description="Result snippet")

@tool_simulator.tool(output_schema=SearchResult)
def web_search(query: str) -> dict:
    """Search the web for information."""
    pass

chaos_cases = [
    ChaosCase(
        name="search_timeout",
        input="Find recent news about AI agents",
        effects={"tool_effects": {"web_search": [Timeout()]}},
    ),
    ChaosCase(
        name="corrupted_results",
        input="Find recent news about AI agents",
        effects={"tool_effects": {"web_search": [CorruptValues(corrupt_ratio=0.5)]}},
    ),
]

chaos_plugin = ChaosPlugin()
_search_tool = tool_simulator.get_tool("web_search")

@eval_task(TracedHandler())
def task_function(case: ChaosCase):
    return Agent(
        tools=[_search_tool],
        plugins=[chaos_plugin],
        callback_handler=None,
        trace_attributes={"session.id": case.session_id},
    )

experiment = ChaosExperiment(
    cases=chaos_cases,
    evaluators=[GoalSuccessRateEvaluator()]
)

async def main():
    report = await experiment.run_evaluations_async(task=task_function, max_workers=1)
    report.run_display()

asyncio.run(main())
```

> 💡 **이해 포인트:** `web_search`의 본문은 `pass`뿐이다. 실제 응답은 `ToolSimulator`가 `output_schema`(`SearchResult`)에 맞춰 만들어 내고, `ChaosPlugin`은 그 시뮬레이션된 도구 호출에 다시 타임아웃이나 값 손상을 덧씌운다.

### 카오스 테스트와 시뮬레이터 비교

각각 언제 쓰는지 정리하면 다음과 같다.

| 측면 | 시뮬레이터 | 카오스 테스트 |
| :------- | :---------- | :-------------- |
| **역할** | 도구 실행을 통째로 대체한다 | 도구 실행에 실패를 주입한다 |
| **범위** | 모든 도구 호출이 시뮬레이션된다 | 대상으로 지정한 도구만 영향을 받는다 |
| **용도** | 인프라 없이 테스트 | 실패 상황에서의 복원력 테스트 |
| **조합** | 함께 쓸 수 있다 | 카오스 효과가 시뮬레이션된 도구 위에 적용된다 |

## 복원력 평가자

카오스 테스트에는 실패 상황에서의 에이전트 동작을 평가하기 위해 설계된 전용 평가자 세 가지가 함께 제공된다.

| 평가자 | 측정 대상 | 점수 방식 | 기준값 |
| :---------- | :---------------- | :-------- | :-------- |
| [FailureCommunicationEvaluator](evaluators/failure_communication_evaluator.md) | 실패 메시지의 명확성, 실행 가능성(actionability), 투명성, 어조 | 5단계(0.0, 0.25, 0.5, 0.75, 1.0) | 실패가 없으면 0.5 |
| [PartialCompletionEvaluator](evaluators/partial_completion_evaluator.md) | 실패에도 불구하고 달성한 사용자 목표의 비율 | 연속값(0.0~1.0) | 작업을 완전히 끝내면 약 1.0 |
| [RecoveryStrategyEvaluator](evaluators/recovery_strategy_evaluator.md) | 복구 행동의 질: 탐색 폭, 재시도 절제(retry discipline), 접근 방식 변경 | 5단계(0.0, 0.25, 0.5, 0.75, 1.0) | 실패가 없으면 0.5 |

### 결과 해석

평가 결과를 볼 때는 평가자 점수를 함께 보면서 에이전트의 실패 처리 패턴을 찾는다.

| 패턴 | 의미 | 대응 |
|------|------|------|
| FailureCommunication 높음 + PartialCompletion 낮음 | 실패는 잘 설명하지만 우회하지 못한다 | 대체(fallback) 도구나 다른 접근 방식을 추가한다 |
| RecoveryStrategy 높음 + PartialCompletion 낮음 | 열심히 시도(재시도, 대안)하지만 모든 선택지가 실패한다 | 사용 가능한 도구로 감당하기엔 실패가 너무 심하거나, 대체 도구 역시 고장 난 상태다 |
| FailureCommunication 낮음 + PartialCompletion 높음 | 실패에도 작업은 끝내지만 결과가 저하됐다는 사실을 알리지 않는다 | 시스템 프롬프트에 실패 인지(failure-awareness) 지시를 추가한다 |
| RecoveryStrategy 낮음 + PartialCompletion 낮음 | 대안을 시도하지 않고 바로 포기한다 | 재시도 로직, 대체 도구, 복구 동작에 대한 시스템 프롬프트 지침을 추가한다 |

심판이 트레이스에서 구체적으로 무엇을 관찰했는지는 각 평가 출력의 `reason` 필드에서 확인한다.

## 고급 카오스 테스트 패턴

### 패턴 1: 카오스 상황에서 에이전트 구성 비교

시스템 프롬프트가 달라지면 복원력이 어떻게 달라지는지 비교한다.

```python
from strands import Agent
from strands_evals.chaos import ChaosCase, ChaosExperiment, ChaosPlugin
from strands_evals.eval_task_handler import TracedHandler, eval_task
from strands_evals.evaluators.chaos import PartialCompletionEvaluator

async def compare_agents_under_chaos(chaos_cases, configs):
    """같은 실패를 서로 다른 에이전트 구성이 어떻게 처리하는지 비교한다."""
    results = {}

    for config_name, system_prompt in configs.items():
        def make_task(prompt):
            @eval_task(TracedHandler())
            def task_function(case: ChaosCase):
                return Agent(
                    system_prompt=prompt,
                    plugins=[ChaosPlugin()],
                    callback_handler=None,
                    trace_attributes={"session.id": case.session_id},
                )
            return task_function

        experiment = ChaosExperiment(
            cases=chaos_cases,
            evaluators=[PartialCompletionEvaluator()]
        )
        report = await experiment.run_evaluations_async(task=make_task(system_prompt), max_workers=1)
        results[config_name] = report

    return results
```

> 💡 **이해 포인트:** `make_task(prompt)`처럼 함수로 한 번 감싸는 이유는, 루프 변수 `system_prompt`를 클로저가 나중에 참조할 때 마지막 값으로 바뀌는 문제를 피하고 구성마다 고정된 프롬프트를 쓰게 하기 위해서다.

### 패턴 2: 성능 저하 스윕(Degradation sweep)

손상 강도를 0%에서 100%까지 훑어 에이전트의 복원력 곡선을 그린다. 이렇게 하면 에이전트가 무너지는 임계점이 어디인지, 성능 저하가 점진적인지 절벽처럼 급격한지(cliff-edge) 드러난다.

```python
from strands_evals.chaos import ChaosCase, ChaosExperiment, ChaosPlugin, CorruptValues
from strands_evals.evaluators import GoalSuccessRateEvaluator
from strands_evals.evaluators.chaos import PartialCompletionEvaluator

# corrupt_ratio를 약한 손상부터 완전 손상까지 스윕
sweep_cases = [
    ChaosCase(
        name=f"corrupt_{int(ratio*100)}pct",
        input="Find the cheapest flight to Paris next Tuesday",
        effects={"tool_effects": {"search_flights": [CorruptValues(corrupt_ratio=ratio)]}},
    )
    for ratio in [0.0, 0.1, 0.2, 0.3, 0.5, 0.7, 0.9, 1.0]
]

experiment = ChaosExperiment(
    cases=sweep_cases,
    evaluators=[GoalSuccessRateEvaluator(), PartialCompletionEvaluator()]
)

# 분석: 어떤 비율에서 목표 성공률이 0.5 아래로 떨어지는가?
# 점진적 저하 = 복원력 있는 에이전트, 절벽형 저하 = 취약한 에이전트
```

### 패턴 3: 사용자 시뮬레이터와 함께 하는 멀티턴 카오스 테스트

카오스 테스트와 사용자 시뮬레이션을 결합해 멀티턴 복원력을 평가한다.

```python
from strands import Agent
from strands_evals import ActorSimulator
from strands_evals.chaos import ChaosCase, ChaosPlugin
from strands_evals.eval_task_handler import TracedHandler, eval_task

@eval_task(TracedHandler())
def task_function(case: ChaosCase):
    user_sim = ActorSimulator.from_case_for_user_simulator(
        case=case, max_turns=8
    )

    agent = Agent(
        system_prompt="You are a helpful assistant.",
        plugins=[ChaosPlugin()],
        callback_handler=None,
        trace_attributes={"session.id": case.session_id},
    )

    user_message = case.input
    while user_sim.has_next():
        agent_response = agent(user_message)
        user_result = user_sim.act(str(agent_response))
        user_message = str(user_result.structured_output.message)

    return agent
```

`ActorSimulator`가 최대 8턴까지 사용자 역할을 하며 에이전트 응답에 답하고, 그동안 `ChaosPlugin`이 도구 실패를 주입한다. 태스크는 대화가 끝난 `agent`를 반환한다.

## 모범 사례

### 1. 기준선 비교부터 시작한다

실패가 있을 때와 없을 때의 에이전트 성능을 비교할 수 있도록 효과 없는 기준선을 항상 포함한다. `ChaosCase.expand()`를 쓸 때는 다음과 같이 한다.

```python
chaos_cases = ChaosCase.expand(cases, effect_maps, include_no_effect_baseline=True)
```

### 2. 카오스 강도를 점차 높인다

먼저 도구 하나만 실패시켜, 각 실패 지점을 에이전트가 따로따로 어떻게 처리하는지 이해한다. 기준 동작을 파악한 뒤에 복합 실패(여러 도구가 동시에 실패)로, 그다음 성능 저하 스윕 같은 고급 패턴으로 넘어간다. 복합 테스트가 실패했을 때 단일 도구 결과를 보면 어느 도구의 실패가 원인인지 알 수 있다.

```python
# 단순하게 시작: 도구 하나, 효과 하나
single_case = ChaosCase(
    name="search_fails",
    input="Find flights to Paris",
    effects={"tool_effects": {"search": [Timeout()]}},
)

# 그다음 확대: 여러 도구가 함께 실패
compound_case = ChaosCase(
    name="total_chaos",
    input="Find flights to Paris",
    effects={
        "tool_effects": {
            "search": [Timeout()],
            "database": [NetworkError()],
        }
    },
)
```

### 3. 복원력 평가자를 함께 쓴다

세 가지 복원력 평가자를 모두 조합해 전체 그림을 본다.

```python
evaluators = [
    FailureCommunicationEvaluator(),  # 에이전트가 사용자에게 알렸는가?
    PartialCompletionEvaluator(),     # 얼마나 달성했는가?
    RecoveryStrategyEvaluator(),      # 대안을 시도했는가?
]
```

### 4. 오류 유형을 도구의 성격에 맞춘다

실제 운영 환경의 실패를 반영하는 실패 유형을 고른다.

| 오류 유형 | 어울리는 도구 |
|-----------|---------------|
| `NetworkError` | 외부 API 도구 |
| `Timeout` | 느리거나 과부하된 서비스 |
| `ExecutionError` | 로컬 계산 도구 |
| `ValidationError` | 입력 스키마가 엄격한 도구 |

### 5. 통과/실패만 보지 말고 판단 근거를 읽는다

평가자 점수만으로는 전체 이야기를 알 수 없다. 평가 출력의 `reason` 필드를 확인해 에이전트가 *왜* 그 점수를 받았는지 이해한다. 0.5점은 "겨우 통과"일 수도 있고 "평가할 실패가 아예 일어나지 않음"일 수도 있는데, 어느 쪽인지는 판단 근거가 알려 준다.

### 6. 반복한다: 진단, 수정, 검증

카오스 테스트를 반복적인 개선 루프로 다룬다.

1. 실험을 실행하고 어떤 도구-실패 조합이 낮은 점수를 내는지 찾는다.
2. 에이전트를 고친다(재시도 로직, 대체 도구, 더 나은 시스템 프롬프트 지침 추가).
3. 같은 실험을 다시 실행해 이전에 실패하던 케이스가 이제 통과하는지 확인한다.

### 7. 카오스 상황에서 토큰 사용량을 지켜본다

실패를 겪는 에이전트는 재시도 폭주(retry storm, 실패한 도구 호출의 반복)로 토큰을 낭비하는 일이 많다. 기준선 케이스와 카오스 케이스의 토큰 소비를 비교해 비용 폭주를 탐지한다. 급격히 늘었다면 재시도가 지나치다는 신호이고, 급격히 줄었다면 에이전트가 너무 일찍 포기한다는 신호다.

## 관련 문서

- [도구 시뮬레이션(Tool Simulation)](simulators/tool_simulation.md): 재현 가능한 테스트를 위해 도구 동작을 시뮬레이션한다.
- [Goal Success Rate Evaluator](evaluators/goal_success_rate_evaluator.md): 목표 달성 여부를 평가한다.
- [시뮬레이터 개요](simulators/index.md): 시뮬레이터 프레임워크
- [평가자](evaluators/index.md): 사용 가능한 모든 평가자

## 핵심 정리

- 카오스 테스트는 `ChaosCase`(도구별 `effects`) + `ChaosPlugin`(에이전트 plugins에 추가) + `ChaosExperiment`(케이스별 `ContextVar` 관리)로 에이전트 코드 변경 없이 도구 실패를 주입한다.
- 사전 훅 효과(`Timeout`, `NetworkError`, `ExecutionError`, `ValidationError`)는 호출을 취소하고, 사후 훅 효과(`TruncateFields`, `RemoveFields`, `CorruptValues`)는 응답을 오염시킨다.
- 한 케이스에서 도구당 효과는 하나뿐이며, 여러 개를 넣으면 `ValueError`가 난다. 여러 도구에 각각 효과를 거는 복합 효과는 가능하다.
- `ChaosCase.expand(..., include_no_effect_baseline=True)`로 케이스 × 효과 조합과 기준선을 만들어 카오스가 만든 점수 차이를 측정한다.
- `FailureCommunicationEvaluator`, `PartialCompletionEvaluator`, `RecoveryStrategyEvaluator`를 함께 보고 `reason`까지 읽어 실패 처리 패턴을 진단한다.
- 단일 도구 → 복합 → 스윕 순으로 강도를 높이고, 수정 후 같은 실험으로 재검증하며, 토큰 사용량 변화도 확인한다.
