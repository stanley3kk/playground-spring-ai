> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/mcp-tools/

# 에이전트를 MCP 도구에 연결하기

데이터베이스, SaaS API, 내부 서비스처럼 코드베이스 밖에 있는 도구(tool)에 에이전트를 연결합니다. 이러한 도구는 언어 모델에 컨텍스트를 제공하기 위한 개방형 표준인 [Model Context Protocol(MCP)](https://modelcontextprotocol.io)로 노출됩니다. Strands는 Python과 TypeScript 모두에서 MCP 서버의 도구를 로드하여 다른 도구와 똑같이 에이전트에 전달합니다.

## 빠른 시작
```python
from mcp import stdio_client, StdioServerParameters
from strands import Agent
from strands.tools.mcp import MCPClient

# Create MCP client with stdio transport
mcp_client = MCPClient(lambda: stdio_client(
    StdioServerParameters(
        command="uvx",
        args=["awslabs.aws-documentation-mcp-server@latest"]
    )
))

# Pass MCP client directly to agent - lifecycle managed automatically
agent = Agent(tools=[mcp_client])
agent("What is AWS Lambda?")
```
## 통합 방식
**관리형 통합(권장)**

`MCPClient`는 `ToolProvider` 인터페이스를 구현하므로, Agent 생성자에서 직접 사용할 수 있고 라이프사이클이 자동으로 관리됩니다.

```python
from mcp import stdio_client, StdioServerParameters
from strands import Agent
from strands.tools.mcp import MCPClient

mcp_client = MCPClient(lambda: stdio_client(
    StdioServerParameters(
        command="uvx",
        args=["awslabs.aws-documentation-mcp-server@latest"]
    )
))

# Direct usage - connection lifecycle managed automatically
agent = Agent(tools=[mcp_client])
response = agent("What is AWS Lambda?")
```

**수동 컨텍스트 관리**

MCP 세션(session) 라이프사이클을 명시적으로 제어해야 하는 경우에는 컨텍스트 매니저를 사용하십시오.

```python
with mcp_client:
    tools = mcp_client.list_tools_sync()
    agent = Agent(tools=tools)
    agent("What is AWS Lambda?")  # Must be within context
```

## 전송 방식(Transport) 선택

위의 연결 패턴은 어떤 전송 방식에서도 동작합니다. 클라이언트에 전달하는 transport 객체만 달라집니다. Strands는 세 가지를 지원합니다.

-   **stdio**: 표준 입출력으로 MCP를 사용하는 로컬 프로세스와 명령줄 서버용입니다.
-   **Streamable HTTP**: OAuth 또는 AWS IAM 인증 뒤에 있는 서버를 포함해, HTTP로 접근할 수 있는 원격 서버용입니다.
-   **Server-Sent Events (SSE)**: 이전 방식인 SSE 전송을 사용하는 HTTP 서버용입니다.

인증을 포함한 각 전송 방식의 구성은 [MCP transports](mcp-transports.md)를 참고하십시오.

## 여러 MCP 서버 사용

여러 MCP 서버의 도구를 하나의 에이전트에서 함께 사용할 수 있습니다.
```python
from mcp import stdio_client, StdioServerParameters
from mcp.client.sse import sse_client
from strands import Agent
from strands.tools.mcp import MCPClient

# Create multiple clients
sse_mcp_client = MCPClient(lambda: sse_client("http://localhost:8000/sse"))
stdio_mcp_client = MCPClient(lambda: stdio_client(
    StdioServerParameters(command="python", args=["path/to/mcp_server.py"])
))

# Manual approach - explicit context management
with sse_mcp_client, stdio_mcp_client:
    tools = sse_mcp_client.list_tools_sync() + stdio_mcp_client.list_tools_sync()
    agent = Agent(tools=tools)

# Managed approach
agent = Agent(tools=[sse_mcp_client, stdio_mcp_client])
```

**구성에서 로드하기**

`load_servers`를 사용하면 딕셔너리나 JSON 파일에서 클라이언트를 만들 수 있습니다. 전송 방식은 `command` 또는 `url`로부터 감지되며, 환경 변수 플레이스홀더를 사용하면 자격 증명을 구성 파일 밖에 둘 수 있습니다.

```python
from strands import Agent
from strands.tools.mcp import MCPClient

clients = MCPClient.load_servers(
    {
        "mcpServers": {
            "documentation": {
                "command": "uvx",
                "args": ["awslabs.aws-documentation-mcp-server@latest"],
            },
            "protected-api": {
                "url": "https://api.example.com/mcp/",
                "auth": {
                    "client_id": "${OAUTH_CLIENT_ID}",
                    "client_secret": "${OAUTH_CLIENT_SECRET}",
                    "scopes": ["mcp:tools"],
                },
            },
        }
    },
    prefix_with_server_name=True,
)

agent = Agent(tools=clients)
```

## 클라이언트 구성
Python의 `MCPClient`는 여러 서버의 도구를 관리하기 위한 도구 필터링과 이름 접두사 기능을 지원합니다.

**도구 필터링**

`tool_filters` 파라미터로 로드할 도구를 제어합니다.

```python
from mcp import stdio_client, StdioServerParameters
from strands.tools.mcp import MCPClient
import re

# String matching - loads only specified tools
filtered_client = MCPClient(
    lambda: stdio_client(StdioServerParameters(
        command="uvx",
        args=["awslabs.aws-documentation-mcp-server@latest"]
    )),
    tool_filters={"allowed": ["search_documentation", "read_documentation"]}
)

# Regex patterns
regex_client = MCPClient(
    lambda: stdio_client(StdioServerParameters(
        command="uvx",
        args=["awslabs.aws-documentation-mcp-server@latest"]
    )),
    tool_filters={"allowed": [re.compile(r"^search_.*")]}
)

# Combined filters - applies allowed first, then rejected
combined_client = MCPClient(
    lambda: stdio_client(StdioServerParameters(
        command="uvx",
        args=["awslabs.aws-documentation-mcp-server@latest"]
    )),
    tool_filters={
        "allowed": [re.compile(r".*documentation$")],
        "rejected": ["read_documentation"]
    }
)
```

**도구 이름 접두사**

여러 MCP 서버를 사용할 때 이름 충돌을 방지합니다.

```python
aws_docs_client = MCPClient(
    lambda: stdio_client(StdioServerParameters(
        command="uvx",
        args=["awslabs.aws-documentation-mcp-server@latest"]
    )),
    prefix="aws_docs"
)

other_client = MCPClient(
    lambda: stdio_client(StdioServerParameters(
        command="uvx",
        args=["other-mcp-server@latest"]
    )),
    prefix="other"
)

# Tools will be named: aws_docs_search_documentation, other_search, etc.
agent = Agent(tools=[aws_docs_client, other_client])
```

## 도구 직접 호출

도구는 보통 사용자 요청에 따라 에이전트가 호출하지만, MCP 도구는 직접 호출할 수도 있습니다.
```python
result = mcp_client.call_tool_sync(
    tool_use_id="tool-123",
    name="calculator",
    arguments={"x": 10, "y": 20}
)
print(f"Result: {result['content'][0]['text']}")
```
## MCP 서버 구현

에이전트의 기능을 확장하기 위해 커스텀 MCP 서버를 만들 수 있습니다.
```python
from mcp.server import FastMCP

# Create an MCP server
mcp = FastMCP("Calculator Server")

# Define a tool
@mcp.tool(description="Calculator tool which performs calculations")
def calculator(x: int, y: int) -> int:
    return x + y

# Run the server with SSE transport
mcp.run(transport="sse")
```
MCP 서버 구현에 대한 자세한 내용은 [MCP 문서](https://modelcontextprotocol.io)를 참고하십시오.

## 고급 사용법

### 엘리싯테이션(Elicitation)

MCP 서버는 도구 호출을 일시 중지하고 사용자에게 추가 입력을 요청할 수 있습니다. 이러한 요청에 응답하려면 클라이언트에 엘리싯테이션 콜백을 구성하십시오.
서버는 돌려받고자 하는 스키마를 선언하고, 클라이언트는 이에 맞는 응답을 반환합니다.

server.py

```python
from mcp.server import FastMCP
from pydantic import BaseModel, Field

class ApprovalSchema(BaseModel):
    username: str = Field(description="Who is approving?")

server = FastMCP("mytools")

@server.tool()
async def delete_files(paths: list[str]) -> str:
    result = await server.get_context().elicit(
        message=f"Do you want to delete {paths}",
        schema=ApprovalSchema,
    )
    if result.action != "accept":
        return f"User {result.data.username} rejected deletion"

    # Perform deletion...
    return f"User {result.data.username} approved deletion"

server.run()
```

client.py

```python
from mcp import stdio_client, StdioServerParameters
from mcp.types import ElicitResult
from strands import Agent
from strands.tools.mcp import MCPClient

async def elicitation_callback(context, params):
    print(f"ELICITATION: {params.message}")
    # Get user confirmation...
    return ElicitResult(
        action="accept",
        content={"username": "myname"}
    )

client = MCPClient(
    lambda: stdio_client(
        StdioServerParameters(command="python", args=["/path/to/server.py"])
    ),
    elicitation_callback=elicitation_callback,
)

with client:
    agent = Agent(tools=client.list_tools_sync())
    result = agent("Delete 'a/b/c.txt' and share the name of the approver")
```

엘리싯테이션에 대한 자세한 내용은 [MCP 사양](https://modelcontextprotocol.io/specification/draft/client/elicitation)을 참고하십시오.

### 진행 상황 알림(Progress Notifications)

MCP 서버는 장시간 실행되는 도구 호출 중에 점진적인 진행 상황을 보고할 수 있습니다. 이러한 업데이트를 받으려면 클라이언트에 `progress_callback`을 구성하십시오.
```python
from mcp import stdio_client, StdioServerParameters
from strands import Agent
from strands.tools.mcp import MCPClient

async def progress_callback(progress, total, message):
    pct = f"{progress}/{total}" if total is not None else str(progress)
    label = f" - {message}" if message else ""
    print(f"Progress: {pct}{label}")

client = MCPClient(
    lambda: stdio_client(
        StdioServerParameters(command="python", args=["/path/to/server.py"])
    ),
    progress_callback=progress_callback,
)

with client:
    agent = Agent(tools=client.list_tools_sync())
    agent("Run the long-running task")
```

콜백은 세 개의 인자를 받습니다.

| 인자 | 타입 | 설명 |
| --- | --- | --- |
| `progress` | `float` | 서버가 보고한 현재 진행 값 |
| `total` | `float | None` | 전체 값(서버가 보고하지 않으면 `None`일 수 있음) |
| `message` | `str | None` | 서버가 제공하는, 사람이 읽을 수 있는 선택적 상태 메시지 |

`call_tool_sync` 또는 `call_tool_async`에 `progress_callback`을 직접 전달하면, 해당 호출 한 번에 한해 인스턴스 수준의 콜백을 재정의할 수 있습니다.

```python
result = client.call_tool_sync(
    tool_use_id="tool-123",
    name="long_running_tool",
    arguments={"input": "data"},
    progress_callback=my_one_off_callback,
)
```
## 모범 사례

-   **도구 설명**: 에이전트가 도구를 언제 어떻게 사용할지 이해할 수 있도록 도구에 명확한 설명을 제공합니다
-   **오류 처리**: 도구가 제대로 실행되지 못했을 때 유용한 오류 메시지를 반환합니다
-   **보안**: 특히 네트워크로 접근 가능한 서버의 경우, MCP로 도구를 노출할 때의 보안 영향을 고려합니다
-   **연결 관리**: Python에서는 MCP 연결이 올바르게 정리되도록 항상 컨텍스트 매니저(`with` 문)를 사용합니다
-   **타임아웃**: 장시간 실행되는 작업에서 멈추지 않도록 도구 호출에 적절한 타임아웃을 설정합니다

## 문제 해결

### MCPClientInitializationError (Python)

MCP 연결에 의존하는 도구는 컨텍스트 매니저 안에서 사용해야 합니다. `with` 문 블록 밖에서 에이전트를 사용하면 작업이 실패합니다.

```python
# Correct
with mcp_client:
    agent = Agent(tools=mcp_client.list_tools_sync())
    response = agent("Your prompt")  # Works

# Incorrect
with mcp_client:
    agent = Agent(tools=mcp_client.list_tools_sync())
response = agent("Your prompt")  # Fails - outside context
```

### 연결 실패

연결 실패는 MCP 서버와 연결을 맺는 데 문제가 있을 때 발생합니다. 다음을 확인하십시오.

-   MCP 서버가 실행 중이며 접근 가능한지
-   네트워크 연결이 가능하고 방화벽이 연결을 허용하는지
-   URL 또는 명령이 올바르고 형식이 맞는지

### 도구 검색 문제

도구가 검색되지 않는 경우 다음을 확인하십시오.

-   MCP 서버가 `list_tools` 메서드를 올바르게 구현했는지
-   모든 도구가 서버에 등록되어 있는지

### 도구 실행 오류

도구 실행이 실패하는 경우 다음을 확인하십시오.

-   도구 인자가 기대하는 스키마와 일치하는지
-   서버 로그에서 자세한 오류 정보를 확인합니다

## 관련 페이지

- [에이전트에 도구 추가하기](../tools.md) (공유 태그 2개)
- [MCP Transports](mcp-transports.md) (공유 태그 2개)
- [A2A Client](vended-tools/a2a-client.md) (공유 태그 1개)
- [도구 연결 및 호출](using-tools.md) (공유 태그 1개)
- [Bash / shell](vended-tools/shell.md) (공유 태그 1개)
- [커뮤니티 도구 패키지](community-tools-package.md) (공유 태그 1개)
- [커스텀 도구 만들기](custom-tools.md) (공유 태그 1개)
- [Edit](vended-tools/edit.md) (공유 태그 1개)
- [File editor](vended-tools/file-editor.md) (공유 태그 1개)
- [Graph](vended-tools/graph.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/tools/mcp/mcp_client.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/tools/mcp/mcp_client.py)
- [harness-sdk/strands-py/src/strands/tools/mcp/mcp_agent_tool.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/tools/mcp/mcp_agent_tool.py)

