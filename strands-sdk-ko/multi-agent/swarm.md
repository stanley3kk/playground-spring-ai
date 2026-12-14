> 원문: https://strandsagents.com/docs/user-guide/sdk/multi-agent/swarm/

# 스웜 (Swarm)

Swarm은 전문화된 에이전트 풀을 하나의 오케스트레이터에 맡기고, 에이전트들이 고정된 경로 없이 자율적으로 서로에게 작업을 넘기게 합니다. 작업에 여러 관점이 도움이 되고, 개발자가 정의한 그래프가 아니라 에이전트가 다음에 작업할 주체를 결정하게 하고 싶을 때 사용하세요.

순차적이거나 계층적인 구성과 달리, Swarm은 공유 컨텍스트와 작업 메모리를 통해 에이전트를 조율합니다.

-   에이전트는 중앙 제어 없이 자율적으로 서로에게 작업을 넘깁니다.
-   모든 에이전트는 전체 작업 컨텍스트와 앞선 에이전트들이 기여한 지식을 읽습니다.
-   작업은 각 에이전트의 전문성에 따라 동적으로 분배됩니다.
-   텍스트, 이미지 및 기타 콘텐츠 타입을 모두 입력으로 지원합니다.

## Swarm의 동작 방식

전문화된 에이전트 그룹이 서로 작업을 넘기면 단일 에이전트보다 문제를 더 철저하게 다룰 수 있습니다. Swarm의 각 에이전트는 다음과 같이 동작합니다.

1.  전체 작업 컨텍스트에 접근할 수 있습니다
2.  어떤 에이전트들이 작업을 수행했는지 이력을 볼 수 있습니다
3.  다른 에이전트가 기여한 공유 지식에 접근할 수 있습니다
4.  다른 전문성을 가진 에이전트에게 넘길 시점을 스스로 결정할 수 있습니다

> **다이어그램:** researcher, architect, coder, reviewer 네 에이전트로 구성된 스웜의 실행 예시 중 하나. 사용자의 작업은 진입점인 researcher에게 전달됩니다. researcher는 architect에게, architect는 coder에게, coder는 reviewer에게 작업을 넘깁니다. 어떤 에이전트든 다른 어떤 에이전트에게도 작업을 넘길 수 있으며, 각 핸드오프는 메시지와 선택적인 컨텍스트를 담습니다. 이후 reviewer가 핸드오프 없이 응답하면 스웜이 종료되고, 그 메시지가 사용자에게 전달되는 최종 응답이 됩니다.

## Swarm 만들기
Swarm을 만들려면 서로 다른 전문 분야를 가진 에이전트 모음을 정의해야 합니다. 기본적으로 목록의 첫 번째 에이전트가 초기 사용자 요청을 받지만, `entry_point` 매개변수로 어떤 에이전트든 진입점으로 지정할 수 있습니다.

```python
import logging
from strands import Agent
from strands.multiagent import Swarm

# Enable debug logs and print them to stderr
logging.getLogger("strands.multiagent").setLevel(logging.DEBUG)
logging.basicConfig(
    format="%(levelname)s | %(name)s | %(message)s",
    handlers=[logging.StreamHandler()]
)

# Create specialized agents
researcher = Agent(name="researcher", system_prompt="You are a research specialist...")
coder = Agent(name="coder", system_prompt="You are a coding specialist...")
reviewer = Agent(name="reviewer", system_prompt="You are a code review specialist...")
architect = Agent(name="architect", system_prompt="You are a system architecture specialist...")

# Create a swarm with these agents, starting with the researcher
swarm = Swarm(
    [coder, researcher, reviewer, architect],
    entry_point=researcher,  # Start with the researcher
    max_handoffs=20,
    max_iterations=20,
    execution_timeout=900.0,  # 15 minutes
    node_timeout=300.0,       # 5 minutes per agent
    repetitive_handoff_detection_window=8,  # There must be >= 3 unique agents in the last 8 handoffs
    repetitive_handoff_min_unique_agents=3
)

# Execute the swarm on a task
result = swarm("Design and implement a simple REST API for a todo app")
# Or use invoke_async for async execution: result = await swarm.invoke_async(...)

# Access the final result
print(f"Status: {result.status}")
print(f"Node history: {[node.node_id for node in result.node_history]}")
```

이 예제의 흐름은 다음과 같습니다.

1.  `researcher`가 초기 요청을 받고, `architect`에게 넘기는 것으로 시작할 수 있습니다
2.  `architect`가 API와 시스템 아키텍처를 설계합니다
3.  API와 아키텍처를 구현하도록 `coder`에게 넘깁니다
4.  `coder`가 코드를 작성합니다
5.  코드 리뷰를 위해 `reviewer`에게 넘깁니다
6.  마지막으로 `reviewer`가 최종 결과를 제공합니다

## Swarm 설정

다음 초기화 매개변수는 스웜의 동작과 안전 한도를 제어합니다.
| 매개변수 | 설명 | 기본값 |
| --- | --- | --- |
| `entry_point` | 시작할 에이전트 인스턴스 | None (첫 번째 에이전트 사용) |
| `max_handoffs` | 허용되는 에이전트 핸드오프의 최대 횟수 | 20 |
| `max_iterations` | 모든 에이전트에 걸친 총 반복 횟수의 최댓값 | 20 |
| `execution_timeout` | 전체 실행 타임아웃(초) | 900.0 (15분) |
| `node_timeout` | 개별 에이전트 타임아웃(초) | 300.0 (5분) |
| `repetitive_handoff_detection_window` | 핑퐁 동작을 확인할 최근 노드의 수 | 0 (비활성화) |
| `repetitive_handoff_min_unique_agents` | 최근 시퀀스에서 필요한 고유 노드의 최소 개수 | 0 (비활성화) |

## 멀티모달 입력 지원

Swarm은 콘텐츠 블록을 사용해 텍스트와 이미지 같은 멀티모달 입력을 지원합니다.
```python
from strands import Agent
from strands.multiagent import Swarm
from strands.types.content import ContentBlock

# Create agents for image processing workflow
image_analyzer = Agent(name="image_analyzer", system_prompt="You are an image analysis expert...")
report_writer = Agent(name="report_writer", system_prompt="You are a report writing expert...")

# Create the swarm
swarm = Swarm([image_analyzer, report_writer])

# Create content blocks with text and image
content_blocks = [
    ContentBlock(text="Analyze this image and create a report about what you see:"),
    ContentBlock(image={"format": "png", "source": {"bytes": image_bytes}}),
]

# Execute the swarm with multi-modal input
result = swarm(content_blocks)
```
## Swarm 조율
**핸드오프 도구**

Python에서 Swarm을 만들면 각 에이전트에는 조율을 위한 특수 도구가 자동으로 제공됩니다. 에이전트는 전문적인 도움이 필요할 때 다른 에이전트에게 제어권을 넘길 수 있습니다.

```python
# Handoff Tool Description: Transfer control to another agent in the swarm for specialized help.
handoff_to_agent(
    agent_name="coder",
    message="I need help implementing this algorithm in Python",
    context={"algorithm_details": "..."}
)
```

**공유 컨텍스트**

Swarm은 모든 에이전트가 접근할 수 있는 공유 컨텍스트를 유지합니다. 여기에는 다음이 포함됩니다.

-   원래의 작업 설명
-   어떤 에이전트들이 작업을 수행했는지의 이력
-   이전 에이전트들이 기여한 지식
-   협업 가능한 에이전트 목록

각 에이전트에 전달되는 형식화된 컨텍스트는 다음과 같습니다.

```plaintext
Handoff Message: The user needs help with Python debugging - I've identified the issue but need someone with more expertise to fix it.

User Request: My Python script is throwing a KeyError when processing JSON data from an API

Previous agents who worked on this: data_analyst → code_reviewer

Shared knowledge from previous agents:
• data_analyst: {"issue_location": "line 42", "error_type": "missing key validation", "suggested_fix": "add key existence check"}
• code_reviewer: {"code_quality": "good overall structure", "security_notes": "API key should be in environment variable"}

Other agents available for collaboration:
Agent name: data_analyst. Agent description: Analyzes data and provides deeper insights
Agent name: code_reviewer.
Agent name: security_specialist. Agent description: Focuses on secure coding practices and vulnerability assessment

You have access to swarm coordination tools if you need help from other agents.
```

## 공유 상태

Swarm은 모든 에이전트에 공유 상태(shared state)를 전달하는 것을 지원합니다. 이를 통해 LLM에 노출하지 않고 에이전트 간에 컨텍스트와 설정을 공유할 수 있으며, 협업에 사용되는 공유 컨텍스트와는 분리되어 유지됩니다.

예제와 모범 사례를 포함한 공유 상태에 대한 자세한 내용은 [멀티 에이전트 패턴 전반의 공유 상태](multi-agent-patterns.md#shared-state-across-multi-agent-patterns)를 참고하세요.

## 스트리밍 이벤트

Swarm은 실행 중 이벤트의 실시간 스트리밍을 지원합니다. 이를 통해 에이전트 협업, 핸드오프, 자율적인 조율 과정을 확인할 수 있습니다.
```python
from strands import Agent
from strands.multiagent import Swarm

# Create specialized agents
coordinator = Agent(name="coordinator", system_prompt="You coordinate tasks...")
specialist = Agent(name="specialist", system_prompt="You handle specialized work...")

# Create swarm
swarm = Swarm([coordinator, specialist])

# Stream events during execution
async for event in swarm.stream_async("Design and implement a REST API"):
    # Track node execution
    if event.get("type") == "multiagent_node_start":
        print(f"Agent {event['node_id']} taking control")

    # Monitor agent events
    elif event.get("type") == "multiagent_node_stream":
        inner_event = event["event"]
        if "data" in inner_event:
            print(inner_event["data"], end="")

    # Track handoffs
    elif event.get("type") == "multiagent_handoff":
        from_nodes = ", ".join(event['from_node_ids'])
        to_nodes = ", ".join(event['to_node_ids'])
        print(f"\nHandoff: {from_nodes} -> {to_nodes}")

    # Get final result
    elif event.get("type") == "multiagent_result":
        result = event["result"]
        print(f"\nSwarm completed: {result.status}")
```
모든 멀티 에이전트 이벤트 타입에 대한 자세한 내용은 [스트림 이벤트 타입](../streaming/events.md#multi-agent-events) 레퍼런스를 참고하세요.

## Swarm 결과

Swarm이 실행을 마치면 상세 정보가 담긴 결과 객체를 반환합니다.
```python
result = swarm("Design a system architecture for...")

# Check execution status
print(f"Status: {result.status}")  # COMPLETED, FAILED, etc.

# See which agents were involved
for node in result.node_history:
    print(f"Agent: {node.node_id}")

# Get results from specific nodes
analyst_result = result.results["analyst"].result
print(f"Analysis: {analyst_result}")

# Get performance metrics
print(f"Total iterations: {result.execution_count}")
print(f"Execution time: {result.execution_time}ms")
print(f"Token usage: {result.accumulated_usage}")
```
## 안전 장치

Swarm에는 무한 루프를 방지하고 안정적인 실행을 보장하기 위한 여러 안전 장치가 포함되어 있습니다.

1.  **단계 제한**: 에이전트 실행의 총 횟수에 상한을 두어 폭주하는 루프를 방지합니다
2.  **실행 타임아웃**: Swarm의 최대 총 실행 시간을 설정합니다
3.  **노드 타임아웃**: 단일 에이전트가 실행될 수 있는 시간을 제한합니다
4.  **반복 핸드오프 감지**: 에이전트가 끝없이 제어권을 주고받는 것을 방지합니다

구체적인 매개변수와 기본값은 SDK마다 다릅니다. 자세한 내용은 [Swarm 설정](#swarm-configuration) 표를 참고하세요.

## 모범 사례

1.  **전문화된 에이전트 만들기**: Swarm의 각 에이전트에 명확한 역할을 정의합니다
2.  **설명적인 에이전트 이름 사용**: 이름은 에이전트의 전문 분야를 반영해야 합니다
3.  **적절한 타임아웃 설정**: 작업 복잡도와 예상 실행 시간에 맞게 조정합니다
4.  **반복 핸드오프 감지 활성화**: 감지 매개변수를 설정하여 에이전트 간 핑퐁 동작을 방지합니다
5.  **다양한 전문성 포함**: Swarm에 서로 보완적인 역량을 가진 에이전트가 있도록 합니다
6.  **에이전트 설명 제공**: 에이전트에 설명을 추가해 다른 에이전트가 그 역량을 이해하도록 돕습니다
7.  **멀티모달 입력 사용**: 이미지를 포함한 풍부한 입력에는 ContentBlock을 전달합니다

## SDK 간 차이점

Swarm 패턴은 여러 SDK에서 사용할 수 있습니다. 핵심 개념은 같지만 동작에 차이가 있습니다.

**핸드오프 메커니즘**: Python은 에이전트가 핸드오프를 일으키기 위해 호출하는 `handoff_to_agent` 도구를 주입합니다. TypeScript는 구조화된 출력 스키마(`{ agentId, message, context }`)를 사용하므로 모든 에이전트의 응답이 이 스키마의 형태를 따릅니다. `agentId`가 있으면 오케스트레이터는 `message`를 입력으로 하여 해당 에이전트에게 넘기고, 생략되면 `message`가 최종 스웜 응답이 됩니다. 마지막 에이전트의 출력도 항상 스키마의 형태를 따르지만, 에이전트는 자신의 턴 동안 부수 효과(도구 호출, API 호출)를 여전히 일으킬 수 있습니다.

**공유 컨텍스트**: Python은 에이전트 간에 키-값 쌍을 누적하는 변경 가능한(mutable) `SharedContext`를 유지하며, 각 에이전트가 이를 읽고 쓸 수 있습니다. TypeScript는 컨텍스트를 직렬화한 JSON 텍스트 블록으로 다음 에이전트에 대한 핸드오프 입력에 담아 전달하므로, 에이전트 간 변경 가능한 상태를 피합니다.

**단계 제한**: Python은 `max_handoffs`와 `max_iterations`라는 별도의 제한을 사용합니다. TypeScript는 시작 에이전트를 포함한 에이전트 실행의 총 횟수를 세는 단일 `maxSteps`를 사용합니다.

**노드 입력**: Python은 원래 작업, 전체 노드 이력 체인, 누적된 공유 컨텍스트, 사용 가능한 에이전트 설명을 포함하는 풍부한 컨텍스트 문자열을 각 수신 에이전트에 대해 구성합니다. TypeScript는 넘기는 에이전트의 핸드오프 메시지와 직렬화된 컨텍스트만 전달합니다. 에이전트 설명은 라우팅 결정을 위해 이미 구조화된 출력 스키마에 포함되어 있습니다.

**오류 처리**: 두 SDK 모두 노드 실패는 FAILED 결과를 만듭니다. `maxSteps`를 초과하면 TypeScript는 이 전역 한도에 대해 빠른 실패(fail-fast) 동작을 촉진하기 위해 예외를 던지고, Python은 FAILED 결과를 반환합니다. 반복 핸드오프 감지는 두 SDK 모두에서 소프트 한도입니다. TypeScript는 감지 사유를 `error`에 담은 FAILED 결과를 반환합니다.

**반복 핸드오프 범위**: Python의 감지 윈도우는 같은 작업의 인터럽트 후 재개 과정에서도 복원되므로, 재개에 걸쳐 일어나는 핑퐁도 감지됩니다. TypeScript의 윈도우는 현재 호출 범위로 한정되며 재개할 때마다 초기화되므로, 여러 번의 재개에 걸쳐 인터럽트와 번갈아 일어나는 핑퐁은 감지되지 않습니다. 스웜이 작업 도중 인터럽트될 수 있다면 `maxSteps`를 설정하세요. 이는 TypeScript가 재개 시에도 단계 수를 이어받는 `maxSteps` 자체와는 반대입니다.

**노드 취소**: 두 SDK 모두 훅 콜백을 통해 실행 전에 노드를 취소하는 것을 지원합니다. TypeScript에서는 취소된 노드가 CANCELLED 결과 상태를 만들어, 오케스트레이터가 취소와 실패를 구분할 수 있습니다. Python에서는 취소된 노드가 FAILED 상태가 됩니다.

## 관련 페이지

- [A2A 서버 설정](a2a-server-configuration.md) (공유 태그 1개)
- [에이전트 워크플로: Strands Agents SDK로 멀티 에이전트 시스템 구축하기](workflow.md) (공유 태그 1개)
- [Agent-to-Agent (A2A) 프로토콜](agent-to-agent.md) (공유 태그 1개)
- [여러 에이전트 조율하기](multi-agent-patterns.md) (공유 태그 1개)
- [그래프 구성 요소](graph-components.md) (공유 태그 1개)
- [Graph 멀티 에이전트 패턴](graph.md) (공유 태그 1개)
- [도구로서의 에이전트](agents-as-tools.md) (공유 태그 1개)
- [멀티 에이전트 시스템의 인터럽트](../interrupts-multi-agent.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/multiagent/base.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/multiagent/base.py)
- [harness-sdk/strands-py/src/strands/multiagent/swarm.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/multiagent/swarm.py)

