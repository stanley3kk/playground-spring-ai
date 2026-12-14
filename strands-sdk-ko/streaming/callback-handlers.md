> 원문: https://strandsagents.com/docs/user-guide/sdk/streaming/callback-handlers/

# 콜백 핸들러(Callback Handlers)

TypeScript에서는 지원되지 않음

TypeScript는 콜백 핸들러를 지원하지 않습니다. TypeScript에서 실시간 이벤트를 처리하려면 `agent.stream()`과 함께 [비동기 이터레이터 패턴](async-iterators.md)을 사용하거나, 라이프사이클 이벤트 처리를 위해 [훅(Hooks)](../agents/hooks.md)을 참고하세요.

Python에서는 콜백 함수로 에이전트 이벤트가 발생하는 즉시 동기적으로 가로채고 처리할 수 있습니다. 콜백 핸들러는 실시간 모니터링, 커스텀 출력 포맷팅, 외부 시스템과의 통합에 활용됩니다.

텍스트, 도구 사용, 라이프사이클, 추론(reasoning) 이벤트를 포함해 스트림이 내보낼 수 있는 모든 이벤트는 [스트림 이벤트 타입](events.md#event-types) 레퍼런스를 참고하세요.

> **참고:** 비동기 애플리케이션에서는 [비동기 이터레이터](async-iterators.md)를 대신 사용하는 것을 고려하세요.

## 기본 사용법

콜백 핸들러를 사용하는 가장 간단한 방법은 에이전트에 콜백 함수를 전달하는 것입니다.

```python
from strands import Agent
from strands.vended_tools import notebook

def custom_callback_handler(**kwargs):
    # Process stream data
    if "data" in kwargs:
        print(f"MODEL OUTPUT: {kwargs['data']}")
    elif "current_tool_use" in kwargs and kwargs["current_tool_use"].get("name"):
        print(f"\nUSING TOOL: {kwargs['current_tool_use']['name']}")

# Create an agent with custom callback handler
agent = Agent(
    tools=[notebook],
    callback_handler=custom_callback_handler
)

agent('Create a notebook named "ideas" and add three project ideas.')
```

## 기본 콜백 핸들러

Strands Agents는 콘솔에 출력을 포맷하여 보여 주는 기본 콜백 핸들러를 제공합니다.

```python
from strands import Agent
from strands.handlers.callback_handler import PrintingCallbackHandler

# The default callback handler prints text and shows tool usage
agent = Agent(callback_handler=PrintingCallbackHandler())
```

모든 출력을 끄려면 콜백 핸들러로 `None`을 지정합니다.

```python
from strands import Agent

# No output will be displayed
agent = Agent(callback_handler=None)
```

## 커스텀 콜백 핸들러

커스텀 콜백 핸들러를 사용하면 에이전트에서 스트리밍되는 내용을 세밀하게 제어할 수 있습니다.

### 예제 - 스트림 시퀀스의 모든 이벤트 출력

커스텀 콜백 핸들러는 에이전트 루프(agent loop)의 이벤트 시퀀스를 디버깅하는 데 유용합니다.

```python
from strands import Agent
from strands.vended_tools import notebook

def debugger_callback_handler(**kwargs):
    # Print the values in kwargs so that we can see everything
    print(kwargs)

agent = Agent(
    tools=[notebook],
    callback_handler=debugger_callback_handler
)

agent('Create a notebook named "ideas" and add three project ideas.')
```

이 핸들러는 전체 이벤트 상세 정보를 포함해 콜백 핸들러에 대한 모든 호출을 출력합니다.

### 예제 - 메시지 단위로 출력 버퍼링

이 핸들러는 텍스트를 버퍼링했다가 완전한 메시지가 생성되었을 때만 보여 줍니다. 다듬어진 완전한 응답을 표시하는 채팅 인터페이스에 적합합니다.

```python
import json
from strands import Agent
from strands.vended_tools import notebook

def message_buffer_handler(**kwargs):
    # When a new message is created from the assistant, print its content
    if "message" in kwargs and kwargs["message"].get("role") == "assistant":
        print(json.dumps(kwargs["message"], indent=2))

# Usage with an agent
agent = Agent(
    tools=[notebook],
    callback_handler=message_buffer_handler
)

agent('Add two AWS Lambda project ideas to the "ideas" notebook.')
```

`message` 이벤트는 완전한 메시지가 생성될 때 발생하므로, 이 핸들러는 점진적으로 스트리밍되는 텍스트를 버퍼링하여 부분 조각이 아닌 전체 메시지를 표시합니다. 대화형 인터페이스나 응답이 완결된 단위로 읽히는 편이 나은 곳에 사용하세요.

### 예제 - 이벤트 루프 라이프사이클 추적

이 핸들러는 각 라이프사이클 이벤트가 도착할 때마다 출력하므로, 에이전트가 루프를 진행하는 순서를 확인할 수 있습니다.

```python
from strands import Agent
from strands.vended_tools import notebook

def event_loop_tracker(**kwargs):
    # Track event loop lifecycle
    if kwargs.get("init_event_loop", False):
        print("Event loop initialized")
    elif kwargs.get("start_event_loop", False):
        print("Event loop cycle starting")
    elif "message" in kwargs:
        print(f"New message created: {kwargs['message']['role']}")
    elif "result" in kwargs:
        print("Agent completed with result")
    elif kwargs.get("force_stop", False):
        print(f"Event loop force-stopped: {kwargs.get('force_stop_reason', 'unknown reason')}")

    # Track tool usage
    if "current_tool_use" in kwargs and kwargs["current_tool_use"].get("name"):
        tool_name = kwargs["current_tool_use"]["name"]
        print(f"Using tool: {tool_name}")

    # Show the first 20 characters of each text chunk to keep output readable
    if "data" in kwargs:
        data_snippet = kwargs["data"][:20] + ("..." if len(kwargs["data"]) > 20 else "")
        print(f"Text: {data_snippet}")

# Create agent with event loop tracker
agent = Agent(
    tools=[notebook],
    callback_handler=event_loop_tracker
)

# This will show the full event lifecycle in the console
agent('Read the "ideas" notebook and summarize it.')
```

출력에는 다음과 같은 이벤트 순서가 나타납니다.

1.  먼저 이벤트 루프가 초기화됩니다(`init_event_loop`).
2.  이어서 사이클이 시작됩니다(`start_event_loop`).
3.  실행 중에 새 사이클이 여러 번 시작될 수 있습니다(`start_event_loop`).
4.  사이클 동안 텍스트 생성 및 도구 사용 이벤트가 발생합니다.
5.  마지막으로 에이전트가 `result` 이벤트와 함께 완료되거나 강제 중지될 수 있습니다.

## 모범 사례

콜백 핸들러를 구현할 때는 다음을 지키세요.

1.  **빠르게 유지하세요**: 콜백 핸들러는 에이전트 실행의 크리티컬 패스(critical path)에서 실행됩니다.
2.  **모든 이벤트 타입을 처리하세요**: 다양한 이벤트 타입이 올 수 있음에 대비하세요.
3.  **오류를 우아하게 처리하세요**: 핸들러 내부에서 예외를 처리하세요.
4.  **상태 관리**: 누적된 상태는 `request_state`에 저장하세요.

## 관련 페이지

- [스트리밍을 위한 비동기 이터레이터](async-iterators.md) (공유 태그 1개)
- [스트림 이벤트 타입](events.md) (공유 태그 1개)
- [응답 스트리밍](../streaming.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/handlers/callback_handler.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/handlers/callback_handler.py)
