> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/sleep/

# Sleep

에이전트를 제한된 시간(초) 동안 일시 중지합니다. 이를 감싸는 호출(invocation)이 취소되면 전체 지속 시간을 기다리지 않고 sleep이 즉시 중단되므로, 호출자가 이미 다른 작업으로 넘어간 세션을 긴 타이머가 붙잡고 있는 일이 없습니다.

*지원 환경: Node.js, 최신 브라우저(TypeScript), 모든 플랫폼(Python).*

최대 지속 시간은 생성 시점에 설정할 수 있으며(기본값 60초), 모델이 이 값을 늘릴 수는 없습니다. 음수, `NaN`, 무한대, 숫자가 아닌 값, 불리언 값은 도구 경계에서 거부됩니다.

**예제:**
```python
from strands import Agent
from strands.vended_tools import sleep

agent = Agent(tools=[sleep])
agent("Pause for two seconds, then continue.")
```
**최대값 사용자 지정:**
```python
from strands import Agent
from strands.vended_tools import make_sleep

short_sleep = make_sleep(max_duration=5)
agent = Agent(tools=[short_sleep])
```
[전체 API 레퍼런스](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/sleep/README.md)

## 관련 페이지

- [A2A Client](a2a-client.md) (공유 태그 1개)
- [도구 연결 및 호출](../using-tools.md) (공유 태그 1개)
- [Bash / shell](shell.md) (공유 태그 1개)
- [커뮤니티 도구 패키지](../community-tools-package.md) (공유 태그 1개)
- [사용자 지정 도구 만들기](../custom-tools.md) (공유 태그 1개)
- [Edit](edit.md) (공유 태그 1개)
- [File editor](file-editor.md) (공유 태그 1개)
- [Graph](graph.md) (공유 태그 1개)
- [Handoff to User](handoff-to-user.md) (공유 태그 1개)
- [HTTP request](http-request.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_tools/sleep/sleep.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/sleep/sleep.py)
