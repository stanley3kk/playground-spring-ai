> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/graph/

# Graph

에이전트가 하위 에이전트(sub-agent) 팀을 설계하고 [Graph](../../multi-agent/graph.md)로 실행할 수 있게 합니다. 모델은 `task`, `nodes` 목록(각 노드는 고유한 `name`과 자체 `instructions`를 가집니다), 그리고 노드의 순서를 정하는 `edges`를 제공합니다. 상위(upstream) 노드가 없는 노드는 병렬로 시작하며, 각 노드는 상위 노드의 출력을 입력으로 받습니다.

노드는 graph 도구를 제외하고 호출자의 모델과 도구(MCP 도구 포함)를 상속합니다. 자식 인터럽트(interrupt)는 도구 호출을 일시 중지시키며 사용자의 응답으로 재개됩니다. 중단된 그래프는 부모 에이전트의 인터럽트 상태에 저장되므로, 부모가 스냅샷이나 세션(session)에서 복원된 뒤에도 재개할 수 있습니다. 기본적으로 호출은 15분, 각 노드는 5분 후에 타임아웃됩니다.

*지원 환경: Python, TypeScript (Node.js, 브라우저).*

**예제:**

```python
from strands import Agent
from strands.vended_tools import graph, http_request

agent = Agent(tools=[graph, http_request])
agent("Research three competing vector databases in parallel, then write a comparison table.")
```

`make_graph`를 사용하면 제한값(`max_nodes`, `max_edges`, `max_node_executions`, 그리고 초 단위의 `execution_timeout`과 `node_timeout`)을 설정하거나, `builder`로 각 노드 에이전트를 직접 구성하거나, `instructions`, `tools`, `model`에 대한 [축 정책(axis policies)](../vended-tools.md#multi-agent-tools)으로 모델이 각 노드에 설정할 수 있는 내용을 제어할 수 있습니다. 실행 중인 그래프는 부모 에이전트에서 취소할 수 없습니다.

```python
from strands import Agent
from strands.multiagent import Choice, Preset
from strands.vended_tools import file_editor, http_request, make_graph

team = make_graph(
    presets={
        "researcher": Preset(
            instructions="Gather facts from the web and cite every source.",
            tools=["http_request"],
            description="Finds and summarizes sources.",
        ),
        "writer": Preset(
            instructions="Turn upstream findings into clear prose.",
            tools=["file_editor"],
            description="Drafts the final document.",
        ),
    },
    tools=Choice(["http_request", "file_editor"], multiple=True),
    max_nodes=6,
    max_edges=10,
    execution_timeout=600,
    node_timeout=120,
)
agent = Agent(tools=[team, http_request, file_editor])
```
전체 API 레퍼런스: [TypeScript](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/graph/README.md)

## 관련 페이지

- [A2A Client](a2a-client.md) (공유 태그 1개)
- [도구 연결 및 호출](../using-tools.md) (공유 태그 1개)
- [Bash / shell](shell.md) (공유 태그 1개)
- [커뮤니티 도구 패키지](../community-tools-package.md) (공유 태그 1개)
- [커스텀 도구 만들기](../custom-tools.md) (공유 태그 1개)
- [Edit](edit.md) (공유 태그 1개)
- [File editor](file-editor.md) (공유 태그 1개)
- [Handoff to User](handoff-to-user.md) (공유 태그 1개)
- [HTTP request](http-request.md) (공유 태그 1개)
- [MCP Router](mcp-router.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_tools/graph/graph.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/graph/graph.py)
