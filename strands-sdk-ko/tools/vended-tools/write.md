> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/write/

# Write

텍스트 파일의 전체 내용을 한 번에 기록합니다. 파일을 새로 만들거나 기존 내용을 덮어씁니다.

모델에 반환되는 확인 메시지는 `Wrote <N> lines to <path>.` 형식이며, `N`은 내용을 `\n`으로 구분한 항목의 개수입니다(따라서 줄바꿈으로 끝나는 내용은 실제 텍스트 줄 수보다 하나 더 많게 보고되고, 빈 내용은 0으로 보고됩니다).

보안 경고

이 도구는 프로세스의 전체 권한으로 임의의 절대 경로에 파일을 씁니다. 신뢰할 수 있는 입력에만 사용하고, 프로덕션 환경에서는 [샌드박스 환경](../../sandbox.md)에서 실행하는 것을 고려하십시오.

**예제:**
```python
from strands import Agent
from strands.vended_tools import write

agent = Agent(tools=[write])
agent("Create a file at /tmp/hello.txt with the contents 'Hello, Strands!'.")
```
[전체 API 레퍼런스](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/write/README.md)

## 관련 페이지

- [A2A Client](a2a-client.md) (공유 태그 1개)
- [도구 연결 및 호출](../using-tools.md) (공유 태그 1개)
- [Bash / shell](shell.md) (공유 태그 1개)
- [커뮤니티 도구 패키지](../community-tools-package.md) (공유 태그 1개)
- [커스텀 도구 만들기](../custom-tools.md) (공유 태그 1개)
- [Edit](edit.md) (공유 태그 1개)
- [File editor](file-editor.md) (공유 태그 1개)
- [Graph](graph.md) (공유 태그 1개)
- [Handoff to User](handoff-to-user.md) (공유 태그 1개)
- [HTTP request](http-request.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_tools/write/write.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/write/write.py)
