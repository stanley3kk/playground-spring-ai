> 원문: https://strandsagents.com/docs/user-guide/sdk/multi-agent/workflow/

# 워크플로

## 워크플로 이해하기

### 에이전트 워크플로란?

에이전트 워크플로는 여러 에이전트에 걸쳐 작업을 조율하는 방식이며, 각 에이전트는 정해진 순서에 따라 전문화된 기능을 수행합니다. 복잡한 문제를 구성 요소로 나누고, 각 구성 요소를 가장 적합한 에이전트에 할당하며, 에이전트 간의 순서, 의존성, 정보 흐름을 제어합니다. 프로세스에 특정하고 반복 가능한 실행 패턴이 필요할 때 워크플로를 사용하십시오.

### 워크플로 아키텍처의 구성 요소

워크플로 아키텍처는 세 가지 핵심 구성 요소로 이루어집니다.

#### 1\. 작업 정의 및 분배

-   **작업 명세(Task Specification)**: 각 에이전트가 달성해야 할 작업에 대한 명확한 설명
-   **에이전트 할당(Agent Assignment)**: 작업을 적절한 역량을 가진 에이전트와 매칭
-   **우선순위(Priority Levels)**: 가능한 경우 어떤 작업을 먼저 실행할지 결정

#### 2\. 의존성 관리

-   **순차 의존성(Sequential Dependencies)**: 특정 순서로 실행되어야 하는 작업
-   **병렬 실행(Parallel Execution)**: 동시에 실행할 수 있는 독립적인 작업
-   **조인 지점(Join Points)**: 여러 병렬 경로가 합쳐진 후 계속 진행되는 지점

#### 3\. 정보 흐름

-   **입출력 매핑(Input/Output Mapping)**: 한 에이전트의 출력을 다른 에이전트의 입력에 연결
-   **컨텍스트 보존(Context Preservation)**: 워크플로 전체에 걸쳐 관련 정보 유지
-   **상태 관리(State Management)**: 전체 워크플로의 진행 상황 추적

### 워크플로를 사용해야 하는 경우

워크플로는 구조화된 실행과 명확한 의존성이 필요한 시나리오에서 강점을 발휘합니다.

-   **복잡한 다단계 프로세스**: 뚜렷하게 구분되는 순차적 단계가 있는 작업
-   **전문 에이전트의 전문성**: 단계마다 서로 다른 역량이 필요한 프로세스
-   **의존성이 많은 작업**: 일부 작업이 다른 작업의 완료를 기다려야 하는 경우
-   **리소스 최적화**: 의존성을 관리하면서 독립적인 작업을 병렬로 실행
-   **오류 복구**: 전체 프로세스를 다시 시작하지 않고 실패한 특정 단계만 재시도
-   **장시간 실행 프로세스**: 모니터링, 일시 중지, 재개 기능이 필요한 작업
-   **감사 요구 사항**: 각 단계를 상세히 추적해야 하는 경우

단순한 작업, 협업 비중이 높은 문제, 에이전트 간 광범위한 통신이 필요한 상황에서는 다른 접근 방식(스웜 또는 그래프)을 고려하십시오.

## 워크플로 아키텍처 구현하기

### Strands Agents로 워크플로 만들기

Strands Agents SDK를 사용하면 서로 다른 모델 프로바이더(model provider)를 사용하거나 구성이 다른 경우에도 기존 Agent 객체로 워크플로를 만들 수 있습니다.

#### 순차 워크플로 아키텍처

> **다이어그램:** 순차 워크플로입니다. 코드가 주제를 받아 세 에이전트를 차례로 호출합니다. 리서치 에이전트(researcher)가 핵심 정보를 찾고, 그 결과가 분석 에이전트(analyst)의 프롬프트로 전달되어 인사이트를 추출하며, 이 인사이트가 다시 보고서 작성 에이전트(writer)의 프롬프트로 전달되어 최종 보고서를 생성합니다.

순차 워크플로에서는 에이전트가 정해진 순서로 작업을 처리하며, 각 에이전트의 출력이 다음 에이전트의 입력이 됩니다.

```python
from strands import Agent

# Create specialized agents
researcher = Agent(system_prompt="You are a research specialist. Find key information.", callback_handler=None)
analyst = Agent(system_prompt="You analyze research data and extract insights.", callback_handler=None)
writer = Agent(system_prompt="You create polished reports based on analysis.")

# Sequential workflow processing
def process_workflow(topic):
    # Step 1: Research
    research_results = researcher(f"Research the latest developments in {topic}")

    # Step 2: Analysis
    analysis = analyst(f"Analyze these research findings: {research_results}")

    # Step 3: Report writing
    final_report = writer(f"Create a report based on this analysis: {analysis}")

    return final_report
```

이 순차 워크플로는 각 에이전트의 출력이 다음 에이전트의 입력이 되는 파이프라인을 만들어, 단계마다 전문화된 처리를 할 수 있게 합니다. 순차 워크플로 구현의 동작하는 예제는 Strands Agents SDK 문서의 [agents\_workflow.py](https://github.com/strands-agents/harness-sdk/blob/main/site/docs/examples/python/agents_workflow.py) 예제를 참고하십시오.

## 결론

워크플로를 사용하면 정해진 실행 순서, 관리되는 의존성, 단계 간에 전달되는 컨텍스트를 통해 다단계 프로세스를 명시적으로 제어할 수 있습니다. 이러한 오케스트레이션을 대신 처리해 주길 원하면 내장 `workflow` 도구(tool)를 사용하고, 특정 단계에 맞춤 동작이 필요하면 조율 로직을 직접 구현하십시오.

## 관련 페이지

- [A2A 서버 구성](a2a-server-configuration.md) (공유 태그 1개)
- [Agent-to-Agent (A2A) 프로토콜](agent-to-agent.md) (공유 태그 1개)
- [여러 에이전트 조율하기](multi-agent-patterns.md) (공유 태그 1개)
- [그래프 구성 요소](graph-components.md) (공유 태그 1개)
- [그래프 멀티 에이전트 패턴](graph.md) (공유 태그 1개)
- [스웜 멀티 에이전트 패턴](swarm.md) (공유 태그 1개)
- [도구로서의 에이전트](agents-as-tools.md) (공유 태그 1개)
- [멀티 에이전트 시스템의 인터럽트](../interrupts-multi-agent.md) (공유 태그 1개)
