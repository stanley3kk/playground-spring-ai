> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/mcp-router/

# MCP Router

에이전트가 런타임에 Model Context Protocol 서버에 연결하고, 서버가 제공하는 도구 목록을 조회하고, 도구를 호출하고, 연결을 끊을 수 있게 합니다. 팩토리는 개발자가 지정한 서버 구성의 허용 목록(allowlist)을 받으며, 모델은 이 목록에 있는 서버에만 연결을 시작할 수 있습니다.

이 도구는 다섯 가지 명령을 제공합니다. `connect`(`connection_id`를 사용해 허용 목록에 있는 서버와 이름이 붙은 연결을 엽니다), `list_connections`(현재 에이전트에 열려 있는 모든 연결 ID를 반환합니다), `list_tools`(서버가 제공하는 도구를 반환합니다), `call_tool`(이름으로 도구를 호출합니다), `disconnect`(연결을 닫습니다)입니다.

연결은 에이전트별로 범위가 지정되며 같은 에이전트 인스턴스에서 여러 호출에 걸쳐 유지됩니다. 연결은 모델이 `disconnect`를 명시적으로 호출하거나 에이전트가 가비지 컬렉션될 때 닫히며, 그렇지 않으면 계속 열려 있습니다.

*지원 환경: Node.js (TypeScript), 모든 플랫폼 (Python).*

보안 경고

허용 목록은 모델이 연결할 수 있는 서버를 제어합니다. HTTP 서버의 경우 일반적인 네트워크 요청과 같이 취급하세요. 이그레스(egress) 제어는 캡슐화 계층에서 담당해야 합니다. stdio 서버의 경우, 허용 목록에 있는 명령이 호스트 파일 시스템, 환경 변수, 네트워크에 접근할 수 있는 로컬 프로세스로 실행됩니다. 호스트에서 직접 실행해도 괜찮은 명령만 허용 목록에 추가하세요.

**예제:**
```python
from strands import Agent
from strands.vended_tools import make_mcp_router

mcp_router = make_mcp_router(
    servers={
        "files": {"command": "npx", "args": ["-y", "@modelcontextprotocol/server-filesystem", "/tmp"]},
        "my-api": {"url": "https://mcp.example.com/mcp"},
    },
    max_connections=5,
)
agent = Agent(tools=[mcp_router])
agent(
    "Connect to 'files', list its tools, "
    "call the read_file tool on /tmp/hello.txt, then disconnect."
)
```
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

- [harness-sdk/strands-py/src/strands/vended_tools/mcp_router/mcp_router.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/mcp_router/mcp_router.py)
