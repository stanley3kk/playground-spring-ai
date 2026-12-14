> 원문: https://strandsagents.com/docs/user-guide/sdk/multi-agent/graph/

# 그래프 멀티 에이전트 패턴

Graph를 사용하면 여러 에이전트가 실행되는 방식을 결정론적으로(deterministic) 제어할 수 있습니다. 노드(에이전트, 커스텀 노드, 또는 [Swarm](swarm.md) 같은 중첩된 멀티 에이전트 시스템)와 노드 사이의 엣지(edge)를 정의합니다. 각 노드는 엣지 의존성에 따라 실행되며, 그 출력은 해당 노드에 의존하는 노드들의 입력으로 전달됩니다. Graph는 비순환(DAG)과 순환 토폴로지를 모두 지원하므로, 피드백 루프와 반복 개선(iterative refinement) 워크플로를 구성할 수 있습니다.

-   그래프 구조에 따른 **결정론적 실행 순서**
-   노드 간 엣지를 따라 이루어지는 **출력 전파**
-   에이전트 간의 **명확한 의존성 관리**
-   **중첩 패턴 지원** (다른 Graph 안의 노드로서의 Graph)
-   분산 워크플로를 위한 A2AAgent 기반의 **원격 에이전트 지원**
-   결정론적 비즈니스 로직과 하이브리드 워크플로를 위한 **커스텀 노드 타입**
-   동적 워크플로를 위한 **조건부 엣지 순회**
-   실행 제한과 상태 관리를 갖춘 **순환 그래프 지원**
-   텍스트, 이미지 등 여러 콘텐츠 타입을 처리하는 **멀티모달 입력 지원**

## 그래프의 동작 방식

그래프에서는 다음과 같이 동작합니다.

1.  노드는 에이전트, 커스텀 노드 또는 멀티 에이전트 시스템을 나타냅니다
2.  엣지는 노드 간의 의존성과 정보 흐름을 정의합니다
3.  실행은 의존성을 지키면서 그래프 구조를 따릅니다
    1.  여러 노드가 대상 노드로 엣지를 가질 때, 대상 노드가 언제 실행되는지에 대한 기본 동작은 SDK마다 다릅니다. 동적 순회는 [조건부 엣지](#conditional-edges) 섹션을 참고하세요.
4.  한 노드의 출력은 의존하는 노드의 입력이 됩니다
5.  진입점(entry point)은 원래의 작업(task)을 입력으로 받습니다
6.  적절한 종료 조건이 있으면 순환 패턴에서 노드를 다시 방문할 수 있습니다

> **다이어그램:** 에이전트 노드 네 개로 이루어진 그래프입니다. 작업은 진입점인 researcher 노드(research)로 전달됩니다. 그 출력은 두 개의 엣지를 따라 analyst 노드(analysis)와 fact checker 노드(fact_check)로 흐릅니다. 두 노드의 출력은 모두 엣지를 따라 report writer 노드(report)로 흘러 들어갑니다.

## 그래프 만들기

그래프는 노드, 노드 사이의 엣지, 진입점을 정의해서 만듭니다. 노드와 엣지 필드의 전체 목록, `GraphBuilder` 메서드, TypeScript 생성자 옵션은 [그래프 컴포넌트](graph-components.md)를 참고하세요.
[`Graph`](https://strandsagents.com/docs/api/python/strands.multiagent.graph#Graph)를 만들려면 [`GraphBuilder`](https://strandsagents.com/docs/api/python/strands.multiagent.graph#GraphBuilder)로 노드, 엣지, 진입점을 정의합니다.

```python
import logging
from strands import Agent
from strands.multiagent import GraphBuilder

# Enable debug logs and print them to stderr
logging.getLogger("strands.multiagent").setLevel(logging.DEBUG)
logging.basicConfig(
    format="%(levelname)s | %(name)s | %(message)s",
    handlers=[logging.StreamHandler()]
)

# Create specialized agents
researcher = Agent(name="researcher", system_prompt="You are a research specialist...")
analyst = Agent(name="analyst", system_prompt="You are a data analysis specialist...")
fact_checker = Agent(name="fact_checker", system_prompt="You are a fact checking specialist...")
report_writer = Agent(name="report_writer", system_prompt="You are a report writing specialist...")

# Build the graph
builder = GraphBuilder()

# Add nodes
builder.add_node(researcher, "research")
builder.add_node(analyst, "analysis")
builder.add_node(fact_checker, "fact_check")
builder.add_node(report_writer, "report")

# Add edges (dependencies)
builder.add_edge("research", "analysis")
builder.add_edge("research", "fact_check")
builder.add_edge("analysis", "report")
builder.add_edge("fact_check", "report")

# Set entry points (optional - will be auto-detected if not specified)
builder.set_entry_point("research")

# Optional: Configure execution limits for safety
builder.set_execution_timeout(600)   # 10 minute timeout

# Build the graph
graph = builder.build()

# Execute the graph on a task
result = graph("Research the impact of AI on healthcare and create a comprehensive report")
# Or use invoke_async for async execution: result = await graph.invoke_async(...)

# Access the results
print(f"\nStatus: {result.status}")
print(f"Execution order: {[node.node_id for node in result.execution_order]}")
```
## 조건부 엣지

엣지에 조건부 로직을 추가해 동적 워크플로를 만들 수 있습니다.
```python
def only_if_research_successful(state):
    """Only traverse if research was successful."""
    research_node = state.results.get("research")
    if not research_node:
        return False

    # Check if research result contains success indicator
    result_text = str(research_node.result)
    return "successful" in result_text.lower()

# Add conditional edge
builder.add_edge("research", "analysis", condition=only_if_research_successful)
```
### 런타임 컨텍스트를 사용하는 조건부 엣지

Python 전용

이 기능은 현재 Python SDK에서만 사용할 수 있습니다.

엣지 조건은 선택적으로 `invocation_state` 딕셔너리를 받을 수 있으며, 이를 통해 기능 플래그(feature flag), 사용자 역할, 환경별 구성 같은 런타임 컨텍스트를 기반으로 라우팅을 결정할 수 있습니다. 이 값은 그래프를 호출할 때 전달되며, 이를 받는 조건에 전달됩니다.

두 가지 시그니처가 모두 지원됩니다. `state`만 받는 기존 조건도 변경 없이 계속 동작합니다.

```python
from strands import Agent
from strands.multiagent import GraphBuilder
from strands.multiagent.graph import GraphState

# New-style condition: receives invocation_state for runtime routing
def requires_admin(state: GraphState, *, invocation_state: dict, **kwargs) -> bool:
    """Only traverse if the invoking user has admin role."""
    return invocation_state.get("role") == "admin"

def requires_feature_flag(state: GraphState, *, invocation_state: dict, **kwargs) -> bool:
    """Only traverse if the experimental feature is enabled."""
    return invocation_state.get("enable_experimental", False)

# Build the graph with conditional routing
builder = GraphBuilder()
builder.add_node(router, "router")
builder.add_node(admin_panel, "admin_panel")
builder.add_node(experimental_feature, "experimental")
builder.add_node(standard_path, "standard")

builder.add_edge("router", "admin_panel", condition=requires_admin)
builder.add_edge("router", "experimental", condition=requires_feature_flag)
builder.add_edge("router", "standard")

graph = builder.build()

# Pass runtime context at invocation time
result = graph("Process this request", invocation_state={"role": "admin", "enable_experimental": True})
```

`invocation_state` 딕셔너리는 다음과 같이 동작합니다.

-   엣지를 평가하는 동안 모든 `EdgeConditionWithContext` 조건에 전달됩니다
-   인터럽트(interrupt)/재개(resume) 주기에 걸쳐 유지됩니다(그래프 체크포인트와 함께 직렬화됨)
-   [`EdgeConditionWithContext`](https://strandsagents.com/docs/api/python/strands.multiagent.graph#EdgeConditionWithContext) 프로토콜을 통해 사용할 수 있습니다

기존 방식의 조건(`Callable[[GraphState], bool]`)은 자동으로 감지되어 `state`만 전달하여 호출되므로, 마이그레이션이 필요하지 않습니다.

### 모든 의존성을 기다리기

Python 전용

Python에서 기본 동작은 OR 시맨틱입니다. 들어오는 엣지 중 **하나라도** 소스가 완료되면 대상 노드가 실행됩니다. 모든 의존성을 명시적으로 기다리려면 조건부 엣지를 사용하세요. 다른 SDK에서는 AND 시맨틱이 기본값입니다.

```python
from strands.multiagent.graph import GraphState
from strands.multiagent.base import Status

def all_dependencies_complete(required_nodes: list[str]):
    """Factory function to create AND condition for multiple dependencies."""
    def check_all_complete(state: GraphState) -> bool:
        return all(
            node_id in state.results and state.results[node_id].status == Status.COMPLETED
            for node_id in required_nodes
        )
    return check_all_complete

# Z will only execute when A AND B AND C have all completed
builder.add_edge("A", "Z", condition=all_dependencies_complete(["A", "B", "C"]))
builder.add_edge("B", "Z", condition=all_dependencies_complete(["A", "B", "C"]))
builder.add_edge("C", "Z", condition=all_dependencies_complete(["A", "B", "C"]))
```

## 중첩된 멀티 에이전트 패턴

Graph나 Swarm을 다른 Graph 안의 노드로 사용할 수 있습니다.
```python
from strands import Agent
from strands.multiagent import GraphBuilder, Swarm

# Create a swarm of research agents
research_agents = [
    Agent(name="medical_researcher", system_prompt="You are a medical research specialist..."),
    Agent(name="technology_researcher", system_prompt="You are a technology research specialist..."),
    Agent(name="economic_researcher", system_prompt="You are an economic research specialist...")
]
research_swarm = Swarm(research_agents)

# Create a single agent node too
analyst = Agent(system_prompt="Analyze the provided research.")

# Create a graph with the swarm as a node
builder = GraphBuilder()
builder.add_node(research_swarm, "research_team")
builder.add_node(analyst, "analysis")
builder.add_edge("research_team", "analysis")

graph = builder.build()

result = graph("Research the impact of AI on healthcare and create a comprehensive report")

# Access the results
print(f"\n{result}")
```
## A2AAgent를 사용하는 원격 에이전트

Graph는 [`A2AAgent`](agent-to-agent.md#consuming-remote-agents) 클래스를 통해 원격 A2A 에이전트를 노드로 지원합니다. 로컬 에이전트와 마찬가지로 그래프에 직접 추가할 수 있습니다. 이를 통해 오케스트레이션은 로컬에서 수행하고 특화된 작업은 원격 서비스에서 실행하는 분산 아키텍처를 구성할 수 있습니다.

> **다이어그램:** 로컬 노드와 원격 노드가 섞여 있는 그래프입니다. 로컬 data prep 노드(prep)가 각자의 서비스에서 실행되는 두 원격 A2A 에이전트인 ML 분석(ml)과 NLP 처리(nlp)에 입력을 전달합니다. 두 원격 노드는 모두 로컬 report writer 노드(report)로 출력을 전달합니다.
```python
import asyncio
from strands import Agent
from strands.agent.a2a_agent import A2AAgent
from strands.multiagent import GraphBuilder

# Local agents for orchestration
data_prep = Agent(
    name="data_prep",
    system_prompt="You prepare data for analysis, cleaning and formatting as needed."
)
report_writer = Agent(
    name="report_writer",
    system_prompt="You synthesize analysis results into clear, actionable reports."
)

# Remote specialized services
ml_analyzer = A2AAgent(
    endpoint="http://ml-service:9000",
    name="ml_analyzer",
    timeout=600  # Allow more time for ML operations
)
nlp_processor = A2AAgent(
    endpoint="http://nlp-service:9000",
    name="nlp_processor"
)

# Build the distributed graph
builder = GraphBuilder()
builder.add_node(data_prep, "prep")
builder.add_node(ml_analyzer, "ml")
builder.add_node(nlp_processor, "nlp")
builder.add_node(report_writer, "report")

builder.add_edge("prep", "ml")
builder.add_edge("prep", "nlp")
builder.add_edge("ml", "report")
builder.add_edge("nlp", "report")

builder.set_execution_timeout(900)
graph = builder.build()

# Execute the distributed workflow
async def main():
    result = await graph.invoke_async("Analyze customer feedback from Q4 2024")
    print(f"Status: {result.status}")

asyncio.run(main())
```
## 커스텀 노드 타입

결정론적 비즈니스 로직, 데이터 처리 파이프라인, 하이브리드 워크플로를 구현하기 위해 커스텀 노드 타입을 만들 수 있습니다.
[`MultiAgentBase`](https://strandsagents.com/docs/api/python/strands.multiagent.base#MultiAgentBase)를 상속해 커스텀 노드를 만듭니다.

```python
from strands.multiagent.base import MultiAgentBase, NodeResult, Status, MultiAgentResult
from strands.agent.agent_result import AgentResult
from strands.types.content import ContentBlock, Message

class FunctionNode(MultiAgentBase):
    """Execute deterministic Python functions as graph nodes."""

    def __init__(self, func, name: str = None):
        super().__init__()
        self.func = func
        self.name = name or func.__name__

    async def invoke_async(self, task, invocation_state, **kwargs):
        # Execute function and create AgentResult
        result = self.func(task if isinstance(task, str) else str(task))

        agent_result = AgentResult(
            stop_reason="end_turn",
            message=Message(role="assistant", content=[ContentBlock(text=str(result))]),
            # ... metrics and state
        )

        # Return wrapped in MultiAgentResult
        return MultiAgentResult(
            status=Status.COMPLETED,
            results={self.name: NodeResult(result=agent_result, ...)},
            # ... execution details
        )

# Usage example
def validate_data(data):
    if not data.strip():
        raise ValueError("Empty input")
    return f"Validated: {data[:50]}..."

validator = FunctionNode(func=validate_data, name="validator")
builder.add_node(validator, "validator")
```

커스텀 노드로 다음을 할 수 있습니다.

-   **결정론적 처리**: 비즈니스 로직의 실행을 보장합니다
-   **성능 최적화**: 결정론적 작업에서는 LLM 호출을 건너뜁니다
-   **하이브리드 워크플로**: AI의 창의성과 결정론적 제어를 결합합니다
-   **비즈니스 규칙**: 복잡한 비즈니스 로직을 그래프 노드로 구현합니다

## 멀티모달 입력 지원

Graph는 텍스트와 이미지 같은 멀티모달 입력을 지원합니다.
```python
from strands import Agent
from strands.multiagent import GraphBuilder
from strands.types.content import ContentBlock

# Create agents for image processing workflow
image_analyzer = Agent(system_prompt="You are an image analysis expert...")
summarizer = Agent(system_prompt="You are a summarization expert...")

# Build the graph
builder = GraphBuilder()
builder.add_node(image_analyzer, "image_analyzer")
builder.add_node(summarizer, "summarizer")
builder.add_edge("image_analyzer", "summarizer")
builder.set_entry_point("image_analyzer")

graph = builder.build()

# Create content blocks with text and image
content_blocks = [
    ContentBlock(text="Analyze this image and describe what you see:"),
    ContentBlock(image={"format": "png", "source": {"bytes": image_bytes}}),
]

# Execute the graph with multi-modal input
result = graph(content_blocks)
```
## 스트리밍 이벤트

Graph는 실행 중에 이벤트를 실시간으로 스트리밍하는 기능을 지원합니다. 이를 통해 노드 실행, 병렬 처리, 중첩된 멀티 에이전트 시스템의 상태를 확인할 수 있습니다.
```python
from strands import Agent
from strands.multiagent import GraphBuilder

# Create specialized agents
researcher = Agent(name="researcher", system_prompt="You are a research specialist...")
analyst = Agent(name="analyst", system_prompt="You are an analysis specialist...")

# Build the graph
builder = GraphBuilder()
builder.add_node(researcher, "research")
builder.add_node(analyst, "analysis")
builder.add_edge("research", "analysis")
builder.set_entry_point("research")
graph = builder.build()

# Stream events during execution
async for event in graph.stream_async("Research and analyze market trends"):
    # Track node execution
    if event.get("type") == "multiagent_node_start":
        print(f"Node {event['node_id']} starting")

    # Monitor agent events within nodes
    elif event.get("type") == "multiagent_node_stream":
        inner_event = event["event"]
        if "data" in inner_event:
            print(inner_event["data"], end="")

    # Track node completion
    elif event.get("type") == "multiagent_node_stop":
        node_result = event["node_result"]
        print(f"\nNode {event['node_id']} completed in {node_result.execution_time}ms")

    # Get final result
    elif event.get("type") == "multiagent_result":
        result = event["result"]
        print(f"Graph completed: {result.status}")
```
모든 멀티 에이전트 이벤트 타입에 대한 자세한 내용은 [스트림 이벤트 타입](../streaming/events.md#multi-agent-events) 레퍼런스를 참고하세요.

## 그래프 결과

Graph가 실행을 완료하면 상세 정보를 담은 결과 객체를 반환합니다.
```python
result = graph("Research and analyze...")

# Check execution status
print(f"Status: {result.status}")  # COMPLETED, FAILED, etc.

# See which nodes were executed and in what order
for node in result.execution_order:
    print(f"Executed: {node.node_id}")

# Get results from specific nodes
analysis_result = result.results["analysis"].result
print(f"Analysis: {analysis_result}")

# Get performance metrics
print(f"Total nodes: {result.total_nodes}")
print(f"Completed nodes: {result.completed_nodes}")
print(f"Failed nodes: {result.failed_nodes}")
print(f"Execution time: {result.execution_time}ms")
print(f"Token usage: {result.accumulated_usage}")
```
## 입력 전파

Graph는 각 노드의 의존성에 따라 노드의 입력을 자동으로 구성합니다.

1.  **진입점 노드**는 원래의 작업을 입력으로 받습니다
2.  **의존하는 노드**는 다음을 포함하는 결합된 입력을 받습니다.
    -   원래의 작업
    -   실행을 완료한 모든 의존성 노드의 결과

이를 통해 각 노드는 원래의 컨텍스트와 의존성 노드의 출력을 모두 사용할 수 있습니다.

## 공유 상태

Graph는 모든 에이전트에 공유 상태를 전달하는 기능을 지원합니다. 이를 통해 LLM에 노출하지 않고도 에이전트 간에 컨텍스트와 구성을 공유할 수 있습니다.

예제와 모범 사례를 포함한 공유 상태에 대한 자세한 내용은 [멀티 에이전트 패턴 전반의 공유 상태](multi-agent-patterns.md#shared-state-across-multi-agent-patterns)를 참고하세요.

## 일반적인 그래프 토폴로지

### 1\. 순차 파이프라인

> **다이어그램:** 네 개의 노드가 일렬로 이어진 순차 파이프라인입니다. researcher(research), analyst(analysis), reviewer(review), report writer(report) 순서이며, 각 노드는 앞선 노드가 끝난 뒤에 실행되어 그 출력을 입력으로 받습니다.
```python
builder = GraphBuilder()
builder.add_node(researcher, "research")
builder.add_node(analyst, "analysis")
builder.add_node(reviewer, "review")
builder.add_node(report_writer, "report")

builder.add_edge("research", "analysis")
builder.add_edge("analysis", "review")
builder.add_edge("review", "report")
```
### 2\. 집계를 포함한 병렬 처리

> **다이어그램:** 집계를 포함한 병렬 처리입니다. coordinator 노드(coordinator)가 세 개의 worker 노드(worker1, worker2, worker3)로 엣지를 가지며, 이들은 병렬로 실행됩니다. 각 worker는 aggregator 노드(aggregator)로 엣지를 가지며, aggregator가 결과를 결합합니다.
```python
builder = GraphBuilder()
builder.add_node(coordinator, "coordinator")
builder.add_node(worker1, "worker1")
builder.add_node(worker2, "worker2")
builder.add_node(worker3, "worker3")
builder.add_node(aggregator, "aggregator")

builder.add_edge("coordinator", "worker1")
builder.add_edge("coordinator", "worker2")
builder.add_edge("coordinator", "worker3")
builder.add_edge("worker1", "aggregator")
builder.add_edge("worker2", "aggregator")
builder.add_edge("worker3", "aggregator")
```
### 3\. 분기 로직

> **다이어그램:** 분기 로직입니다. classifier 노드(classifier)는 두 개의 조건부 엣지를 가집니다. 출력에 'technical'이 언급되면 그래프는 기술 전문가(tech_specialist)를 실행한 뒤 기술 보고서(tech_report)를 실행합니다. 'business'가 언급되면 비즈니스 전문가(business_specialist)를 실행한 뒤 비즈니스 보고서(business_report)를 실행합니다.
```python
def is_technical(state):
    classifier_result = state.results.get("classifier")
    if not classifier_result:
        return False
    result_text = str(classifier_result.result)
    return "technical" in result_text.lower()

def is_business(state):
    classifier_result = state.results.get("classifier")
    if not classifier_result:
        return False
    result_text = str(classifier_result.result)
    return "business" in result_text.lower()

builder = GraphBuilder()
builder.add_node(classifier, "classifier")
builder.add_node(tech_specialist, "tech_specialist")
builder.add_node(business_specialist, "business_specialist")
builder.add_node(tech_report, "tech_report")
builder.add_node(business_report, "business_report")

builder.add_edge("classifier", "tech_specialist", condition=is_technical)
builder.add_edge("classifier", "business_specialist", condition=is_business)
builder.add_edge("tech_specialist", "tech_report")
builder.add_edge("business_specialist", "business_report")
```
### 4\. 피드백 루프

> **다이어그램:** 피드백 루프입니다. draft writer 노드(draft_writer)는 reviewer 노드(reviewer)로 엣지를 가집니다. reviewer는 두 개의 조건부 엣지를 가집니다. 초안에 수정이 필요하면 draft writer로 되돌아가고, 승인되면 publisher 노드(publisher)로 넘어갑니다. 루프 때문에 모든 노드가 들어오는 엣지를 가지므로, draft writer가 진입점으로 명시적으로 지정됩니다. 초안이 끝내 승인되지 않으면 실행 제한이 루프를 중단시킵니다.
```python
def needs_revision(state):
    review_result = state.results.get("reviewer")
    if not review_result:
        return False
    result_text = str(review_result.result)
    return "revision needed" in result_text.lower()

def is_approved(state):
    review_result = state.results.get("reviewer")
    if not review_result:
        return False
    result_text = str(review_result.result)
    return "approved" in result_text.lower()

builder = GraphBuilder()
builder.add_node(draft_writer, "draft_writer")
builder.add_node(reviewer, "reviewer")
builder.add_node(publisher, "publisher")

builder.add_edge("draft_writer", "reviewer")
builder.add_edge("reviewer", "draft_writer", condition=needs_revision)
builder.add_edge("reviewer", "publisher", condition=is_approved)

# The loop gives draft_writer an incoming edge, so set the entry point explicitly
builder.set_entry_point("draft_writer")

# Set execution limits to prevent infinite loops
builder.set_max_node_executions(10)  # Maximum 10 node executions total
builder.set_execution_timeout(300)   # 5 minute timeout
builder.reset_on_revisit(True)       # Reset node state when revisiting

graph = builder.build()
```
## SDK 간 차이점

Graph 패턴은 여러 SDK에서 사용할 수 있습니다. 핵심 개념은 같지만 동작에는 차이가 있습니다.

**의존성 해석**: Python은 OR 시맨틱을 사용하며, 완료된 배치에서 들어오는 엣지 중 하나라도 충족되면 노드가 실행됩니다. TypeScript는 AND 시맨틱을 사용하며, 들어오는 엣지의 소스가 모두 완료되어야 노드가 실행됩니다. 이는 진행하기 전에 모든 입력을 기다려야 하는 조인(join)/다이아몬드 패턴에서 더 직관적입니다.

**스케줄링**: Python은 개별 배치 단위로 실행하며, 전체 배치가 완료될 때까지 기다린 후 다음 노드 집합을 스케줄링합니다. TypeScript는 노드가 준비되는 대로 `maxConcurrency`까지 개별적으로 시작합니다. 이를 통해 빠른 노드가 느린 형제 노드의 완료를 기다려야 그 후속 노드를 시작할 수 있는 인위적인 병목을 피합니다.

**노드 상태**: Python은 `reset_on_revisit`를 명시적으로 활성화하지 않는 한 실행 간에 에이전트 상태를 누적합니다. TypeScript의 에이전트 노드는 기본적으로 상태를 갖지 않으며(stateless), 실행할 때마다 에이전트의 메시지와 상태를 캡처하고 복원합니다. 다시 방문하는 노드에서 누적을 사용하려면 개별 `AgentNode`에 `preserveContext: true`를 설정하세요.

**오류 처리**: Python에서는 노드 실패가 예외를 던지며(fail-fast), 오케스트레이터 수준의 제한 위반은 FAILED 결과를 반환합니다. TypeScript는 그 반대입니다. 노드 실패는 FAILED 결과를 만들어 병렬 경로가 계속 진행되도록 하고, 오케스트레이터 수준의 제한(`maxSteps`)은 전역 실패에 대해 fail-fast 동작을 유도하도록 예외를 던집니다.

**노드 취소**: 두 SDK 모두 훅 콜백을 통해 실행 전에 노드를 취소하는 것을 지원합니다. TypeScript에서는 취소된 노드가 CANCELLED 결과 상태를 만들어, 오케스트레이터가 취소와 실패를 구분할 수 있습니다. Python에서는 취소된 노드가 FAILED 상태가 됩니다.

## 관련 페이지

- [A2A 서버 구성](a2a-server-configuration.md) (공유 태그 1개)
- [에이전트 워크플로: Strands Agents SDK로 멀티 에이전트 시스템 구축하기](workflow.md) (공유 태그 1개)
- [Agent-to-Agent (A2A) 프로토콜](agent-to-agent.md) (공유 태그 1개)
- [여러 에이전트 조율하기](multi-agent-patterns.md) (공유 태그 1개)
- [그래프 컴포넌트](graph-components.md) (공유 태그 1개)
- [스웜 멀티 에이전트 패턴](swarm.md) (공유 태그 1개)
- [도구로서의 에이전트](agents-as-tools.md) (공유 태그 1개)
- [멀티 에이전트 시스템의 인터럽트](../interrupts-multi-agent.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/multiagent/base.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/multiagent/base.py)
- [harness-sdk/strands-py/src/strands/multiagent/graph.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/multiagent/graph.py)

