> 원문: https://strandsagents.com/docs/user-guide/sdk/multi-agent/graph-components/

# 그래프 구성 요소

[Graph](graph.md)는 노드(node)와 엣지(edge)로 구성됩니다. 이 페이지는 이러한 구성 요소에 대한 레퍼런스로, 각 타입의 필드, 이를 조립하는 빌더 또는 생성자, 실행 범위를 제한하는 옵션을 다룹니다. 그래프를 만들고 실행하는 방법은 [Graph](graph.md)를 참고하세요.

## 그래프 구성 요소
**1\. GraphNode**

[`GraphNode`](https://strandsagents.com/docs/api/python/strands.multiagent.graph#GraphNode)는 그래프의 노드를 나타내며 다음을 가집니다.

-   **node\_id**: 노드의 고유 식별자
-   **executor**: 실행할 Agent, A2AAgent 또는 MultiAgentBase 인스턴스
-   **dependencies**: 이 노드가 의존하는 노드의 집합
-   **execution\_status**: 현재 상태(PENDING, EXECUTING, COMPLETED, FAILED)
-   **result**: 실행 후의 NodeResult
-   **execution\_time**: 노드 실행에 걸린 시간(밀리초)

**2\. GraphEdge**

[`GraphEdge`](https://strandsagents.com/docs/api/python/strands.multiagent.graph#GraphEdge)는 노드 간의 연결을 나타내며 다음을 가집니다.

-   **from\_node**: 출발 노드
-   **to\_node**: 도착 노드
-   **condition**: 엣지를 통과해야 하는지 결정하는 선택적 함수

**3\. GraphBuilder**

[`GraphBuilder`](https://strandsagents.com/docs/api/python/strands.multiagent.graph#GraphBuilder)는 그래프를 구성합니다.

-   **add\_node()**: 에이전트 또는 멀티 에이전트 시스템을 노드로 추가
-   **add\_edge()**: 노드 간 의존 관계 생성
-   **set\_entry\_point()**: 실행의 시작 노드 정의
-   **set\_max\_node\_executions()**: 전체 노드 실행 횟수 제한(순환 그래프에 유용)
-   **set\_execution\_timeout()**: 최대 실행 시간 설정
-   **set\_node\_timeout()**: 개별 노드의 타임아웃 설정
-   **reset\_on\_revisit()**: 노드를 다시 방문할 때 상태를 초기화할지 제어
-   **build()**: 유효성을 검사하고 Graph 인스턴스 생성

## 관련 페이지

- [A2A 서버 구성](a2a-server-configuration.md) (공유 태그 1개)
- [에이전트 워크플로: Strands Agents SDK로 멀티 에이전트 시스템 구축하기](workflow.md) (공유 태그 1개)
- [Agent-to-Agent (A2A) 프로토콜](agent-to-agent.md) (공유 태그 1개)
- [여러 에이전트 조율하기](multi-agent-patterns.md) (공유 태그 1개)
- [Graph 멀티 에이전트 패턴](graph.md) (공유 태그 1개)
- [Swarm 멀티 에이전트 패턴](swarm.md) (공유 태그 1개)
- [도구로서의 에이전트](agents-as-tools.md) (공유 태그 1개)
- [멀티 에이전트 시스템의 인터럽트](../interrupts-multi-agent.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/multiagent/graph.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/multiagent/graph.py)

