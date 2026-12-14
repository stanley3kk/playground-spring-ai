> 원문: https://strandsagents.com/docs/user-guide/sdk/memory/test-memory-store/

# Test Memory Store

`TestMemoryStore`는 JSON 파일을 기반으로 하는 [`MemoryStore`](managing-memory.md#stores)입니다. 별도의 설정이나 프로비저닝된 리소스가 필요 없으므로, 한 줄로 에이전트에 메모리를 부여하고 프로토타이핑이나 테스트 작성을 위해 회상(recall), 주입(injection), 추출(extraction)을 시험해 볼 수 있습니다.

기본적으로 디스크에 저장하므로 별도 설정 없이도 에이전트가 재시작 후에도 기억합니다. 스토어 이름만 지정하면 됩니다.
```python
from strands import Agent
from strands.memory import MemoryManager
from strands.vended_memory_stores.test_memory_store import TestMemoryStore

# Persists to ~/.strands/memory/notes.json by default. Survives restarts.
store = TestMemoryStore(name="notes")

agent = Agent(memory_manager=MemoryManager(stores=[store]))
```
읽기 전용인 관리형 스토어와 달리 이 스토어는 기본적으로 쓰기가 가능합니다. 따라서 [`add_memory` 도구](managing-memory.md#memory-tools)와 [자동 추출](managing-memory.md#automatic-extraction)을 활성화하는 즉시, 먼저 데이터 소스를 설정할 필요 없이 바로 동작합니다.

이 스토어는 프로토타이핑과 테스트에 적합하며 프로덕션 코퍼스에는 적합하지 않습니다. 쓰기마다 파일 전체를 다시 쓰고, 회상은 의미 기반이 아니라 키워드 매칭이기 때문입니다. 프로덕션 백엔드에는 [Bedrock Knowledge Base 스토어](bedrock-knowledge-base.md)를 사용하세요.

## 영속성과 위치

스토어는 `name`에서 파일 이름을 만들어 `~/.strands/memory/<store-name>.json`에 기록합니다. 파일이 저장될 위치를 직접 제어하려면 명시적인 `path`를 지정하고, 메모리에만 존재하는 스토어를 쓰려면 영속성을 끄세요.
```python
from strands.vended_memory_stores.test_memory_store import TestMemoryStore

# Ephemeral: nothing is written to disk, and a fresh instance forgets everything.
scratch = TestMemoryStore(name="notes", persist=False)

# Explicit file location instead of the default under ~/.strands/memory/.
project = TestMemoryStore(name="notes", path="./notes.json")
```
파일을 남기지 않고 회상과 랭킹만 사용하고 싶은 테스트나 일회성 실행에는 `persist=False`를 사용하세요. 기본값(디스크에 영속화)은 재시작 후에도 유지되는 메모리라는 기능을 보여 주는 설정입니다.

영속성은 SDK의 `Storage` 인터페이스 위에서 동작합니다. `persist=False`는 인메모리 백엔드를 사용하고, 디스크에 영속화할 때는 로컬 파일 백엔드를 사용합니다. 위의 설정이 구성할 전부이며, 백엔드는 스토어가 알아서 선택합니다.

디스크에 저장되는 형식은 Python SDK와 TypeScript SDK가 공유합니다. 레코드는 같은 키와 타임스탬프 형식을 사용하므로, 한쪽 SDK가 쓴 파일을 다른 쪽에서 읽을 수 있습니다.

## 구성

`TestMemoryStore`는 [공통 `MemoryStore` 필드](managing-memory.md#stores)(`name`, `description`, `max_search_results`, `writable`, `extraction`)에 더해 두 가지 고유 필드를 가집니다.

| 필드 | 용도 |
| --- | --- |
| `persist` | 항목을 디스크에 기록할지 여부입니다. 기본값은 켜짐이며 `path`로 플러시합니다. 끄면 항목은 메모리에만 남고 프로세스가 종료될 때 사라집니다. |
| `path` | 백업 JSON 파일의 전체 경로입니다. 기본값은 `~/.strands/memory/<store-name>.json`입니다. 영속성이 꺼져 있으면 무시됩니다. |

여기서 `writable`은 기본적으로 켜져 있습니다. 생성 시 빈 `name`, 빈 `path`, 또는 `1` 미만의 `max_search_results`는 거부됩니다.

## 회상(Recall)

`search`는 어휘 겹침(lexical overlap)으로 항목의 순위를 매깁니다. 쿼리의 서로 다른 단어 중 각 항목의 내용에 몇 개가 나타나는지 세어 점수가 높은 항목부터 반환하며, 동점이면 가장 최근 항목이 앞에 옵니다. 각 결과는 이 개수를 예약된 `_relevanceScore` 메타데이터 키에 담고 있습니다. 사용할 수 있는 단어가 없는 쿼리는 아무것도 반환하지 않습니다.

참고

회상은 의미 기반 검색이 아니라 키워드 매칭입니다. 쿼리 단어는 동의어가 아니라 같은 단어에만 매칭되므로, "seat"로 "chair"에 대한 항목을 찾을 수 없습니다. 관리형 벡터 스토어에서 임베딩 기반 의미 검색이 필요하면 [Bedrock Knowledge Base 스토어](bedrock-knowledge-base.md)를 사용하세요.

## 메모리 쓰기

`add`는 하나의 콘텐츠를 저장하고 해당 id를 반환합니다. 동일한 콘텐츠는 중복 제거됩니다. 같은 내용을 다시 쓰면 두 번째 사본을 저장하는 대신 기존 레코드의 id를 반환하므로, 추출 과정에서 수행될 수 있는 최소 한 번(at-least-once) 재시도로 중복이 쌓이지 않습니다.
```python
from strands.vended_memory_stores.test_memory_store import TestMemoryStore

store = TestMemoryStore(name="notes")

# add returns the id of the stored (or already-present, on dedup) record.
result = await store.add("User prefers aisle seats", {"category": "travel"})
print(result.id)

results = await store.search("which seats does the user prefer?")
for entry in results:
    print(entry.content, entry.metadata.get("_relevanceScore"))
```
`writable=False`로 생성된 스토어에 쓰거나 빈 콘텐츠를 추가하면 예외가 발생합니다. 백업 디렉터리에 접근할 수 없거나 쓸 수 없는 경우에도 쓰기에서 예외가 발생하며, 예외에는 백업 파일이 명시됩니다.

## 추출(Extraction)

에이전트가 도구를 호출하지 않아도 대화에서 메모리를 캡처하려면 [자동 추출](managing-memory.md#automatic-extraction)을 활성화하세요.
```python
from strands.vended_memory_stores.test_memory_store import TestMemoryStore

store = TestMemoryStore(
    name="notes",
    extraction=True,  # distill facts from the conversation, every 5 turns
)
```
이 스토어는 `add`를 구현하지만 `add_messages`는 구현하지 않으므로, 추출은 클라이언트 측에서 실행됩니다. `ModelExtractor`가 대화에서 사실(fact)을 추려 내고 각각을 `add`로 기록합니다. 실행 주기를 바꾸거나 추출기를 교체하려면 메모리 페이지의 [자동 추출](managing-memory.md#automatic-extraction)을 참고하세요.

## 규모와 제한 사항

`add`를 호출할 때마다 현재 파일을 읽고 전체를 다시 쓰며, 쓰기 도중 크래시가 나도 불완전한 파일이 남지 않도록 원자적으로(atomically) 교체합니다. 이 설계는 프로토타이핑과 개인용 메모리(수백에서 수천 개 이하의 항목)에 적합하며 프로덕션 코퍼스에는 적합하지 않습니다. 대규모이거나 처리량이 높은 워크로드에는 [Bedrock Knowledge Base 스토어](bedrock-knowledge-base.md) 같은 관리형 스토어를 사용하세요.

하나의 스토어 인스턴스에 대한 동시 `add` 호출은 직렬화되므로 서로를 덮어쓰지 않습니다. 같은 파일에 쓰는 별개의 인스턴스나 프로세스는 조율되지 않으므로, 두 개 이상이 같은 파일을 가리키지 않도록 하세요. 마지막 쓰기가 우선합니다. 손상되었거나 형식이 잘못된 백업 파일은 잘못된 데이터를 반환하는 대신 예외를 발생시키며, 파일이 없으면 빈 상태로 시작합니다.

## 관련 문서

-   [메모리](overview.md) - 이 스토어가 연결되는 `MemoryManager` 개념과, 이를 통해 활성화되는 도구, 추출, 주입을 설명합니다.
-   [파일 메모리 스토어](file-memory-store.md) - `Storage` 인터페이스 기반의 제공(vended) `MemoryStore`로, 주제를 인식하는 추출과 함께 지식을 마크다운 파일로 영속화합니다.
-   [Bedrock Knowledge Base 스토어](bedrock-knowledge-base.md) - 프로덕션 워크로드를 위한, 의미 검색을 지원하는 관리형 `MemoryStore`입니다.

## 관련 페이지

- [에이전트가 기억하는 내용 제어하기](managing-memory.md) (공유 태그 1개)
- [파일 메모리 스토어](file-memory-store.md) (공유 태그 1개)
- [에이전트에 장기 메모리 부여하기](overview.md) (공유 태그 1개)
- [Bedrock Knowledge Base 스토어](bedrock-knowledge-base.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_memory_stores/test_memory_store/store.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_memory_stores/test_memory_store/store.py)

