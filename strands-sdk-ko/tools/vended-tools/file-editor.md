> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/file-editor/

# 파일 편집기(File editor)

지원 중단(Deprecated)

`file_editor` / `fileEditor`는 더 목적에 맞게 분리된 `edit`, `read`, `write` 도구로 대체되어 지원이 중단되었으며, 향후 릴리스에서 제거될 예정입니다. `make_file_editor`를 호출하면 Python에서는 `DeprecationWarning`이 발생하고, TypeScript에서는 `makeFileEditor`와 `fileEditor`에 `@deprecated`가 표시됩니다. Docker 및 SSH 샌드박스는 호환성을 위해 `file_editor`를 `sandbox_file_editor`라는 이름으로 계속 제공합니다.

에이전트가 디스크의 파일을 읽고 수정할 수 있게 합니다. 코딩 에이전트, 설정 관리, 또는 에이전트가 출력을 확인하고 필요한 부분만 편집하는 모든 워크플로에 유용합니다.

보안 경고

이 도구는 프로세스의 전체 권한으로 임의의 절대 경로에 있는 파일을 읽고 씁니다. 신뢰할 수 있는 입력에서만 사용하고, 프로덕션에서는 [샌드박스 환경](../../sandbox.md)에서 실행하는 것을 고려하세요.

**예제:**
```python
from strands import Agent
from strands.vended_tools import file_editor

agent = Agent(tools=[file_editor])
agent("Create a file at /tmp/hello.txt with the contents 'Hello, world!'")
```
[전체 API 레퍼런스](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/file-editor/README.md)

## 관련 페이지

- [A2A 클라이언트](a2a-client.md) (공유 태그 1개)
- [도구 연결 및 호출](../using-tools.md) (공유 태그 1개)
- [Bash / 셸](shell.md) (공유 태그 1개)
- [커뮤니티 도구 패키지](../community-tools-package.md) (공유 태그 1개)
- [사용자 정의 도구 만들기](../custom-tools.md) (공유 태그 1개)
- [Edit](edit.md) (공유 태그 1개)
- [Graph](graph.md) (공유 태그 1개)
- [사용자에게 넘기기(Handoff to User)](handoff-to-user.md) (공유 태그 1개)
- [HTTP 요청](http-request.md) (공유 태그 1개)
- [MCP Router](mcp-router.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_tools/file_editor/file_editor.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/file_editor/file_editor.py)
