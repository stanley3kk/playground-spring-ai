# 도구 시뮬레이션 (Tool Simulation)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/simulators/tool_simulation/

**한눈에 보기**

- `ToolSimulator`는 실제 인프라가 필요한 도구를 LLM이 생성한, 스키마에 맞는 응답으로 대체해 평가할 수 있게 한다.
- 데코레이터(`@tool_simulator.tool()`)로 도구를 등록하고 `output_schema`를 주면, 함수 본문은 실행되지 않고 LLM이 응답을 만든다.
- `share_state_id`로 관련 도구끼리 상태(호출 기록)를 공유하고, `initial_state_description`으로 환경의 초기 상태를 알려 준다.
- 모델, 캐시 크기, `StateRegistry`를 바꿀 수 있고, 인스턴스를 여러 개 만들어 A/B 테스트할 수 있다.

---

에이전트가 라이브 인프라를 필요로 하는 도구를 호출할 때, 평가에서는 그 도구를 LLM이 생성한 응답으로 대체할 수 있다. `ToolSimulator`를 쓰면 데코레이터로 도구를 등록하고, 출력 스키마를 지정하고, 원한다면 관련 도구끼리 상태를 공유할 수 있다. 에이전트가 시뮬레이션된 도구를 호출할 때마다 실제 함수를 실행하는 대신 LLM이 스키마에 맞는 응답을 생성한다.

다음과 같은 경우에 도구 시뮬레이션을 쓴다.

- 실제 도구가 라이브 인프라(API, 데이터베이스, 하드웨어)를 필요로 할 때
- 평가를 위해 도구 동작을 제어할 수 있어야 할 때
- 부작용(side effect) 없이 에이전트의 도구 사용 패턴을 테스트하고 싶을 때
- 도구가 아직 개발 중이거나 테스트 환경에서 쓸 수 없을 때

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

## 동작 방식

1. **도구 등록(Tool Registration)**: `@tool_simulator.tool()` 데코레이터가 Strands의 `FunctionToolMetadata`를 통해 함수 메타데이터(이름, 독스트링, 타입 힌트)를 수집한다. 함수 본문은 절대 실행되지 않는다.
2. **시뮬레이션 래퍼(Simulation Wrapper)**: `get_tool()`로 꺼내면 실제 함수가 LLM 기반 래퍼로 바뀌어 있으며, 이 래퍼를 Strands `Agent`에 넘길 수 있다.
3. **LLM 호출(LLM Invocation)**: 호출될 때마다 래퍼는 도구의 입력 스키마, 출력 스키마, 사용자가 넘긴 파라미터, 현재 상태 맥락을 담은 프롬프트를 만들고, Agent를 호출해 응답을 생성한다.
4. **상태 추적(State Tracking)**: `StateRegistry`가 도구 간 호출 기록과 공유 상태를 기록해, LLM이 일관된 응답을 만들 수 있도록 맥락을 제공한다.

> 💡 **이해 포인트:** 즉 도구 함수는 "명세서" 역할만 한다. 이름·독스트링·타입 힌트가 LLM에게 이 도구가 무엇을 하는지 알려 주므로, 독스트링과 타입 힌트를 성실하게 쓸수록 시뮬레이션 응답이 그럴듯해진다.

## 기본 사용법

### 도구 등록하기

타입 힌트와 독스트링을 갖춘 함수를 정의하고 `@tool_simulator.tool()`로 데코레이트한다. 응답 구조를 제어하려면 `output_schema`를 지정한다. 등록된 도구는 `get_tool()`로 꺼내 Strands 에이전트에 넘긴다.

```python
from typing import Any
from pydantic import BaseModel, Field
from strands import Agent
from strands_evals.simulation.tool_simulator import ToolSimulator

tool_simulator = ToolSimulator()

class OrderStatus(BaseModel):
    order_id: str = Field(..., description="Order identifier")
    status: str = Field(..., description="Current order status")
    estimated_delivery: str = Field(..., description="Estimated delivery date")

@tool_simulator.tool(output_schema=OrderStatus)
def check_order(order_id: str) -> dict[str, Any]:
    """Check the current status of a customer order."""
    pass

order_tool = tool_simulator.get_tool("check_order")
agent = Agent(
    system_prompt="You are a customer service assistant.",
    tools=[order_tool],
    callback_handler=None,
)
response = agent("Where is my order #12345?")
```

### 커스텀 도구 이름

기본값인 함수 이름 대신 다른 이름을 쓸 수 있다.

```python
@tool_simulator.tool(name="lookup_order", output_schema=OrderStatus)
def check_order(order_id: str) -> dict[str, Any]:
    """Check the current status of a customer order."""
    pass

# 커스텀 이름으로 꺼낸다
tool = tool_simulator.get_tool("lookup_order")
```

## 공유 상태 (Shared state)

같은 환경을 다루는 도구들은 `share_state_id`로 상태를 공유할 수 있다. 여러 도구가 같은 상태 키를 공유하면 LLM이 그 도구들 모두의 호출 기록을 보게 되므로, 관련 도구끼리 일관되게 동작한다.

```python
from enum import Enum
from pydantic import BaseModel, Field

tool_simulator = ToolSimulator()

class HVACMode(str, Enum):
    HEAT = "heat"
    COOL = "cool"
    AUTO = "auto"
    OFF = "off"

class HVACResponse(BaseModel):
    temperature: float = Field(..., description="Target temperature in Fahrenheit")
    mode: HVACMode = Field(..., description="HVAC mode")
    status: str = Field(default="success", description="Operation status")

class SensorResponse(BaseModel):
    temperature: float = Field(..., description="Current temperature in Fahrenheit")
    humidity: float = Field(..., description="Current humidity percentage")

@tool_simulator.tool(
    share_state_id="room_environment",
    initial_state_description="Room environment: temperature 68F, humidity 45%, HVAC off",
    output_schema=HVACResponse,
)
def hvac_controller(temperature: float, mode: str) -> dict:
    """Control heating/cooling system that affects room temperature and humidity."""
    pass

@tool_simulator.tool(
    share_state_id="room_environment",
    output_schema=SensorResponse,
)
def room_sensor() -> dict:
    """Read current room temperature and humidity."""
    pass

# 두 도구가 "room_environment" 상태를 공유한다
hvac_tool = tool_simulator.get_tool("hvac_controller")
sensor_tool = tool_simulator.get_tool("room_sensor")
agent = Agent(tools=[hvac_tool, sensor_tool], callback_handler=None)
```

> 💡 **이해 포인트:** 예를 들어 에이전트가 `hvac_controller`로 온도를 72F로 올린 뒤 `room_sensor`를 호출하면, 센서 시뮬레이션 LLM은 앞선 HVAC 호출 기록을 보고 그에 맞는 온도를 돌려줄 수 있다. 상태를 공유하지 않으면 센서는 HVAC 조작을 전혀 모른 채 응답한다.

### 초기 상태 설명

`initial_state_description` 파라미터는 LLM에게 환경에 대한 기준 맥락을 준다. 이 설명은 모든 프롬프트에 포함되므로, LLM이 시작 조건과 일관된 응답을 생성할 수 있다.

```python
@tool_simulator.tool(
    initial_state_description="Database contains users: alice (admin), bob (viewer). No pending invitations.",
    output_schema=UserLookupResponse,
)
def lookup_user(username: str) -> dict:
    """Look up a user in the system."""
    pass
```

## 실험과 통합하기

`Experiment` 안에서 `ToolSimulator`를 쓰면 에이전트의 도구 사용 행동을 처음부터 끝까지(end-to-end) 평가할 수 있다.

```python
import asyncio

from pydantic import BaseModel, Field
from strands import Agent
from strands_evals import Case, Experiment
from strands_evals.evaluators import GoalSuccessRateEvaluator
from strands_evals.simulation.tool_simulator import ToolSimulator
from strands_evals.mappers import StrandsInMemorySessionMapper
from strands_evals.telemetry import StrandsEvalsTelemetry

# 텔레메트리 설정
telemetry = StrandsEvalsTelemetry().setup_in_memory_exporter()
memory_exporter = telemetry.in_memory_exporter
tool_simulator = ToolSimulator()

class HVACResponse(BaseModel):
    temperature: float = Field(..., description="Target temperature in Fahrenheit")
    mode: str = Field(..., description="HVAC mode")
    status: str = Field(default="success", description="Operation status")

@tool_simulator.tool(
    share_state_id="room_environment",
    initial_state_description="Room: 68F, humidity 45%, HVAC off",
    output_schema=HVACResponse,
)
def hvac_controller(temperature: float, mode: str) -> dict:
    """Control heating/cooling system."""
    pass

def task_function(case: Case) -> dict:
    hvac_tool = tool_simulator.get_tool("hvac_controller")
    agent = Agent(
        trace_attributes={
            "gen_ai.conversation.id": case.session_id,
            "session.id": case.session_id,
        },
        system_prompt="You are an HVAC control assistant.",
        tools=[hvac_tool],
        callback_handler=None,
    )
    response = agent(case.input)

    spans = memory_exporter.get_finished_spans()
    mapper = StrandsInMemorySessionMapper()
    session = mapper.map_to_session(spans, session_id=case.session_id)

    return {"output": str(response), "trajectory": session}

test_cases = [
    Case(name="heat_control", input="Turn on the heat to 72 degrees"),
    Case(name="cool_down", input="It's too hot, cool the room to 65 degrees"),
]

evaluators = [GoalSuccessRateEvaluator()]
experiment = Experiment(cases=test_cases, evaluators=evaluators)

async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

## API 레퍼런스

### ToolSimulator

| 메서드 | 설명 |
|--------|------|
| `tool(output_schema, name, share_state_id, initial_state_description)` | 시뮬레이션 도구를 등록하는 데코레이터 |
| `get_tool(tool_name)` | 이름으로 시뮬레이션 래퍼가 씌워진 도구를 꺼낸다 |
| `get_state(state_key)` | 도구 하나 또는 공유 상태 그룹의 현재 상태를 가져온다 |
| `list_tools()` | 등록된 모든 도구 이름을 나열한다 |
| `clear_tools()` | 등록된 모든 도구를 지운다 |

`tool()` 데코레이터의 파라미터를 정리하면 다음과 같다.

| 파라미터 | 설명 |
|----------|------|
| `output_schema` | 응답 구조를 정하는 Pydantic 모델. 없으면 `DefaultToolResponse`가 쓰인다 |
| `name` | 도구 이름. 생략하면 함수 이름을 쓴다 |
| `share_state_id` | 상태를 공유할 키. 같은 키를 쓰는 도구끼리 호출 기록을 공유한다 |
| `initial_state_description` | 환경의 초기 상태를 자연어로 설명한 문자열. 모든 프롬프트에 포함된다 |

### StateRegistry

| 메서드 | 설명 |
|--------|------|
| `initialize_state_via_description(initial_state_description, state_key)` | 맥락으로 상태를 미리 채운다 |
| `get_state(state_key)` | 도구 하나 또는 공유 그룹의 상태 딕셔너리를 가져온다 |
| `cache_tool_call(tool_name, state_key, response_data, parameters)` | 도구 호출을 기록한다 |
| `clear_state(state_key)` | 특정 키의 상태를 지운다 |

### 데이터 모델

**RegisteredTool:**

```python
class RegisteredTool(BaseModel):
    name: str                                    # 도구 이름
    function: Callable | None                    # 내부의 DecoratedFunctionTool
    output_schema: type[BaseModel] | None        # Pydantic 출력 스키마
    initial_state_description: str | None         # 초기 상태 맥락
    share_state_id: str | None                   # 공유 상태 키
```

**DefaultToolResponse:**

```python
class DefaultToolResponse(BaseModel):
    response: str  # output_schema가 없을 때 쓰는 기본 응답
```

## 고급 사용법과 설정

### 상태 확인하기

디버깅할 때는 `get_state()`로 호출 기록과 초기 상태를 살펴본다.

```python
# 에이전트 호출 전
initial_state = tool_simulator.get_state("room_environment")
print(f"Initial state: {initial_state.get('initial_state')}")
print(f"Previous calls: {initial_state.get('previous_calls', [])}")

# 에이전트 호출 후
final_state = tool_simulator.get_state("room_environment")
for call in final_state["previous_calls"]:
    print(f"  {call['tool_name']}: {call['parameters']} -> {call['response']}")
```

각 호출 기록에는 다음이 들어 있다.

| 키 | 내용 |
|----|------|
| `tool_name` | 호출된 도구 이름 |
| `parameters` | 도구에 넘긴 파라미터 |
| `response` | LLM이 생성한 응답 |
| `timestamp` | 호출 시각 |

### 설정

#### 커스텀 모델

시뮬레이션 추론에 다른 모델을 지정할 수 있다.

```python
# 모델 ID 문자열로 지정 (Bedrock)
tool_simulator = ToolSimulator(model="anthropic.claude-haiku-4-5-20251001-v1:0")

# Strands Model 제공자로 지정
from strands.models import BedrockModel

model = BedrockModel(model_id="anthropic.claude-haiku-4-5-20251001-v1:0")
tool_simulator = ToolSimulator(model=model)
```

#### 캐시 크기

상태 키마다 보관할 도구 호출 개수를 조절한다.

```python
# 기본값: 상태 키당 20개 호출
tool_simulator = ToolSimulator(max_tool_call_cache_size=20)

# 오래 실행되는 평가에서는 늘린다
tool_simulator = ToolSimulator(max_tool_call_cache_size=50)
```

캐시가 가득 차면 가장 오래된 호출부터 제거된다(FIFO).

#### 커스텀 상태 레지스트리

고급 상태 관리를 위해 직접 만든 `StateRegistry`를 넘길 수 있다.

```python
from strands_evals.simulation.tool_simulator import StateRegistry, ToolSimulator

registry = StateRegistry(max_tool_call_cache_size=100)
tool_simulator = ToolSimulator(state_registry=registry)
```

`ToolSimulator` 생성자 인자를 정리하면 다음과 같다.

| 인자 | 기본값 | 설명 |
|------|--------|------|
| `model` | – | 시뮬레이션 추론에 쓸 모델. Bedrock 모델 ID 문자열 또는 Strands `Model` 인스턴스 |
| `max_tool_call_cache_size` | `20` | 상태 키당 보관할 호출 기록 수. 넘치면 FIFO로 제거 |
| `state_registry` | – | 직접 만든 `StateRegistry` 인스턴스 |

### 독립된 시뮬레이터 인스턴스 여러 개 실행하기

`ToolSimulator` 인스턴스를 여러 개 나란히 만들 수 있다. 인스턴스마다 자체 도구 레지스트리와 상태를 가지므로, 한 코드베이스 안에서 여러 실험 구성을 병렬로 돌릴 수 있다.

```python
simulator_a = ToolSimulator()
simulator_b = ToolSimulator()

# 인스턴스마다 도구 레지스트리와 상태가 독립적이라,
# 서로 다른 도구 구성에서 에이전트 행동을 비교하기에 알맞다.
```

같은 에이전트를 대상으로 도구 구성, 출력 스키마, 초기 상태 설명을 달리해 A/B 테스트하고 싶을 때 유용하다.

### 실제 데이터로 상태 채우기

`initial_state_description`은 자연어를 받으므로 맥락을 채우는 방식을 자유롭게 고안할 수 있다. 표 형식 데이터를 다루는 도구라면 `DataFrame.describe()`로 통계 요약을 만들어 그 통계를 그대로 상태 설명으로 넘긴다. 그러면 `ToolSimulator`는 실제 데이터에 전혀 접근하지 않고도 현실적인 데이터 분포를 반영한 응답을 생성한다.

```python
import pandas as pd

df = pd.read_csv("sales_data.csv")
stats_summary = df.describe().to_string()

@tool_simulator.tool(
    initial_state_description=f"Sales database statistics:\n{stats_summary}",
    output_schema=SalesQueryResponse,
)
def query_sales(region: str, quarter: str) -> dict:
    """Query sales data by region and quarter."""
    pass
```

이 방법을 쓰면 실제 데이터는 평가 루프 밖에 둔 채로, 시뮬레이션 응답을 실제 데이터의 특성에 근거하게 만들 수 있다.

> 💡 **이해 포인트:** LLM에 넘어가는 것은 평균·표준편차·사분위수 같은 요약 통계뿐이고 개별 행은 넘어가지 않는다. 그래서 민감한 원본 데이터를 평가 프롬프트에 노출하지 않으면서도 그럴듯한 응답을 얻을 수 있다.

## 문제 해결

### 문제: 도구를 찾을 수 없다

도구 이름이 맞지 않으면 `get_tool()`은 `None`을 반환한다.

```python
tool = tool_simulator.get_tool("my_tool")
if tool is None:
    print(f"Available tools: {tool_simulator.list_tools()}")
```

### 문제: 호출마다 응답이 일관되지 않다

관련 도구들이 상태를 공유하는지, 초기 상태가 설정돼 있는지 확인한다.

```python
# 상태를 공유하지 않으면 도구마다 독립된 맥락을 가진다
@tool_simulator.tool(share_state_id="shared_env", initial_state_description="...", output_schema=...)
def tool_a(...): ...

@tool_simulator.tool(share_state_id="shared_env", output_schema=...)
def tool_b(...): ...
```

### 문제: 상태 재초기화 경고

상태가 이미 초기화됐다는 경고가 보인다면, 같은 `share_state_id`를 가진 두 도구가 모두 `initial_state_description`을 지정했다는 뜻이다. 이때는 첫 번째 것만 적용된다.

```python
# 첫 번째 도구가 상태를 초기화한다
@tool_simulator.tool(
    share_state_id="env",
    initial_state_description="Starting state",  # 이것이 적용된다
    output_schema=...,
)
def tool_a(...): ...

# 두 번째 도구의 initial_state_description은 경고와 함께 무시된다
@tool_simulator.tool(
    share_state_id="env",
    initial_state_description="Different state",  # 무시됨
    output_schema=...,
)
def tool_b(...): ...
```

## 관련 문서

- [시뮬레이터 개요](index.md): 시뮬레이터 프레임워크 개요
- [사용자 시뮬레이션](user_simulation.md): 멀티턴 사용자 대화 시뮬레이션
- [빠른 시작 가이드](../quickstart.md): Strands Evals 시작하기
- [Goal Success Rate 평가기](../evaluators/goal_success_rate_evaluator.md): 목표 달성 평가

## 핵심 정리

- `@tool_simulator.tool(output_schema=...)`로 등록한 도구는 함수 본문이 실행되지 않고, 메타데이터(이름·독스트링·타입 힌트)를 바탕으로 LLM이 스키마에 맞는 응답을 생성한다.
- 에이전트에는 `get_tool(name)`으로 꺼낸 시뮬레이션 래퍼를 넘긴다. 이름이 틀리면 `None`이 반환되므로 `list_tools()`로 확인한다.
- `share_state_id`가 같은 도구들은 호출 기록을 공유해 일관된 응답을 내며, `initial_state_description`은 그룹에서 처음 지정한 것만 적용된다.
- 상태는 `get_state()`로 확인하고, 호출 기록은 상태 키당 기본 20개(`max_tool_call_cache_size`)까지 FIFO로 보관된다.
- `DataFrame.describe()` 같은 요약 통계를 초기 상태로 넣으면 실제 데이터를 노출하지 않고도 현실적인 응답을 얻을 수 있다.
