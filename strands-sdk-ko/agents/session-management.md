> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/session-management/

# 세션 관리 (Session Management)

에이전트의 상태와 대화 기록을 재시작과 요청에 걸쳐 유지합니다. 세션(session)은 에이전트가 알고 있는 내용을 영속화하므로, 애플리케이션이 재시작되거나 여러 머신에서 실행되더라도 에이전트가 중단된 지점부터 이어서 작업할 수 있습니다.

## 세션에 담기는 내용

세션은 에이전트와 멀티 에이전트 시스템이 동작하는 데 필요한 상태 정보를 보관하며, 다음을 포함합니다.

**단일 에이전트 세션**:

-   대화 기록(메시지)
-   에이전트 상태(키-값 저장소)
-   기타 상태 정보([Conversation Manager](state.md#conversation-manager) 등)

**멀티 에이전트 세션**:

-   오케스트레이터 상태 및 설정
-   오케스트레이터 내 개별 에이전트의 상태와 결과
-   에이전트 간 공유 상태 및 컨텍스트
-   실행 흐름과 노드 전이 이력

기본 제공 세션 영속화는 이 정보를 자동으로 캡처하고 복원하므로, 에이전트는 대화를 중단된 지점부터 이어갈 수 있습니다.

기본 제공 옵션 외에도 [서드파티 세션 매니저](#third-party-session-managers)가 추가적인 스토리지 및 메모리 기능을 제공합니다.

## 기본 사용법

### 단일 에이전트 세션

세션 매니저를 가진 에이전트를 생성하여 사용합니다.
```python
from strands import Agent
from strands.session import SnapshotSessionManager
from strands.storage import LocalFileStorage

# Create a snapshot session manager with a unique session ID
session_manager = SnapshotSessionManager(
    session_id="test-session",
    storage=LocalFileStorage("./sessions/"),
)

# Create an agent with the session manager
agent = Agent(session_manager=session_manager)

# Use the agent - all messages and state are automatically persisted
agent("Hello!")  # This conversation is persisted
```

Strands는 대화와 그 상태를 기반 스토리지 백엔드에 영속화합니다.

Python에서는 새로운 단일 에이전트 세션에 `SnapshotSessionManager`를 사용하는 것을 권장합니다. `FileSessionManager`와 `S3SessionManager`는 Graph, Swarm, 그리고 기존 리포지토리 형식 세션을 위한 [호환 경로](#storage-backends)로 계속 지원됩니다. TypeScript는 둘 다 단일 `SessionManager`를 사용합니다.

`FileSessionManager`와 `S3SessionManager`는 Python에서 계속 지원되지만, 새로운 단일 에이전트 세션에는 `SnapshotSessionManager`를 사용하세요.

### 멀티 에이전트 세션

멀티 에이전트 시스템(Graph/Swarm)도 세션 관리를 사용해 상태를 영속화할 수 있습니다.
주의

오케스트레이터만 세션 매니저를 가져야 합니다. 그래프나 스웜 내부의 에이전트는 자체 세션 매니저를 가져서는 안 됩니다. 세션 매니저를 가진 에이전트를 Graph 또는 Swarm에 추가하면 Python은 `ValueError`를 발생시킵니다.

[`SnapshotSessionManager`](https://strandsagents.com/docs/api/python/strands.session.snapshot_session_manager)에 명시적인 스토리지 백엔드를 전달합니다.

```python
from strands import Agent
from strands.multiagent import GraphBuilder
from strands.session import SnapshotSessionManager
from strands.storage import LocalFileStorage

researcher = Agent(name="researcher")
writer = Agent(name="writer")

session_manager = SnapshotSessionManager(
    session_id="multi-agent-session",
    storage=LocalFileStorage("./sessions/"),
    multi_agent_save_latest_on="node",
)

builder = GraphBuilder()
builder.add_node(researcher, "researcher")
builder.add_node(writer, "writer")
builder.add_edge("researcher", "writer")
builder.set_session_manager(session_manager)
graph = builder.build()

result = graph("Research and write about AI")
```

기본값인 `"node"` 전략은 모든 노드 실행 후와 호출이 끝날 때 저장합니다. 스토리지 쓰기를 줄이고 호출이 끝날 때만 저장하려면 `"invocation"`을 사용하세요. `MultiAgentSaveLatestStrategy`와 허용되는 값은 [API 레퍼런스](https://strandsagents.com/docs/api/python/strands.session.snapshot_session_manager)를 참고하세요.

멀티 에이전트 세션 매니저는 Graph/Swarm 실행의 현재 상태만 추적하며, 개별 에이전트의 대화 기록은 영속화하지 않습니다.

## 세션 ID 읽기

에이전트는 읽기 가능한 `agent.session_id` 프로퍼티로 세션 식별자를 노출합니다. 세션 매니저가 연결되어 있으면 이 프로퍼티는 매니저의 `session_id`를 반환합니다(세션 매니저에서 직접 읽을 수도 있습니다). 세션 매니저가 없으면 생성 시점에 만들어진 임의의 8자리 16진수 문자열을 반환하며, 이는 에이전트 인스턴스마다 고유하지만 재시작 후에는 유지되지 않습니다.

스냅샷 기반 세션 매니저는 `InMemoryStorage`, `LocalFileStorage`, `S3Storage`, 그리고 커스텀 구현을 포함한 모든 [Storage](../storage.md) 백엔드를 받습니다. 백엔드 설정, 트레이드오프, 커스텀 백엔드, 필요한 S3 권한은 [Storage](../storage.md)를 참고하세요.
```python
from strands import Agent
from strands.session import SnapshotSessionManager
from strands.storage import LocalFileStorage

session_manager = SnapshotSessionManager(
    session_id="user-123",
    storage=LocalFileStorage("./sessions/"),
)
agent = Agent(session_manager=session_manager)

print(agent.session_id)            # "user-123"
print(session_manager.session_id)  # "user-123"

# Without a session manager, the id is a generated, non-persisted handle
print(Agent().session_id)          # e.g. "a1b2c3d4"
```
## 스토리지 백엔드

[Storage](../storage.md)는 영속화 백엔드가 문서화된 유일한 위치입니다. 세션 관리가 백엔드에 접근하는 방식은 매니저에 따라 다릅니다.

-   **`SnapshotSessionManager`(Python)와 `SessionManager`(TypeScript)**는 공유 `Storage` 추상화를 조합합니다. 임의의 `Storage` 백엔드를 전달하면 매니저가 그것을 통해 스냅샷을 영속화합니다. 매니저 수준의 스토리지는 에이전트 수준의 `storage`보다 우선합니다. 둘 다 스토리지를 제공하지 않으면 Python은 `LocalFileStorage("./.strands/")`로 대체되고 TypeScript는 초기화 중에 실패합니다.
-   **`FileSessionManager`와 `S3SessionManager`(Python, 호환 경로)**는 스토리지 디렉터리나 S3 버킷으로 스토리지를 직접 설정합니다. `Storage` 백엔드를 받지 않습니다.

아래 예제는 각 방식을 보여줍니다.
권장되는 `SnapshotSessionManager`는 임의의 [Storage](../storage.md) 백엔드를 받으므로, 오프로더(offloader) 및 메모리 서브시스템과 같은 방식으로 내구성을 선택할 수 있습니다.

```python
from strands import Agent
from strands.session import SnapshotSessionManager
from strands.storage import LocalFileStorage, S3Storage

# File-based persistence (development, single-machine)
session_manager = SnapshotSessionManager(
    session_id="user-123",
    storage=LocalFileStorage("./sessions/"),
)

# S3-based persistence (production, distributed)
session_manager = SnapshotSessionManager(
    session_id="user-123",
    storage=S3Storage(bucket="my-agent-sessions", prefix="production/"),
)

agent = Agent(session_manager=session_manager)
```

리포지토리 기반 매니저는 Graph, Swarm, 그리고 기존 리포지토리 형식 세션을 다룹니다. 이들은 `Storage` 백엔드를 통하지 않고 스토리지를 직접 설정합니다.

| 세션 매니저 | 영속화 | 적합한 용도 |
| --- | --- | --- |
| [`FileSessionManager`](https://strandsagents.com/docs/api/python/strands.session.file_session_manager#FileSessionManager) | 로컬 디스크 | 개발, 단일 머신 |
| [`S3SessionManager`](https://strandsagents.com/docs/api/python/strands.session.s3_session_manager#S3SessionManager) | Amazon S3 | 프로덕션, 분산 환경 |

```python
from strands import Agent
from strands.session import FileSessionManager, S3SessionManager

# File-based persistence
session_manager = FileSessionManager(
    session_id="user-123",
    storage_dir="/path/to/sessions",
)

# S3-based persistence
session_manager = S3SessionManager(
    session_id="user-123",
    bucket="my-agent-sessions",
    prefix="production/",
)

agent = Agent(session_manager=session_manager)
```
## 세션 관리의 동작 방식

### 스냅샷 기반 세션 매니저

Python의 `SnapshotSessionManager`와 TypeScript의 `SessionManager`는 특정 시점의 전체 스냅샷을 영속화합니다. 단일 에이전트의 경우 둘 다 초기화 중에 `snapshot_latest`를 복원하며 불변(immutable) 체크포인트를 지원합니다. 그래프와 스웜의 경우 둘 다 첫 번째 호출 전에 최신 오케스트레이터 스냅샷을 복원합니다.

**단일 에이전트 이벤트**
-   **에이전트 초기화**: 세션 매니저와 함께 에이전트가 생성되면 세션에서 기존 상태와 메시지를 자동으로 복원합니다.
-   **메시지 추가**: 대화에 새 메시지가 추가되면 자동으로 세션에 영속화됩니다(`SnapshotSessionManager`는 `save_latest_on="message"`에서 이렇게 동작합니다).
-   **에이전트 호출**: 각 에이전트 호출 후 에이전트 상태가 세션과 동기화되어 변경 사항을 캡처합니다(`SnapshotSessionManager`의 기본값인 `save_latest_on="invocation"`).
-   **메시지 마스킹(Redaction)**: 민감한 정보를 마스킹해야 할 때 세션 매니저는 대화 흐름을 유지하면서 원본 메시지를 마스킹된 버전으로 대체합니다. `SnapshotSessionManager`는 모든 전략에서 마스킹된 콘텐츠를 최신 스냅샷에 반영(flush)합니다.
-   **스냅샷 트리거**(`SnapshotSessionManager`): `snapshot_trigger` 콜백이 `True`를 반환하면 불변 체크포인트를 생성합니다.

**멀티 에이전트 이벤트**
-   **멀티 에이전트 호출 전**: 첫 번째 호출에서 `snapshot_latest`로부터 오케스트레이터 상태를 복원합니다.
-   **노드 호출 후**(`multi_agent_save_latest_on="node"`, 기본값): 각 노드 후와 호출이 끝날 때 다시 저장합니다.
-   **멀티 에이전트 호출 후**(`multi_agent_save_latest_on="invocation"`): 전체 호출이 끝날 때만 저장합니다.

### 리포지토리 기반 세션 매니저

Python 전용

리포지토리 기반 세션 매니저는 Python SDK에서만 사용할 수 있습니다.

## 불변 스냅샷 (Immutable snapshots)

[스냅샷](snapshots.md)은 특정 시점의 에이전트 상태를 캡처합니다. 스냅샷 기반 세션 매니저는 이를 대신 영속화합니다. `snapshot_latest`와 함께 `SnapshotSessionManager`(Python)와 `SessionManager`(TypeScript)는 UUID v7로 식별되는, 추가만 가능한(append-only) 체크포인트인 **불변 스냅샷**을 보관합니다. 이를 통해 타임 트래블 복원이 가능합니다. 최신 상태뿐 아니라 이전의 어떤 체크포인트로든 에이전트를 복원할 수 있습니다.

### 불변 스냅샷 생성

스냅샷 트리거 콜백으로 불변 스냅샷이 생성되는 시점을 제어합니다. 콜백은 현재 에이전트 데이터를 받아 불리언을 반환합니다.
```python
from strands import Agent
from strands.session import SnapshotSessionManager
from strands.storage import LocalFileStorage

session_manager = SnapshotSessionManager(
    session_id="my-session",
    storage=LocalFileStorage("./sessions/"),
    snapshot_trigger=lambda *, agent_data, **_: len(agent_data.messages) % 4 == 0,
)

agent = Agent(session_manager=session_manager)
```
### 스냅샷 조회 및 복원

스냅샷 ID는 UUID v7이므로 사전순으로 정렬하면 시간순이 됩니다. 세션 매니저의 `list_snapshot_ids`로 ID를 가져온 뒤, `snapshot_id`를 `restore_snapshot`에 전달합니다.
```python
import asyncio

from strands import Agent
from strands.session import SnapshotSessionManager
from strands.storage import LocalFileStorage

session_manager = SnapshotSessionManager(
    session_id="my-session",
    storage=LocalFileStorage("./sessions/"),
)
agent = Agent(session_manager=session_manager)

async def restore() -> None:
    # Force an immutable checkpoint and read it back later
    snapshot_id = await session_manager.save_snapshot(agent, is_latest=False)
    snapshot_ids = await session_manager.list_snapshot_ids(agent)
    assert snapshot_id in snapshot_ids
    await session_manager.restore_snapshot(agent, snapshot_id=snapshot_id)

asyncio.run(restore())
```
## 세션 삭제

세션의 모든 스냅샷을 제거하려면 세션 매니저의 delete 메서드를 호출합니다. 파일 시스템의 경우 세션 루트 디렉터리 전체를, S3의 경우 세션 프리픽스 아래의 모든 객체를 제거합니다.
```python
import asyncio

from strands.session import SnapshotSessionManager
from strands.storage import LocalFileStorage

session_manager = SnapshotSessionManager(
    session_id="my-session",
    storage=LocalFileStorage("./sessions/"),
)
asyncio.run(session_manager.delete_session())
```
## 데이터 모델
`SnapshotSessionManager`는 `data` 필드에 메시지, 에이전트 상태, 대화 매니저 상태, 인터럽트(interrupt) 상태, 모델 상태, 시스템 프롬프트를 담은, 버전이 지정된 단일 [`Snapshot`](snapshots.md) JSON 블롭(blob)을 저장합니다.

아래의 레코드 기반 모델은 각 메시지를 개별적으로 영속화하는 `FileSessionManager`, `S3SessionManager`, `RepositorySessionManager`에 적용됩니다.

**Session**

[`Session`](https://strandsagents.com/docs/api/python/strands.types.session#Session) 모델은 세션 데이터의 최상위 컨테이너입니다.

-   **목적**: 여러 에이전트와 그 상호작용을 정리하기 위한 네임스페이스를 제공합니다
-   **주요 필드**:
    -   `session_id`: 세션의 고유 식별자
    -   `session_type`: 세션 유형(하위 호환성을 위해 에이전트와 멀티 에이전트 모두 현재 `"AGENT"`)
    -   `created_at`: 세션이 생성된 시각의 ISO 형식 타임스탬프
    -   `updated_at`: 세션이 마지막으로 업데이트된 시각의 ISO 형식 타임스탬프

**SessionAgent**

[`SessionAgent`](https://strandsagents.com/docs/api/python/strands.types.session#SessionAgent) 모델은 에이전트별 데이터를 저장합니다.

-   **목적**: 세션 내 특정 에이전트의 상태와 설정을 유지합니다
-   **주요 필드**:
    -   `agent_id`: 세션 내 에이전트의 고유 식별자
    -   `state`: 에이전트의 상태 데이터(키-값 쌍)를 담은 딕셔너리
    -   `conversation_manager_state`: 대화 매니저의 상태를 담은 딕셔너리
    -   `created_at`: 에이전트가 생성된 시각의 ISO 형식 타임스탬프
    -   `updated_at`: 에이전트가 마지막으로 업데이트된 시각의 ISO 형식 타임스탬프

**SessionMessage**

[`SessionMessage`](https://strandsagents.com/docs/api/python/strands.types.session#SessionMessage) 모델은 대화의 개별 메시지를 저장합니다.

-   **목적**: 메시지 마스킹을 지원하면서 대화 기록을 보존합니다
-   **주요 필드**:
    -   `message`: 원본 메시지 콘텐츠(역할, 콘텐츠 블록)
    -   `redact_message`: 메시지의 마스킹된 버전(선택 사항, 민감한 정보가 감지되었을 때 사용)
    -   `message_id`: 에이전트의 메시지 배열에서 해당 메시지의 인덱스
    -   `created_at`: 메시지가 생성된 시각의 ISO 형식 타임스탬프
    -   `updated_at`: 메시지가 마지막으로 업데이트된 시각의 ISO 형식 타임스탬프

이러한 데이터 모델은 함께 동작하여 에이전트의 상태와 대화 기록을 완전하게 표현합니다. 세션 관리 시스템은 이 모델들의 직렬화와 역직렬화를 처리하며, base64 인코딩을 사용한 바이너리 데이터의 특수 처리도 포함합니다.

**멀티 에이전트 상태**

멀티 에이전트 시스템은 상태를 다음을 포함하는 JSON 객체로 직렬화합니다.

-   **오케스트레이터 설정**: 설정, 파라미터, 실행 기본 설정
-   **노드 상태**: 현재 실행 상태와 노드 전이 이력
-   **공유 컨텍스트**: 에이전트 간 공유 상태와 변수

## 서드파티 세션 매니저

다음 서드파티 세션 매니저는 추가적인 스토리지 및 메모리 기능으로 Strands를 확장합니다.

| 세션 매니저 | 제공자 | 설명 | 문서 |
| --- | --- | --- | --- |
| AgentCoreMemorySessionManager | Amazon | Amazon Bedrock AgentCore Memory를 사용하는 지능형 검색 기반의 고급 메모리. 단기 메모리(STM)와 장기 메모리(LTM)를 모두 지원하며, 사용자 선호도, 사실, 세션 요약에 대한 전략을 제공합니다. | [문서 보기](https://strandsagents.com/docs/integrations/session-managers/agentcore-memory/) |
| **직접 기여하기** | 커뮤니티 | 세션 매니저를 만드셨나요? 커뮤니티와 공유해 주세요! | [방법 알아보기](https://strandsagents.com/integrations/) |

## 커스텀 세션 리포지토리

고급 사용 사례에서는 자체 세션 스토리지 백엔드를 구현할 수 있습니다.
새로운 단일 에이전트 세션에는 [커스텀 `Storage` 백엔드](../storage.md#custom-backends)를 구현하여 `SnapshotSessionManager`에 전달하세요. 세션 레이아웃은 매니저가 관리하므로 백엔드는 바이트를 옮기는 일만 합니다.

리포지토리 기반 세션을 커스터마이징하려면 `SessionRepository` 인터페이스를 구현합니다.

```python
from typing import Optional
from strands import Agent
from strands.session.repository_session_manager import RepositorySessionManager
from strands.session.session_repository import SessionRepository
from strands.types.session import Session, SessionAgent, SessionMessage

class CustomSessionRepository(SessionRepository):
    """Custom session repository implementation."""

    def __init__(self):
        """Initialize with your custom storage backend."""
        # Initialize your storage backend (e.g., database connection)
        self.db = YourDatabaseClient()

    def create_session(self, session: Session) -> Session:
        """Create a new session."""
        self.db.sessions.insert(asdict(session))
        return session

    def read_session(self, session_id: str) -> Optional[Session]:
        """Read a session by ID."""
        data = self.db.sessions.find_one({"session_id": session_id})
        if data:
            return Session.from_dict(data)
        return None

    # Implement other required methods...
    # create_agent, read_agent, update_agent
    # create_message, read_message, update_message, list_messages

# Use your custom repository with RepositorySessionManager
custom_repo = CustomSessionRepository()
session_manager = RepositorySessionManager(
    session_id="user-789",
    session_repository=custom_repo
)

agent = Agent(session_manager=session_manager)
```

이를 통해 기본 제공 세션 관리 로직을 재사용하면서 세션 데이터를 어떤 백엔드에도 저장할 수 있습니다.

## 데이터 레이아웃

파일 백엔드와 S3 백엔드는 동일한 키 구조를 사용합니다.
`SnapshotSessionManager` 레이아웃(새로운 단일 에이전트 세션에 권장). `Storage` 백엔드가 `session/` 네임스페이스를 앞에 붙이므로, 레이아웃은 TypeScript SDK와 바이트 단위로 동일합니다.

```plaintext
<root>/
└── session/
    └── <session_id>/
        └── scopes/
            └── agent/
                └── <agent_id>/
                    └── snapshots/
                        ├── snapshot_latest.json
                        └── immutable_history/
                            └── snapshot_<uuid7>.json
```

리포지토리 기반 레이아웃(`FileSessionManager`, `S3SessionManager`):

```plaintext
<root>/
└── session_<session_id>/
    ├── session.json
    ├── agents/
    │   └── agent_<agent_id>/
    │       ├── agent.json
    │       └── messages/
    │           ├── message_0.json
    │           └── message_1.json
    └── multi_agents/
        └── multi_agent_<orchestrator_id>/
            └── multi_agent.json
```
동일한 세션 ID와 스토리지 위치를 사용한다고 해서 리포지토리 기반 Python 데이터가 `SnapshotSessionManager`로 마이그레이션되지는 않습니다. 기존 세션은 현재 매니저를 계속 사용하거나, 애플리케이션에서 필요한 상태를 명시적으로 마이그레이션할 수 있습니다.

## 세션, 에이전트, 동시성

세션 관리는 대화당 하나의 활성 라이터(writer)를 전제로 설계되었습니다. 세션 ID와 에이전트 ID(`agent_id`), 또는 Graph나 Swarm의 경우 오케스트레이터 ID가 스토리지에서 하나의 대화 스레드를 가리킵니다.

### 세션당 하나의 대화

각 대화에 고유한 세션 ID를 부여하세요. 여러 에이전트가 에이전트 ID만 다르면 하나의 세션 ID를 공유할 수 있습니다. 세션이 네임스페이스 역할을 하고, 각 에이전트는 그 안에서 자신의 메시지와 상태를 유지합니다. 단일 에이전트 인스턴스는 기본적으로 한 번에 하나의 호출만 처리하며 겹치는 호출은 거부합니다. 이는 [동시 호출](agent-loop.md#concurrent-invocations)에 설명되어 있습니다.

### 대화마다 에이전트 생성

에이전트 생성은 비용이 거의 들지 않습니다. 도구, 훅(hook), 플러그인을 로컬에서 연결할 뿐 모델 호출은 하지 않습니다. 요청마다 하나를 만들어 호출한 뒤 스코프를 벗어나게 두세요. 재사용할 가치가 있는 것은 모델 프로바이더(model provider)입니다. `BedrockModel` 같은 프로바이더는 생성자에서 클라이언트를 만들므로, 프로세스당 한 번만 프로바이더를 생성하여 모든 에이전트에 같은 인스턴스를 전달하세요.

### 일반적인 실패 유형

기본 제공 세션 매니저는 분산 락을 사용하지 않고, 단일 인스턴스 호출 가드는 프로세스 내부에서만 동작하므로, 어느 쪽도 다른 곳에서 실행 중인 두 번째 라이터를 감지할 수 없습니다. 그 결과 두 가지 패턴이 발생합니다.

-   **같은 세션 ID와 에이전트 ID를 가리키는 두 개의 활성 에이전트.** 기본 ID(`agent_id="default"`) 때문에 실수로 이런 상황이 되기 쉬우며, 각자 에이전트를 만드는 별개의 실행 간에도 마찬가지입니다. 겹치는 호출은 서로의 턴을 덮어쓰고, 순차적인 호출은 두 대화를 하나의 기록으로 병합하며, 어느 쪽도 오류를 발생시키지 않습니다.
-   **두 호출자가 동시에 같은 세션을 생성.** 세션 생성은 원자적 연산이 아니라 확인 후 쓰기이므로, 새 세션 ID에 대해 동시에 콜드 스타트하면 둘 다 성공할 수 있으며 나중에 쓴 쪽이 이깁니다.

## 세션 영속화 모범 사례

애플리케이션에서 세션 영속화를 구현할 때 다음 모범 사례를 고려하세요.

-   **고유한 세션 ID 사용**: 데이터가 겹치지 않도록 사용자 또는 대화 컨텍스트마다 고유한 세션 ID를 생성하세요.
-   **세션 정리**: 오래되었거나 비활성 상태인 세션을 정리하는 전략을 구현하세요. 프로덕션 환경에서는 세션에 TTL(Time To Live)을 추가하는 것을 고려하세요.
-   **영속화 트리거 이해**: 에이전트 상태나 메시지의 변경 사항은 특정 라이프사이클 이벤트 중에만 영속화된다는 점을 기억하세요.
-   **동시 접근**: 세션 매니저는 스레드 세이프하지 않으며 분산 락을 사용하지 않습니다. [세션, 에이전트, 동시성](#sessions-agents-and-concurrency)을 참고하세요.
-   **스토리지 디렉터리 보호**: 세션 스토리지 디렉터리는 신뢰할 수 있는 데이터 저장소입니다. 세션 상태는 신뢰된 입력이므로, 복제한 리포지토리 안의 세션 파일처럼 신뢰할 수 없는 출처의 세션을 로드하지 마세요. 에이전트 프로세스만 읽고 쓸 수 있도록 파일 시스템 권한을 제한하세요. 공유 또는 멀티 테넌트 환경(공유 볼륨, 컨테이너)에서는 SDK가 세션 스토리지 디렉터리의 심볼릭 링크를 차단하지 않는다는 점에 유의하세요. 스토리지 디렉터리에 쓰기 권한이 있는 공격자가 심볼릭 링크(예: 임의의 파일을 가리키는 `message_0.json`)를 만들면 SDK가 이를 따라가며, 민감한 파일 내용이 에이전트의 대화 기록에 로드될 수 있습니다.

## 관련 페이지

- [상태 관리](state.md) (공유 태그 3개)
- [세션 관리](../bidi/session-management.md) (공유 태그 2개)
- [검색 전략](../storage/search-strategies.md) (공유 태그 1개)
- [스토리지](../storage.md) (공유 태그 1개)
- [OpenAI Responses API](../model-providers/openai-responses.md) (공유 태그 1개)
- [대화 관리](conversation-management.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/session/session_manager.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/session/session_manager.py)
- [harness-sdk/strands-py/src/strands/session/snapshot_session_manager.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/session/snapshot_session_manager.py)
- [harness-sdk/strands-py/src/strands/session/file_session_manager.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/session/file_session_manager.py)
- [harness-sdk/strands-py/src/strands/session/s3_session_manager.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/session/s3_session_manager.py)
- [harness-sdk/strands-py/src/strands/storage/storage.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/storage/storage.py)

