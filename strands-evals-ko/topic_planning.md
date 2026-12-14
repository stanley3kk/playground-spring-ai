# 커버리지를 위한 주제 계획 (Plan topics for coverage)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/topic_planning/

**한눈에 보기**

- 큰 실험을 생성할 때 케이스가 한 주제에 몰리지 않고 에이전트가 하는 일 전반에 퍼지도록 하는 기능이다.
- `ExperimentGenerator.from_context_async`에 `num_topics`를 넘기면 자동으로 주제를 나눠 케이스를 분배한다.
- CLI에서는 `strands-evals generate --num-topics`로 같은 기능을 쓴다.
- 주제를 미리 확인하거나 조정하려면 `TopicPlanner`를 직접 사용한다.

큰 실험을 생성할 때는 케이스가 한 가지 작업에 몰리지 않고, 에이전트가 처리하는 작업 전 범위에 고르게 퍼져 있기를 원한다. 주제 계획(topic planning)은 주어진 컨텍스트를 서로 다른 주제로 나누고 그 주제들에 케이스를 분배한다. 이 작업은 `ExperimentGenerator`를 통해 자동으로 할 수도 있고, `TopicPlanner` 유틸리티로 명시적으로 할 수도 있다.

## 주제 기반 다단계 생성

`from_context_async`에 `num_topics`를 넘기면, 생성기가 컨텍스트를 서로 다른 주제로 나눈 다음 요청한 케이스 수를 그 주제들에 나눠 담는다.

```python
import asyncio
from strands_evals.generators import ExperimentGenerator
from strands_evals.evaluators import TrajectoryEvaluator

generator = ExperimentGenerator[str, str](
    input_type=str,
    output_type=str,
    include_expected_trajectory=True
)

async def generate_with_topics():
    experiment = await generator.from_context_async(
        context="""
        Customer service agent with tools:
        - search_knowledge_base(query: str) -> str
        - create_ticket(issue: str, priority: str) -> str
        - send_email(to: str, subject: str, body: str) -> str
        """,
        task_description="Customer service assistant",
        num_cases=15,
        num_topics=3,  # 3개 주제에 분배
        evaluator=TrajectoryEvaluator
    )

    # 케이스는 대략 다음과 같이 주제별로 분배된다:
    # - 주제 1: 지식 베이스 조회 (5개 케이스)
    # - 주제 2: 티켓 생성 시나리오 (5개 케이스)
    # - 주제 3: 이메일 커뮤니케이션 (5개 케이스)

    return experiment

experiment = asyncio.run(generate_with_topics())
```

같은 옵션을 명령줄에서도 [`strands-evals generate`](cli/generate.md)의 `--num-topics`로 쓸 수 있다.

```bash
strands-evals generate \
  --context "$(cat tools.txt)" \
  --task-description "Customer service assistant" \
  --num-cases 15 \
  --num-topics 3 \
  --evaluator TrajectoryEvaluator \
  -o experiments/generated.json
```

`--num-topics`를 생략하면 모든 케이스를 하나의 프롬프트로 생성한다.

> 💡 **이해 포인트:** 주제 없이 한 번에 생성하면 LLM이 비슷한 유형의 케이스를 반복해 만들기 쉽다. 주제를 먼저 나누고 주제별로 생성하는 "다단계" 방식이 다양성을 확보하는 핵심이다.

## TopicPlanner

`TopicPlanner`는 테스트 케이스 생성을 위해 다양하면서도 서로 겹치지 않는 주제를 계획한다. 그래서 케이스가 에이전트가 하는 여러 일에 골고루 퍼진다. 케이스를 생성하기 전에 주제를 직접 살펴보거나 조정하고 싶을 때 이 클래스를 직접 쓴다.

### TopicPlanner의 동작 방식

1. **컨텍스트 분석**: 에이전트의 컨텍스트와 작업 설명(task description)을 검토한다.
2. **주제 식별**: 다양하고 서로 겹치지 않는 주제를 생성한다.
3. **커버리지 계획**: 테스트 케이스를 주제들에 전략적으로 분배한다.
4. **핵심 측면 정의**: 집중 테스트를 위해 주제마다 2~5개의 핵심 측면(key aspect)을 지정한다.

### 주제 계획 예제

```python
import asyncio
from strands_evals.generators.topic_planner import TopicPlanner

planner = TopicPlanner()

async def plan_topics():
    topic_plan = await planner.plan_topics_async(
        context="""
        E-commerce agent with capabilities:
        - Product search and recommendations
        - Order management and tracking
        - Customer support and returns
        - Payment processing
        """,
        task_description="E-commerce assistant",
        num_topics=4,
        num_cases=20
    )

    # 생성된 주제 확인
    for topic in topic_plan.topics:
        print(f"\nTopic: {topic.title}")
        print(f"Description: {topic.description}")
        print(f"Key Aspects: {', '.join(topic.key_aspects)}")

    return topic_plan

topic_plan = asyncio.run(plan_topics())
```

### 주제(Topic) 구조

각 주제는 다음 필드를 갖는다.

```python
class Topic(BaseModel):
    title: str  # 짧은 설명형 제목
    description: str  # 간단한 설명
    key_aspects: list[str]  # 탐색할 측면 2~5개
```

| 필드 | 타입 | 설명 |
|------|------|------|
| `title` | `str` | 짧은 설명형 제목 |
| `description` | `str` | 간단한 설명 |
| `key_aspects` | `list[str]` | 탐색할 측면 2~5개 |

## 관련 문서

- [실험 생성기](experiment_generator.md): 실험을 자동으로 생성한다.
- [`strands-evals generate`](cli/generate.md): 명령줄에서 주제 계획 기반 생성을 한다.
- [빠른 시작 가이드](quickstart.md): Strands Evals를 시작한다.

## 핵심 정리

- 주제 계획은 생성된 케이스가 에이전트의 작업 범위 전반에 고르게 퍼지도록 한다.
- 가장 간단한 방법은 `from_context_async(..., num_topics=N)`이며, CLI에서는 `--num-topics N`이다. 생략하면 단일 프롬프트로 생성한다.
- `TopicPlanner.plan_topics_async()`로 주제를 먼저 뽑아 확인·조정할 수 있다.
- 각 `Topic`은 `title`, `description`, 2~5개의 `key_aspects`로 구성된다.
