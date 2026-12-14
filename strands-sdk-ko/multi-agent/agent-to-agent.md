> 원문: https://strandsagents.com/docs/user-guide/sdk/multi-agent/agent-to-agent/

# Agent-to-Agent (A2A) 프로토콜

[Agent-to-Agent (A2A) 프로토콜](https://a2aproject.github.io/A2A/latest/)을 사용하면 Strands 에이전트가 다른 플랫폼과 프레임워크에서 만들어진 에이전트를 호출할 수 있고, 그 에이전트들도 여러분의 에이전트를 호출할 수 있습니다. Strands는 A2A의 양쪽을 모두 지원합니다. 클라이언트로서 원격 에이전트를 사용하는 것과, 직접 만든 에이전트를 프로토콜로 서빙하는 것입니다.

## Agent-to-Agent (A2A)란 무엇인가요?

Agent-to-Agent 프로토콜은 AI 에이전트가 서로를 발견하고, 소통하고, 협업하는 방법을 정의하는 개방형 표준입니다.

### 사용 사례

A2A 지원은 여러 패턴을 포괄합니다.

-   **멀티 에이전트 워크플로**: 여러 특화된 에이전트를 체인으로 연결
-   **에이전트 마켓플레이스**: 서로 다른 제공자의 에이전트를 발견하고 사용
-   **크로스 플랫폼 통합**: Strands 에이전트를 다른 A2A 호환 시스템과 연결
-   **분산 AI 시스템**: 확장 가능한 분산 에이전트 아키텍처 구축

A2A 프로토콜에 대해 더 알아보세요.

-   [A2A 문서](https://a2aproject.github.io/A2A/latest/)
-   [A2A GitHub 조직](https://github.com/a2aproject/A2A)

전체 예제 제공

바로 실행할 수 있는 완전한 클라이언트, 서버, 도구 구현은 [네이티브 A2A 지원 샘플](https://github.com/strands-agents/samples/tree/main/python/03-integrate/protocols/a2a-native)을 확인하세요.

## 설치

Strands에서 A2A 기능을 사용하려면 A2A 의존성과 함께 패키지를 설치합니다.
```bash
pip install 'strands-agents[a2a]'
```

이 명령은 핵심 Strands Harness SDK와 필요한 A2A 프로토콜 의존성을 함께 설치합니다.

## 원격 에이전트 사용하기

`A2AAgent` 클래스를 통해 원격 A2A 에이전트를 사용합니다. 이 클래스는 프로토콜 통신을 익숙한 인터페이스 뒤에 감춥니다. 에이전트 카드(agent card)를 해석하거나, HTTP 클라이언트를 구성하거나, 프로토콜 메시지를 만들거나, 응답을 직접 파싱할 필요 없이 일반 Strands `Agent`처럼 호출하면 됩니다.

### 기본 사용법
```python
from strands.agent.a2a_agent import A2AAgent

# Create an A2AAgent pointing to a remote A2A server
a2a_agent = A2AAgent(endpoint="http://localhost:9000")

# Invoke it just like a regular Agent
result = a2a_agent("Show me 10 ^ 6")
print(result.message)
# {'role': 'assistant', 'content': [{'text': '10^6 = 1,000,000'}]}
```
`A2AAgent`는 로컬 `Agent`가 반환하는 것과 같은 타입인 `AgentResult`를 반환하므로, 원격 에이전트를 에이전트 결과를 이미 처리하는 코드에 그대로 끼워 넣을 수 있습니다.

### 구성 옵션
`A2AAgent` 생성자는 다음 파라미터를 받습니다.

| 파라미터 | 타입 | 기본값 | 설명 |
| --- | --- | --- | --- |
| `endpoint` | `str` | 필수 | 원격 A2A 에이전트의 기본 URL |
| `name` | `str` | None | 에이전트 이름(제공하지 않으면 에이전트 카드에서 자동으로 채워짐) |
| `description` | `str` | None | 에이전트 설명(제공하지 않으면 에이전트 카드에서 자동으로 채워짐) |
| `timeout` | `int` | 300 | HTTP 작업 타임아웃(초) |
| `client_config` | `ClientConfig` | None | 인증된 전송(SigV4, OAuth, 베어러 토큰)을 위한 A2A 클라이언트 구성. 해당 `httpx_client`가 카드 탐색과 메시지 전송을 모두 처리합니다 |

인증이 필요한 엔드포인트에 접근하려면 구성된 `httpx_client`가 포함된 `ClientConfig`를 전달하세요. `a2a_client_factory` 파라미터는 더 이상 권장되지 않으니(deprecated) `client_config`를 사용하세요.

### 비동기 호출
비동기 워크플로에서는 `invoke_async`를 사용합니다.

```python
import asyncio
from strands.agent.a2a_agent import A2AAgent

async def main():
    a2a_agent = A2AAgent(endpoint="http://localhost:9000")
    result = await a2a_agent.invoke_async("Calculate the square root of 144")
    print(result.message)

asyncio.run(main())
```

### 응답 스트리밍
응답을 실시간으로 스트리밍하려면 `stream_async`를 사용합니다.

```python
import asyncio
from strands.agent.a2a_agent import A2AAgent

async def main():
    a2a_agent = A2AAgent(endpoint="http://localhost:9000")

    async for event in a2a_agent.stream_async("Explain quantum computing"):
        if "data" in event:
            print(event["data"], end="", flush=True)

asyncio.run(main())
```

### 에이전트 카드 가져오기
`get_agent_card`로 원격 에이전트의 메타데이터를 가져올 수 있습니다.

```python
import asyncio
from strands.agent.a2a_agent import A2AAgent

async def main():
    a2a_agent = A2AAgent(endpoint="http://localhost:9000")
    card = await a2a_agent.get_agent_card()
    print(f"Agent: {card.name}")
    print(f"Description: {card.description}")
    print(f"Skills: {card.skills}")

asyncio.run(main())
```
## 멀티 에이전트 패턴에서의 A2AAgent

`A2AAgent` 클래스는 이를 지원하는 Strands 멀티 에이전트 패턴과 통합됩니다. 현재 원격 A2A 에이전트는 [Graph](graph.md) 워크플로(Python 전용)와 [오케스트레이터 에이전트의 도구](#as-a-tool)로 사용할 수 있습니다.

### 도구로 사용하기

`A2AAgent`를 오케스트레이터 에이전트의 도구 모음에 도구로 감싸서 넣을 수 있습니다.
```python
from strands import Agent, tool
from strands.agent.a2a_agent import A2AAgent

calculator_agent = A2AAgent(
    endpoint="http://calculator-service:9000",
    name="calculator"
)

@tool
def calculate(expression: str) -> str:
    """Perform a mathematical calculation."""
    result = calculator_agent(expression)
    return str(result.message["content"][0]["text"])

orchestrator = Agent(
    system_prompt="You are a helpful assistant. Use the calculate tool for math.",
    tools=[calculate]
)
```
### Graph 워크플로에서

`A2AAgent`는 [Graph](graph.md) 워크플로의 노드로 동작합니다. 그래프 기반 파이프라인에서 로컬 에이전트와 원격 에이전트를 함께 사용하는 자세한 예제는 [A2AAgent를 사용한 원격 에이전트](graph.md#remote-agents-with-a2aagent)를 참고하세요.

### Swarm 패턴에서

아직 지원되지 않음

`A2AAgent`는 현재 두 SDK 모두에서 Swarm 패턴을 지원하지 않습니다. Swarm 조율은 아직 A2A 프로토콜에서 제공되지 않는 기능이 필요한 도구 기반 핸드오프에 의존합니다. 원격 A2A 에이전트를 사용하는 멀티 에이전트 패턴에는 [Graph](graph.md) 워크플로를 사용하세요.

## A2A 서버 만들기

### 기본 서버 설정

Strands 에이전트를 만들고 A2A 서버로 노출합니다.
```python
import logging
from strands import Agent
from strands.multiagent.a2a import A2AServer
from strands.vended_tools import notebook

logging.basicConfig(level=logging.INFO)

# Build a fresh agent for each A2A context so callers stay isolated
def create_agent(context_id: str) -> Agent:
    return Agent(
        name="Notebook Agent",
        description="A note-taking agent that organizes information in notebooks.",
        tools=[notebook],
        callback_handler=None
    )

# Create A2A server with a per context agent factory (streaming enabled by default)
a2a_server = A2AServer(agent_factory=create_agent)

# Start the server
a2a_server.serve()
```
서버는 `/.well-known/agent-card.json`에서 에이전트 카드를 제공하고, 루트 경로에서 JSON-RPC 요청을 처리합니다. 스트리밍은 기본적으로 지원됩니다.

### 대화 격리

A2A 프로토콜은 각 대화를 `context_id`로 식별합니다. 서버는 `context_id`별로 대화 상태를 격리하므로, 서로 다른 컨텍스트의 호출자는 서로의 기록을 읽거나 영향을 줄 수 없습니다. 격리 방식은 두 가지 모드로 제어됩니다.

권장 모드는 `agent_factory`입니다. `context_id`를 받아 각 대화를 위한 전용 에이전트를 반환하는 callable을 제공하면, 해당 컨텍스트의 이후 요청에서 그 에이전트를 재사용합니다. 각 대화가 독립적인 에이전트를 소유하므로 서로 다른 대화를 동시에 실행할 수 있습니다.

팩토리는 대화별 관심사를 연결하는 곳이기도 합니다. 예를 들어 해당 대화의 기록을 영속화하는 `session_manager`를 여기서 연결합니다.
```python
from strands import Agent
from strands.multiagent.a2a import A2AServer

def create_agent(context_id: str) -> Agent:
    return Agent(
        name="Calculator Agent",
        description="A calculator agent.",
        callback_handler=None
    )

a2a_server = A2AServer(agent_factory=create_agent)
a2a_server.serve()
```
서버는 한 번에 최대 `max_contexts`개의 컨텍스트를 유지합니다(기본값 1000). 이 상한을 넘으면 서버는 가장 오랫동안 사용되지 않은(least recently used) 컨텍스트를 제거(evict)하며, 제거된 `context_id`를 재사용하는 이후 요청은 새 대화로 시작됩니다. 장시간 실행되는 서버에서 메모리를 제한하려면 이 상한을 조정하세요.

`context_id`는 인증 경계가 아닙니다

컨텍스트는 클라이언트가 제공한 `context_id`를 키로 사용합니다. 다른 호출자의 `context_id`를 아는 호출자는 해당 대화에 연결할 수 있습니다. 멀티 테넌트 배포에서는 전송 계층이나 게이트웨이 계층에서 인증된 ID를 강제해야 합니다.

단일 `agent`를 전달하는 방식은 더 이상 권장되지 않습니다

단일 에이전트 모드에서 서버는 모든 컨텍스트에 하나의 에이전트를 재사용하며, 락(lock) 아래에서 각 컨텍스트의 저장된 상태를 공유 인스턴스에 넣었다 빼는 방식을 사용하므로 모든 요청이 직렬화됩니다. `session_manager`가 구성된 단일 `agent`는 세션 매니저가 모든 컨텍스트를 하나의 뒤섞인 세션에 영속화하게 되므로 거부됩니다. 둘 이상의 대화를 서빙하는 모든 배포에서는 `agent_factory`를 사용하세요.

### 인터럽트에 응답하기

Python 전용

이 기능은 현재 Python SDK에서만 사용할 수 있습니다.

서빙되는 에이전트의 도구나 훅이 [인터럽트](../interrupts.md)를 발생시키면 태스크는 A2A `input_required` 상태로 전환되어 대기합니다. 클라이언트가 이에 응답하면, 태스크는 일시 중지되었던 도구를 멈춘 바로 그 지점부터 재개합니다.

인터럽트에 응답하는 것은 이 페이지에서 `A2AAgent`가 아니라 원시 [`a2a-sdk`](https://github.com/a2aproject/a2a-python) 클라이언트가 필요한 유일한 흐름입니다. `A2AAgent`는 텍스트로 소통하므로 인터럽트 응답을 전달하면 `ValueError`를 발생시키고, 응답을 읽을 때 인터럽트 ID를 담은 `DataPart`를 버립니다. 아래 예제는 A2A 메시지를 직접 만듭니다.

각 인터럽트에는 서버가 생성한 ID가 있으며, 응답은 그것을 발생시킨 인터럽트의 ID에 바인딩됩니다. 서버는 사람이 읽을 수 있는 `TextPart`와 함께, 대기 중인 인터럽트를 `input_required` 상태 메시지의 `DataPart`로 알립니다.

```json
{
  "kind": "data",
  "data": {
    "interrupts": [
      {
        "interruptId": "v1:tool_call:tu-1:a71adb48-e65d-55fa-b155-0359c9cd3b66",
        "name": "approve_campaign",
        "reason": {"name": "spring-launch"}
      }
    ]
  }
}
```

응답하려면 같은 `taskId`로, `interruptId`를 응답과 함께 되돌려 주는 `DataPart`를 담은 새 메시지를 보냅니다.

```json
{
  "kind": "data",
  "data": {
    "interruptResponse": {
      "interruptId": "v1:tool_call:tu-1:a71adb48-e65d-55fa-b155-0359c9cd3b66",
      "response": {"approved": true}
    }
  }
}
```

`response`는 도구를 일시 중지시킨 `interrupt()` 호출의 반환값이 됩니다. `null`을 제외한 모든 JSON 값이 가능하며, 서버는 `null`을 거부합니다. null 응답은 인터럽트를 충족시키지 못한 채 다시 발생시키기 때문입니다. `false`와 `0`은 괜찮습니다. 여러 인터럽트에 한 메시지로 응답하려면 각각에 대해 `DataPart`를 하나씩 보냅니다.

상태 메시지에서 ID를 읽어 응답하는 예시는 다음과 같습니다.

```python
from a2a.types import DataPart, Part

# The task parked in input_required; read the interrupts it is waiting on.
pending = next(
    part.root.data["interrupts"]
    for part in task.status.message.parts
    if isinstance(part.root, DataPart) and "interrupts" in part.root.data
)

# Answer each one on the same taskId.
answers = [
    Part(root=DataPart(data={
        "interruptResponse": {"interruptId": item["interruptId"], "response": {"approved": True}}
    }))
    for item in pending
]
```

서버는 바인딩할 수 없는 응답을 에이전트가 실행되기 전에 거부하므로, 거부된 응답은 인터럽트를 대기 상태로 남기고 태스크는 여전히 응답 가능한 상태로 유지됩니다. 다음의 경우 응답이 거부됩니다.

-   `interruptId`가 태스크가 대기 중인 인터럽트와 일치하지 않는 경우
-   대기 중인 인터럽트가 없는 경우
-   한 메시지에서 같은 `interruptId`에 두 번 응답한 경우
-   페이로드에 `interruptId`가 없거나, `response`가 없거나 `null`인 경우
-   다른 콘텐츠 파트와 함께 전송된 경우

대기 중인 인터럽트가 있는 태스크는 일반 대화 메시지도 거부합니다. 인터럽트에 응답하거나 태스크를 취소하세요.

`interruptResponse` 키가 없는 `DataPart`는 영향을 받지 않으며, 이전과 같이 구조화된 데이터로 에이전트에 전달됩니다.

### 서버 구성 및 배포

`A2AServer`(Python)와 `A2AExpressServer`(TypeScript)는 전체 생성자 옵션, 커스텀 태스크 저장소와 요청 핸들러 구성 요소, 로드 밸런싱 배포를 위한 경로 기반 마운트를 제공합니다. 전체 레퍼런스는 [A2A 서버 구성](a2a-server-configuration.md)을 참고하세요.

## 문제 해결

A2A 지원에서 버그를 발견했거나 기능을 요청해야 한다면 다음을 따르세요.

1.  프로토콜 관련 문제는 [A2A 문서](https://a2aproject.github.io/A2A/latest/)를 확인하세요.
2.  Strands 관련 문제는 [GitHub](https://github.com/strands-agents/harness-sdk/issues/new/choose)에 보고하세요.
3.  보고서에 관련 오류 메시지와 코드 샘플을 포함하세요.

## 관련 페이지

- [A2A 서버 구성](a2a-server-configuration.md) (공유 태그 1개)
- [에이전트 워크플로: Strands Agents SDK로 멀티 에이전트 시스템 구축](workflow.md) (공유 태그 1개)
- [여러 에이전트 조율](multi-agent-patterns.md) (공유 태그 1개)
- [Graph 구성 요소](graph-components.md) (공유 태그 1개)
- [Graph 멀티 에이전트 패턴](graph.md) (공유 태그 1개)
- [Swarm 멀티 에이전트 패턴](swarm.md) (공유 태그 1개)
- [도구로서의 에이전트](agents-as-tools.md) (공유 태그 1개)
- [멀티 에이전트 시스템의 인터럽트](../interrupts-multi-agent.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/agent/a2a_agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/agent/a2a_agent.py)
- [harness-sdk/strands-py/src/strands/multiagent/a2a/server.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/multiagent/a2a/server.py)
- [harness-sdk/strands-py/src/strands/multiagent/a2a/executor.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/multiagent/a2a/executor.py)

