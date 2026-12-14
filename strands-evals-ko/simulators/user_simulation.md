# 사용자 시뮬레이션 (User Simulation)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/simulators/user_simulation/

**한눈에 보기**

- 멀티턴 대화로 에이전트를 평가하려면 사용자 역할을 해 줄 무언가가 필요하다. `ActorSimulator`가 그 역할을 맡는다.
- `from_case_for_user_simulator()`는 `Case`의 입력과 `task_description`으로 사용자 프로필과 목표를 만들어 시뮬레이터를 구성한다.
- 시뮬레이터는 목표를 이루면(`stop=True`) 또는 `max_turns`에 도달하면 자동으로 멈춘다.
- `act()`의 결과에는 `message`와 함께 `reasoning`(왜 그렇게 응답했는지)이 들어 있어 디버깅에 유용하다.

---

멀티턴 대화로 에이전트를 평가하려면 사용자를 연기할 무언가가 필요하다. `ActorSimulator`가 바로 그 일을 한다. 목표 지향적인 사용자 메시지를 생성하고, 에이전트의 응답마다 반응하며, 목표를 달성하거나 턴 한도에 도달하면 멈춘다.

`from_case_for_user_simulator()` 팩토리는 `Case`로부터 사용자 시뮬레이터를 만든다. 이때 케이스 입력과 `task_description` 메타데이터로 사용자 프로필과 목표를 생성한다.

```python
from strands_evals import ActorSimulator, Case

case = Case(
    input="I need to book a flight to Paris",
    metadata={"task_description": "Flight booking confirmed"}
)

# 사용자 시뮬레이션용으로 자동 구성된다
user_sim = ActorSimulator.from_case_for_user_simulator(
    case=case,
    max_turns=10
)
```

## 언제 쓰는가

다음이 필요할 때 사용자 시뮬레이션을 쓴다.

- 멀티턴 사용자 대화에서 에이전트 평가
- 에이전트가 현실적인 사용자 행동을 어떻게 다루는지 테스트
- 사용자 관점에서 목표 달성 여부 평가
- 다양한 사용자 상호작용 패턴 생성
- 미리 정한 대화 스크립트 없이 에이전트 평가
- 사용자와의 대화 흐름과 맥락 유지 테스트

## 기본 사용법

### 간단한 사용자 시뮬레이션

```python
from strands import Agent
from strands_evals import Case, ActorSimulator

# 테스트 케이스 생성
case = Case(
    name="flight-booking",
    input="I need to book a flight to Paris next week",
    metadata={"task_description": "Flight booking confirmed"}
)

# 사용자 시뮬레이터 생성
user_sim = ActorSimulator.from_case_for_user_simulator(
    case=case,
    max_turns=5  # 대화 길이 제한. 목표를 달성하면 더 일찍 멈출 수 있다
)

# 평가할 대상 에이전트 생성
agent = Agent(
    system_prompt="You are a helpful travel assistant.",
    callback_handler=None
)

# 멀티턴 대화 실행
user_message = case.input
conversation_log = []

while user_sim.has_next():
    # 에이전트가 응답한다
    agent_response = agent(user_message)
    agent_message = str(agent_response)
    conversation_log.append({"role": "agent", "message": agent_message})
    
    # 사용자 시뮬레이터가 다음 메시지를 생성한다
    user_result = user_sim.act(agent_message)
    user_message = str(user_result.structured_output.message)
    conversation_log.append({"role": "user", "message": user_message})

print(f"Conversation completed in {len(conversation_log) // 2} turns")
```

> 💡 **이해 포인트:** 대화 루프의 뼈대는 세 줄이다. `has_next()`로 계속할지 확인하고, 에이전트를 호출한 뒤, 그 응답을 `act()`에 넘겨 다음 사용자 메시지(`structured_output.message`)를 얻는다. 첫 사용자 메시지는 `case.input`이다.

팩토리 기본값을 넘어 시뮬레이션되는 사용자(프로필, 시스템 프롬프트, 도구, 모델)를 다듬고 싶다면 [사용자 시뮬레이션 커스터마이즈](customize_user_simulation.md)를 참고한다.

## 평가기와 통합하기

### 트레이스 기반 평가기와 함께 쓰기

```python
import asyncio

from strands import Agent
from strands_evals import Case, Experiment, ActorSimulator
from strands_evals.evaluators import HelpfulnessEvaluator
from strands_evals.mappers import StrandsInMemorySessionMapper
from strands_evals.telemetry import StrandsEvalsTelemetry

# 텔레메트리 설정
telemetry = StrandsEvalsTelemetry().setup_in_memory_exporter()
memory_exporter = telemetry.in_memory_exporter

def task_function(case: Case) -> dict:
    # 시뮬레이터 생성
    user_sim = ActorSimulator.from_case_for_user_simulator(
        case=case,
        max_turns=5
    )
    
    # 대상 에이전트 생성
    agent = Agent(
        trace_attributes={
            "gen_ai.conversation.id": case.session_id,
            "session.id": case.session_id
        },
        system_prompt="You are a helpful assistant.",
        callback_handler=None
    )
    
    # 모든 턴에 걸쳐 스팬 수집
    all_spans = []
    user_message = case.input
    
    while user_sim.has_next():
        # 에이전트가 응답한다
        agent_response = agent(user_message)
        agent_message = str(agent_response)
        
        # 사용자 시뮬레이터가 응답한다
        user_result = user_sim.act(agent_message)
        user_message = str(user_result.structured_output.message)
    
    all_spans = memory_exporter.get_finished_spans()
    # 스팬을 세션으로 매핑
    mapper = StrandsInMemorySessionMapper()
    session = mapper.map_to_session(all_spans, session_id=case.session_id)
    
    return {"output": agent_message, "trajectory": session}

# 테스트 케이스 생성
test_cases = [
    Case(
        name="booking-1",
        input="I need to book a flight to Paris",
        metadata={"task_description": "Flight booking confirmed"}
    )
]

# 평가 실행
evaluators = [HelpfulnessEvaluator()]
experiment = Experiment(cases=test_cases, evaluators=evaluators)

async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

> 💡 **이해 포인트:** 에이전트의 `trace_attributes`에 `case.session_id`를 넣어 두면, 매핑 단계에서 같은 `session_id`로 스팬을 하나의 `Session`으로 묶을 수 있다. 이 `Session`을 `trajectory`로 반환해야 트레이스 기반 평가기가 대화 전체를 평가한다.

## 대화 제어

### 자동 종료

시뮬레이터는 다음 경우에 자동으로 멈춘다.

1. **목표 달성**: 액터가 구조화된 출력에 `stop=True`를 설정한다(목표에 도달했다는 신호). 그러면 `simulator.stop`이 `True`가 되고 `has_next()`는 `False`를 반환한다.
2. **턴 한도**: 설정한 `max_turns`에 도달한다.

목표 달성 여부는 메시지 텍스트를 훑어보지 말고 `user_result.structured_output.stop`으로 확인한다.

```python
user_sim = ActorSimulator.from_case_for_user_simulator(
    case=case,
    max_turns=10  # 10턴 후 멈춤
)

# 대화를 계속할지 확인
while user_sim.has_next():
    # ... 대화 로직 ...
    pass
```

### 수동으로 턴 세기

```python
turn_count = 0
max_turns = 5

while user_sim.has_next() and turn_count < max_turns:
    agent_response = agent(user_message)
    user_result = user_sim.act(str(agent_response))
    user_message = str(user_result.structured_output.message)
    turn_count += 1

print(f"Conversation ended after {turn_count} turns")
```

## 액터 응답 구조

`act()`를 호출할 때마다 `AgentResult`가 반환되며, 그 `structured_output`은 `reasoning` 필드와 `message` 필드를 가진 `ActorResponse`다. `reasoning` 필드는 시뮬레이터가 왜 그렇게 응답했는지 보여 주므로, 시뮬레이터가 현실적으로 행동하는지 판단하는 데 도움이 된다.

| 필드 | 내용 |
|------|------|
| `reasoning` | 시뮬레이터가 그렇게 응답한 이유 |
| `message` | 에이전트에게 보낼 다음 사용자 메시지 |
| `stop` | 목표를 달성했을 때 `True` (위 "자동 종료" 참고) |

```python
user_result = user_sim.act(agent_message)

# 구조화된 출력에 접근
reasoning = user_result.structured_output.reasoning
message = user_result.structured_output.message

print(f"Actor's reasoning: {reasoning}")
print(f"Actor's message: {message}")

# 출력 예:
# Actor's reasoning: "The agent provided flight options but didn't ask for my preferred time. 
#                     I should specify that I prefer morning flights to move the conversation forward."
# Actor's message: "Thanks! Do you have any morning flights available?"
```

출력 예에서 시뮬레이터는 "에이전트가 항공편 선택지를 줬지만 선호 시간을 묻지 않았으니, 대화를 진전시키려면 오전 항공편을 원한다고 말해야겠다"고 추론한 뒤, 오전 항공편이 있는지 묻는 메시지를 보낸다.

`reasoning`은 특히 다음에 유용하다.

- **디버깅**: 시뮬레이터가 왜 목표에 도달하지 못하는지 이해한다
- **검증**: 시뮬레이터가 현실적으로 행동하는지 확인한다
- **분석**: 사용자가 에이전트 행동에 어떻게 반응하는지 패턴을 찾는다

## 전체 예제: 고객 서비스 평가

```python
from strands import Agent
from strands_evals import Case, Experiment, ActorSimulator
from strands_evals.evaluators import HelpfulnessEvaluator, GoalSuccessRateEvaluator
from strands_evals.mappers import StrandsInMemorySessionMapper
from strands_evals.telemetry import StrandsEvalsTelemetry

# 텔레메트리 설정
telemetry = StrandsEvalsTelemetry().setup_in_memory_exporter()
memory_exporter = telemetry.in_memory_exporter

def customer_service_task(case: Case) -> dict:
    """고객 서비스 상호작용을 시뮬레이션한다."""
    
    # 사용자 시뮬레이터 생성
    user_sim = ActorSimulator.from_case_for_user_simulator(
        case=case,
        max_turns=8
    )
    
    # 고객 서비스 에이전트 생성
    agent = Agent(
        trace_attributes={
            "gen_ai.conversation.id": case.session_id,
            "session.id": case.session_id
        },
        system_prompt="""
        You are a helpful customer service agent.
        - Be empathetic and professional
        - Gather necessary information
        - Provide clear solutions
        - Confirm customer satisfaction
        """,
        callback_handler=None
    )
    
    # 대화 실행
    all_spans = []
    user_message = case.input
    conversation_history = []
    
    while user_sim.has_next():
        memory_exporter.clear()
        
        # 에이전트가 응답한다
        agent_response = agent(user_message)
        agent_message = str(agent_response)
        conversation_history.append({
            "role": "agent",
            "message": agent_message
        })
        
        # 스팬 수집
        turn_spans = list(memory_exporter.get_finished_spans())
        all_spans.extend(turn_spans)
        
        # 사용자가 응답한다
        user_result = user_sim.act(agent_message)
        user_message = str(user_result.structured_output.message)
        conversation_history.append({
            "role": "user",
            "message": user_message,
            "reasoning": user_result.structured_output.reasoning
        })
    
    # 세션으로 매핑
    mapper = StrandsInMemorySessionMapper()
    session = mapper.map_to_session(all_spans, session_id=case.session_id)
    
    return {
        "output": agent_message,
        "trajectory": session,
        "conversation_history": conversation_history
    }

# 다양한 테스트 케이스 생성
test_cases = [
    Case(
        name="order-issue",
        input="My order #12345 hasn't arrived and it's been 2 weeks",
        metadata={
            "category": "order_tracking",
            "task_description": "Order status checked, issue resolved, customer satisfied"
        }
    ),
    Case(
        name="product-return",
        input="I want to return a product that doesn't fit",
        metadata={
            "category": "returns",
            "task_description": "Return initiated, return label provided, customer satisfied"
        }
    ),
    Case(
        name="billing-question",
        input="I was charged twice for my last order",
        metadata={
            "category": "billing",
            "task_description": "Billing issue identified, refund processed, customer satisfied"
        }
    )
]

# 여러 평가기로 평가 실행
evaluators = [
    HelpfulnessEvaluator(),
    GoalSuccessRateEvaluator()
]

experiment = Experiment(cases=test_cases, evaluators=evaluators)

async def main():
    report = await experiment.run_evaluations_async(customer_service_task)

    # 실험은 하나의 통합 리포트를 반환한다. `report.cases`의 각 행에는
    # 결과를 만든 평가기 이름이 `evaluator` 키로 들어 있다.
    report.run_display()

asyncio.run(main())
```

> **참고:** 원문 예제에는 `import asyncio`가 빠져 있다. 그대로 실행하려면 파일 맨 위에 `import asyncio`를 추가해야 한다.

> 💡 **이해 포인트:** 이 예제는 앞의 통합 예제와 달리 턴마다 `memory_exporter.clear()`로 익스포터를 비운 뒤 그 턴의 스팬만 `all_spans`에 모은다. 또 사용자 메시지와 함께 `reasoning`을 `conversation_history`에 남겨, 나중에 시뮬레이터의 판단 과정을 돌아볼 수 있게 했다.

## 문제 해결

### 문제: 시뮬레이터가 너무 일찍 멈춘다

**해결**: `max_turns`를 늘리거나 `task_description`이 명확한지 확인한다.

```python
user_sim = ActorSimulator.from_case_for_user_simulator(
    case=case,
    max_turns=15  # 한도를 늘린다
)
```

### 문제: 시뮬레이터가 멈추지 않는다

**해결**: `task_description`이 달성 가능하고 명확한지 확인한다.

```python
# 목표를 구체적이고 달성 가능하게 만든다
case = Case(
    input="I need help",
    metadata={
        "task_description": "Specific, measurable goal that can be completed"
    }
)
```

### 문제: 응답이 비현실적이다

**해결**: 커스텀 프로필을 쓰거나 시스템 프롬프트를 조정한다.

```python
custom_prompt = """
You are simulating a realistic user with: {actor_profile}

Be natural and human-like:
- Don't be overly formal
- Ask follow-up questions naturally
- Express emotions appropriately
- Set `stop=True` only when truly satisfied
"""

user_sim = ActorSimulator.from_case_for_user_simulator(
    case=case,
    system_prompt_template=custom_prompt
)
```

이 프롬프트는 시뮬레이터에게 지나치게 격식을 차리지 말고, 자연스럽게 후속 질문을 하고, 감정을 적절히 표현하고, 정말 만족했을 때만 `stop=True`를 설정하도록 지시한다.

### 문제: 시뮬레이터 트레이스 수집

**해결**: 에이전트를 호출하기 전에 항상 익스포터를 비운다.

```python
while user_sim.has_next():
    memory_exporter.clear()  # 중요: 에이전트 호출 전에 비운다
    agent_response = agent(user_message)
    spans = list(memory_exporter.get_finished_spans())
    # ... 나머지 로직 ...
```

## 관련 문서

- [사용자 시뮬레이션 커스터마이즈](customize_user_simulation.md): 커스텀 프로필, 프롬프트, 도구, 모델
- [시뮬레이터 개요](index.md): ActorSimulator와 시뮬레이터 프레임워크 알아보기
- [빠른 시작 가이드](../quickstart.md): Strands Evals 시작하기
- [Helpfulness 평가기](../evaluators/helpfulness_evaluator.md): 대화의 유용성 평가
- [Goal Success Rate 평가기](../evaluators/goal_success_rate_evaluator.md): 목표 달성 평가

## 핵심 정리

- `ActorSimulator.from_case_for_user_simulator(case=..., max_turns=...)`로 `Case`에서 사용자 시뮬레이터를 바로 만든다.
- 대화 루프는 `has_next()` → 에이전트 호출 → `act(agent_message)` → `structured_output.message`를 다음 입력으로 쓰는 반복이다.
- 시뮬레이터는 목표 달성(`stop=True`) 또는 `max_turns` 도달 시 멈추며, 목표 달성은 `structured_output.stop`으로 판별한다.
- `structured_output.reasoning`은 시뮬레이터가 왜 그렇게 응답했는지 보여 주어 디버깅·검증·분석에 쓰인다.
- 평가기와 함께 쓸 때는 스팬을 `StrandsInMemorySessionMapper`로 `Session`에 매핑해 `trajectory`로 반환하고, 턴마다 `memory_exporter.clear()`로 트레이스를 정리한다.
