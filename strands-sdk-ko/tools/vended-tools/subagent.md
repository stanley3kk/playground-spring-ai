> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/subagent/

# Subagent

독립적인 작업을 자체 컨텍스트에서 실행되는 하위 에이전트(child agent)에 위임하고, 하위 에이전트는 최종 보고서를 반환합니다. 하위 작업의 중간 과정이 부모의 컨텍스트를 가득 채울 수 있고 결론만 필요할 때 사용합니다. 모델은 도구를 호출할 때마다 작업을 작성합니다. 하위 에이전트는 후속 질문을 할 수 없으므로 작업에는 필요한 모든 컨텍스트가 포함되어야 합니다.

`make_subagent` 팩토리는 [축 정책(axis policy)](../vended-tools.md#multi-agent-tools)을 사용하여 모델이 각 하위 에이전트에 대해 무엇을 구성할 수 있는지 제어합니다. 구성 가능한 축은 `instructions`, `tools`, `model`, `context`입니다. 부모는 하위 에이전트에 작업(task)도 함께 전달합니다.

기본적으로 하위 에이전트는 작업만 볼 수 있지만(`context=Fixed("none")`), `context`를 `"none"`, `"all"`(도구 호출을 포함한 전체 기록), `"no_tools"`(텍스트 턴만)에 대한 `Choice`로 설정하면 부모의 대화를 공유할 수 있습니다. `"none"`이 아닌 옵션을 사용할 수 있는 경우, 모델은 공유할 부모 메시지 수를 제한하기 위해 `last_messages`도 전달할 수 있습니다.

*지원 환경: Python, TypeScript (Node.js, 브라우저).*

**퀵스타트 예제:**
```python
from strands import Agent
from strands.vended_tools.subagent import subagent

agent = Agent(
    system_prompt="You are a manager.",
    tools=[subagent],
)
agent("Research the latest Python 3.13 features and summarize them.")
```
**예제 — `make_subagent`로 완전히 제어하기:**
```python
from strands import Agent
from strands.multiagent.spec import Choice, Option, Preset
from strands.vended_tools.subagent import make_subagent

subagent = make_subagent(
    presets={
        "researcher": Preset(
            instructions="You research topics thoroughly.",
            description="deep research on a topic",
        ),
        "reviewer": Preset(
            instructions="You review code for correctness and style.",
            description="code review",
        ),
    },
    model=Choice([
        Option("fast", "global.anthropic.claude-sonnet-4-6", "quick tasks"),
        Option("deep", "global.anthropic.claude-opus-4-6-v1", "hard problems"),
    ]),
    context=Choice(["none", "all", "no_tools"]),
    tools=Choice(["read", "shell", "write"], multiple=True),
    max_depth=3,
)
agent = Agent(tools=[subagent])
agent("Review the changes in src/main.py for correctness.")
```
전체 API 레퍼런스: [TypeScript](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/subagent/README.md)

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

- [harness-sdk/strands-py/src/strands/vended_tools/subagent/subagent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/subagent/subagent.py)
