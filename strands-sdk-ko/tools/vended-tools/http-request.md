> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/http-request/

# HTTP 요청

에이전트가 외부 API를 호출하고 웹 콘텐츠를 가져올 수 있게 해줍니다. 모든 HTTP 메서드, 사용자 지정 헤더, 요청 본문을 지원합니다. 기본 타임아웃은 30초입니다.

*지원 환경: Python, Node.js 22+ 및 최신 브라우저(TypeScript).*
Python 도구는 모든 네트워킹을 `httpx.AsyncClient`에 위임합니다. 인증, 타임아웃, 리디렉션, 프록시 또는 기타 전송 계층 설정이 미리 구성된 클라이언트를 제공하려면 `make_http_request` 팩토리를 사용하십시오.
**예시:**
```python
from strands import Agent
from strands.vended_tools import http_request

agent = Agent(tools=[http_request])
agent("Get data from https://api.example.com/data")
```

미리 구성된 클라이언트를 사용한 사용자 지정 설정:

```python
import httpx
from strands import Agent
from strands.vended_tools import make_http_request

client = httpx.AsyncClient(
    headers={"Authorization": "Bearer token"},
)
tool = make_http_request(client=client)
agent = Agent(tools=[tool])
```
전체 API 레퍼런스: [TypeScript](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/http-request/README.md), [Python](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/http_request/README.md)

## 관련 페이지

- [A2A Client](a2a-client.md) (공통 태그 1개)
- [도구 연결 및 호출](../using-tools.md) (공통 태그 1개)
- [Bash / shell](shell.md) (공통 태그 1개)
- [커뮤니티 도구 패키지](../community-tools-package.md) (공통 태그 1개)
- [사용자 지정 도구 만들기](../custom-tools.md) (공통 태그 1개)
- [Edit](edit.md) (공통 태그 1개)
- [File editor](file-editor.md) (공통 태그 1개)
- [Graph](graph.md) (공통 태그 1개)
- [Handoff to User](handoff-to-user.md) (공통 태그 1개)
- [MCP Router](mcp-router.md) (공통 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_tools/http_request/http_request.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/http_request/http_request.py)
