> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/stop/

# Stop

모델이 선택적인 최종 메시지와 함께 에이전트 루프(agent loop)를 정상적으로 종료할 수 있게 해 주는 도구입니다. 기본 루프는 모델이 도구 호출 없이 응답을 반환하면 이미 종료됩니다. stop 도구는 명시적인 "작업 완료" 수단이 필요할 때, 워크플로가 종료를 모델의 의도적인 결정으로 강제할 때, 또는 하위 에이전트(sub-agent)가 루프의 마지막 어시스턴트 메시지를 통해 코디네이터에게 완료를 알려야 할 때 유용합니다.

*지원 환경: Node.js, 최신 브라우저(TypeScript), 모든 플랫폼(Python).*

이는 협력적 중지(cooperative stop)이며 강제 중단(abort)이 아닙니다. 모델이 같은 턴에서 요청한 다른 도구는 끝까지 실행되며, 루프는 그 묶음이 끝난 뒤 모델을 다시 호출하지 않고 멈춥니다. 최종 메시지는 기본적으로 4096자로 제한됩니다. 더 긴 요약이 정당하게 필요하다면 `make_stop` / `makeStop`에 `max_message_length` / `maxMessageLength`를 전달하세요.

두 SDK 모두 지연(deferred) 플래그를 지정한 `agent.cancel()`로 루프를 멈추므로(`agent.cancel({ message, afterCurrentTools: true })` / `agent.cancel(message=..., after_current_tools=True)`), 최종 `AgentResult`는 양쪽에서 동일합니다. `stopReason: "cancelled"` / `stop_reason: "cancelled"`이며, 중지 텍스트가 마지막 어시스턴트 메시지가 됩니다. 이런 방식으로 종료된 하위 에이전트는 `agent.as_tool()` 및 서브에이전트 도구에서 성공한 결과로 보고됩니다. 즉시 `agent.cancel()`을 호출한 경우만 오류로 보고됩니다.

**예제:**
```python
from strands import Agent
from strands.vended_tools import stop

agent = Agent(
    tools=[stop],
    system_prompt="Complete the task. Call stop with a short summary when you are done.",
)
result = agent("Summarize the changes in ./CHANGELOG.md")
```
[전체 API 레퍼런스](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/stop/README.md)

## 관련 페이지

- [A2A 클라이언트](a2a-client.md) (공유 태그 1개)
- [도구 연결 및 호출](../using-tools.md) (공유 태그 1개)
- [Bash / 셸](shell.md) (공유 태그 1개)
- [커뮤니티 도구 패키지](../community-tools-package.md) (공유 태그 1개)
- [커스텀 도구 만들기](../custom-tools.md) (공유 태그 1개)
- [Edit](edit.md) (공유 태그 1개)
- [파일 편집기](file-editor.md) (공유 태그 1개)
- [Graph](graph.md) (공유 태그 1개)
- [사용자에게 넘기기(Handoff to User)](handoff-to-user.md) (공유 태그 1개)
- [HTTP 요청](http-request.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_tools/stop/stop.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/stop/stop.py)
