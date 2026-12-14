> 원문: https://strandsagents.com/docs/user-guide/sdk/memory/managing-memory/

# 메모리 관리하기

[메모리 매니저를 에이전트에 연결](overview.md)하면, 제공한 스토어(store)들에 대해 에이전트가 무엇을 읽고 쓸지를 매니저가 결정합니다. 회상(recall)과 주입(injection)은 기본적으로 켜져 있습니다. 이 페이지에서는 쓰기를 켜는 방법, 세 가지 작업 각각을 조정하는 방법, 프로그래밍 방식으로 메모리에 접근하는 방법, 직접 만든 스토어로 메모리를 뒷받침하는 방법을 다룹니다.

쓰기는 옵트인(opt-in) 방식이며 두 가지 모드가 있습니다.

-   **`add_memory` 도구**는 에이전트가 무엇을 저장할지 스스로 결정하게 합니다. 매니저에서 `add_tool_config=True`로 활성화합니다.
-   **자동 추출(automatic extraction)**은 도구 호출 없이 대화에서 메모리를 캡처합니다. 쓰기 가능한 스토어에서 활성화하며, 기본적으로 에이전트의 모델을 사용해 5턴마다 실행됩니다.
```python
from strands import Agent
from strands.memory import MemoryManager
from strands.vended_memory_stores import BedrockKnowledgeBaseStore

store = BedrockKnowledgeBaseStore(
    name="preferences",
    writable=True,
    extraction=True,  # capture memories from the conversation, every 5 turns
    config={"knowledge_base_id": "KB123", "data_source_type": "CUSTOM", "data_source_id": "DS456"},
)

agent = Agent(
    memory_manager=MemoryManager(
        stores=[store],
        add_tool_config=True,  # let the agent save memories itself
    ),
)
```
## 스토어

매니저는 한 번에 여러 스토어를 소유할 수 있으며, 이를 통해 멀티 테넌시를 애플리케이션 코드 밖에서 처리할 수 있습니다. 하나의 에이전트가 각각 자신의 테넌트로 범위가 지정된 스토어를 통해 개인, 팀, 조직 지식을 함께 조회할 수 있습니다.
```python
from strands import Agent
from strands.memory import MemoryManager

# personal and team are two MemoryStore instances, each scoped to its own tenant.
agent = Agent(memory_manager=MemoryManager(stores=[personal, team]))
```
각 스토어는 고유한 식별 정보와 동작을 가집니다.

| 필드 | 용도 |
| --- | --- |
| `name` | 고유 식별자. 도구와 프로그래밍 API에서 스토어를 지정하는 데 사용됩니다. |
| `description` | 사람이 읽을 수 있는 요약. 메모리 도구 설명에 노출되어 모델이 각 스토어에 무엇이 들어 있는지 알 수 있게 합니다. |
| `max_search_results` | 호출자가 지정하지 않았을 때 검색당 기본 결과 상한. 둘 다 설정되지 않으면 매니저는 `3`을 기본값으로 사용합니다. |
| `writable` | 스토어가 쓰기를 받아들이는지 여부. |

매니저는 각 스토어의 `name`을 결과에 붙이므로, 모델과 코드는 각 항목을 어느 스토어가 만들었는지 구분하고 후속 쿼리의 대상을 지정할 수 있습니다.

## 메모리 도구

매니저는 에이전트가 루프 중에 호출할 수 있는 두 가지 도구를 등록할 수 있으며, 둘 다 구성할 수 있습니다. `search_memory`는 자동으로 등록되고, `add_memory`는 옵트인입니다.
```python
from strands import Agent
from strands.memory import MemoryManager
from strands.memory.types import MemoryAddToolConfig, MemoryToolConfig

agent = Agent(
    memory_manager=MemoryManager(
        stores=[store],
        search_tool_config=MemoryToolConfig(
            name="recall",
            description="Look up what you remember about the user.",
        ),
        # opt in, and return as soon as writes dispatch instead of awaiting them
        add_tool_config=MemoryAddToolConfig(wait_for_writes=False),
    ),
)
```
`search_memory`는 에이전트가 필요할 때 지식을 회상하게 합니다. 구성을 통해 이름이나 설명을 바꾸거나 끌 수 있습니다. 매니저가 여러 스토어를 소유하면 스토어의 이름과 설명이 도구 설명에 합쳐져, 모델이 이름으로 특정 스토어를 지정하거나 모든 스토어를 검색할 수 있습니다.

`add_memory`는 에이전트가 새 메모리를 쓰게 합니다. 쓰기 가능한 스토어에 대한 쓰기를 허용하려면 활성화하고, 특정 스토어로 범위를 좁히려면 구성을 전달하세요. 기본적으로 이 도구는 쓰기가 끝날 때까지 기다리므로 실패를 모델에 다시 보고할 수 있습니다. 실행 후 결과를 기다리지 않는(fire-and-forget) 옵션은 쓰기가 디스패치되자마자 반환하므로, 느린 백엔드가 에이전트 루프를 막지 않습니다. 이 도구는 `add`를 구현한 스토어만 대상으로 할 수 있습니다.

## 컨텍스트 주입

주입은 모델 호출 전에 메모리를 검색하고 상위 결과를 프롬프트에 합쳐 넣어, 매 턴마다 관련 지식이 존재하도록 합니다. **기본적으로 켜져 있습니다.** 매니저는 새로운 사용자 턴에서 주입하고, 최대 5개 항목을 가져오며, 최신 사용자 메시지에서 쿼리를 적응적으로 도출하고, 결과를 `<memory>` 블록으로 렌더링합니다. 주입 구성을 비활성화하면 끌 수 있습니다.

주입된 텍스트는 **설계상 일시적(ephemeral)**입니다. 단일 호출의 모델 입력을 보강할 뿐, 영속적인 대화나 세션에는 저장되지 않습니다.

구성 객체로 검색, 시점, 포맷을 맞춤 설정합니다.
```python
from strands import Agent
from strands.memory import MemoryManager
from strands.memory.types import MemoryInjectionConfig

agent = Agent(
    memory_manager=MemoryManager(
        stores=[store],
        injection=MemoryInjectionConfig(
            trigger="everyTurn",  # inject before every model call
            max_entries=3,
            format=lambda context: "\n".join(f"- {entry.content}" for entry in context.entries),
        ),
    ),
)
```
-   `trigger`는 `'userTurn'`(기본값, 새로운 사용자 요청에서만 주입), `'everyTurn'`(자율 에이전트를 위해 모든 모델 호출 전에 주입), 또는 프레디케이트(predicate)를 받습니다. 프레디케이트는 주입 컨텍스트를 받아 이번 호출에서 주입할지 여부를 반환하는 함수입니다.
-   `max_entries`는 가져와서 주입할 항목 수의 상한입니다.
-   `query`는 적응형 기본값을 직접 작성한 쿼리 로직으로 대체합니다. 이번 호출에서 주입을 건너뛰려면 빈 값을 반환하세요.
-   `format`은 가져온 항목을 렌더링합니다. 기본값은 이스케이프된 `<memory>` 블록을 내보냅니다. 마크업을 내보내는 커스텀 포매터는 자체 이스케이프를 책임집니다.

주입은 실패 시 열린 상태(fail open)로 동작합니다. 검색이 실패하거나 콜백이 예외를 던지면 매니저는 이를 로깅하고 주입 없이 모델 호출을 진행합니다. 에이전트는 오류를 내는 대신 메모리 컨텍스트 없이 실행되므로, 백엔드 장애가 조용히 성능 저하로 나타납니다.

### 주입 엔진은 범용입니다

메모리 주입은 재사용 가능한 엔진 위에 구축되어 있습니다. 메모리가 아닌 컨텍스트(시계, 샌드박스 설명자, 고정된 리마인더)를 위해 동일한 메커니즘이 [`ContextInjector`](../plugins/context-injector.md) 제공(vended) 플러그인으로 노출되어 있습니다. 렌더 콜백을 제공하면 같은 방식으로 결과를 모델 입력에 합쳐 넣습니다.

## 자동 추출

추출은 에이전트가 `add_memory` 도구를 호출하길 기대하는 대신, 대화에서 메모리를 자동으로 캡처합니다. 쓰기 가능한 스토어에서 활성화합니다.
```python
from strands.vended_memory_stores import BedrockKnowledgeBaseStore

# Set extraction on the store at construction; True uses the defaults.
store = BedrockKnowledgeBaseStore(
    name="preferences",
    writable=True,
    extraction=True,
    config={"knowledge_base_id": "KB123", "data_source_type": "CUSTOM", "data_source_id": "DS456"},
)
```
기본값에서는 추출이 5턴마다 실행됩니다. `add`만 구현한 스토어(예: Bedrock Knowledge Bases)에서는 `ModelExtractor`를 사용해 대화에서 사실을 추려 냅니다. `add_messages`를 구현한 스토어는 대신 서버 측에서 추출하며, 이는 [커스텀 스토어](#custom-stores)에서 다룹니다.

### 트리거와 추출기

추출 구성은 두 부분으로 이루어집니다. **트리거(trigger)**는 추출이 *언제* 실행될지를 결정하고, **추출기(extractor)**는 메시지가 *어떻게* 항목이 될지를 결정합니다.
```python
from strands.models import BedrockModel
from strands.memory.extraction.triggers import InvocationTrigger
from strands.memory.extraction.types import ExtractionConfig
from strands.memory.extraction.model_extractor import ModelExtractor
from strands.vended_memory_stores import BedrockKnowledgeBaseStore

store = BedrockKnowledgeBaseStore(
    name="preferences",
    writable=True,
    extraction=ExtractionConfig(
        trigger=InvocationTrigger(),  # after every turn, not every 5
        extractor=ModelExtractor(
            model=BedrockModel(model_id="us.anthropic.claude-haiku-4-5-20251001-v1:0"),  # cheaper than the agent's
            system_prompt="Extract durable user preferences as discrete facts.",
        ),
    ),
    config={"knowledge_base_id": "KB123", "data_source_type": "CUSTOM", "data_source_id": "DS456"},
)
```
`ModelExtractor`는 모델 호출로 메시지에서 개별 사실을 추려 냅니다. 기본적으로 `agent.aux_model`을 사용합니다. 비용을 줄이려면 더 저렴한 모델을 전달하고, 메모리로 저장하려는 정보를 유도하려면 시스템 프롬프트를 전달하세요. 일부 백엔드는 대신 서버 측에서 추출합니다. `add_messages` 싱크(sink)를 구현한 스토어는 모델 호출 없이 원시 메시지 배치를 받으므로, 그런 스토어에서는 추출기를 생략합니다.

SDK는 두 가지 트리거를 제공합니다. `InvocationTrigger`는 매 턴 후에 실행되고, `IntervalTrigger`는 N턴마다 실행됩니다. 커스텀 트리거는 `ExtractionTrigger`를 확장해 만듭니다. 트리거는 에이전트에 훅을 등록하고, 추출이 실행되어야 할 때 `fire()`를 호출합니다. 에이전트 상태와 연결하면 턴 주기로 추출하는 대신 도구가 시점을 결정하게 할 수 있습니다.
```python
from strands.memory.extraction.types import ExtractionConfig, ExtractionTrigger, ExtractionTriggerContext
from strands.hooks import AfterInvocationEvent
from strands.vended_memory_stores import BedrockKnowledgeBaseStore

class CustomTrigger(ExtractionTrigger):
    name = "custom-trigger"

    def attach(self, context: ExtractionTriggerContext) -> None:
        # Extract only after a tool has flagged extraction.
        def maybe_fire(event: AfterInvocationEvent) -> None:
            if context.agent.state.get("extract"):
                context.fire()

        context.agent.add_hook(maybe_fire, AfterInvocationEvent)

store = BedrockKnowledgeBaseStore(
    name="preferences",
    writable=True,
    extraction=ExtractionConfig(trigger=CustomTrigger()),
    config={"knowledge_base_id": "KB123", "data_source_type": "CUSTOM", "data_source_id": "DS456"},
)
```
`fire()`는 저장을 백그라운드에서 실행하고 즉시 반환하므로, 트리거가 에이전트 루프를 막는 일은 없습니다. 한 번도 발화하지 않는 트리거는 추출하지 않습니다. 트리거와 관계없이 마지막 쓰기를 보장하려면 매니저의 flush 메서드를 사용하세요.

추출은 최소 한 번(at-least-once) 방식입니다. 실패한 배치는 재시도되므로 같은 항목이 두 번 이상 쓰일 수 있습니다. 추출과 함께 사용하는 스토어는 중복 쓰기를 허용해야 합니다(매니저는 스토어별로 하이 워터마크(high-water mark)를 추적하므로, 성공한 배치는 다시 추출되지 않습니다).

### 대기 중인 쓰기 flush하기

추출 쓰기는 백그라운드에서 실행되며 에이전트 루프가 기다리지 않으므로, 에이전트가 응답하는 시점에는 가장 최근 턴이 아직 저장되지 않았을 수 있습니다. 매니저의 flush 메서드가 이 간극을 메웁니다. 이번 턴에 트리거가 발화하지 않은 스토어나 현재 백오프(back off) 중인 스토어를 포함해 모든 스토어가 버퍼링된 메시지를 저장하도록 강제하고, 그 쓰기들이 모두(기다리는 동안 시작된 쓰기 포함) 끝날 때까지 대기합니다. 정상적인 종료(graceful shutdown)의 일부로 이를 대기하면 버퍼에 있는 내용이 유실되지 않음이 보장됩니다.

언제 호출해야 하는지는 SDK마다 다릅니다.
수동으로 flush해야 하는지는 에이전트를 호출하는 방식에 따라 달라집니다.

-   **`agent(...)`**(동기 호출)는 각 호출을 자체 이벤트 루프에서 실행합니다. 해당 루프를 닫으면 진행 중인 백그라운드 저장이 취소되므로, 이 경로는 매 호출 후 flush를 대기합니다. 호출이 반환될 때는 쓰기가 이미 영속화되어 있으므로 수동으로 flush할 필요가 없습니다.
-   **`agent.invoke_async(...)`**와 **`agent.stream_async(...)`**는 사용자가 직접 관리하는 오래 사는 이벤트 루프를 공유하며 flush하지 않습니다. 추출은 트리거 주기를 따르므로, 루프가 닫히기 전에 종료 시점에서 직접 flush하세요.

```python
# After driving the agent with invoke_async / stream_async, before the loop closes.
await memory_manager.flush()
```

`await agent.shutdown_async()`(또는 동기 `agent.shutdown()`)는 에이전트를 통해 동일한 flush를 수행하며, `async with agent:`로 에이전트의 범위를 지정하면 예외가 발생한 경우를 포함해 블록이 끝날 때 해당 종료가 실행됩니다.

```python
async with agent:
    await agent.invoke_async("Summarize the conversation so far")
# agent.shutdown() runs here as the scope exits, flushing pending memory
```

이는 정상 종료를 보호합니다. 정상 종료 없이 강제로 종료된 프로세스(크래시, `SIGKILL`, 하드 타임아웃)는 flush가 실행되지 않으므로 마지막으로 저장되지 않은 턴을 여전히 잃을 수 있습니다. 더 자주 발화하는 트리거는 그 위험 구간을 좁혀 줍니다. 주기적 트리거와 함께 매 턴 후에 `flush()`를 호출하지 마세요. 매번 저장을 강제하게 되어 트리거의 스케줄이 무의미해집니다.

## 프로그래밍 방식 접근

에이전트 루프 밖에서 메모리 매니저에 직접 검색하고 쓸 수 있습니다. 두 메서드 모두 기본적으로 관련된 모든 스토어를 대상으로 하며, 이름으로 일부만 지정할 수도 있습니다.
```python
from strands.memory.types import MemoryAddOptions, MemorySearchOptions

# Search every store, or a subset by name.
all_results = await memory_manager.search("travel plans")
scoped = await memory_manager.search(
    "travel plans",
    MemorySearchOptions(stores=["personal"], max_search_results=5),
)

# Write to writable stores, with metadata.
await memory_manager.add(
    "Prefers aisle seats",
    MemoryAddOptions(stores=["personal"], metadata={"category": "travel"}),
)
```
부분 실패는 메서드별로 처리됩니다. `search`는 실패한 스토어를 로깅하고 건너뛰며, 나머지 스토어가 생성한 결과를 반환합니다. `add`는 대상 스토어를 먼저 검증한 다음, 쓰기가 하나라도 실패하면 집계된 오류를 발생시키므로 실패한 쓰기가 조용히 넘어가는 일은 없습니다.

## 커스텀 스토어

`MemoryStore` 인터페이스를 구현하면 어떤 백엔드에서도 메모리 매니저를 사용할 수 있습니다. `search`만 필수입니다. 스토어를 쓰기 가능하게 하려면 `add` 메서드를 추가하고, 매니저의 도구와 함께 백엔드 네이티브 도구를 노출하려면 도구 메서드를 추가합니다.
스토어는 구성 속성(`name`, `writable` 등)과 비동기 `search`를 구현하며, 선택적으로 `add`, `add_messages`, `get_tools`를 구현합니다.

```python
from strands.memory.types import MemoryEntry, SearchOptions

class InMemoryStore:
    name = "preferences"
    description = "User preferences and stable facts."
    max_search_results = None
    writable = True
    extraction = None

    def __init__(self) -> None:
        self._entries: list[str] = []

    async def search(self, query: str, options: SearchOptions | None = None) -> list[MemoryEntry]:
        limit = (options and options.max_search_results) or 3
        matches = [content for content in self._entries if query in content]
        return [MemoryEntry(content=content) for content in matches[:limit]]

    async def add(self, content: str, metadata: dict | None = None) -> None:
        self._entries.append(content)

store = InMemoryStore()
```

스토어는 두 가지 쓰기 경로를 노출할 수 있으며, 어떤 경로를 구현하는지에 따라 쓰기 방식이 결정됩니다.

-   `add`는 하나의 콘텐츠 조각을 받습니다. `add_memory` 도구, 프로그래밍 방식의 `add` 메서드, 그리고 `ModelExtractor`로 클라이언트 측에서 사실을 추려 내는 추출을 뒷받침합니다.
-   `add_messages`는 원시 대화 메시지 배치를 받습니다. **서버 측 추출**을 뒷받침합니다. 매니저는 필터링된 메시지 배치를 클라이언트 측 모델 호출 없이 이 메서드에 바로 넘기며, 백엔드가 직접 정제를 수행합니다. 배치는 대화의 역할(role) 구조를 보존합니다.

스토어는 두 경로 중 하나 또는 둘 다 구현할 수 있습니다. 다음 스토어는 관리형 백엔드 클라이언트를 대신하는 `my_backend`에 위임하여 서버 측에서 추출합니다.
```python
from strands.memory.types import AddMessagesContext, MemoryEntry, SearchOptions
from strands.types.content import Message

class ServerSideStore:
    name = "preferences"
    description = "User preferences and stable facts."
    max_search_results = None
    writable = True
    extraction = True  # extract every 5 turns; no extractor, so add_messages is used

    async def search(self, query: str, options: SearchOptions | None = None) -> list[MemoryEntry]:
        return await my_backend.retrieve(query, options and options.max_search_results)

    # The manager hands the raw message batch here; the backend extracts server-side.
    async def add_messages(
        self, messages: list[Message], context: AddMessagesContext | None = None
    ) -> None:
        await my_backend.ingest_conversation(messages)
```
관리형 서비스를 기반으로 한 참조 구현은 클라이언트 측에서 추출하는 [Bedrock Knowledge Base 스토어](bedrock-knowledge-base.md)를 참고하세요.

## 모범 사례

-   **에이전트가 읽는 방식을 선택하세요.** `search_memory` 도구는 모델이 필요하다고 판단할 때 지식을 가져오게 하고, 주입은 매 사용자 턴마다 관련 컨텍스트를 보장합니다. 둘은 함께 쓸 수 있습니다. 둘 다 활성화하면 보장된 기본 컨텍스트에 필요 시 깊이 있는 조회를 더할 수 있습니다.
-   **추출 주기를 비용에 맞추세요.** 모델 추출기와 매 턴 트리거를 함께 쓰면 턴마다 모델 호출이 발생합니다. 추출은 백그라운드에서 실행되므로 지연 시간 비용이 아니라 토큰 비용입니다. 간격(interval) 트리거는 이를 낮춰 주며, 실행 사이에 건너뛴 턴은 트리거가 다음에 발화할 때 여전히 캡처됩니다.
-   **멀티 테넌시를 위해 스토어의 범위를 지정하세요.** 하나의 스토어에 지식을 섞어 두지 말고 테넌트마다 범위가 지정된 별도의 스토어를 제공하세요([Bedrock Knowledge Base](bedrock-knowledge-base.md) 참고).
-   **에이전트에게 컨텍스트를 제공하세요.** 각 스토어에 의미 있는 설명을 추가하여 에이전트가 각 스토어에 어떤 종류의 지식이 들어 있는지 알 수 있게 하세요.
-   추출과 함께 사용하는 커스텀 스토어에서는 실패한 배치가 재시도되므로 **중복 쓰기를 허용하세요**.

## 메모리와 다른 Strands 구성 요소의 관계

세 가지 SDK 기능은 서로 다른 종류의 상태를 관리하며, 세션을 가로지르는 것은 메모리입니다.

-   [세션 관리](../agents/session-management.md)는 에이전트가 중단된 지점에서 재개할 수 있도록 전체 대화를 영속화합니다.
-   [대화 관리](../agents/conversation-management.md)는 세션 중에 대화가 모델의 컨텍스트 윈도우 안에 유지되도록 합니다.
-   **메모리**는 과거 대화를 다시 재생하지 않고도 세션 *간에* 지속되는 지식을 전달합니다.

## 관련 문서

-   [에이전트에 장기 메모리 부여하기](overview.md) - 메모리 허브: 매니저가 하는 일과 함께 동작하는 스토어.
-   [테스트 메모리 스토어](test-memory-store.md) - 프로토타이핑과 테스트를 위한, 로컬 JSON 파일을 기반으로 한 별도 설정이 필요 없는 제공(vended) `MemoryStore`.
-   [파일 메모리 스토어](file-memory-store.md) - `Storage` 인터페이스를 기반으로 하며 주제를 인식하는 추출로 지식을 마크다운 파일로 영속화하는 제공 `MemoryStore`.
-   [Bedrock Knowledge Base 스토어](bedrock-knowledge-base.md) - Amazon Bedrock Knowledge Bases를 기반으로 한 제공 `MemoryStore`.
-   [컨텍스트 인젝터(Context Injector)](../plugins/context-injector.md) - 메모리 주입의 기반이 되는 범용 주입 플러그인.

## 관련 페이지

- [파일 메모리 스토어](file-memory-store.md) (공유 태그 1개)
- [에이전트에 장기 메모리 부여하기](overview.md) (공유 태그 1개)
- [테스트 메모리 스토어](test-memory-store.md) (공유 태그 1개)
- [Bedrock Knowledge Base 스토어](bedrock-knowledge-base.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/memory/memory_manager.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/memory/memory_manager.py)
- [harness-sdk/strands-py/src/strands/memory/types.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/memory/types.py)

