> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/shell/

# Bash / Shell

에이전트가 셸 명령을 실행하고 그 출력을 바탕으로 동작할 수 있게 해 줍니다. 두 SDK는 이 기능에 서로 다른 도구를 제공합니다.

-   **TypeScript `bash`**는 호스트에서 영속적인 `bash` 프로세스를 띄웁니다. 셸 상태(변수, 작업 디렉터리, export한 함수)가 같은 세션(session) 내의 여러 호출에 걸쳐 유지되므로, 에이전트가 컨텍스트를 점진적으로 쌓아갈 수 있습니다. 세션을 재시작하면 상태를 초기화할 수 있습니다.
-   **Python `shell`**(및 TypeScript의 `makeShell`)은 각 명령을 에이전트의 [샌드박스(Sandbox)](../../sandbox.md)를 통해 실행하며 상태를 가지지 않습니다(stateless). 모든 호출이 새로운 셸에서 실행되므로 변수와 작업 디렉터리가 이어지지 않습니다. 인터프리터는 샌드박스가 결정하므로(로컬과 Docker에서는 `sh`, SSH에서는 원격 로그인 셸) 이식 가능한 POSIX 문법을 사용하십시오.

*지원 환경: Unix/Linux/macOS의 Node.js (TypeScript), 모든 플랫폼 (Python).*

보안 경고

이 도구들은 임의의 셸 명령을 실행합니다. [샌드박스](../../sandbox.md) 없이는 명령이 프로세스의 전체 권한으로 실행됩니다. 신뢰할 수 있는 입력에만 사용하고, 프로덕션에서는 [샌드박스 환경](../../sandbox.md)에서 실행하는 것을 고려하십시오.

**예제 - 파일 작업:**
```python
from strands import Agent
from strands.vended_tools import shell

agent = Agent(tools=[shell])
agent("List all Python files in the current directory and count them")
```
전체 API 레퍼런스: [shell](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/shell/README.md), [bash (TypeScript 전용)](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/bash/README.md)

## 관련 페이지

- [A2A Client](a2a-client.md) (공유 태그 1개)
- [Attach and invoke tools](../using-tools.md) (공유 태그 1개)
- [Community tools package](../community-tools-package.md) (공유 태그 1개)
- [Create custom tools](../custom-tools.md) (공유 태그 1개)
- [Edit](edit.md) (공유 태그 1개)
- [File editor](file-editor.md) (공유 태그 1개)
- [Graph](graph.md) (공유 태그 1개)
- [Handoff to User](handoff-to-user.md) (공유 태그 1개)
- [HTTP request](http-request.md) (공유 태그 1개)
- [MCP Router](mcp-router.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_tools/shell/shell.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/shell/shell.py)
