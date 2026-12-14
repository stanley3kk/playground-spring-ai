> 원문: https://strandsagents.com/docs/user-guide/sdk/multi-agent/agents-as-tools/

# 도구로서의 에이전트(Agents as Tools)

## 개념: 도구로서의 에이전트

한 에이전트가 자신의 전문 분야 밖의 전문성이 필요할 때, 특화된 에이전트를 호출 가능한 도구로 감싸 오케스트레이터 에이전트가 작업을 위임하게 할 수 있습니다. 이렇게 하면 다음과 같은 계층 구조가 만들어집니다.

1.  **주(primary) 오케스트레이터 에이전트**가 사용자와의 상호작용을 처리하고 어떤 전문가를 호출할지 결정합니다
2.  **특화된 도구 에이전트**가 오케스트레이터의 호출을 받아 도메인별 작업을 수행합니다

이는 관리자가 팀의 전문가들을 조율하고, 각 전문가가 집중된 전문성을 발휘하는 방식과 비슷합니다. 하나의 에이전트가 모든 것을 처리하는 대신 각 작업이 가장 적합한 에이전트에게 돌아갑니다. 각 전문가는 집중된 책임 영역을 유지하고, 오케스트레이터는 명확한 지휘 체계를 가지며, 전문가는 각자의 시스템 프롬프트와 도구를 가진 채 독립적으로 추가, 제거, 조정될 수 있습니다.

## 패턴 구현하기

Strands는 에이전트를 도구로 구현하는 세 가지 방법을 제공합니다. 가장 간단한 설정은 `tools` 배열에 에이전트를 직접 전달하는 것이고, 도구 이름, 설명, 컨텍스트 동작을 사용자 지정하려면 `.as_tool()`을 사용하며, 에이전트 호출 방식을 완전히 제어하려면 `@tool` 데코레이터나 `tool()` 함수를 사용합니다.

> **다이어그램:** 도구로서의 에이전트. 사용자가 오케스트레이터 에이전트와 대화하고, 오케스트레이터는 research_assistant, product_recommendation_assistant, trip_planning_assistant라는 세 전문가 에이전트를 도구로 호출합니다. 각 전문가의 답변은 도구 결과로 오케스트레이터에 반환되며, 오케스트레이터는 여러 전문가를 호출한 뒤 그 답변을 종합해 사용자에게 응답할 수 있습니다.

### 에이전트를 직접 전달하기

에이전트를 도구로 사용하는 가장 간단한 방법은 `tools` 배열에 직접 전달하는 것입니다. SDK는 이를 `input` 문자열 매개변수를 받고 에이전트의 텍스트 응답을 반환하는 도구로 자동 변환합니다.
```python
from strands import Agent
from strands.vended_tools import http_request

# Create specialized agents
research_agent = Agent(
    system_prompt="""You are a specialized research assistant. Focus only on providing
    factual, well-sourced information in response to research questions.
    Always cite your sources when possible.""",
    tools=[http_request],
    callback_handler=None,
)

product_agent = Agent(
    system_prompt="""You are a specialized product recommendation assistant.
    Provide personalized product suggestions based on user preferences.""",
    tools=[http_request],
    callback_handler=None,
)

travel_agent = Agent(
    system_prompt="""You are a specialized travel planning assistant.
    Create detailed travel itineraries based on user preferences.""",
    tools=[http_request],
    callback_handler=None,
)

# Create the orchestrator: agents are automatically converted to tools
orchestrator = Agent(
    system_prompt="""You are an assistant that routes queries to specialized agents:
    - For research questions and factual information → Use the research_agent tool
    - For product recommendations and shopping advice → Use the product_agent tool
    - For travel planning and itineraries → Use the travel_agent tool
    - For simple questions not requiring specialized knowledge → Answer directly

    Always select the most appropriate tool based on the user's query.""",
    tools=[research_agent, product_agent, travel_agent],
)
```
각 전문가는 `callback_handler=None`를 설정하여 오케스트레이터만 콘솔에 출력하도록 합니다. 이 설정이 없으면 전문가의 기본 핸들러가 오케스트레이터의 출력과 함께 자신의 응답도 출력하며, [위임(delegation)](#delegation)을 사용할 때는 전문가의 텍스트가 두 번 나타납니다.

### 에이전트 도구 사용자 지정

도구 이름, 설명, 컨텍스트 동작을 사용자 지정해야 한다면 `.as_tool()`을 명시적으로 사용하세요.
```python
orchestrator = Agent(
    system_prompt="You are an assistant that routes queries to specialized agents.",
    tools=[
        research_agent.as_tool(
            name="research_assistant",
            description="Process and respond to research-related queries requiring factual information.",
        ),
    ],
)
```
#### 컨텍스트 관리

기본적으로 직접 전달과 `.as_tool()` 모두 호출 사이에 에이전트의 대화 컨텍스트를 초기화하므로, 모든 호출이 깨끗한 기준선에서 시작됩니다. 호출 간에 에이전트의 대화 히스토리를 유지하려면 다음과 같이 합니다.
```python
# Agent will remember prior interactions within the same orchestrator session
orchestrator = Agent(
    system_prompt="You are an assistant that routes queries to specialized agents.",
    tools=[research_agent.as_tool(preserve_context=True)],
)
```
이 설정은 서브 에이전트의 [인터럽트(interrupt)](../interrupts.md)가 어디에서 재개를 기다리는지도 결정합니다. `preserve_context=False`이면 오케스트레이터가 인터럽트된 턴을 저장하므로 재시작 후에도 재개할 수 있습니다. `preserve_context=True`이면 서브 에이전트가 자체 상태를 유지하므로, 이를 위해 서브 에이전트에 별도의 세션 매니저를 제공해야 합니다.

### 사용자 지정 에이전트 도구 만들기

사용자 지정 전처리/후처리, 오류 처리, 여러 매개변수 전달 등 에이전트 호출 방식을 더 세밀하게 제어하려면 에이전트를 감싸는 사용자 지정 도구를 만드세요.
```python
from strands import Agent, tool
from strands.vended_tools import http_request

RESEARCH_ASSISTANT_PROMPT = """
You are a specialized research assistant. Focus only on providing
factual, well-sourced information in response to research questions.
Always cite your sources when possible.
"""

@tool
def research_assistant(query: str) -> str:
    """
    Process and respond to research-related queries.

    Args:
        query: A research question requiring factual information

    Returns:
        A detailed research answer with citations
    """
    try:
        research_agent = Agent(
            system_prompt=RESEARCH_ASSISTANT_PROMPT,
            tools=[http_request],
            callback_handler=None,
        )

        response = research_agent(query)
        return str(response)
    except Exception as e:
        return f"Error in research assistant: {str(e)}"
```
같은 패턴으로 여러 특화 에이전트를 만들 수 있습니다.
```python
@tool
def product_recommendation_assistant(query: str) -> str:
    """
    Handle product recommendation queries by suggesting appropriate products.

    Args:
        query: A product inquiry with user preferences

    Returns:
        Personalized product recommendations with reasoning
    """
    try:
        product_agent = Agent(
            system_prompt="""You are a specialized product recommendation assistant.
            Provide personalized product suggestions based on user preferences.""",
            tools=[http_request, dialog],
            callback_handler=None,
        )
        # Implementation with response handling
        # ...
        return processed_response
    except Exception as e:
        return f"Error in product recommendation: {str(e)}"

@tool
def trip_planning_assistant(query: str) -> str:
    """
    Create travel itineraries and provide travel advice.

    Args:
        query: A travel planning request with destination and preferences

    Returns:
        A detailed travel itinerary or travel advice
    """
    try:
        travel_agent = Agent(
            system_prompt="""You are a specialized travel planning assistant.
            Create detailed travel itineraries based on user preferences.""",
            tools=[http_request],
            callback_handler=None,
        )
        # Implementation with response handling
        # ...
        return processed_response
    except Exception as e:
        return f"Error in trip planning: {str(e)}"
```
#### 오케스트레이터 에이전트 만들기

모든 특화 에이전트를 도구로 사용할 수 있는 오케스트레이터 에이전트를 만듭니다.
```python
from strands import Agent
from .specialized_agents import research_assistant, product_recommendation_assistant, trip_planning_assistant

MAIN_SYSTEM_PROMPT = """
You are an assistant that routes queries to specialized agents:
- For research questions and factual information → Use the research_assistant tool
- For product recommendations and shopping advice → Use the product_recommendation_assistant tool
- For travel planning and itineraries → Use the trip_planning_assistant tool
- For simple questions not requiring specialized knowledge → Answer directly

Always select the most appropriate tool based on the user's query.
"""

orchestrator = Agent(
    system_prompt=MAIN_SYSTEM_PROMPT,
    callback_handler=None,
    tools=[research_assistant, product_recommendation_assistant, trip_planning_assistant]
)
```
이 멀티 에이전트 구성이 복잡한 사용자 쿼리를 어떻게 처리하는지 살펴보겠습니다.
```python
# Example: e-commerce customer service system
customer_query = "I'm looking for hiking boots for a trip to Patagonia next month"

response = orchestrator(customer_query)

# This query can require multiple specialists. For example:
# 1. Call trip_planning_assistant to understand travel requirements for Patagonia
#    - Weather conditions in the region next month
#    - Typical terrain and hiking conditions
# 2. Call product_recommendation_assistant with that context to suggest boots
#    - Waterproof options for potential rain
#    - Proper ankle support for uneven terrain
#    - Brands known for durability in harsh conditions
# 3. Combine the specialist responses into one answer covering both the travel
#    planning and product recommendation aspects of the query
```
오케스트레이터는 쿼리의 각 측면을 가장 적합한 전문가에게 라우팅한 다음, 그 응답들을 두 도메인에 걸친 하나의 답변으로 종합합니다.

## 위임(Delegation)

서브 에이전트의 응답을 오케스트레이터 에이전트가 다시 처리하는 것을 원하지 않을 때가 있습니다. 불필요한 토큰 사용이 발생하고 서브 에이전트의 응답이 훼손될 수 있기 때문입니다. 예를 들면 다음과 같습니다.

-   다시 표현되어서는 안 되는, 생성된 소스 코드를 반환하는 코딩 에이전트
-   컴플라이언스 검토를 거친 문구가 사용자에게 변경 없이 전달되어야 하는 고객 서비스 에이전트
-   호출자가 직접 사용하는 구조화된 데이터를 반환하는 검색(retrieval) 에이전트

이런 경우 `.as_tool()`에 `delegate: true`를 전달하여 도구 에이전트를 위임자(delegate)로 표시할 수 있습니다. 이렇게 하면 오케스트레이터 에이전트는 위임자의 응답을 사용자에게 직접 반환하며, 오케스트레이터 모델의 추가 왕복을 건너뜁니다.
```python
from pydantic import BaseModel
from strands import Agent

class BillingResponse(BaseModel):
    summary: str
    refund_amount: float

billing_agent = Agent(
    name="billing_expert",
    description="Answers billing questions: charges, refunds, and invoices.",
    system_prompt="You handle billing questions with precision.",
    structured_output_model=BillingResponse,
    callback_handler=None,
)

orchestrator = Agent(
    system_prompt="""Route billing questions to billing_expert.
Answer general questions yourself.""",
    tools=[billing_agent.as_tool(delegate=True)],
)

result = orchestrator("Why was I charged twice?")
# result contains the billing agent's structured JSON response, unchanged
```
성공하면 에이전트 루프(agent loop)가 `stop_reason == 'end_turn'`으로 중지되고, `AgentResult`에는 추가적인 모델 처리 없이 위임자의 콘텐츠가 담깁니다. 위임자의 스트리밍 이벤트는 부모의 스트림에 그대로 나타나므로, 호출자는 전문가의 토큰이 도착하는 대로 볼 수 있습니다.

알아 두어야 할 제한 사항은 다음과 같습니다.

-   **턴당 하나의 위임 도구**: 에이전트는 위임 도구와 비위임 도구를 모두 가질 수 있습니다. 그러나 에이전트가 한 턴에서 위임 도구를 호출하면 그 도구는 단독으로 호출되어야 합니다. 위임 도구와 함께 다른 도구가 요청되면 SDK는 해당 도구 배치(batch)를 취소합니다.
-   **상태 유지(stateful) 모델과 비호환**: 위임은 에이전트 루프를 일찍 종료하므로, 대화 상태를 서버 측에서 관리하는 모델에서는 서버에 닫히지 않은 함수 호출이 남게 됩니다. 위임 도구와 상태 유지 모델의 조합은 지원되지 않습니다.

## A2A를 이용한 원격 에이전트

[Agent-to-Agent(A2A) 프로토콜](agent-to-agent.md)을 통해 원격 에이전트를 도구로 사용할 수도 있습니다. `A2AAgent` 클래스를 사용하면 A2A와 호환되는 원격 에이전트를 오케스트레이터의 도구로 감쌀 수 있으며, 앞에서 설명한 것과 같은 패턴을 따르되 네트워크를 통해 통신합니다. 자세한 내용은 [도구로서의 A2AAgent](agent-to-agent.md#as-a-tool)를 참고하세요.

## 모범 사례

-   **명확한 도구 문서화**: 에이전트의 전문성을 설명하는 서술적인 이름과 설명을 작성합니다
-   **집중된 시스템 프롬프트**: 각 특화 에이전트가 자신의 도메인에 엄격하게 집중하도록 유지합니다
-   **적절한 응답 처리**: 응답을 추출하고 포맷하는 데 일관된 패턴을 사용합니다
-   **도구 선택 가이드**: 오케스트레이터에게 각 특화 에이전트를 언제 사용해야 하는지 명확한 기준을 제공합니다

## 전체 동작 예제

이 패턴의 전체 구현은 다음 예제를 참고하세요.
[Teacher's Assistant](https://strandsagents.com/examples/) 예제는 학생의 질문을 수학, 영어, 언어 번역, 컴퓨터 과학, 일반 지식을 담당하는 특화 에이전트로 라우팅하는 오케스트레이터 에이전트를 보여 줍니다.
## 관련 페이지

- [A2A 서버 구성](a2a-server-configuration.md) (공유 태그 1개)
- [에이전트 워크플로: Strands Agents SDK로 멀티 에이전트 시스템 구축하기](workflow.md) (공유 태그 1개)
- [Agent-to-Agent (A2A) 프로토콜](agent-to-agent.md) (공유 태그 1개)
- [여러 에이전트 조율하기](multi-agent-patterns.md) (공유 태그 1개)
- [그래프 구성 요소](graph-components.md) (공유 태그 1개)
- [Graph 멀티 에이전트 패턴](graph.md) (공유 태그 1개)
- [Swarm 멀티 에이전트 패턴](swarm.md) (공유 태그 1개)
- [사용자 지정 모델 프로바이더 만들기](../model-providers/custom_model_provider.md) (공유 태그 1개)
- [A2A Client](../tools/vended-tools/a2a-client.md) (공유 태그 1개)
- [도구 연결 및 호출](../tools/using-tools.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/agent/_agent_as_tool.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/agent/_agent_as_tool.py)
- [harness-sdk/strands-py/src/strands/agent/_agent_delegation.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/agent/_agent_delegation.py)

