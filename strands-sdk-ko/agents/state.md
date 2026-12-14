> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/state/

# 상태(State)

Strands 에이전트는 상태를 세 가지 형태로 유지하며, 각각 수명과 역할이 다릅니다.

1.  **대화 기록(Conversation history):** 사용자와 에이전트 사이에 오간 메시지의 시퀀스입니다.
2.  **에이전트 상태(Agent state):** 대화 컨텍스트 밖에 존재하며 여러 요청에 걸쳐 유지되는 키-값 데이터입니다.
3.  **호출 상태(Invocation state):** 단일 호출 동안에만 유지되는 컨텍스트 데이터입니다.

어떤 것을 사용할지 알면, 원하지 않는 데이터가 모델의 프롬프트로 새어 나가지 않게 하면서도 멀티 턴 상호작용 전반에서 컨텍스트를 유지할 수 있습니다.

## 대화 기록(Conversation History)

대화 기록은 Strands 에이전트에서 가장 기본적인 컨텍스트 형태입니다. 에이전트에서 직접 읽을 수 있습니다.
```python
from strands import Agent

# Create an agent
agent = Agent()

# Send a message and get a response
agent("Hello!")

# Access the conversation history
print(agent.messages)  # Shows all messages exchanged so far
```
`agent.messages`에는 도구(tool) 호출과 도구 결과를 포함한 모든 사용자 및 어시스턴트 메시지가 들어 있습니다. 대화에서 무슨 일이 있었는지 확인하는 가장 기본적인 방법입니다.

기존 대화를 이어가거나 컨텍스트를 미리 채우려면 기존 메시지로 에이전트를 초기화합니다.
```python
from strands import Agent

# Create an agent with initial messages
agent = Agent(messages=[
    {"role": "user", "content": [{"text": "Hello, my name is Strands!"}]},
    {"role": "assistant", "content": [{"text": "Hi there! How can I help you today?"}]}
])

# Continue the conversation
agent("What's my name?")
```
Strands는 대화 기록을 대신 관리해 줍니다. 구체적으로 다음을 수행합니다.

-   에이전트 호출 사이에 대화 기록을 유지합니다.
-   추론할 때마다 대화 기록을 모델에 전달합니다.
-   도구 실행 시 컨텍스트로 대화 기록을 제공합니다.
-   모델의 컨텍스트 윈도우(context window) 안에 들어오도록 대화 기록을 잘라냅니다.

### 직접 도구 호출(Direct Tool Calling)

직접 도구 호출은 (기본적으로) 대화 기록에 기록됩니다.
```python
from strands import Agent
from strands.vended_tools import notebook

agent = Agent(tools=[notebook])

# Direct tool call with recording (default behavior)
agent.tool.notebook(mode="create", name="ideas", new_str="# Project ideas")

# Direct tool call without recording
agent.tool.notebook(mode="list", record_direct_tool_call=False)

print(agent.messages)
```

첫 번째 `agent.tool.notebook()` 호출은 대화 기록에 남습니다. 두 번째 호출은 `record_direct_tool_call=False`를 전달했으므로 남지 않습니다.
### 대화 매니저(Conversation Manager)

대화 매니저는 대화 기록이 모델의 컨텍스트 윈도우 안에 머물도록 관리합니다. 기본값인 [`SlidingWindowConversationManager`](https://strandsagents.com/docs/api/python/strands.agent.conversation_manager.sliding_window_conversation_manager#SlidingWindowConversationManager)는 최근 메시지를 유지하고, 윈도우가 가득 차면 오래된 메시지를 삭제합니다.
```python
from strands import Agent
from strands.agent.conversation_manager import SlidingWindowConversationManager

# Create a conversation manager with custom window size
# By default, SlidingWindowConversationManager is used even if not specified
conversation_manager = SlidingWindowConversationManager(
    window_size=10,  # Maximum number of message pairs to keep
)

# Use the conversation manager with your agent
agent = Agent(conversation_manager=conversation_manager)
```
슬라이딩 윈도우 대화 매니저는 다음과 같이 동작합니다.

-   가장 최근의 N개 메시지 쌍을 유지합니다.
-   윈도우 크기를 초과하면 가장 오래된 메시지부터 제거합니다.
-   컨텍스트 윈도우 초과 예외가 발생하면 컨텍스트를 줄여서 처리합니다.
-   대화가 모델의 컨텍스트 한도를 넘지 않도록 보장합니다.

대화 매니저에 대한 자세한 내용은 [대화 관리](conversation-management.md)를 참고하세요.

## 에이전트 상태(Agent State)

에이전트 상태(앱 상태(app state)라고도 합니다)는 대화 컨텍스트 밖에 존재하는 키-값 저장소입니다. Strands는 추론 중에 이 값을 모델에 전달하지 않지만, 도구와 애플리케이션 로직은 자유롭게 읽고 수정할 수 있습니다.

### 기본 사용법
```python
from strands import Agent

# Create an agent with initial state
agent = Agent(state={"user_preferences": {"theme": "dark"}, "session_count": 0})

# Access state values
theme = agent.state.get("user_preferences")
print(theme)  # {"theme": "dark"}

# Set new state values
agent.state.set("last_action", "login")
agent.state.set("session_count", 1)

# Get entire state
all_state = agent.state.get()
print(all_state)  # All state data as a dictionary

# Delete state values
agent.state.delete("last_action")
```
### 상태 검증과 안전성

에이전트 상태는 데이터를 저장하고 복원할 수 있도록 JSON 직렬화 가능 여부를 검증합니다.
```python
from strands import Agent

agent = Agent()

# Valid JSON-serializable values
agent.state.set("string_value", "hello")
agent.state.set("number_value", 42)
agent.state.set("boolean_value", True)
agent.state.set("list_value", [1, 2, 3])
agent.state.set("dict_value", {"nested": "data"})
agent.state.set("null_value", None)

# Invalid values will raise ValueError
try:
    agent.state.set("function", lambda x: x)  # Not JSON serializable
except ValueError as e:
    print(f"Error: {e}")
```
### 도구에서 상태 사용하기

참고

도구 함수에서 `ToolContext`를 사용하려면 매개변수 이름이 반드시 `tool_context`여야 합니다. 자세한 내용은 [ToolContext 문서](../tools/custom-tools.md#toolcontext)를 참고하세요.

에이전트 상태는 도구 실행 사이에 정보를 유지할 때 특히 유용합니다.
```python
from strands import Agent, tool, ToolContext

@tool(context=True)
def track_user_action(action: str, tool_context: ToolContext):
    """Track user actions in agent state.

    Args:
        action: The action to track
    """
    # Get current action count
    action_count = tool_context.agent.state.get("action_count") or 0

    # Update state
    tool_context.agent.state.set("action_count", action_count + 1)
    tool_context.agent.state.set("last_action", action)

    return f"Action '{action}' recorded. Total actions: {action_count + 1}"

@tool(context=True)
def get_user_stats(tool_context: ToolContext):
    """Get user statistics from agent state."""
    action_count = tool_context.agent.state.get("action_count") or 0
    last_action = tool_context.agent.state.get("last_action") or "none"

    return f"Actions performed: {action_count}, Last action: {last_action}"

# Create agent with tools
agent = Agent(tools=[track_user_action, get_user_stats])

# Use tools that modify and read state
agent("Track that I logged in")
agent("Track that I viewed my profile")
print(f"Actions taken: {agent.state.get('action_count')}")
print(f"Last action: {agent.state.get('last_action')}")
```
## 호출 상태(Invocation State)

에이전트와의 각 상호작용은 호출 상태 딕셔너리를 유지합니다. 이 딕셔너리는 에이전트 루프(agent loop) 사이클 전반에 걸쳐 유지되지만 에이전트의 컨텍스트에는 포함되지 **않습니다**.
```python
from strands import Agent, tool, ToolContext

@tool(context=True)
def whoami(tool_context: ToolContext) -> str:
    """Return the user ID carried in the invocation state."""
    user_id = tool_context.invocation_state.get("user_id", "unknown")
    return f"Current user: {user_id}"

agent = Agent(tools=[whoami])

# Pass per-invocation state when invoking. Hooks and tools read and
# mutate it during the invocation.
result = agent("Who am I?", invocation_state={"request_id": "r-42", "user_id": "u-1"})
```
호출 상태(`invocation_state`)의 특징은 다음과 같습니다.

-   호출 시 전달하는 `invocation_state` 인자에서 가져오며, 생략하면 기본값은 `{}`입니다.
-   단일 호출 내에서 재귀적으로 반복되는 에이전트 루프 사이클 전반에 걸쳐 유지됩니다.
-   모든 훅(hook) 이벤트와 도구가 참조로 공유하므로, 한 곳에서 변경하면 같은 호출 안의 이후 훅과 도구에서 그 변경 내용이 보입니다.
-   결과에 노출됩니다. TypeScript는 전체 호출 상태를 `result.invocationState`로 반환하고, Python은 `request_state` 슬롯을 `result.state`로 반환합니다.
-   에이전트의 모델 컨텍스트에는 포함되지 **않습니다**.

## 세션 간 상태 유지

애플리케이션을 재시작해도 에이전트 상태와 대화 기록이 자동으로 유지되게 하려면 [세션 관리](session-management.md)를 참고하세요. 에이전트 상태를 특정 시점에 수동으로 캡처하고 복원하려면 [스냅샷](snapshots.md)을 참고하세요.

## 관련 페이지

- [세션 간 상태 유지](session-management.md) (공유 태그 3개)
- [세션 관리](../bidi/session-management.md) (공유 태그 2개)
- [검색 전략](../storage/search-strategies.md) (공유 태그 1개)
- [스토리지](../storage.md) (공유 태그 1개)
- [OpenAI Responses API](../model-providers/openai-responses.md) (공유 태그 1개)
- [대화 관리](conversation-management.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/agent/state.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/agent/state.py)
- [harness-sdk/strands-py/src/strands/types/json_dict.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/types/json_dict.py)

