# 시뮬레이터 개요 (Simulators)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/simulators/

**한눈에 보기**

- 시뮬레이터(Simulator)는 입력/출력 한 쌍이 아니라 **상호작용 전체**로 에이전트를 평가한다. 멀티턴 대화를 이끌고, 도구 응답을 런타임에 생성한다.
- Strands Evals는 두 가지를 제공한다. `ActorSimulator`는 가상의 사용자(또는 다른 대화 참여자)를 연기하고, `ToolSimulator`는 에이전트가 호출하는 도구를 대신한다.
- 시뮬레이터가 대화를 만들고, 평가기(Evaluator)가 그 대화의 품질을 평가하는 식으로 함께 쓴다.
- 명확한 목표(`task_description`), 적절한 턴 한도(`max_turns`), 여러 평가기 조합이 모범 사례다.

---

시뮬레이터는 입력/출력 한 쌍이 아니라 상호작용 전체에 걸쳐 에이전트를 평가한다. 멀티턴 대화를 이끌고 도구 응답을 런타임에 생성하므로, 에이전트가 대화를 어떻게 다루고 목표를 향해 어떻게 나아가는지 테스트할 수 있다. Strands Evals는 두 가지 시뮬레이터를 제공한다. `ActorSimulator`는 가상의 사용자(또는 다른 어떤 대화 참여자)를 연기하고, `ToolSimulator`는 에이전트가 호출하는 도구를 대신한다.

## 왜 시뮬레이터가 필요한가

전통적인 평가 방식은 대화형 에이전트를 평가할 때 한계가 있다.

**정적 평가기(Static Evaluators):**

- 입력/출력 한 쌍만 평가한다
- 멀티턴 대화 흐름을 테스트할 수 없다
- 맥락에 따라 달라지는 행동을 놓친다
- 목표 지향적인 상호작용을 포착하지 못한다

**시뮬레이터:**

- 동적인 멀티턴 대화를 생성한다
- 에이전트의 행동에 맞춰 응답을 바꾼다
- 현실적인 시나리오에서 목표 달성 여부를 테스트한다
- 대화 흐름과 맥락 유지를 평가한다
- 미리 정해 둔 스크립트 없이 테스트할 수 있다
- 실제 인프라 없이 도구 동작을 시뮬레이션한다

## 언제 시뮬레이터를 쓰는가

다음이 필요할 때 시뮬레이터를 쓴다.

- **멀티턴 대화 평가**: 여러 대화 턴에 걸쳐 에이전트를 테스트한다
- **목표 달성 평가**: 에이전트가 대화를 통해 사용자 목표를 이룰 수 있는지 확인한다
- **대화 흐름 테스트**: 에이전트가 맥락과 후속 질문을 어떻게 다루는지 평가한다
- **다양한 상호작용 생성**: 여러 대화 패턴을 자동으로 만든다
- **스크립트 없는 평가**: 미리 정한 대화 경로 없이 에이전트를 테스트한다
- **실제 사용자 시뮬레이션**: 현실적인 사용자 행동 패턴을 생성한다
- **인프라 없이 도구 사용 테스트**: 실제 API, 데이터베이스, 서비스 없이 에이전트의 도구 사용 행동을 평가한다

## ActorSimulator

`ActorSimulator`는 Strands Evals의 핵심 시뮬레이터 클래스다. 여기서 "액터(actor)"란 대화에 참여하는 모든 존재를 말한다. 사용자, 고객 지원 담당자, 도메인 전문가, 적대적 테스터 등 대화를 주고받는 무엇이든 될 수 있다. 시뮬레이터는 액터 프로필(actor profile)을 가지고, 대화 기록을 바탕으로 응답을 생성하며, 목표 달성 여부를 추적한다. 프로필과 시스템 프롬프트를 바꾸면 시뮬레이터가 연기하는 대상이 바뀐다.

### 사용자 시뮬레이션

`ActorSimulator`의 가장 흔한 용도는 **사용자 시뮬레이션(user simulation)**이다. 평가 중에 에이전트와 상호작용하는 현실적인 최종 사용자를 연기하는 것이다. 문서가 주로 다루는 사용 사례도 이것이다.

전체 과정은 [사용자 시뮬레이션 가이드](user_simulation.md)를 참고한다.

### 다른 액터 유형

사용자가 아닌 다른 액터를 시뮬레이션하려면 커스텀 프로필을 제공한다. 같은 클래스로 다음을 모두 다룰 수 있다.

- **고객 지원 담당자**: 에이전트 대 에이전트 상호작용을 테스트한다
- **도메인 전문가**: 전문 지식이 필요한 대화를 시뮬레이션한다
- **적대적 액터(Adversarial Actors)**: 에이전트가 적대적이거나 형식이 잘못된 입력, 엣지 케이스를 어떻게 처리하는지 테스트한다
- **내부 직원**: 사내 도구 워크플로를 평가한다

## ToolSimulator

`ToolSimulator`는 에이전트가 호출하는 도구를 대신한다. 실제 함수를 실행하는 대신 LLM에게 스키마에 맞는 응답을 생성하게 하고, 호출 사이에 상태를 유지해 관련 도구끼리 일관성을 지킨다.

실제 도구가 라이브 인프라를 필요로 할 때, 평가를 위해 동작을 제어할 수 있어야 할 때, 도구가 아직 개발 중일 때 쓴다.

```python
from typing import Any
from pydantic import BaseModel, Field
from strands import Agent
from strands_evals.simulation.tool_simulator import ToolSimulator

tool_simulator = ToolSimulator()

class WeatherResponse(BaseModel):
    temperature: float = Field(..., description="Temperature in Fahrenheit")
    conditions: str = Field(..., description="Weather conditions")

@tool_simulator.tool(output_schema=WeatherResponse)
def get_weather(city: str) -> dict[str, Any]:
    """Get current weather for a city."""
    pass

weather_tool = tool_simulator.get_tool("get_weather")
agent = Agent(tools=[weather_tool], callback_handler=None)
response = agent("What's the weather in Seattle?")
```

> 💡 **이해 포인트:** `get_weather` 함수 본문은 `pass`뿐이다. 실제 로직은 실행되지 않고, 함수 시그니처·독스트링과 `output_schema`(`WeatherResponse`)를 바탕으로 LLM이 응답을 만들어 낸다.

주요 기능은 다음과 같다.

- **데코레이터 기반 등록**: 함수 시그니처에서 메타데이터를 자동으로 추출한다
- **스키마 검증 응답**: Pydantic 출력 모델로 응답을 검증한다
- **공유 상태(Shared state)**: `share_state_id`로 관련 도구끼리 상태를 공유한다(예: 같은 환경을 다루는 센서와 컨트롤러)
- **상태 기반 맥락**: 초기 상태 설명과 크기가 제한된 호출 기록 캐시를 제공한다

전체 과정은 [도구 시뮬레이션 가이드](tool_simulation.md)를 참고한다.

## 확장성

시뮬레이터 프레임워크는 확장 가능하도록 설계됐다. `ActorSimulator`와 `ToolSimulator`는 범용 기반을 제공하며, 필요가 생기면 특정 평가 패턴에 맞춘 전문 시뮬레이터를 추가로 만들 수 있다.

## 시뮬레이터 vs 평가기

언제 시뮬레이터를 쓰고 언제 평가기를 쓰는지 비교하면 다음과 같다.

| 관점 | 평가기(Evaluators) | ActorSimulator | ToolSimulator |
|------|-------------------|----------------|---------------|
| **역할** | 수동적 평가 | 능동적 대화 참여자 | 도구 실행 시뮬레이션 |
| **턴** | 단일 턴 | 멀티턴 | 도구 호출마다 |
| **적응성** | 정적 기준 | 동적 응답 | 상태를 유지하는 응답 |
| **활용** | 출력 품질 | 대화 흐름 | 도구 사용 행동 |
| **목표** | 응답 채점 | 상호작용 주도 | 인프라 대체 |

**함께 쓰기:** 시뮬레이터와 평가기는 서로를 보완한다. 시뮬레이터로 멀티턴 대화를 만들고, 평가기로 그 상호작용의 품질을 평가한다.

## 평가기와 통합하기

시뮬레이터는 트레이스 기반 평가기와 함께 동작한다.

```python
import asyncio

from strands import Agent
from strands_evals import Case, Experiment, ActorSimulator
from strands_evals.evaluators import HelpfulnessEvaluator, GoalSuccessRateEvaluator
from strands_evals.mappers import StrandsInMemorySessionMapper
from strands_evals.telemetry import StrandsEvalsTelemetry

# 텔레메트리 설정
telemetry = StrandsEvalsTelemetry().setup_in_memory_exporter()
memory_exporter = telemetry.in_memory_exporter

def task_function(case: Case) -> dict:
    # 대화를 이끌 시뮬레이터 생성
    simulator = ActorSimulator.from_case_for_user_simulator(
        case=case,
        max_turns=10
    )
    
    # 평가할 에이전트 생성
    agent = Agent(
        trace_attributes={
            "gen_ai.conversation.id": case.session_id,
            "session.id": case.session_id
        },
        callback_handler=None
    )
    
    # 멀티턴 대화 실행
    user_message = case.input
    
    while simulator.has_next():
        agent_response = agent(user_message)
        turn_spans = list(memory_exporter.get_finished_spans())
        
        user_result = simulator.act(str(agent_response))
        user_message = str(user_result.structured_output.message)
    
    all_spans = memory_exporter.get_finished_spans()
    # 평가를 위해 세션으로 매핑
    mapper = StrandsInMemorySessionMapper()
    session = mapper.map_to_session(all_spans, session_id=case.session_id)
    
    return {"output": str(agent_response), "trajectory": session}

# 평가기로 시뮬레이션된 대화를 평가
evaluators = [
    HelpfulnessEvaluator(),
    GoalSuccessRateEvaluator()
]

# 테스트 케이스 설정
test_cases = [
    Case(
        input="I need to book a flight to Paris",
        metadata={"task_description": "Flight booking confirmed"}
    ),
    Case(
        input="Help me write a Python function to sort a list",
        metadata={"task_description": "Programming assistance"}
    )
]

experiment = Experiment(cases=test_cases, evaluators=evaluators)

async def main():
    report = await experiment.run_evaluations_async(task_function)

asyncio.run(main())
```

> 💡 **이해 포인트:** 흐름은 "에이전트 응답 → 시뮬레이터가 그 응답을 보고 다음 사용자 메시지 생성(`act`) → 다시 에이전트에 전달"의 반복이다. 대화가 끝나면 인메모리 익스포터에 쌓인 스팬을 `StrandsInMemorySessionMapper`로 `Session`으로 바꿔 `trajectory`로 반환하고, 트레이스 기반 평가기가 이것을 평가한다.

## 모범 사례

### 1. 목표를 명확하게 정의한다

시뮬레이터는 목표가 잘 정의돼 있을 때 가장 잘 동작한다.

```python
case = Case(
    input="I need to book a flight",
    metadata={
        "task_description": "Flight booked with confirmation number and email sent"
    }
)
```

### 2. 적절한 턴 한도를 정한다

철저함과 효율 사이에서 균형을 잡는다.

```python
# 단순한 작업: 3-5턴
simulator = ActorSimulator.from_case_for_user_simulator(case=case, max_turns=5)

# 복잡한 작업: 8-15턴
simulator = ActorSimulator.from_case_for_user_simulator(case=case, max_turns=12)
```

### 3. 여러 평가기와 조합한다

시뮬레이션된 대화의 서로 다른 측면을 평가한다.

```python
evaluators = [
    HelpfulnessEvaluator(),      # 사용자 경험
    GoalSuccessRateEvaluator(),  # 작업 완료
    FaithfulnessEvaluator()      # 응답 정확성
]
```

### 4. 분석을 위해 대화를 기록한다

디버깅에 쓸 수 있도록 대화 세부 내용을 남긴다.

```python
conversation_log = []
while simulator.has_next():
    # ... 대화 로직 ...
    conversation_log.append({
        "turn": turn_number,
        "agent": agent_message,
        "simulator": simulator_message,
        "reasoning": simulator_reasoning
    })
```

## 자주 쓰는 패턴

### 패턴 1: 목표 달성 테스트

액터가 목표를 달성했다고 알리면 시뮬레이터는 `result.structured_output.stop = True`(그리고 자체 `simulator.stop` 플래그)를 설정한다. 메시지 텍스트를 훑어보지 말고 이 플래그를 확인한다.

```python
def test_goal_completion(case: Case) -> bool:
    simulator = ActorSimulator.from_case_for_user_simulator(case=case)
    agent = Agent(system_prompt="Your prompt")

    user_message = case.input
    while simulator.has_next():
        agent_response = agent(user_message)
        user_result = simulator.act(str(agent_response))
        user_message = str(user_result.structured_output.message)

    # has_next()가 False가 되는 이유는 시뮬레이터가 멈췄거나(목표 달성)
    # max_turns에 도달했기 때문이다. 필요하면 stop_reason으로 구분한다.
    return user_result.structured_output.stop and (
        getattr(user_result.structured_output, "stop_reason", "") == "goal_completed"
    )
```

### 패턴 2: 대화 흐름 분석

```python
def analyze_conversation_flow(case: Case) -> dict:
    simulator = ActorSimulator.from_case_for_user_simulator(case=case)
    agent = Agent(system_prompt="Your prompt")
    
    metrics = {
        "turns": 0,
        "agent_questions": 0,
        "user_clarifications": 0
    }
    
    user_message = case.input
    while simulator.has_next():
        agent_response = agent(user_message)
        if "?" in str(agent_response):
            metrics["agent_questions"] += 1
        
        user_result = simulator.act(str(agent_response))
        user_message = str(user_result.structured_output.message)
        metrics["turns"] += 1
    
    return metrics
```

### 패턴 3: 비교 평가

```python
def compare_agent_configurations(case: Case, configs: list) -> dict:
    results = {}
    
    for config in configs:
        simulator = ActorSimulator.from_case_for_user_simulator(case=case)
        agent = Agent(**config)
        
        # 대화를 실행하고 지표를 수집한다
        # ... 평가 로직 ...
        
        results[config["name"]] = metrics
    
    return results
```

## 다음 단계

- [사용자 시뮬레이션 가이드](user_simulation.md): 멀티턴 사용자 대화를 시뮬레이션한다
- [사용자 시뮬레이션 커스터마이즈](customize_user_simulation.md): 커스텀 프로필, 프롬프트, 도구, 모델
- [도구 시뮬레이션 가이드](tool_simulation.md): LLM 기반 응답으로 도구 동작을 시뮬레이션한다
- [평가기](../evaluators/output_evaluator.md): 평가기와 조합한다

## 관련 문서

- [빠른 시작 가이드](../quickstart.md): Strands Evals 시작하기
- [평가기 개요](../evaluators/output_evaluator.md): 평가기 알아보기
- [실험 생성기](../experiment_generator.md): 테스트 케이스 자동 생성

## 핵심 정리

- 시뮬레이터는 단일 입출력이 아닌 멀티턴 상호작용 전체로 에이전트를 평가하며, `ActorSimulator`(대화 상대)와 `ToolSimulator`(도구 대체) 두 가지가 있다.
- `ActorSimulator`는 프로필과 시스템 프롬프트에 따라 사용자, 상담원, 전문가, 적대적 테스터 등 어떤 액터든 연기할 수 있다.
- `ToolSimulator`는 실제 함수를 실행하지 않고 LLM으로 스키마에 맞는 응답을 만들며, `share_state_id`로 도구 간 상태를 공유한다.
- 시뮬레이터로 대화를 만들고, 스팬을 `Session`으로 매핑해 트레이스 기반 평가기로 평가하는 것이 기본 통합 방식이다.
- 목표 달성은 메시지 텍스트가 아니라 `structured_output.stop` 플래그로 판단한다.
