# 사용자 시뮬레이션 커스터마이즈 (Customizing User Simulation)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/simulators/customize_user_simulation/

**한눈에 보기**

- `from_case_for_user_simulator()` 팩토리는 `Case` 하나로 바로 쓸 수 있는 사용자 시뮬레이터를 만들어 준다.
- 시뮬레이션되는 사용자의 행동을 더 세밀하게 다루려면 프로필, 시스템 프롬프트, 도구, 모델을 직접 지정한다.
- 프로필은 자동 생성할 수도 있고 `ActorProfile`로 직접 정의할 수도 있다.

---

`from_case_for_user_simulator()` 팩토리는 `Case`로부터 동작하는 사용자 시뮬레이터를 구성한다. 시뮬레이션되는 사용자의 행동을 더 세밀하게 제어하고 싶다면 프로필, 시스템 프롬프트, 도구, 모델을 재정의(override)한다.

## 액터 프로필 (Actor profiles)

액터 프로필은 시뮬레이션되는 액터의 특성(traits), 맥락(context), 목표(goal)를 정의한다.

### 프로필 자동 생성

시뮬레이터는 테스트 케이스로부터 현실적인 프로필을 자동으로 생성할 수 있다.

```python
from strands_evals import Case, ActorSimulator

case = Case(
    input="My order hasn't arrived yet",
    metadata={"task_description": "Order status resolved and customer satisfied"}
)

# 프로필은 input과 task_description으로부터 자동 생성된다
user_sim = ActorSimulator.from_case_for_user_simulator(case=case)

# 생성된 프로필 확인
print(user_sim.actor_profile.traits)
print(user_sim.actor_profile.context)
print(user_sim.actor_profile.actor_goal)
```

### 커스텀 액터 프로필

더 세밀하게 제어하려면 프로필을 직접 만든다.

```python
from strands_evals.simulation import ActorSimulator
from strands_evals.types.simulation import ActorProfile

# 커스텀 프로필 정의
profile = ActorProfile(
    traits={
        "expertise_level": "expert",
        "communication_style": "technical",
        "patience_level": "low",
        "detail_preference": "high"
    },
    context="A software engineer debugging a production memory leak issue.",
    actor_goal="Identify the root cause and get actionable steps to resolve the memory leak."
)

# 커스텀 프로필로 시뮬레이터 생성
simulator = ActorSimulator(
    actor_profile=profile,
    initial_query="Our service is experiencing high memory usage in production.",
    system_prompt_template="You are simulating: {actor_profile}",
    max_turns=10
)
```

`ActorProfile`의 필드는 다음과 같다.

| 필드 | 예제에서의 값 | 의미 |
|------|---------------|------|
| `traits` | `expertise_level`, `communication_style`, `patience_level`, `detail_preference` 등을 담은 딕셔너리 | 액터의 성격·성향 |
| `context` | 운영 환경의 메모리 누수를 디버깅하는 소프트웨어 엔지니어 | 액터가 처한 상황 |
| `actor_goal` | 근본 원인을 찾고 메모리 누수를 해결할 실행 가능한 단계 얻기 | 액터가 대화로 이루려는 목표 |

생성자 `ActorSimulator(...)`를 직접 호출할 때 예제에서 쓴 인자는 다음과 같다.

| 인자 | 설명 |
|------|------|
| `actor_profile` | 위에서 정의한 `ActorProfile` |
| `initial_query` | 대화를 시작하는 첫 질의 |
| `system_prompt_template` | 시스템 프롬프트 템플릿. `{actor_profile}` 자리에 프로필이 들어간다 |
| `max_turns` | 최대 대화 턴 수 |

> 💡 **이해 포인트:** 팩토리(`from_case_for_user_simulator`)는 `Case`의 `input`과 `task_description`에서 프로필과 첫 질의를 알아서 만들어 주는 지름길이다. 생성자를 직접 쓰면 이 둘(`actor_profile`, `initial_query`)을 직접 넘긴다.

## 커스텀 시스템 프롬프트

```python
custom_prompt = """
You are simulating a user with the following profile:
{actor_profile}

Guidelines:
- Be concise and direct
- Ask clarifying questions when needed
- Express satisfaction when goals are met
- Set `stop=True` on your structured response when your goal is achieved
"""

user_sim = ActorSimulator.from_case_for_user_simulator(
    case=case,
    system_prompt_template=custom_prompt,
    max_turns=10
)
```

프롬프트 템플릿에는 `{actor_profile}` 자리 표시자가 들어간다. 위 예제의 지침은 "간결하고 직접적으로 말할 것, 필요하면 확인 질문을 할 것, 목표가 충족되면 만족을 표현할 것, 목표를 이루면 구조화된 응답에 `stop=True`를 설정할 것"이다.

> 💡 **이해 포인트:** 커스텀 프롬프트를 쓸 때도 `stop=True` 지침을 넣어 두는 것이 좋다. 시뮬레이터는 이 플래그로 목표 달성을 알리고 대화를 끝내기 때문이다([사용자 시뮬레이션](user_simulation.md)의 "자동 종료" 참고).

## 커스텀 도구 추가하기

```python
from strands import tool

@tool
def check_order_status(order_id: str) -> str:
    """Check the status of an order."""
    return f"Order {order_id} is in transit"

user_sim = ActorSimulator.from_case_for_user_simulator(
    case=case,
    tools=[check_order_status],  # 시뮬레이터가 쓸 추가 도구
    max_turns=10
)
```

`tools` 인자로 넘긴 도구는 평가 대상 에이전트가 아니라 **시뮬레이터(가상 사용자)**가 쓰는 추가 도구다.

## 시뮬레이션에 다른 모델 쓰기

```python
user_sim = ActorSimulator.from_case_for_user_simulator(
    case=case,
    model="global.anthropic.claude-sonnet-5",  # 특정 모델 지정
    max_turns=10
)
```

## 재정의할 수 있는 항목 요약

| 인자 | 용도 |
|------|------|
| `system_prompt_template` | 시뮬레이션되는 사용자의 시스템 프롬프트 템플릿 |
| `tools` | 시뮬레이터에 추가로 줄 도구 목록 |
| `model` | 시뮬레이션에 쓸 모델(예: Bedrock 모델 ID 문자열) |
| `max_turns` | 최대 대화 턴 수 |

## 관련 문서

- [사용자 시뮬레이션](user_simulation.md): 멀티턴 사용자 시뮬레이션 평가 실행
- [시뮬레이터 개요](index.md): ActorSimulator와 시뮬레이터 프레임워크 알아보기
- [빠른 시작 가이드](../quickstart.md): Strands Evals 시작하기

## 핵심 정리

- `from_case_for_user_simulator()`는 `Case`의 `input`과 `task_description`으로 프로필을 자동 생성하며, 결과는 `actor_profile.traits`/`context`/`actor_goal`로 확인한다.
- 직접 제어하려면 `ActorProfile(traits, context, actor_goal)`을 만들어 `ActorSimulator(actor_profile=..., initial_query=..., system_prompt_template=..., max_turns=...)`에 넘긴다.
- `system_prompt_template`에는 `{actor_profile}` 자리 표시자를 넣고, 목표 달성 시 `stop=True`를 설정하라는 지침을 포함한다.
- `tools`로 시뮬레이터에 도구를 더 주고, `model`로 시뮬레이션 모델을 바꿀 수 있다.
