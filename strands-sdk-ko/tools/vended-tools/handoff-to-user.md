> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/handoff-to-user/

# 사용자에게 넘기기 (Handoff to User)

모델이 에이전트 루프(agent loop)를 일시 중지하고 사용자에게 메시지를 전달하여 휴먼 인 더 루프(human-in-the-loop) 입력을 받을 수 있게 합니다. 에이전트가 진행하기 전에 명시적인 확인, 추가 정보, 또는 사용자 승인이 필요할 때 사용하세요.

*지원 환경: Node.js, 최신 브라우저(TypeScript), 모든 플랫폼(Python).*

양방향 스트리밍은 지원되지 않음

`handoff_to_user`는 인터럽트(interrupt)/재개(resume) 메커니즘에 의존하며, 이는 에이전트 루프가 완전히 멈췄다가 다시 시작되어야 합니다. 루프가 깨끗하게 일시 중지될 지점 없이 계속 실행되는 양방향 스트리밍 세션 안에서는 사용할 수 없습니다.

루프는 `stop_reason` / `stopReason`이 `"interrupt"`인 상태로 멈추며, 메시지는 `AgentResult.interrupts`에 있는 인터럽트의 `reason` 필드에서 확인할 수 있습니다. 인터럽트 ID와 사용자의 답변을 담은 `interruptResponse` 콘텐츠 블록을 다시 전달하면 에이전트가 재개됩니다. 그러면 도구는 해당 답변을 결과로 반환하고 모델이 계속 진행합니다. 핸드오프 인터럽트를 식별하려면 인터럽트의 `name`을 내보내진(exported) `HANDOFF_INTERRUPT_NAME` 상수와 비교하세요.

HumanInTheLoop과 함께 사용하기

`HumanInTheLoop()`은 기본적으로 모든 도구에 승인을 요구하므로, `handoff_to_user`와 함께 사용하면 사용자에게 두 번 묻게 됩니다. 한 번은 호출을 승인하기 위해, 또 한 번은 질문에 답하기 위해서입니다. `HumanInTheLoop(allowed_tools=["handoff_to_user"])` / `new HumanInTheLoop({ allowedTools: ["handoff_to_user"] })`로 이 도구를 허용 목록에 추가하면 핸드오프 자체에서만 사용자에게 묻습니다.

**예제:**
```python
from strands import Agent
from strands.vended_tools.handoff_to_user import HANDOFF_INTERRUPT_NAME, handoff_to_user

agent = Agent(
    tools=[handoff_to_user],
    system_prompt=(
        "Before deleting any files, call handoff_to_user to confirm with the user."
    ),
)

result = agent("Delete all .tmp files in /workspace.")
interrupt = next(i for i in (result.interrupts or []) if i.name == HANDOFF_INTERRUPT_NAME)
print(interrupt.reason)

resumed = agent([
    {
        "interruptResponse": {
            "interruptId": interrupt.id,
            "response": "confirmed",
        }
    }
])
```
📖 [전체 API 레퍼런스](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/handoff-to-user/README.md)

## 관련 페이지

- [A2A 클라이언트](a2a-client.md) (공유 태그 1개)
- [도구 연결 및 호출](../using-tools.md) (공유 태그 1개)
- [Bash / 셸](shell.md) (공유 태그 1개)
- [커뮤니티 도구 패키지](../community-tools-package.md) (공유 태그 1개)
- [사용자 정의 도구 만들기](../custom-tools.md) (공유 태그 1개)
- [편집](edit.md) (공유 태그 1개)
- [파일 편집기](file-editor.md) (공유 태그 1개)
- [그래프](graph.md) (공유 태그 1개)
- [HTTP 요청](http-request.md) (공유 태그 1개)
- [MCP 라우터](mcp-router.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_tools/handoff_to_user/handoff_to_user.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/handoff_to_user/handoff_to_user.py)
