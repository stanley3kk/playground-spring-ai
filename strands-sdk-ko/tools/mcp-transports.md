> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/mcp-transports/

# MCP 전송 방식(Transports)

전송(transport)은 에이전트와 MCP 서버 사이에서 메시지를 전달합니다. 어떤 전송을 사용할지는 서버가 실행되는 위치에 따라 달라집니다. 표준 I/O로 접근하는 로컬 프로세스인지, HTTP로 접근하는 원격 서버인지에 따라 선택합니다. 이 페이지에서는 Strands가 지원하는 각 전송과 그 설정 방법, 그리고 HTTP 서버의 인증을 다룹니다.

에이전트를 서버에 연결하여 서버의 도구(tool)를 사용하는 방법은 [에이전트를 MCP 도구에 연결하기](mcp-tools.md)를 참고하십시오. 연결 패턴은 모든 전송에서 동일하며, 클라이언트가 서버를 가리키는 방식만 달라집니다.

## 표준 I/O (stdio)

stdin과 stdout으로 MCP를 사용하는 명령줄 도구와 로컬 프로세스용입니다.
```python
from mcp import stdio_client, StdioServerParameters
from strands import Agent
from strands.tools.mcp import MCPClient

# For macOS/Linux:
stdio_mcp_client = MCPClient(lambda: stdio_client(
    StdioServerParameters(
        command="uvx",
        args=["awslabs.aws-documentation-mcp-server@latest"]
    )
))

# For Windows:
stdio_mcp_client = MCPClient(lambda: stdio_client(
    StdioServerParameters(
        command="uvx",
        args=[
            "--from",
            "awslabs.aws-documentation-mcp-server@latest",
            "awslabs.aws-documentation-mcp-server.exe"
        ]
    )
))

with stdio_mcp_client:
    tools = stdio_mcp_client.list_tools_sync()
    agent = Agent(tools=tools)
    response = agent("What is AWS Lambda?")
```
## Streamable HTTP

Streamable HTTP 전송을 사용하는 HTTP 기반 MCP 서버용입니다.
서버 `url`을 전달하면 `MCPClient`가 설치된 `mcp` 패키지로 전송을 구성합니다.

```python
from strands import Agent
from strands.tools.mcp import MCPClient

streamable_http_mcp_client = MCPClient(url="http://localhost:8000/mcp")

with streamable_http_mcp_client:
    tools = streamable_http_mcp_client.list_tools_sync()
    agent = Agent(tools=tools)
```

인증 또는 기타 요청 헤더를 보내려면 `headers`를 전달합니다.

```python
import os
from strands.tools.mcp import MCPClient

github_mcp_client = MCPClient(
    url="https://api.githubcopilot.com/mcp/",
    headers={"Authorization": f"Bearer {os.getenv('MCP_PAT')}"},
)
```

전송을 직접 구성하려면 stdio 예제처럼 전송을 여는 콜백을 대신 전달합니다. Streamable HTTP의 경우 `mcp.client.streamable_http`의 `streamable_http_client`가 이에 해당합니다.

#### OAuth 인증

OAuth로 보호되는 서버에서는 서버 `url`을 `auth` 자격 증명과 함께 직접 전달합니다. `MCPClient`는 내부적으로 Streamable HTTP 전송을 구성하고 OAuth client\_credentials grant로 인증합니다. 이는 브라우저 흐름을 완료할 사용자가 없는 머신 간(machine-to-machine) 배포에 적합합니다.

```python
import os
from strands.tools.mcp import MCPClient

oauth_mcp_client = MCPClient(
    url="https://api.example.com/mcp/",
    auth={
        "client_id": os.environ["OAUTH_CLIENT_ID"],
        "client_secret": os.environ["OAUTH_CLIENT_SECRET"],
        "scopes": ["mcp:tools"],  # optional
    },
)
```

`scopes`는 공백으로 연결되며 참고용일 뿐입니다. 서버가 자체 스코프를 알려주는 경우(`WWW-Authenticate` 헤더 또는 protected-resource, authorization-server 메타데이터를 통해) 이 값은 무시되고 서버의 스코프가 대신 사용됩니다. 토큰 획득과 갱신은 자동으로 이루어집니다. 서버가 커스텀 헤더도 요구한다면 `headers`를 `auth`와 함께 사용하십시오.

대화형 authorization\_code grant 같은 고급 흐름에서는 `auth` 대신 `httpx.Auth` 구현체를 `auth_provider`로 전달합니다. `mcp` 패키지의 `OAuthClientProvider`가 그러한 구현체 중 하나입니다.

```python
from mcp.client.auth import OAuthClientProvider

oauth_mcp_client = MCPClient(
    url="https://api.example.com/mcp/",
    auth_provider=OAuthClientProvider(...),
)
```

`auth`와 `auth_provider`는 서로 배타적이며 둘 다 `url`이 필요하고, OAuth는 Streamable HTTP에서만 지원됩니다. 동일한 `auth` 자격 증명을 [`load_servers`](mcp-tools.md#using-multiple-mcp-servers) 설정의 서버 항목에도 지정할 수 있으며, 여기서는 `${VAR}` 보간(interpolation)을 사용하여 비밀 값을 환경 변수에 둘 수 있습니다.

```json
{
  "mcpServers": {
    "protected-server": {
      "url": "https://api.example.com/mcp/",
      "auth": {
        "client_id": "${OAUTH_CLIENT_ID}",
        "client_secret": "${OAUTH_CLIENT_SECRET}"
      }
    }
  }
}
```

#### AWS IAM

IAM 자격 증명으로 SigV4 인증을 사용하는 AWS 상의 MCP 서버에는 [`mcp-proxy-for-aws`](https://pypi.org/project/mcp-proxy-for-aws/) 패키지가 AWS 자격 증명 관리와 요청 서명을 처리합니다. 배경 설명은 [상세 가이드](https://dev.to/aws/no-oauth-required-an-mcp-client-for-aws-iam-k1o)를 참고하십시오.

먼저 패키지를 설치합니다.

```bash
pip install mcp-proxy-for-aws
```

그런 다음 다른 전송과 동일하게 사용합니다.

```python
from mcp_proxy_for_aws.client import aws_iam_streamablehttp_client
from strands.tools.mcp import MCPClient

mcp_client = MCPClient(lambda: aws_iam_streamablehttp_client(
    endpoint="https://your-service.us-east-1.amazonaws.com/mcp",
    aws_region="us-east-1",
    aws_service="bedrock-agentcore"
))
```
## Server-Sent Events (SSE)

이전 방식인 Server-Sent Events 전송을 사용하는 HTTP 기반 MCP 서버용입니다.
```python
from mcp.client.sse import sse_client
from strands import Agent
from strands.tools.mcp import MCPClient

sse_mcp_client = MCPClient(lambda: sse_client("http://localhost:8000/sse"))

with sse_mcp_client:
    tools = sse_mcp_client.list_tools_sync()
    agent = Agent(tools=tools)
```
## 관련 페이지

- [Add tools to your agent](../tools.md) (공유 태그 2개)
- [Connect your agent to MCP tools](mcp-tools.md) (공유 태그 2개)
- [A2A Client](vended-tools/a2a-client.md) (공유 태그 1개)
- [Attach and invoke tools](using-tools.md) (공유 태그 1개)
- [Bash / shell](vended-tools/shell.md) (공유 태그 1개)
- [Community tools package](community-tools-package.md) (공유 태그 1개)
- [Create custom tools](custom-tools.md) (공유 태그 1개)
- [Edit](vended-tools/edit.md) (공유 태그 1개)
- [File editor](vended-tools/file-editor.md) (공유 태그 1개)
- [Graph](vended-tools/graph.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/tools/mcp/mcp_client.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/tools/mcp/mcp_client.py)

