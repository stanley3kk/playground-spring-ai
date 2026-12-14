> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/interventions/human-in-the-loop/

# Human-in-the-Loop

에이전트가 동작하기 전에 일시 중지하고, 사람이 도구(tool) 호출을 승인, 수정 또는 거부하도록 할 수 있습니다. `HumanInTheLoop` 인터벤션(intervention) 핸들러를 사용하면 별도의 인터럽트(interrupt) 로직을 작성하지 않고도 이러한 감독 기능을 추가할 수 있습니다. 이 핸들러를 `interventions`에 전달하고, 사람의 응답을 수집하는 방식을 선택하면 됩니다.

## 동작 방식

이 핸들러는 [`confirm` 액션](../interventions.md)을 사용하여 사람의 입력을 받기 위해 일시 중지합니다. SDK의 [인터럽트 메커니즘](../../interrupts.md)을 기반으로 하며, `ask` 옵션을 제공하면 수동 인터럽트/재개 루프를 직접 다루지 않아도 됩니다.

> **다이어그램:** 핸들러가 도구 호출을 처리하는 방식입니다. 도구가 허용되었거나 이미 신뢰된 경우 바로 실행됩니다. 그렇지 않은 경우 분류기(classifier)가 설정되어 있고 해당 호출을 안전하다고 평가하면 실행됩니다. 분류기가 위험하다고 평가하거나 분류기가 없으면 사람에게 묻습니다. 사람이 승인하면 도구가 실행되고, 승인하지 않으면 호출이 취소됩니다. 부정 패턴 도구(!name)는 항상 사람에게 묻고, 신뢰(trust)가 활성화된 경우 trust 응답은 해당 세션이 끝날 때까지 그 도구를 승인합니다.

## 사용법

사람의 응답을 수집하는 방식을 선택합니다.

| 모드 | 사용 시점 |
| --- | --- |
| 인터럽트/재개 (기본값) | 요청 간에 상태를 영속화하는 stateless 배포 |
| `"stdio"` | 사용자가 터미널에서 입력하는 CLI 애플리케이션 |
| 커스텀 콜백 | 웹 UI, Slack 봇 등 기타 비동기 인터페이스 |

### 인터럽트/재개 모드 (기본값)

`ask` 옵션이 없으면 핸들러가 인터럽트를 발생시키고 에이전트가 일시 중지됩니다. 호출자는 사용자에게 인터럽트를 보여주고 응답을 수집한 뒤 에이전트를 재개합니다. 이는 SDK 전반에서 사용되는 [인터럽트/재개 패턴](../../interrupts.md#hooks)과 동일합니다. stateless 배포에서는 [세션 매니저](../session-management.md)와 함께 사용하여 요청 간에 상태를 영속화하십시오.
```python
agent = Agent(
    tools=[delete_files],
    interventions=[HumanInTheLoop()],
)

# Agent pauses with stop_reason 'interrupt' when a tool needs approval
result = agent("Delete the temp files")

if result.stop_reason == "interrupt":
    # Present the interrupt to the user (web UI, Slack, etc.)
    print(result.interrupts[0].reason)

    # Resume with the human's response
    result = agent(
        [
            {
                "interruptResponse": {
                    "interruptId": result.interrupts[0].id,
                    "response": "yes",  # 'y', 'yes', or True -> approved
                }
            }
        ]
    )
```
### Stdio 모드

CLI 애플리케이션에서는 `ask="stdio"`를 전달하여 stdin으로 사용자에게 바로 프롬프트를 표시합니다. 사용자가 응답할 때까지 에이전트가 대기(block)하므로 호출자 쪽에서 인터럽트를 처리할 필요가 없습니다.
```python
agent = Agent(
    tools=[delete_files],
    interventions=[HumanInTheLoop(ask="stdio")],
)

agent("Delete the temp files")
# Terminal prompt:
# Tool "delete_files" requires human approval. Input: {...} (y/n):
```
### 커스텀 UI 콜백

웹 UI, Slack 봇 등 커스텀 인터페이스에서는 `ask`에 함수를 전달합니다. 이 함수는 도구 호출을 설명하는 프롬프트 문자열을 받아 사용자의 응답을 반환해야 합니다.
```python
async def ask(prompt: str) -> str:
    # Your UI: Slack DM, web modal, push notification, etc.
    return await ask_user_via_slack(prompt)

agent = Agent(
    tools=[delete_files],
    interventions=[HumanInTheLoop(ask=ask)],
)

agent("Delete the temp files")
```
### 위험도 분류기(Risk Classifier)

`classifier` 옵션을 사용하면 도구 호출마다 승인이 필요한지를 LLM이 판단하도록 할 수 있습니다. `allowed_tools`에 있는 도구는 분류기를 완전히 건너뜁니다(안전하다고 알려진 도구를 위한 빠른 경로).
```python
agent = Agent(
    tools=[read_file, delete_files],
    interventions=[
        HumanInTheLoop(
            allowed_tools=["read_file"],
            classifier=True,
        ),
    ],
)

agent("Read config.json then delete /tmp/old-logs")
# read_file: allowed (bypasses classifier)
# delete_files: classifier evaluates -> risky -> prompts human
```
분류기의 시스템 프롬프트나 모델을 커스터마이징하거나, 직접 분류 함수를 제공할 수도 있습니다.
```python
# Custom system prompt and model
agent = Agent(
    tools=[delete_files],
    interventions=[
        HumanInTheLoop(
            classifier=LLMClassifierConfig(
                system_prompt="Only flag destructive operations.",
            ),
        ),
    ],
)

# Or provide your own classification function
def my_classifier(event, **kwargs):
    from strands.vended_interventions.hitl.classifier import (
        ClassifierResult,
    )

    is_dangerous = event.tool_use["name"].startswith("delete")
    return ClassifierResult(
        requires_human_in_the_loop=is_dangerous,
        reason="destructive tool" if is_dangerous else None,
    )

agent = Agent(
    tools=[delete_files],
    interventions=[HumanInTheLoop(classifier=my_classifier)],
)
```
## 설정

| 매개변수 | 타입 | 기본값 | 설명 |
| --- | --- | --- | --- |
| `allowed_tools` | `list[str]` | `None` | 승인을 건너뛰는 도구입니다. `"*"`(전체)와 `"!tool_name"`(부정)을 지원합니다. |
| `classifier` | `bool, LLMClassifierConfig, or callable` | `None` | LLM 위험도 분류기입니다. `True`는 기본 제공 설정, 설정 객체는 커스텀 프롬프트/모델, 또는 커스텀 함수를 지정합니다. |
| `enable_trust` | `bool` | `False` | 활성화하면 trust 응답이 세션 동안 기억됩니다. |
| `evaluate_trust` | Function | `"t"` 또는 `"trust"`를 허용 | trust 응답을 위한 커스텀 검증기입니다. trust가 활성화된 경우에만 평가됩니다. |
| `evaluate` | Function | `True, "y", or "yes"`를 허용 | 승인 응답을 위한 커스텀 검증기입니다. |
| `ask` | `Function or "stdio"` | `None` | 커스텀 UI에는 함수를, CLI 프롬프트에는 `"stdio"`를 전달하고, 인터럽트/재개 방식을 쓰려면 생략합니다. |

### 허용 도구(Allowed Tools)

허용 도구 목록을 사용하면 안전한 읽기 전용 도구의 승인 절차를 생략할 수 있습니다.
```python
agent = Agent(
    tools=[read_file, delete_files],
    interventions=[
        HumanInTheLoop(
            ask="stdio",
            # Pattern syntax:
            #   "read_file"             -> runs without approval
            #   "*"                     -> all tools run freely (disables handler)
            #   ["*", "!delete_files"]  -> all except delete_files
            allowed_tools=["read_file"],
        ),
    ],
)

agent("Read config.json then delete /tmp/old-logs")
# Only delete_files prompts; read_file executes immediately
```
### 신뢰 모드(Trust Mode)

trust를 활성화하면 사람이 `'t'` 또는 `'trust'`로 응답하여 현재 도구 호출을 승인하는 동시에, 그 결정을 세션이 끝날 때까지 기억시킬 수 있습니다. 이후 같은 도구를 호출할 때는 프롬프트를 완전히 건너뜁니다. trust는 인터럽트/재개, stdio, 커스텀 콜백 등 모든 모드에서 동작합니다.

trust 상태는 `agent.state`에 저장되며, 한 세션 내의 여러 턴에 걸쳐 유지되지만 에이전트를 다시 생성하면 초기화됩니다. 또한 trust가 활성화된 경우에만 읽힙니다. 부정 패턴 도구(`"!tool_name"`)는 신뢰할 수 없으며 항상 프롬프트를 표시합니다.
```python
agent = Agent(
    tools=[delete_files],
    interventions=[
        HumanInTheLoop(
            ask="stdio",
            enable_trust=True,
        ),
    ],
)

agent("Delete all log files in /tmp")
# First call: user responds 't' -> approved AND remembered
# Subsequent calls: no prompt needed for the session
```
### 커스텀 평가(Custom Evaluate)

기본적으로 핸들러는 `True, "y", or "yes"`를 승인으로 받아들입니다. 예를 들어 사용자가 "confirm"을 입력하도록 요구하는 것처럼, 자체 승인 로직을 정의하려면 `evaluate`를 사용합니다.
```python
agent = Agent(
    tools=[delete_files],
    interventions=[
        HumanInTheLoop(
            ask="stdio",
            # Only approve if the user types "confirm"
            evaluate=lambda response: isinstance(response, str) and response.lower() == "confirm",
        ),
    ],
)

agent("Delete the temp files")
# Prompt: Tool "delete_files" requires human approval. Input: {...}
# User must type "confirm" to approve (not just "y" or "yes")
```
## 사용 시점

최소한의 코드로 도구 단위 승인 게이팅이 필요할 때 `HumanInTheLoop`를 사용하십시오. 허용 목록, trust, 수집 모드를 기본으로 처리해 줍니다. 커스텀 인터럽트 형태, 다단계 상호작용, 단순 승인/거부를 넘어서는 워크플로처럼 완전한 제어가 필요할 때는 [원시 인터럽트](../../interrupts.md)를 사용하십시오.

## 관련 주제

-   [인터벤션(Interventions)](../interventions.md): HITL이 기반으로 하는 인터벤션 핸들러 프레임워크
-   [인터럽트(Interrupts)](../../interrupts.md): 저수준 인터럽트/재개 메커니즘
-   [에이전트 상태(Agent State)](../state.md): `agent.state`를 통해 trust 결정이 유지되는 방식
-   [세션 관리(Session Management)](../session-management.md): 세션 간 인터럽트 상태 영속화

## 관련 페이지

- [Cedar Authorization](cedar-authorization.md) (공유 태그 2개)
- [Interventions](../interventions.md) (공유 태그 2개)
- [Creating a Custom Model Provider](../../model-providers/custom_model_provider.md) (공유 태그 1개)
- [Tools](../../bidi/tools.md) (공유 태그 1개)
- [Middleware](../middleware.md) (공유 태그 1개)
- [Tool Executors](../../tools/executors.md) (공유 태그 1개)
- [Available Sandboxes](../../sandbox/available-sandboxes.md) (공유 태그 1개)
- [Building a Custom Sandbox](../../sandbox/custom-sandbox.md) (공유 태그 1개)
- [Sandbox](../../sandbox.md) (공유 태그 1개)
- [Agents as tools](../../multi-agent/agents-as-tools.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_interventions/hitl/hitl.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_interventions/hitl/hitl.py)
- [harness-sdk/strands-py/src/strands/vended_interventions/hitl/classifier.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_interventions/hitl/classifier.py)

