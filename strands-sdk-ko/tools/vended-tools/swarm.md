> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/swarm/

# Swarm

에이전트가 전문화된 하위 에이전트 팀을 구성하고, 이들이 핸드오프(handoff)를 통해 자율적으로 협업하여 복잡한 작업을 해결하도록 해 줍니다. 이는 모델이 각 에이전트의 이름과 역할을 정의하는 메타 에이전트 도구입니다. 도구는 권한 모드(authority-mode) 시스템을 통해 이 스펙을 확정하고, 에이전트를 만들고, 스웜을 실행한 뒤, 통합된 결과를 반환합니다.

팩토리를 사용하면 안전 한도를 제어하고, [축 정책(axis policy)](../vended-tools.md#multi-agent-tools)으로 instructions나 도구를 고정하거나, 모델이 선택할 수 있는 이름 있는 프리셋을 제공할 수 있습니다.

*지원 환경: Python, TypeScript (Node.js, 브라우저).*

**예제:**

```python
from strands import Agent
from strands.vended_tools import swarm

agent = Agent(tools=[swarm])
agent("Research the pros and cons of microservices vs monoliths and write a summary")
```

`make_swarm`을 사용한 커스텀 구성입니다. `max_agents`는 호출당 에이전트 수의 상한이며, 나머지 한도는 `Swarm`으로 그대로 전달됩니다. `max_handoffs`와 `max_iterations`는 각각 핸드오프와 에이전트 실행 횟수의 상한이고, `execution_timeout`과 `node_timeout`은 초 단위입니다.

```python
from strands import Agent
from strands.multiagent.spec import Choice, Fixed, Inherit, Preset
from strands.vended_tools import make_swarm
from strands.vended_tools import http_request, web_fetch

swarm = make_swarm(
    presets={
        "researcher": Preset(
            instructions="You search for and synthesise information.",
            tools=["http_request", "web_fetch"],
            description="Gathers raw information from the web.",
        ),
        "writer": Preset(
            instructions="You write clear, engaging prose.",
            description="Turns research into polished text.",
        ),
    },
    default_preset="researcher",
    instructions=Choice(["You are a researcher.", "You are a writer.", "You are an editor."]),
    tools=Inherit(),
    model=Fixed("us.amazon.nova-pro-v1:0"),
    max_agents=5,
    max_handoffs=10,
    max_iterations=15,
    execution_timeout=300.0,
    node_timeout=120.0,
    repetitive_handoff_detection_window=6,
    repetitive_handoff_min_unique_agents=3,
)
agent = Agent(tools=[swarm, http_request, web_fetch])
agent("Write a blog post about AI agents")
```
전체 API 레퍼런스: [TypeScript](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/swarm/README.md)

## 관련 페이지

- [A2A Client](a2a-client.md) (공유 태그 1개)
- [Attach and invoke tools](../using-tools.md) (공유 태그 1개)
- [Bash / shell](shell.md) (공유 태그 1개)
- [Community tools package](../community-tools-package.md) (공유 태그 1개)
- [Create custom tools](../custom-tools.md) (공유 태그 1개)
- [Edit](edit.md) (공유 태그 1개)
- [File editor](file-editor.md) (공유 태그 1개)
- [Graph](graph.md) (공유 태그 1개)
- [Handoff to User](handoff-to-user.md) (공유 태그 1개)
- [HTTP request](http-request.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_tools/swarm/swarm.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/swarm/swarm.py)
