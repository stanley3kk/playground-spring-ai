> 원문: https://strandsagents.com/docs/user-guide/sdk/bidi/session-management/

# 세션 관리 (Session Management)

`SnapshotSessionManager`를 사용하면 애플리케이션을 재시작해도 대화를 유지할 수 있습니다. 에이전트의 대화 상태를 저장하고, 같은 세션(session)에 대해 다른 `BidiAgent`를 생성할 때 그 상태를 복원합니다. 스토리지와 체크포인트 동작은 [`Agent`의 세션 관리](../agents/session-management.md)와 동일하게 작동합니다.

## 저장과 재개

에이전트에 `SnapshotSessionManager`를 전달하면 대화 기록과 애플리케이션 상태를 저장할 수 있습니다. 나중에 재개하려면 동일한 `session_id`, `agent_id`, 스토리지 위치로 다른 에이전트를 생성합니다.

이 예제는 기본값인 `"message"` 전략을 사용하며, 메시지가 추가되거나 갱신될 때마다 스냅샷을 저장합니다. 대화와 함께 여행 목적지를 저장한 뒤, 새 에이전트에서 이를 다시 읽어옵니다.

```python
import asyncio

from strands.bidi.agent import BidiAgent
from strands.bidi.types import BidiResponseStopEvent
from strands.session import SnapshotSessionManager
from strands.storage import LocalFileStorage

def create_agent() -> BidiAgent:
    return BidiAgent(
        agent_id="voice-assistant",
        session_manager=SnapshotSessionManager(
            session_id="conversation-123",
            storage=LocalFileStorage("./sessions/"),
            bidi_agent_save_latest_on="message",
        ),
    )

async def main() -> None:
    async with create_agent() as agent:
        agent.state.set("destination", "Lisbon")
        await agent.send("I'm planning a trip to Lisbon.")

        async for event in agent.receive():
            if isinstance(event, BidiResponseStopEvent):
                break

    resumed_agent = create_agent()
    print(resumed_agent.state.get("destination"))  # Lisbon

asyncio.run(main())
```

`resumed_agent`를 생성하면 모델 연결을 열기 전에 `messages`, `state`, `system_prompt`가 즉시 복원됩니다. 다음 `start()` 호출 시 에이전트는 복원된 기록을 모델로 전송합니다.

위 예제의 목적지처럼 유지하려는 애플리케이션 값에는 `agent.state`를 사용하십시오. 매니저는 `invocation_state`를 저장하지 않습니다.

S3 및 사용자 지정 백엔드를 포함한 다른 스토리지 옵션은 [스토리지](../storage.md)를 참고하십시오.

## 저장 전략

`SnapshotSessionManager`의 `bidi_agent_save_latest_on`을 설정하면, `BidiAgent`가 세션 재개에 사용하는 최신 스냅샷을 언제 갱신할지 선택할 수 있습니다.

| 전략 | 최신 스냅샷이 저장되는 시점 |
| --- | --- |
| `"message"` (기본값) | 메시지가 추가되거나 교체될 때마다, 에이전트가 중지된 후, 그리고 연결이 재시작되기 전에 저장합니다. |
| `"stop"` | 에이전트가 중지된 후, 그리고 연결이 재시작되기 전에 저장합니다. |
| `"trigger"` | 에이전트가 중지된 후 연결이 재시작되기 전에, `snapshot_trigger`가 `True`를 반환하면 저장합니다. |

`"message"` 전략은 완료된 트랜스크립트를 포함하여 `agent.messages`의 변경을 따라갑니다. 개별 스트리밍 델타와 응답 완료만으로는 저장이 트리거되지 않습니다.

`"trigger"` 전략에서는 `snapshot_trigger`가 최신 스냅샷을 갱신할지 결정합니다. [아래 예제](#checkpoints)는 나중에 복원할 수 있는 체크포인트를 유지하는 데에도 이 전략을 사용합니다.

## 체크포인트

이전 대화 상태로 돌아가고 싶다면 체크포인트를 유지하십시오. **체크포인트(checkpoint)** 는 해당 상태를 저장한 스냅샷으로, 고유한 ID로 보관됩니다. 이후의 저장은 자동 재개에 사용되는 **최신 스냅샷**만 갱신하며, 기존 체크포인트를 덮어쓰지 않습니다.

이 예제에서 `snapshot_trigger`는 목적지가 설정되어 있는지 확인합니다. 매니저는 중지 후와 연결 재시작 전에 이를 평가합니다. `"trigger"` 전략에서는 `True`가 반환되면 새 체크포인트를 저장하고, 같은 상태로 최신 스냅샷도 갱신합니다.

```python
import asyncio

from strands.bidi.agent import BidiAgent
from strands.bidi.types import BidiResponseStopEvent
from strands.session import SnapshotSessionManager
from strands.storage import LocalFileStorage

async def main() -> None:
    session_manager = SnapshotSessionManager(
        session_id="trip-checkpoints",
        storage=LocalFileStorage("./sessions/"),
        bidi_agent_save_latest_on="trigger",
        snapshot_trigger=lambda *, agent_data, **_: bool(
            agent_data.state.get("destination")
        ),
    )
    agent = BidiAgent(
        agent_id="voice-assistant",
        session_manager=session_manager,
    )

    for destination in ["Lisbon", "Paris"]:
        async with agent:
            agent.state.set("destination", destination)
            await agent.send(f"Let's plan a trip to {destination}.")

            async for event in agent.receive():
                if isinstance(event, BidiResponseStopEvent):
                    break

    print(agent.state.get("destination"))  # Paris

    snapshot_ids = await session_manager.list_snapshot_ids(agent)
    await session_manager.restore_snapshot(agent, snapshot_id=snapshot_ids[0])
    print(agent.state.get("destination"))  # Lisbon

asyncio.run(main())
```

`list_snapshot_ids()`는 체크포인트 ID를 오래된 것부터 최신 순으로 반환하므로, 이 예제에서는 Lisbon 체크포인트를 선택합니다. 이를 복원하면 에이전트의 대화 기록과 목적지가 Lisbon으로 되돌아갑니다. 스토리지에 있는 최신 스냅샷은 Paris 계획을 담은 채로 변경되지 않습니다.

체크포인트를 복원할 때 에이전트는 중지된 상태여야 합니다. 다음 `start()` 호출 시 에이전트는 복원된 기록을 모델로 전송합니다.

체크포인트 저장과 복원에 대한 자세한 내용은 [불변 스냅샷(Immutable snapshots)](../agents/session-management.md#immutable-snapshots)을 참고하십시오. 스냅샷을 직접 캡처하고 로드하는 방법은 [스냅샷](../agents/snapshots.md) 가이드에서 다룹니다.

## 관련 페이지

- [세션 간 상태 유지](../agents/session-management.md) (공통 태그 2개)
- [상태 관리](../agents/state.md) (공통 태그 2개)
- [검색 전략](../storage/search-strategies.md) (공통 태그 1개)
- [스토리지](../storage.md) (공통 태그 1개)
- [BidiAgent](agent.md) (공통 태그 1개)
- [양방향 스트리밍](../bidi.md) (공통 태그 1개)
- [양방향 스트리밍 모델](models.md) (공통 태그 1개)
- [Google Gemini Live](models/google.md) (공통 태그 1개)
- [I/O 스트림](io.md) (공통 태그 1개)
- [입력 콘텐츠](content.md) (공통 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/bidi/agent/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/agent.py)
- [harness-sdk/strands-py/src/strands/bidi/agent/loop.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/loop.py)
- [harness-sdk/strands-py/src/strands/session/snapshot_session_manager.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/session/snapshot_session_manager.py)
- [harness-sdk/strands-py/src/strands/types/_snapshot.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/types/_snapshot.py)
