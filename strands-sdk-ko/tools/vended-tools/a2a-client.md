> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/a2a-client/

# A2A Client

에이전트가 원격 [A2A(Agent-to-Agent) 프로토콜](https://google.github.io/A2A/) 에이전트를 탐색하고 통신할 수 있게 해 줍니다. 두 가지 작업을 사용할 수 있습니다.

-   **`discover`** — 원격 A2A 엔드포인트에서 에이전트 카드(agent card)를 가져와 해당 에이전트의 기능, 이름, 설명, 스킬을 반환합니다.
-   **`send_message`** — 원격 A2A 에이전트에 텍스트 메시지를 보내고 응답을 반환합니다.

이 도구는 상태를 유지하지 않습니다(stateless). 엔드포인트별 구성을 사용해 호출할 때마다 새로운 `A2AAgent`가 생성됩니다. 모델이 접근할 수 있는 엔드포인트를 제어하고, 엔드포인트별 인증을 설정하고, 크기 제한을 조정하려면 `make_a2a_client` / `makeA2AClient`를 사용하세요.

*지원 환경: Python, TypeScript(Node.js, 브라우저).*

설치 필요
`a2a_client`는 선택적 `a2a` extra가 필요합니다.

```bash
pip install 'strands-agents[a2a]'
```

엔드포인트 보안

`allowed_endpoints` / `allowedEndpoints`는 필수이며 네트워크 연결이 이루어지기 전에 검사되지만, 에이전트 카드를 가져오는 요청만 제한합니다. `send_message`는 해당 카드에 있는 `url`로 전달되는데, 이 URL은 다른 호스트를 가리킬 수 있으며 HTTP 리디렉션도 검사하지 않습니다. 외부로 나가는 트래픽(egress)을 완전히 통제하려면 네트워크 계층에서 적용하세요.

**예제:**
```python
import httpx
from a2a.client import ClientConfig
from strands import Agent
from strands.vended_tools import make_a2a_client

a2a_client = make_a2a_client(
    allowed_endpoints=[
        "https://agent.example.com",
        ("https://researcher.example.com", ClientConfig(
            httpx_client=httpx.AsyncClient(
                headers={"Authorization": "Bearer your-token"},
                timeout=60.0,
            ),
        )),
    ],
)
agent = Agent(tools=[a2a_client])
agent("What has the research agent found recently?")
```
전체 API 레퍼런스: [TypeScript](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/a2a-client/README.md)

## 관련 페이지

- [도구 연결 및 호출](../using-tools.md) (공유 태그 1개)
- [Bash / shell](shell.md) (공유 태그 1개)
- [커뮤니티 도구 패키지](../community-tools-package.md) (공유 태그 1개)
- [사용자 지정 도구 만들기](../custom-tools.md) (공유 태그 1개)
- [Edit](edit.md) (공유 태그 1개)
- [File editor](file-editor.md) (공유 태그 1개)
- [Graph](graph.md) (공유 태그 1개)
- [Handoff to User](handoff-to-user.md) (공유 태그 1개)
- [HTTP request](http-request.md) (공유 태그 1개)
- [MCP Router](mcp-router.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_tools/a2a_client/a2a_client.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/a2a_client/a2a_client.py)
