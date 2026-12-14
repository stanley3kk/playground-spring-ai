> 원문: https://strandsagents.com/docs/user-guide/sdk/multi-agent/multi-agent-patterns/

# 멀티 에이전트 패턴

에이전트 하나로 충분하지 않을 때는 여러 에이전트를 조율합니다. Strands는 에이전트를 구성하는 여러 방법을 제공합니다. 한 에이전트가 다른 에이전트를 도구로 호출하게 하거나, 프로세스 간에 에이전트를 연결하거나, 에이전트 풀을 내장 오케스트레이터에 맡길 수 있습니다. 아래에서 패턴을 고르거나, 세 가지 내장 오케스트레이터(Graph, Swarm, Workflow)를 비교한 내용을 이어서 읽어 보세요.

## 멀티 에이전트 패턴

[도구로서의 에이전트](agents-as-tools.md)한 에이전트에 다른 에이전트를 특화된 도구로 제공하여, 오케스트레이터가 도메인 전문가에게 위임하게 합니다.

[Agent-to-Agent (A2A)](agent-to-agent.md)별도의 서비스로 실행되는 에이전트를 Agent-to-Agent 프로토콜로 연결합니다.

[Swarm](swarm.md)서로에게 자율적으로 작업을 넘기는 특화된 에이전트 풀을 구성합니다.

[Graph](graph.md)각 노드에서의 LLM 결정이 경로를 선택하는 에이전트 플로차트를 분기와 루프와 함께 정의합니다.

[Workflow](workflow.md)고정된 태스크 그래프(DAG)를 재사용 가능한 단일 도구로 실행하며, 독립적인 태스크는 병렬로 실행합니다.

## 가장 작은 멀티 에이전트 시스템

에이전트를 구성하는 가장 간단한 방법은 한 에이전트를 다른 에이전트에 도구로 전달하는 것입니다. 오케스트레이터는 각 전문 에이전트의 설명을 읽고, 쿼리가 맞을 때 다른 도구를 호출하는 것과 똑같이 해당 에이전트를 호출합니다.
```python
from strands import Agent

# A specialized agent, passed directly to an orchestrator's tools
weather_agent = Agent(
    name="weather_agent",
    description="Answers questions about the weather.",
    system_prompt="You are a weather specialist.",
)

# The orchestrator calls the specialist when the query fits
orchestrator = Agent(
    system_prompt="Route weather questions to weather_agent; answer the rest yourself.",
    tools=[weather_agent],
)

orchestrator("What should I pack for Seattle this weekend?")
```
구조화된 오케스트레이션이 필요하면 내장된 Graph, Swarm, Workflow 패턴을 사용하세요. 이 페이지의 나머지 부분에서는 이 패턴들을 비교하여 어떤 것이 문제에 맞는지 판단할 수 있도록 돕습니다.

어떤 패턴이 문제에 가장 적합한지 판단하는 데 도움이 되도록, 핵심 개념, 공통점, 차이점 순으로 설명합니다.

## 멀티 에이전트 시스템의 핵심 아이디어

비교를 시작하기 전에 공통된 개념을 정리합시다. 멀티 에이전트 시스템은 단일 에이전트 혼자서는 달성하기에 너무 복잡하거나 큰 공통의 목표를 이루기 위해 서로 상호작용하는 여러 자율 에이전트로 구성된 시스템입니다.

핵심 원칙은 다음과 같습니다.

-   오케스트레이션(Orchestration): 에이전트 간 정보와 작업의 흐름을 관리하는 제어 로직 또는 구조
-   전문화(Specialization): 에이전트는 특정한 역할이나 전문성, 그리고 사용할 수 있는 도구 집합을 가집니다.
-   협업(Collaboration): 에이전트는 소통하고 정보를 공유하며 서로의 작업을 이어받아 작업합니다.

Graph, Swarm, Workflow는 서로 다른 오케스트레이션 방식입니다. Graph와 Swarm은 SDK에 내장된 오케스트레이터입니다. Workflow는 에이전트를 코드로 연결하여 직접 구현하는 패턴입니다.

## Graph, Swarm, Workflow의 상위 수준 공통점

Strands 시스템 안에서 이들은 몇 가지 공통점을 가집니다.

-   모두 사용자의 복잡한 문제를 해결하는 것을 궁극적인 목표로 합니다.
-   모두 하나의 Strands `Agent`를 행동의 최소 단위로 사용합니다.
-   모두 최종 답에 도달하기 위해 서로 다른 구성 요소 간에 정보를 전달합니다.

## Graph, Swarm, Workflow의 차이점

> ⚠️ 더 명확히 말하면, 이 패턴들 사이에서 가장 중요하게 고려해야 할 차이는 **실행 경로가 어떻게 결정되는가**입니다.

| 항목 | Graph | Swarm | Workflow |
| --- | --- | --- | --- |
| 핵심 개념 | 개발자가 정의한 구조화된 플로차트로, 에이전트가 어떤 경로를 택할지 결정합니다. | 자율적으로 작업을 넘기는 동적이고 협업적인 에이전트 팀입니다. | 대화형이 아닌 단일 도구로 실행되는, 미리 정의된 태스크 그래프(DAG)입니다. |
| 구조 | 개발자가 모든 노드(에이전트)와 엣지(전환)를 미리 정의합니다. | 개발자가 에이전트 풀을 제공합니다. 경로는 에이전트들이 스스로 결정합니다. | 개발자가 모든 태스크와 그 의존성을 코드로 정의합니다. |
| 실행 흐름 | 통제되지만 동적입니다.  
흐름은 그래프 엣지를 따르지만, 각 노드에서의 LLM 결정이 경로를 정합니다. | 순차적이며 자율적입니다.  
에이전트가 작업을 수행한 뒤 가장 적합한 동료에게 제어권을 넘깁니다. | 결정적이며 병렬적입니다.  
흐름은 의존성 그래프로 고정됩니다. 독립적인 태스크는 병렬로 실행됩니다. |
| 사이클 허용? | 예. | 예. | 아니요. |
| 상태 공유 메커니즘 | 공유 상태 객체가 모든 에이전트에 전달되며, 에이전트는 이를 자유롭게 읽고 수정할 수 있습니다. | 원래 요청, 작업 기록, 이전 에이전트의 지식을 담은 공유 컨텍스트 또는 작업 메모리를 모든 에이전트가 사용할 수 있습니다. | 도구가 태스크 출력을 자동으로 캡처하여 의존하는 태스크의 입력으로 전달합니다. |
| 대화 기록 | 전체 트랜스크립트.  
전체 대화 기록이 공유 상태의 일부이므로 모든 에이전트가 완전하고 공개된 컨텍스트를 갖습니다. | 공유 트랜스크립트.  
공유 컨텍스트는 에이전트 핸드오프의 전체 기록과 이전 에이전트가 기여한 지식을 현재 에이전트에게 제공합니다. | 태스크별 컨텍스트.  
태스크는 전체 기록이 아니라 의존하는 태스크의 관련 결과를 선별한 요약을 받습니다. |
| 동작 제어 | 각 단계에서의 사용자 입력이 그래프가 다음에 택할 경로에 직접 영향을 줄 수 있습니다. | 사용자의 초기 프롬프트가 목표를 정의하지만, 그 이후 Swarm은 자율적으로 실행됩니다. | 사용자의 프롬프트가 미리 정의된 워크플로를 트리거할 수는 있지만, 내부 구조를 바꿀 수는 없습니다. |
| 확장성 | 프로세스 복잡도(많은 분기, 조건)에 잘 확장됩니다. | 팀의 전문 에이전트 수와 협업 작업의 복잡도에 따라 확장됩니다. | 반복 가능한 복잡한 작업에 잘 확장됩니다. |
| 오류 처리 | 제어 가능합니다.  
개발자가 명시적인 "오류" 엣지를 정의하여 단계가 실패하면 특정 오류 처리 노드로 흐름을 보낼 수 있습니다. | 에이전트 주도입니다.  
에이전트가 오류 처리 전문가에게 넘기기로 결정할 수 있습니다. 시스템은 타임아웃과 핸드오프 제한으로 무한 루프를 방지합니다. | 시스템 차원입니다. 한 태스크의 실패는 하위의 의존 태스크를 모두 중단시킵니다. 전체 워크플로가 `Failed` 상태가 될 가능성이 높습니다. |

## 각 패턴을 사용할 때

이제 패턴 간 차이에 대한 일반적인 개념이 잡혔을 것입니다. 효과적인 시스템을 만들려면 올바른 패턴을 선택하는 것이 중요합니다.

### [Graph](graph.md)를 사용할 때

조건부 로직, 분기, 루프가 필요하면서도 결정적인 실행 흐름을 갖는 구조화된 프로세스가 필요할 때 사용합니다. `Graph`는 비즈니스 프로세스나, 현재 단계의 결과에 따라 다음 단계가 결정되는 모든 작업을 모델링하는 데 적합합니다.

예시:

-   대화형 고객 지원: 사용자 의도에 따라 대화를 라우팅합니다("주문에 대해 질문이 있어요, 주소를 변경해야 해요, 상담원이 필요해요").
-   오류 경로가 있는 데이터 검증: 에이전트가 데이터를 검증하고, 결과에 따라 조건부 엣지가 "처리" 노드 또는 미리 정의된 "오류 처리" 노드로 보냅니다.

### [Swarm](swarm.md)을 사용할 때

문제를 서로 다른 전문적 관점이 도움이 되는 하위 작업으로 나눌 수 있을 때 사용합니다. `Swarm`은 탐색, 브레인스토밍, 또는 협업적 핸드오프를 통한 여러 소스의 정보 종합에 이상적입니다. 에이전트 전문화와 공유 컨텍스트를 활용하여 다양하고 포괄적인 결과를 생성합니다.

예시:

-   다학제 인시던트 대응: 모니터링 에이전트가 문제를 감지하여 network\_specialist에게 넘기고, 이 에이전트가 데이터베이스 문제로 진단하여 database\_admin에게 넘깁니다.
-   소프트웨어 개발: [`Swarm` 문서](swarm.md#how-swarms-work)에 나온 것처럼, researcher가 architect에게, architect가 coder에게, coder가 reviewer에게 넘깁니다. 경로는 창발적(emergent)으로 만들어집니다.

### [Workflow](workflow.md)를 사용할 때

복잡하지만 반복 가능한 프로세스를 하나의 신뢰할 수 있고 재사용 가능한 도구로 캡슐화하고 싶을 때 사용합니다. `Workflow`는 에이전트가 하나의 강력한 동작으로 실행할 수 있는, 개발자가 정의한 태스크 그래프입니다.

예시:

-   자동화된 데이터 파이프라인: 데이터를 추출, 분석, 보고하는 고정된 태스크 집합으로, 독립적인 분석 단계는 병렬로 실행할 수 있습니다.
-   표준 비즈니스 프로세스: 계정 생성, 교육 배정, 환영 이메일 발송으로 신규 직원을 온보딩하는 과정 전체를 하나의 에이전트 동작으로 트리거합니다.

## 멀티 에이전트 패턴 간 공유 상태
Graph와 Swarm 패턴 모두 `invocation_state` 파라미터를 통해 모든 에이전트에 공유 상태를 전달할 수 있습니다. 이를 통해 LLM에 노출하지 않고도 에이전트 간에 컨텍스트와 구성을 공유할 수 있습니다.

**공유 상태의 동작 방식**

`invocation_state`는 다음 대상에 자동으로 전파됩니다.

-   패턴 내 모든 에이전트(`**kwargs`를 통해)
-   `@tool(context=True)`를 사용할 때 `ToolContext`를 통한 도구 - [Python 도구](../tools/custom-tools.md#accessing-state-in-tools) 참고
-   도구 관련 훅(BeforeToolCallEvent, AfterToolCallEvent) - [훅](../agents/hooks.md#accessing-invocation-state-in-hooks) 참고

**사용 예시**

```python
# Same invocation_state works for both patterns
shared_state = {
    "user_id": "user123",
    "session_id": "sess456",
    "debug_mode": True,
    "database_connection": db_connection_object
}

# Execute with Graph
result = graph(
    "Analyze customer data",
    invocation_state=shared_state
)

# Execute with Swarm (same shared_state)
result = swarm(
    "Analyze customer data",
    invocation_state=shared_state
)
```

**도구에서 공유 상태 접근하기**

```python
from strands import tool, ToolContext

@tool(context=True)
def query_data(query: str, tool_context: ToolContext) -> str:
    user_id = tool_context.invocation_state.get("user_id")
    debug_mode = tool_context.invocation_state.get("debug_mode", False)
    # Use context for personalized queries...
```

### 중요한 구분

-   **공유 상태**: 프롬프트에 나타나지 않고 에이전트 간에 공유되는 구성과 객체입니다. 각 SDK에서 공유 상태가 동작하는 방식은 위의 언어별 탭을 참고하세요.
-   **패턴별 데이터 흐름**: 각 패턴은 LLM이 추론해야 하는 데이터를 전달하는 고유한 메커니즘을 가집니다. Swarm의 공유 컨텍스트와 Graph의 에이전트 입력이 그 예입니다.

프롬프트에 나타나면 안 되는 컨텍스트와 구성에는 공유 상태를 사용하고, LLM이 추론해야 하는 데이터에는 각 패턴 고유의 데이터 흐름 메커니즘을 사용하세요.

## 다음으로 볼 내용

에이전트 구성이 처음이라면 위에서 소개한 가장 작은 패턴인 [도구로서의 에이전트](agents-as-tools.md)부터 시작하고, 구조화된 조율이 필요해지면 내장 오케스트레이터를 사용하세요. 실행 경로가 어떻게 결정되는지를 기준으로 선택합니다. 분기와 루프가 있는 개발자 정의 플로차트가 프로세스에 맞으면 [Graph](graph.md), 전문 에이전트가 자율적으로 작업을 넘겨야 하면 [Swarm](swarm.md), 고정된 태스크 그래프를 재사용 가능한 단일 도구로 실행해야 하면 [Workflow](workflow.md)를 선택하세요.

별도의 서비스로 실행되는 에이전트를 연결하려면 [Agent-to-Agent (A2A)](agent-to-agent.md)를 참고하세요.

## 관련 페이지

- [A2A 서버 구성](a2a-server-configuration.md) (공유 태그 1개)
- [에이전트 워크플로: Strands Agents SDK로 멀티 에이전트 시스템 구축](workflow.md) (공유 태그 1개)
- [Agent-to-Agent (A2A) 프로토콜](agent-to-agent.md) (공유 태그 1개)
- [Graph 구성 요소](graph-components.md) (공유 태그 1개)
- [Graph 멀티 에이전트 패턴](graph.md) (공유 태그 1개)
- [Swarm 멀티 에이전트 패턴](swarm.md) (공유 태그 1개)
- [도구로서의 에이전트](agents-as-tools.md) (공유 태그 1개)
- [멀티 에이전트 시스템의 인터럽트](../interrupts-multi-agent.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/multiagent/base.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/multiagent/base.py)
- [harness-sdk/strands-py/src/strands/multiagent/graph.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/multiagent/graph.py)
- [harness-sdk/strands-py/src/strands/multiagent/swarm.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/multiagent/swarm.py)

