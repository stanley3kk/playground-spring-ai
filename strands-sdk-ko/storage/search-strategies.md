> 원문: https://strandsagents.com/docs/user-guide/sdk/storage/search-strategies/

# 검색 전략

스토리지 백엔드는 플러그인 방식의 검색 전략(search strategy)에 위임하는 `search()` 메서드를 제공합니다. 검색 전략은

`SearchStrategy`

프로토콜/인터페이스를 구현합니다. 스토리지 백엔드와 질의 문자열을 받아, 관련도 점수가 매겨진 일치 키의 순위 목록을 반환합니다. 인덱스를 유지하는 전략은 `index()`를 사용해 쓰기가 일어날 때마다 인덱스를 점진적으로 갱신하며, 즉석에서 검색하는 전략은 이를 no-op으로 구현하거나 생략합니다.

제공되는 모든 백엔드는 기본적으로 `KeywordSearchStrategy`를 사용합니다. 이를 바꾸려면 기본 제공 백엔드의 `search_strategy` 매개변수로 다른 전략을 전달하세요.

## KeywordSearchStrategy

두 SDK에 모두 포함된 기본 전략입니다. 질의를 소문자 단어로 토큰화하고 스토리지의 모든 키를 읽은 다음, 키와 콘텐츠에 나타나는 서로 다른 질의 토큰의 개수로 각 항목의 점수를 매깁니다. 인덱스, 임베딩 모델, 외부 의존성이 필요 없습니다.
```python
from strands.storage import LocalFileStorage
from strands.storage.search import KeywordSearchStrategy

strategy = KeywordSearchStrategy()
storage = LocalFileStorage("./my-data/")
results = await strategy.search(
    storage, "dark mode toggle"
)
```
키워드 검색은 검색할 때마다 모든 항목을 읽기 때문에 중소 규모의 스토어(최대 수천 개의 키)에 가장 적합합니다. 더 큰 스토어에는 BM25 전략을 사용하세요.

## BM25 검색

SQLite 역인덱스(inverted index)를 기반으로 하는 BM25 전문(full-text) 검색입니다. 용어 빈도, 역문서 빈도, 문서 길이 정규화로 결과의 점수를 매기므로, 대규모 스토어에서 키워드 중복 방식보다 훨씬 나은 관련도 순위를 제공합니다. 인덱스 파일을 스토리지 디렉터리 옆의 호스트 파일 시스템에 보관하기 때문에 `LocalFileStorage`에서만 동작합니다. 같은 이유로 샌드박스 처리된 `LocalFileStorage`에서는 사용할 수 없으며, 이 경우에는 모든 백엔드에서 동작하는 키워드 검색을 사용하세요.
`Bm25SearchStrategy`는 내장 `sqlite3` FTS5 모듈을 사용하므로 외부 의존성이 없습니다. 쓰기 시점에 항목을 인덱싱하고 스토리지를 다시 스캔하지 않으므로, 전략을 연결한 이후에 기록된 콘텐츠만 검색할 수 있습니다(백필(backfill)은 없습니다).

```python
from strands.storage import LocalFileStorage
from strands.storage.search import Bm25SearchStrategy

strategy = Bm25SearchStrategy()
storage = LocalFileStorage(
    "./memory/", search_strategy=strategy
)

await storage.write(
    "auth.md",
    b"OAuth2 authentication flow",
)
results = await storage.search("authentication")

await strategy.close()
```

이 전략은 스토리지 디렉터리 옆에 SQLite 데이터베이스를 유지합니다. 전략이 더 이상 필요하지 않으면 `close()`를 호출하여 데이터베이스 연결을 해제하세요.

## 스토리지 백엔드에 전략 전달하기

모든 기본 제공 백엔드(`InMemoryStorage`, `LocalFileStorage`, `S3Storage`)는 `search_strategy` 매개변수를 받습니다. 이 값을 설정하면 쓰기가 일어날 때 전략의 `index()` 메서드가 자동으로 호출되고, `search()`는 기본 키워드 스캔 대신 해당 전략에 위임됩니다.
```python
from strands.storage import LocalFileStorage
from strands.storage.search import Bm25SearchStrategy

storage = LocalFileStorage(
    "./memory/",
    search_strategy=Bm25SearchStrategy(),
)
```
## 사용자 정의 전략 작성하기

결과를 원하는 방식으로 순위 매기려면

`SearchStrategy`

를 직접 구현하세요. `search()` 메서드는 스토리지 백엔드와 질의를 받아

`StorageSearchResult`

항목(키, 점수, 그리고 선택적으로 저장된 바이트)을 가장 잘 일치하는 순서로 반환합니다. 전략이 모든 백엔드에서 동작하도록, 전달받은 스토리지의 `list()`와 `read()`로 항목을 읽으세요. 검색 중에 이미 항목의 바이트를 읽었다면 결과에 `data`로 포함시켜 호출자가 항목을 다시 읽지 않아도 되게 하세요.

전략이 벡터 스토어나 전문 인덱스처럼 자체 인덱스를 유지한다면 `index()`에서 이를 갱신하세요. 백엔드는 쓰기가 일어날 때마다 키와 저장된 바이트를 인자로 이 메서드를 호출합니다.

아래 예제는 정확한 질의 구문이 나타나는 빈도에 따라 항목의 순위를 매깁니다.
`SearchStrategy`는 프로토콜이므로 비동기 `index()`와 `search()` 메서드를 가진 클래스라면 상속 없이도 동작합니다. `index()`는 필수이며, 즉석에서 검색하는 전략은 이를 no-op으로 구현합니다.

```python
from typing import Any

from strands.storage import InMemoryStorage, Storage
from strands.storage.search import StorageSearchResult

class PhraseSearchStrategy:
    """Rank entries by how often the exact query phrase appears."""

    async def index(
        self, storage: Storage, key: str, data: bytes, **kwargs: Any
    ) -> None:
        pass  # Searches on the fly, so there is nothing to index.

    async def search(
        self, storage: Storage, query: str, **kwargs: Any
    ) -> list[StorageSearchResult]:
        phrase = query.strip().lower()
        if not phrase:
            return []
        results = []
        for key in await storage.list(""):
            data = await storage.read(key)
            if data is None:
                continue
            text = data.decode("utf-8", errors="replace")
            count = text.lower().count(phrase)
            if count:
                results.append(
                    StorageSearchResult(key=key, score=count, data=data)
                )
        results.sort(key=lambda result: result.score, reverse=True)
        return results

storage = InMemoryStorage(search_strategy=PhraseSearchStrategy())
```

샌드박스 처리된 `LocalFileStorage`에 전략을 전달하려면 `KeywordSearchStrategy`처럼 클래스에 `requires_host_fs: Literal[False] = False`를 선언하세요. 이를 선언하지 않은 전략을 샌드박스 처리된 `LocalFileStorage`에 전달하면 타입 검사기가 거부합니다. 전략이 호스트 파일 시스템을 직접 읽거나 쓴다면 `Bm25SearchStrategy`처럼 `requires_host_fs: Literal[True] = True`를 대신 선언하세요. 이 경우 샌드박스가 설정되면 `LocalFileStorage`가 `ValueError`를 발생시킵니다.

## 관련 페이지

- [스토리지](../storage.md) (공유 태그 1개)
- [대화 관리](../agents/conversation-management.md) (공유 태그 1개)
- [세션 관리](../bidi/session-management.md) (공유 태그 1개)
- [세션 간 상태 유지하기](../agents/session-management.md) (공유 태그 1개)
- [상태 관리](../agents/state.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/storage/search/types.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/storage/search/types.py)
- [harness-sdk/strands-py/src/strands/storage/search/keyword.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/storage/search/keyword.py)
- [harness-sdk/strands-py/src/strands/storage/search/bm25.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/storage/search/bm25.py)

