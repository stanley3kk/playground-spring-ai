> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/snapshots/

# 스냅샷(Snapshots)

스냅샷은 특정 시점의 에이전트 상태를 캡처하여 나중에 저장하고 복원할 수 있게 합니다. 프리셋(미리 구성된 필드 집합)을 선택하거나 필드를 직접 지정하는 방식으로 포함할 필드를 정할 수 있으며, include와 exclude로 더 세밀하게 조정할 수 있습니다. 스냅샷은 JSON 직렬화가 가능한 일반 객체이므로 영속화는 사용자가 직접 처리합니다. 재시작 후에도 자동으로 유지되게 하려면 [세션 관리(session management)](session-management.md)가 스냅샷을 대신 저장하고 복원합니다.

## 기본 사용법

### 스냅샷 생성

가장 일반적인 필드를 캡처하려면 `"session"` 프리셋을 사용합니다.
```python
from strands import Agent

agent = Agent(system_prompt="You are a helpful assistant")
agent("Hello!")
agent.state.set("user_id", "user-123")

# Capture a snapshot with the session preset
snapshot = agent.take_snapshot(preset="session")

print(snapshot.schema_version)  # "1.0"
print(snapshot.created_at)      # ISO 8601 timestamp
print(snapshot.data.keys())     # messages, state, conversation_manager_state, interrupt_state, model_state
```

`"session"` 프리셋은 `messages`, `state`, `conversation_manager_state`, `interrupt_state`, `model_state`를 캡처합니다. 기본적으로 `system_prompt`는 포함하지 않습니다. 캡처할 필드를 맞춤 설정하는 방법은 [필드 선택](#field-selection)을 참고하세요.

### 스냅샷 복원

스냅샷을 로드하면 에이전트를 이전 상태로 복원합니다.
```python
from strands import Agent

agent = Agent(system_prompt="You are a helpful assistant")
agent("Hello!")

# Take a snapshot
snapshot = agent.take_snapshot(preset="session")

# Continue the conversation
agent("Tell me a joke")
agent("Tell me another one")

# Restore to the earlier state
agent.load_snapshot(snapshot)

# The agent is back to the state after "Hello!"
print(len(agent.messages))  # Only the messages from before the jokes
```
복원은 스냅샷에 들어 있는 필드에만 적용됩니다. 스냅샷을 생성할 때 어떤 필드를 제외했다면, 에이전트는 해당 필드의 현재 값을 그대로 유지합니다.

스냅샷은 있는 그대로 복원됩니다

스냅샷의 `messages`는 담고 있는 도구 호출(tool-call) 콘텐츠를 포함해 에이전트에 그대로 로드됩니다. 직접 통제하는 소스의 스냅샷만 로드하세요. 신뢰할 수 없는 주체가 영향을 준 스냅샷은 신뢰할 수 없는 입력입니다. 그 내용이 모델에 전달되며, Python SDK에서는 끝에 있는 도구 호출 블록이 다음 호출 시 도구를 직접 실행합니다. [신뢰할 수 있는 메시지 기록](../safety-security/trusted-message-history.md)을 참고하세요.

## 필드 선택

프리셋, include, exclude로 필드를 선택합니다. 적용 순서는 **프리셋 → include → exclude**입니다. 프리셋이 정의한 필드로 시작하여 `include`에 나열된 필드를 추가한 뒤, `exclude`에 나열된 필드를 제거합니다.
| 필드 | 설명 |
| --- | --- |
| `messages` | 대화 기록 |
| `state` | 에이전트 키-값 상태 |
| `conversation_manager_state` | 대화 관리자(conversation manager)의 내부 상태 |
| `interrupt_state` | 휴먼 인 더 루프(human-in-the-loop) 인터럽트 상태 |
| `system_prompt` | 시스템 프롬프트 내용 |
| `model_state` | 모델 프로바이더 상태(예: 상태 유지형 모델의 응답 ID) |
참고

`"session"` 프리셋은 현재 사용할 수 있는 유일한 프리셋입니다. [세션 매니저(Session Manager)](session-management.md)가 기본적으로 영속화하는 필드와 동일한 필드를 포함합니다.

프리셋 없이 특정 필드를 선택하거나 프리셋에 필드를 추가하려면 `include`를 사용하세요. 프리셋에서 필드를 제거하려면 `exclude`를 사용하세요.
```python
# Capture only messages and state (no preset)
snapshot = agent.take_snapshot(include=["messages", "state"])

# Session preset plus system_prompt
snapshot = agent.take_snapshot(preset="session", include=["system_prompt"])

# Session preset minus interrupt_state
snapshot = agent.take_snapshot(preset="session", exclude=["interrupt_state"])
```
## 애플리케이션 데이터

스냅샷에는 에이전트 상태와 함께 애플리케이션이 소유한 데이터를 저장하는 `app_data` 필드가 있습니다. Strands는 이 데이터를 읽거나 수정하지 않고 그대로 전달합니다.

스냅샷의 표시 이름, 워크플로의 현재 단계, 사용자 환경설정처럼 특정 시점에 연결해야 하는 애플리케이션 컨텍스트나 메타데이터를 붙이는 데 유용합니다.
```python
snapshot = agent.take_snapshot(
    preset="session",
    app_data={
        "snapshot_label": "After onboarding",
        "workflow_step": 3,
        "user_display_name": "Alice",
    },
)

# Access app data later
print(snapshot.app_data["snapshot_label"])     # "After onboarding"
print(snapshot.app_data["user_display_name"])  # "Alice"
```
## 직렬화

스냅샷은 JSON 직렬화가 가능하므로 어떤 스토리지 백엔드에도 쉽게 영속화할 수 있습니다.
```python
import json
from strands import Agent, Snapshot

agent = Agent()
agent("Hello!")

# Take a snapshot
snapshot = agent.take_snapshot(preset="session")

# Serialize to JSON
json_str = json.dumps(snapshot.to_dict())

# Store to file, database, S3, etc.
with open("snapshot.json", "w") as f:
    f.write(json_str)

# Later, restore from JSON
with open("snapshot.json", "r") as f:
    data = json.loads(f.read())

restored_snapshot = Snapshot.from_dict(data)

# Load into a new agent
new_agent = Agent()
new_agent.load_snapshot(restored_snapshot)
```
## 사용 사례

### 체크포인트

워크플로의 핵심 지점마다 에이전트 상태를 저장해 두면, 문제가 생겼을 때 마지막 체크포인트부터 재개할 수 있습니다.
```python
from strands import Agent

agent = Agent(system_prompt="You are a research assistant")

# Step 1: Gather information
agent("Research the latest trends in AI agents")
checkpoint_1 = agent.take_snapshot(preset="session")

# Step 2: Analyze (might fail or produce poor results)
agent("Analyze the key themes and summarize")
checkpoint_2 = agent.take_snapshot(preset="session")

# If step 2 didn't go well, roll back to checkpoint 1
agent.load_snapshot(checkpoint_1)
agent("Focus specifically on multi-agent systems and summarize")
```
### 대화 분기

같은 시작점에서 여러 대화 분기를 만들 수 있습니다.
```python
from strands import Agent

agent = Agent(system_prompt="You are a creative writer")
agent("Write the opening paragraph of a mystery novel")

# Save the branch point
branch_point = agent.take_snapshot(preset="session")

# Branch A: formal tone
agent("Continue in a formal, academic tone")
formal_snapshot = agent.take_snapshot(preset="session")

# Branch B: go back and try casual tone
agent.load_snapshot(branch_point)
agent("Continue in a casual, conversational tone")
casual_snapshot = agent.take_snapshot(preset="session")
```
## 세션 관리와의 관계

[세션 관리](session-management.md)는 영속화를 자동으로 처리합니다. 별도의 영속화 코드를 작성하지 않아도 적절한 라이프사이클 시점에 상태를 저장하고 복원합니다. 스냅샷 기반 세션 매니저(Python의 `SnapshotSessionManager`, TypeScript의 `SessionManager`)는 바로 이 스냅샷들을 [스토리지](../storage.md) 백엔드에 영속화하며, 불변(immutable) 체크포인트로부터의 타임 트래블(time-travel) 복원을 지원합니다. 스냅샷은 수동 제어를 제공합니다. 상태를 언제 캡처할지, 무엇을 포함할지, 어디에 저장할지를 직접 결정합니다. 손을 대지 않는 영속화가 필요하면 세션 관리를, 저장 시점을 정밀하게 제어해야 하면 스냅샷을 사용하세요.

## 함께 보기

-   [상태 관리](state.md): 대화 기록, 에이전트 상태, 요청 상태
-   [세션 관리](session-management.md): 파일 또는 S3 스토리지를 사용한 자동 영속화
-   [대화 관리](conversation-management.md): 대화 기록과 컨텍스트 윈도우 관리

## 구현

### Python

- [harness-sdk/strands-py/src/strands/types/_snapshot.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/types/_snapshot.py)

