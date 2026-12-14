> 원문: https://strandsagents.com/docs/user-guide/sdk/memory/file-memory-store/

# 파일 메모리 스토어(File Memory Store)

`FileMemoryStore`는 SDK의 통합 [`Storage`](../storage.md) 인터페이스를 통해 메모리를 마크다운 파일로 저장하는 [`MemoryStore`](managing-memory.md#stores)입니다. 각 토픽(topic)은 자체 `.md` 파일을 가지며, 같은 토픽에 반복해서 쓰면 덮어쓰지 않고 내용을 덧붙이므로 관련된 사실이 한곳에 쌓입니다.

이 스토어는 `Storage` 인터페이스하고만 통신하므로 어떤 백엔드든 사용할 수 있습니다. 로컬 파일, S3, 인메모리, 또는 자체 데이터베이스용으로 직접 작성한 [커스텀 백엔드](../storage.md#custom-backends)가 모두 가능합니다. [스토리지 백엔드](#storage-backend)를 참고하세요.

스토어 이름만 지정하면 기본 로컬 파일 백엔드가 나머지를 처리합니다.
```python
from strands import Agent
from strands.memory import MemoryManager
from strands.vended_memory_stores.file_memory_store import (
    FileMemoryStore,
)

store = FileMemoryStore(name="agent-memory")

agent = Agent(
    memory_manager=MemoryManager(stores=[store]),
)
```
에이전트는 곧바로 스토어에서 기억을 불러올 수 있지만, 메모리를 추가하는 방법을 켜기 전까지는 아무것도 기록되지 않습니다. `MemoryManager`에

`add_tool_config=True`

를 전달해 에이전트에 [`add_memory` 도구](managing-memory.md#memory-tools)를 제공하거나, 스토어에 `extraction`을 설정해 [자동 추출](#extraction)을 켜세요. `writable`은 설정할 필요가 없습니다. 기본값이 `true`이므로 둘 중 하나가 켜지는 즉시 스토어가 쓰기를 받아들입니다.

## 동작 방식

스토어는 스토리지의 `memory/<name>/` 네임스페이스 아래에 토픽마다 마크다운 파일 하나를 기록합니다. 콘텐츠를 추가하면 첫 줄이 파일 이름이 됩니다(슬러그화하고, 50자로 자르고, 소문자로 변환). 예를 들어 `# Travel preferences` 같은 제목은 `travel-preferences.md`가 됩니다.

같은 슬러그의 파일이 이미 있으면 스토어는 새 사실(제목 이후의 줄)을 덮어쓰지 않고 그 파일에 덧붙입니다. 덕분에 에이전트가 이미 무엇이 있는지 알 필요 없이 관련 메모리가 토픽별로 묶여 유지됩니다.

슬러그에 사용할 수 있는 문자가 없으면(예: 구두점뿐인 경우) `entry-1717459200000.md` 같은 타임스탬프 기반 이름으로 대체됩니다.

## 구성

대부분의 스토어는 `name`만 있으면 됩니다. 파일이 저장될 위치를 제어하려면 파일 작업에 사용할 `Storage` 백엔드인 `storage`를 전달합니다. 기본값은 `./.strands/`의 `LocalFileStorage`입니다([스토리지 백엔드](#storage-backend) 참고).

스토어는 [공통 `MemoryStore` 필드](managing-memory.md#stores)(`name`, `description`, `max_search_results`, `writable`, `extraction`)도 받습니다. `extraction`은 설정하기 전까지 꺼져 있습니다([추출](#extraction) 참고).

## 스토리지 백엔드

기본 `LocalFileStorage`는 작업 디렉터리를 기준으로 `./.strands/`에 기록하므로, `agent-memory`라는 이름의 스토어는 `./.strands/memory/agent-memory/`에 저장됩니다.

다른 곳에 저장하려면 백엔드를 바꿉니다. 공유 버킷에는 `S3Storage`, 일회성 실행에는 `InMemoryStorage`, 또는 커스텀 백엔드를 사용할 수 있습니다.
```python
from strands.storage import S3Storage
from strands.vended_memory_stores.file_memory_store import (
    FileMemoryStore,
)

store = FileMemoryStore(
    name="agent-memory",
    storage=S3Storage(bucket="my-memory-bucket"),
)
```
스토어는 읽고 쓰는 모든 것을 전달받은 백엔드의 `memory/<name>/` 경로 접두사로 한정합니다. 스토어를 서로 구분하는 것은 이름이 아니라 이 접두사입니다. 스토어는 그 아래의 모든 파일(하위 폴더 포함)을 나열하고 검색합니다.

-   각 스토어에는 `/`가 없는 고유한 이름을 지정하세요. `team`이라는 스토어는 `team/alice`라는 스토어의 파일도 접두사 아래에 있으므로 읽고 검색합니다.
-   같은 백엔드에서 이름이 같은 스토어는 같은 파일을 읽고 쓰며, 이들의 쓰기는 조율되지 않습니다([규모와 제약 사항](#scale-and-limitations) 참고).
-   빈 `name`은 사용하지 마세요. 스토어의 범위가 `memory/` 자체가 되어, 해당 백엔드에 있는 모든 이름 있는 스토어의 파일을 읽고 검색하게 됩니다.

예외는 내장 백엔드의 `namespace(...)`로 이미 범위를 지정한 뷰(view)입니다. 스토어는 그 뷰를 그대로 사용하며 `memory/<name>/`을 **추가하지 않으므로**, 파일이 지정한 접두사 바로 아래에 저장됩니다. 같은 뷰를 전달받은 모든 스토어는 `name`과 관계없이 같은 파일을 공유하므로, 스토어마다 자신만의 네임스페이스 뷰를 지정하세요.

주의

`namespace("")`로 만든 뷰를 전달하지 마세요. 빈 접두사는 아무것도 한정하지 않습니다. 스토어가 백엔드의 루트에서 동작하며, 같은 백엔드에 저장된 세션 등 다른 하위 시스템의 데이터를 포함해 그곳의 모든 키를 읽고 검색하게 됩니다.

## 메모리 쓰기

메모리를 직접 쓰려면 `add`를 호출합니다. 이 메서드는 콘텐츠를 저장하고, 스토어의 `memory/<name>/` 네임스페이스를 기준으로 한 파일의 키를 반환합니다. 제목 줄이 파일 이름을 결정하고, 이후 줄이 사실(fact)입니다.
```python
from strands.vended_memory_stores.file_memory_store import (
    FileMemoryStore,
)

store = FileMemoryStore(name="agent-memory")

key = await store.add(
    "# Travel preferences\n- Prefers aisle seats"
)
print(key)  # travel-preferences.md

results = await store.search("aisle seats")
for entry in results:
    print(entry.content, entry.metadata.get("score"))
```
스토어는 하나의 인스턴스를 통한 동시 쓰기를 직렬화하므로, 서로 덮어쓰지 않습니다.

## 검색

기본 검색은 키워드 토큰의 겹침 정도로 파일의 순위를 매깁니다. 쿼리에 포함된 서로 다른 단어 중 몇 개가 각 파일의 이름과 내용에 나타나는지 세어, 점수가 높은 파일을 반환합니다. "the", "is" 같은 일반적인 불용어(stop word)와 `.md` 확장자는 계산에서 제외됩니다. 사용할 수 있는 단어가 없는 쿼리는 아무것도 반환하지 않습니다.

참고

기본 검색은 의미가 아니라 정확한 단어를 매칭합니다. "seats"는 "seats"와는 일치하지만 "seat"나 "chair"와는 일치하지 않습니다. 관리형 벡터 스토어에서 임베딩 기반 시맨틱 검색을 사용하려면 [Bedrock Knowledge Base 스토어](bedrock-knowledge-base.md)를 사용하세요.

스토어의 `search`는 스토리지 백엔드의 플러그형 [검색 전략](../storage/search-strategies.md)에 위임되므로, 순위 방식을 바꾸려면 백엔드에 다른 전략을 지정하세요.
백엔드는 각 쓰기를 전략을 통해 인덱싱합니다. `Bm25SearchStrategy`는 내장 `sqlite3` FTS5 모듈을 사용해 BM25로 순위를 매깁니다. 이 전략은 연결한 이후에 기록된 콘텐츠만 인덱싱하므로, 스토어의 첫 쓰기 전에 연결하세요.

```python
from strands.storage import LocalFileStorage
from strands.storage.search import Bm25SearchStrategy
from strands.vended_memory_stores.file_memory_store import (
    FileMemoryStore,
)

strategy = Bm25SearchStrategy()
store = FileMemoryStore(
    name="agent-memory",
    storage=LocalFileStorage(search_strategy=strategy),
)

results = await store.search("aisle seats")

await strategy.close()
```

설정 방법은 [BM25 검색](../storage/search-strategies.md#bm25-search)을 참고하세요. 자체 순위 방식이 필요하면 `SearchStrategy` 인터페이스를 구현해 [커스텀 전략을 작성](../storage/search-strategies.md#writing-a-custom-strategy)할 수 있습니다. 전략에 대한 참조를 보관해 두었다가 `close()`를 호출하세요. 스토어는 전략을 대신 닫아 주지 않습니다.

## 추출

에이전트가 도구를 호출하지 않아도 대화에서 메모리를 가져오도록 [자동 추출](managing-memory.md#automatic-extraction)을 활성화합니다.
```python
from strands.vended_memory_stores.file_memory_store import (
    FileMemoryStore,
)

store = FileMemoryStore(
    name="agent-memory",
    extraction=True,
)
```
`extraction=True`로 설정하면 스토어는 **키 인식(key-aware) 추출기**를 생성합니다. 이 추출기는 스토리지에 있는 기존 토픽 파일 이름을 읽어 추출 프롬프트에 주입합니다. 그러면 모델은 새 사실이 기존 토픽에 속할 때 해당 제목을 재사용하므로, 관련 메모리가 여러 파일로 흩어지지 않고 함께 묶여 유지됩니다.
주기(cadence)나 필터만 바꾸려면 `extractor` 없이 `trigger` 또는 `filter`를 지정한 `ExtractionConfig`를 전달하세요. 스토어는 키 인식 추출기를 그대로 유지합니다.

추출기가 무엇을 가져올지 조정하려면 커스텀 `ModelExtractor`를 지정한 `ExtractionConfig`를 전달합니다.

```python
from strands.models import BedrockModel
from strands.memory.extraction.model_extractor import (
    ModelExtractor,
)
from strands.memory.extraction.types import ExtractionConfig
from strands.vended_memory_stores.file_memory_store import (
    FileMemoryStore,
)

store = FileMemoryStore(
    name="agent-memory",
    extraction=ExtractionConfig(
        extractor=ModelExtractor(
            model=BedrockModel(
                model_id="us.anthropic.claude-haiku-4-5-20251001-v1:0",
            ),
            system_prompt=(
                "Extract durable user preferences. Start each"
                " entry with a markdown heading naming its topic."
            ),
        ),
    ),
)
```

지정한 `system_prompt`는 추출기의 기본 지침을 대체하며, 추출기는 파싱할 JSON 출력 형식을 여전히 뒤에 덧붙입니다. 다만 커스텀 추출기는 키 인식 추출기를 대체하므로, 스토어가 제목 레이아웃이나 기존 토픽을 더 이상 프롬프트에 추가하지 않습니다. 스토어는 각 항목의 첫 줄로 파일 이름을 정하므로, 사실을 토픽별로 묶어 두려면 프롬프트에서 각 항목을 토픽을 나타내는 마크다운 제목으로 시작하도록 지시하세요.

스토어는 `add`는 구현하지만 `add_messages`는 구현하지 않으므로 추출이 클라이언트 측에서 실행됩니다. `ModelExtractor`가 대화에서 사실을 정제하고, 각 사실을 `add`를 통해 기록합니다.

## 규모와 제약 사항

이 스토어는 단일 에이전트 또는 소규모 팀의 작업 메모리(working memory)에 적합하며, 수백에서 수천 개 정도의 파일을 대상으로 합니다. 기본 키워드 검색은 검색할 때마다 스토어 접두사 아래의 모든 파일을 나열하고 읽으므로, 검색 비용은 파일의 수와 크기에 따라 증가합니다. 각 `add`는 대상 파일을 읽은 뒤 다시 쓰므로 쓰기 처리량은 스토리지 백엔드에 따라 달라집니다.

쓰기 잠금은 스토어 인스턴스 단위입니다. 같은 이름이나 같은 네임스페이스 뷰를 통해 같은 파일에 쓰는 별개의 인스턴스는, 하나의 프로세스든 여러 프로세스든 조율되지 않으며 마지막 쓰기가 우선합니다. 한 프로세스 안의 에이전트끼리 메모리를 공유하려면 같은 스토어 인스턴스를 전달하세요.

## 관련 문서

-   [메모리](overview.md) - 이 스토어가 연결되는 `MemoryManager` 개념과, 이를 통해 활성화되는 도구, 추출, 주입을 설명합니다.
-   [테스트 메모리 스토어](test-memory-store.md) - 프로토타이핑과 테스트를 위한, 로컬 JSON 파일 기반의 별도 설정이 필요 없는 제공형(vended) `MemoryStore`입니다.
-   [Bedrock Knowledge Base 스토어](bedrock-knowledge-base.md) - 프로덕션 워크로드를 위한, 시맨틱 검색을 지원하는 관리형 `MemoryStore`입니다.

## 관련 페이지

- [에이전트가 기억하는 내용 제어하기](managing-memory.md) (공유 태그 1개)
- [에이전트에 장기 메모리 부여하기](overview.md) (공유 태그 1개)
- [테스트 메모리 스토어](test-memory-store.md) (공유 태그 1개)
- [Bedrock Knowledge Base 스토어](bedrock-knowledge-base.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_memory_stores/file_memory_store/store.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_memory_stores/file_memory_store/store.py)

