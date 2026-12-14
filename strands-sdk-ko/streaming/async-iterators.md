> 원문: https://strandsagents.com/docs/user-guide/sdk/streaming/async-iterators/

# 비동기 이터레이터 스트리밍

에이전트 이벤트를 발생하는 즉시 스트리밍하고 각 이벤트를 직접 작성한 비동기 코드로 처리합니다. 비동기 이터레이터(async iterator)는 FastAPI, aiohttp, Express처럼 실행 흐름을 직접 제어하는 비동기 프레임워크를 위한 스트리밍 인터페이스입니다.

텍스트, 도구 사용, 라이프사이클, 추론(reasoning) 이벤트를 포함해 스트림이 내보낼 수 있는 모든 이벤트는 [스트림 이벤트 타입](events.md#event-types) 레퍼런스를 참고하세요.

## 기본 사용법
Python은 비동기 스트리밍을 위해 [`stream_async`](https://strandsagents.com/docs/api/python/strands.agent.agent#Agent.stream_async)를 사용하며, 이는 [`invoke_async`](https://strandsagents.com/docs/api/python/strands.agent.agent#Agent.invoke_async) 메서드에 대응하는 스트리밍 메서드입니다. FastAPI, aiohttp, Django Channels 같은 프레임워크에 이상적입니다.

> **참고**: Python은 [콜백 핸들러](callback-handlers.md)를 통한 동기 이벤트 처리도 지원합니다.

```python
import asyncio
from strands import Agent
from strands.vended_tools import notebook

# Initialize our agent without a callback handler
agent = Agent(
    tools=[notebook],
    callback_handler=None
)

# Async function that iterates over streamed agent events
async def process_streaming_response():
    agent_stream = agent.stream_async(
        'Create a notebook named "ideas" and add three project ideas.'
    )
    async for event in agent_stream:
        print(event)

# Run the agent
asyncio.run(process_streaming_response())
```

## 서버 예제

웹 프레임워크와 스트리밍을 통합하여 스트리밍 엔드포인트를 만드는 방법은 다음과 같습니다.
**▶ Python - FastAPI**
```python
from fastapi import FastAPI, HTTPException
from fastapi.responses import StreamingResponse
from pydantic import BaseModel
from strands import Agent
from strands.vended_tools import notebook, http_request

app = FastAPI()

class PromptRequest(BaseModel):
    prompt: str

@app.post("/stream")
async def stream_response(request: PromptRequest):
    async def generate():
        agent = Agent(
            tools=[notebook, http_request],
            callback_handler=None
        )

        try:
            async for event in agent.stream_async(request.prompt):
                if "data" in event:
                    # Only stream text chunks to the client
                    yield event["data"]
        except Exception as e:
            yield f"Error: {str(e)}"

    return StreamingResponse(
        generate(),
        media_type="text/plain"
    )
```

### 에이전트 루프(Agentic Loop)

이 프로세서는 각 라이프사이클 이벤트를 도착하는 대로 출력하므로, 에이전트가 루프를 거치는 순서를 확인할 수 있습니다.
```python
from strands import Agent
from strands.vended_tools import notebook

# Create agent with event loop tracker
agent = Agent(
    tools=[notebook],
    callback_handler=None
)

# Print the full event lifecycle to the console
async for event in agent.stream_async(
    'Create a notebook named "ideas" and add three project ideas.'
):
    # Track event loop lifecycle
    if event.get("init_event_loop", False):
        print("Event loop initialized")
    elif event.get("start_event_loop", False):
        print("Event loop cycle starting")
    elif "message" in event:
        print(f"New message created: {event['message']['role']}")
    elif "result" in event:
        print("Agent completed with result")
    elif event.get("force_stop", False):
        print(f"Event loop force-stopped: {event.get('force_stop_reason', 'unknown reason')}")

    # Track tool usage
    if "current_tool_use" in event and event["current_tool_use"].get("name"):
        tool_name = event["current_tool_use"]["name"]
        print(f"Using tool: {tool_name}")

    # Show the first 20 characters of each text chunk to keep output readable
    if "data" in event:
        data_snippet = event["data"][:20] + ("..." if len(event["data"]) > 20 else "")
        print(f"Text: {data_snippet}")
```

출력에는 다음과 같은 이벤트 순서가 나타납니다.

1.  먼저 이벤트 루프가 초기화됩니다(`init_event_loop`)
2.  그다음 사이클이 시작됩니다(`start_event_loop`)
3.  실행 중에 새 사이클이 여러 번 시작될 수 있습니다(`start_event_loop`)
4.  사이클 동안 텍스트 생성 및 도구 사용 이벤트가 발생합니다
5.  마지막으로 에이전트가 `result` 이벤트와 함께 완료되거나 강제 중지(`force_stop`)될 수 있습니다

## 서브 에이전트에서 스트리밍

이 예제는 [도구로서의 에이전트](../multi-agent/agents-as-tools.md)와 [도구 스트리밍](../tools/custom-tools.md#tool-streaming)을 결합하여 서브 에이전트의 이벤트를 스트리밍합니다.
```python
from typing import AsyncIterator
from dataclasses import dataclass
from strands import Agent, tool
from strands.vended_tools import notebook

@dataclass
class SubAgentResult:
    agent: Agent
    event: dict

@tool
async def notes_agent(query: str) -> AsyncIterator:
    """Organize notes using the notebook tool."""
    agent = Agent(
        name="Notes Expert",
        system_prompt="Organize the user's information with the notebook tool.",
        callback_handler=None,
        tools=[notebook]
    )

    result = None
    async for event in agent.stream_async(query):
        yield SubAgentResult(agent=agent, event=event)
        if "result" in event:
            result = event["result"]

    yield str(result)

def process_sub_agent_events(event):
    """Shared processor for sub-agent streaming events"""
    tool_stream = event.get("tool_stream_event", {}).get("data")

    if isinstance(tool_stream, SubAgentResult):
        current_tool = tool_stream.event.get("current_tool_use", {})
        tool_name = current_tool.get("name")

        if tool_name:
            print(f"Agent '{tool_stream.agent.name}' using tool '{tool_name}'")

    # Also show regular text output
    if "data" in event:
        print(event["data"], end="")

# Using with async iterators
orchestrator_async_iterator = Agent(
    system_prompt="Route note-taking requests to the notes_agent tool.",
    callback_handler=None,
    tools=[notes_agent]
)

# With async-iterator
async for event in orchestrator_async_iterator.stream_async(
    'Create a notebook named "ideas" and add three project ideas.'
):
    process_sub_agent_events(event)

# With callback handler
def handle_events(**kwargs):
    process_sub_agent_events(kwargs)

orchestrator_callback = Agent(
    system_prompt="Route note-taking requests to the notes_agent tool.",
    callback_handler=handle_events,
    tools=[notes_agent]
)

orchestrator_callback('Add two more ideas to the "ideas" notebook.')
```
## 관련 페이지

- [콜백 핸들러](callback-handlers.md) (공유 태그 1개)
- [스트림 이벤트 타입](events.md) (공유 태그 1개)
- [응답 스트리밍](../streaming.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/agent/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/agent/agent.py)
- [harness-sdk/strands-py/src/strands/event_loop/streaming.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/event_loop/streaming.py)

