> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/edit/

# Edit

에이전트가 정확히 일치하는 고유한 문자열(`old_str`은 파일 내에 정확히 한 번만 나타나야 합니다)을 교체하여 텍스트 파일을 정밀하게 제자리에서 수정할 수 있게 해 줍니다.

`edit` 도구는 `read` 및 `write` 제공 도구(vended tool)와 함께 사용하며, `file_editor`를 대체합니다.

보안 경고

이 도구는 프로세스의 전체 권한으로 임의의 절대 경로에 파일을 씁니다. 신뢰할 수 있는 입력에만 사용하고, 프로덕션 환경에서는 [샌드박스 환경](../../sandbox.md)에서 실행하는 것을 고려하십시오.

**예제:**
```python
from strands import Agent
from strands.vended_tools import edit

agent = Agent(tools=[edit])
agent("In /tmp/hello.txt, replace 'world' with 'Strands'.")
```
## 관련 페이지

- [A2A Client](a2a-client.md) (공유 태그 1개)
- [도구 연결 및 호출](../using-tools.md) (공유 태그 1개)
- [Bash / shell](shell.md) (공유 태그 1개)
- [커뮤니티 도구 패키지](../community-tools-package.md) (공유 태그 1개)
- [커스텀 도구 만들기](../custom-tools.md) (공유 태그 1개)
- [File editor](file-editor.md) (공유 태그 1개)
- [Graph](graph.md) (공유 태그 1개)
- [Handoff to User](handoff-to-user.md) (공유 태그 1개)
- [HTTP request](http-request.md) (공유 태그 1개)
- [MCP Router](mcp-router.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_tools/edit/edit.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/edit/edit.py)
