> 원문: https://strandsagents.com/docs/user-guide/sdk/plugins/context-offloader/

# Context Offloader

`ContextOffloader` 플러그인은 큰 도구(tool) 결과가 에이전트의 컨텍스트 윈도우를 차지하지 않도록 방지합니다. 도구가 설정 가능한 토큰 임계값을 초과하는 결과를 반환하면, 플러그인은 각 콘텐츠 블록을 외부 스토리지 백엔드에 개별적으로 저장하고, 대화 내의 해당 결과를 잘라낸 미리보기와 블록별 참조(reference)로 대체합니다. 오프로드된 각 결과에는 에이전트가 필요한 데이터를 선택적으로 가져오기 위해 사용 가능한 도구를 활용하도록 안내하는 인라인 가이드가 포함됩니다.

## 문제 상황

파일 리더, API 클라이언트, 데이터베이스 쿼리와 같은 도구는 수만에서 수십만 자에 이르는 결과를 반환할 수 있습니다. 이런 큰 결과가 대화에 들어오면 다른 컨텍스트를 밀어내고 모델의 토큰 한도를 초과할 수 있습니다.

기본 [`SlidingWindowConversationManager`](../agents/conversation-management.md)는 이를 사후적으로 처리합니다. 컨텍스트가 넘친 뒤에 도구 결과를 처음과 끝 200자만 남기고 잘라냅니다. 안전망으로는 동작하지만, 이 잘라내기는 손실이 발생하며(중간 내용이 영구적으로 사라집니다) 이미 API 호출이 실패해 낭비된 뒤에 일어납니다.

`ContextOffloader`는 선제적인 접근 방식을 취합니다. 결과가 대화에 들어오기 **전에**, 도구 실행 시점에 결과를 가로채므로 오버플로 자체가 발생하지 않습니다.

## 동작 방식

각 도구 호출 후 플러그인은 결과의 토큰 수를 추정하여 `max_result_tokens` 임계값(기본값: 2,500 토큰)과 비교합니다. 결과가 임계값을 초과하면 플러그인은 다음을 수행합니다.

1.  각 콘텐츠 블록을 콘텐츠 타입을 유지한 채 설정된 스토리지 백엔드에 개별적으로 저장합니다
2.  컨텍스트 내 결과를 처음 `preview_tokens` 토큰(기본값: 1,000)과 블록별 스토리지 참조로 대체합니다

토큰 추정에는 `model.count_tokens()`를 사용합니다. 모델 프로바이더의 네이티브 카운팅 API가 있으면 이에 위임하고, 없으면 문자 수 기반 휴리스틱(텍스트는 문자 수/4, JSON은 문자 수/2)으로 대체합니다.

임계값 이하의 결과는 변경 없이 그대로 전달됩니다.

### 에이전트에게 보이는 내용

도구가 150KB의 JSON을 반환하는 경우, 에이전트에게는 다음과 같은 내용이 보입니다.

```plaintext
{"users": [{"id": 1, "name": "Alice", ...}, {"id": 2, "name": "Bob", ...},
... (first ~1,000 tokens of the result) ...

[Full content offloaded to storage - reference: a1b2c3d4]
```

텍스트가 아닌 콘텐츠의 경우, 플러그인은 결과를 설명형 플레이스홀더와 참조로 대체합니다.

| 콘텐츠 타입 | 에이전트에게 보이는 내용 |
| --- | --- |
| 텍스트 / JSON | 처음 `preview_tokens` 토큰 + 스토리지 참조 |
| 이미지 | `[image: format, N bytes]` 플레이스홀더 + 스토리지 참조 |
| 문서 | `[document: format, name, N bytes]` 플레이스홀더 + 스토리지 참조 |

## 시작하기

빠른 설정

[ContextManager](../context-management.md)에는 stash와 검색(retrieval)을 갖춘 내장 오프로딩 전략이 포함되어 있습니다. 대부분의 에이전트에서는 `ContextOffloader`를 따로 설정하는 대신 `context_manager="auto"`를 전달하십시오.

참고

`ContextOffloader`는 `context_manager`와 별도로 오프로딩을 설정하는 에이전트를 위한 것입니다. `context_manager`가 설정되어 있으면 내장 전략이 오프로딩을 처리하므로 이 플러그인은 필요하지 않습니다.

[Storage](../storage.md) 백엔드와 함께 `ContextOffloader` 인스턴스를 에이전트의 `plugins` 목록에 전달합니다.
```python
from strands import Agent
from strands.storage import InMemoryStorage
from strands.vended_plugins.context_offloader import ContextOffloader

agent = Agent(plugins=[
    ContextOffloader(storage=InMemoryStorage())
])
```
토큰 임계값을 커스터마이징하려면 다음과 같이 합니다.
```python
from strands.storage import InMemoryStorage
from strands.vended_plugins.context_offloader import ContextOffloader

agent = Agent(plugins=[
    ContextOffloader(
        storage=InMemoryStorage(),
        max_result_tokens=5_000,
        preview_tokens=2_000,
    )
])
```
### 스토리지 백엔드

`ContextOffloader`는 모든 [Storage](../storage.md) 백엔드를 받을 수 있습니다. 필요한 내구성에 따라 선택하십시오.

| 백엔드 | 영속성 | 적합한 용도 |
| --- | --- | --- |
| `InMemoryStorage` | 프로세스 수명 동안만 | 테스트, 서버리스, 단명하는 에이전트 |
| `LocalFileStorage` | 로컬 디스크 | 개발, 디버깅, 저장된 아티팩트 확인 |
| `S3Storage` | Amazon S3 | 프로덕션 워크로드, 공유 또는 내구성 있는 아티팩트 보존 |

각 백엔드의 자세한 내용과 커스텀 백엔드를 구현하는 방법은 [Storage](../storage.md)를 참고하십시오.

**제거(Eviction)**: 오프로드된 항목은 `evict_after_cycles`회의 에이전트 루프 사이클 이후 자동으로 삭제됩니다(기본값: 20). 비활성화하려면 `None`/`null`로 설정합니다.
```python
from strands import Agent
from strands.storage import InMemoryStorage
from strands.vended_plugins.context_offloader import ContextOffloader

# Default: entries evicted after 20 cycles of disuse
agent = Agent(plugins=[
    ContextOffloader(storage=InMemoryStorage())
])

# Custom eviction window
agent = Agent(plugins=[
    ContextOffloader(
        storage=InMemoryStorage(),
        evict_after_cycles=50,
    )
])

# Disable eviction
agent = Agent(plugins=[
    ContextOffloader(
        storage=InMemoryStorage(),
        evict_after_cycles=None,
    )
])
```
**로컬 파일 스토리지**: 디스크의 디렉터리에 영속화합니다.
```python
from strands.storage import LocalFileStorage
from strands.vended_plugins.context_offloader import ContextOffloader

agent = Agent(plugins=[
    ContextOffloader(
        storage=LocalFileStorage("./artifacts/"),
    )
])
```
**S3 스토리지**: Amazon S3 버킷에 영속화합니다.
```python
from strands.storage import S3Storage
from strands.vended_plugins.context_offloader import ContextOffloader

agent = Agent(plugins=[
    ContextOffloader(
        storage=S3Storage(
            "my-agent-artifacts",
            prefix="tool-results/",
        ),
    )
])
```
## 설정
| 매개변수 | 기본값 | 설명 |
| --- | --- | --- |
| `storage` | *(필수)* | 스토리지 백엔드 인스턴스 |
| `max_result_tokens` | `2_500` | 추정 토큰 수가 이 값을 초과하는 결과를 오프로드합니다 |
| `preview_tokens` | `1_000` | 컨텍스트 내 미리보기로 유지할 토큰 수 |
| `include_retrieval_tool` | `True` | 에이전트가 참조로 전체 콘텐츠를 가져올 수 있는 `retrieve_offloaded_content` 도구를 등록합니다. 기본적으로 활성화되어 있으며, 비활성화하려면 `False`로 설정합니다 |
## 검색 도구(Retrieval Tool)

이 플러그인에는 에이전트가 참조로 오프로드된 콘텐츠를 가져올 수 있게 해 주는 `retrieve_offloaded_content` 도구가 포함되어 있습니다. 이 도구는 콘텐츠를 원래 형식 그대로 반환합니다. 텍스트는 문자열로, JSON은 JSON 블록으로, 이미지는 이미지 블록으로, 문서는 문서 블록으로 반환합니다. 이 도구는 기본적으로 등록됩니다.

검색 도구는 선택적 매개변수를 통한 표적 검색을 지원하므로, 에이전트는 오프로드된 콘텐츠를 컨텍스트로 전부 다시 불러오지 않고도 검색하고 필터링할 수 있습니다.

**매개변수:**
| 매개변수 | 타입 | 설명 |
| --- | --- | --- |
| `reference` | `str` | *(필수)* 오프로드된 결과의 스토리지 참조 |
| `pattern` | `str` | grep으로 검색할 정규식 또는 키워드 |
| `line_range` | `start`와 `end` 키를 가진 `dict` | 가져올 1부터 시작하는 인덱스의 포함(inclusive) 줄 범위 |
| `context_lines` | `int` | 패턴 일치 주변의 컨텍스트 줄 수 (기본값: 5) |
**검색 모드:**

-   **패턴 검색**: `pattern`을 제공하면 정규식/키워드 일치를 grep으로 검색하며, `context_lines`를 설정할 수 있습니다
-   **줄 범위**: `line_range`를 제공하면 특정 줄 번호에 임의 접근(random access)할 수 있습니다
-   **조합**: `pattern`과 `line_range`를 모두 제공하면 특정 범위 안에서 검색합니다
-   **앞부분(Head)**: `pattern`이나 `line_range` 없이 `context_lines`만 제공하면 콘텐츠의 처음 N줄을 반환합니다
-   **전체 검색**: 선택적 매개변수를 모두 생략하면 전체를 가져옵니다 (큰 콘텐츠에는 권장하지 않음)

결과에는 후속 쿼리를 할 수 있도록 줄 번호가 포함됩니다. 큰 결과 집합은 잘리며, 검색 범위를 좁히도록 안내가 제공됩니다. 바이너리 콘텐츠는 검색할 수 없으며, 바이너리 참조에 pattern 및 line range 매개변수를 사용하면 오류가 반환됩니다.

### 검색 예시

**1\. 도구 결과가 오프로드됨 (원래 결과를 인라인으로 대체)**

```plaintext
[Offloaded: 1 blocks, ~10,000 tokens]
Tool result was offloaded to external storage due to size.
Use the preview below if it answers your question.
If you need more detail, use retrieve_offloaded_content with a reference and:
  - pattern: regex or keyword to find matching lines with context
  - line_range: { start, end } to read a specific span of lines
Retrieve full content (omit pattern/line_range) as a last resort.

{"users":[{"id":1,"name":"Alice","role":"admin"},{"id":2,"name":"Bob","role":"user"},{"id":3,"name":"Charlie","rol

[Stored references:]
  mem_1_tool-123_0 (json, 42,000 bytes)
```

**2\. 에이전트가 패턴으로 검색**

입력: `{ reference: "mem_1_tool-123_0", pattern: "admin", context_lines: 2 }`

```plaintext
[2 matches for /admin/]

   1| {
   2|   "users": [
>  3|     { "id": 1, "name": "Alice", "role": "admin" },
   4|     { "id": 2, "name": "Bob", "role": "user" },
   5|     { "id": 3, "name": "Charlie", "role": "user" },
---
  48|     { "id": 15, "name": "Dana", "role": "user" },
> 49|     { "id": 16, "name": "Eve", "role": "admin" },
  50|     { "id": 17, "name": "Frank", "role": "user" }
  51|   ]
```

**3\. 에이전트가 줄 범위를 가져옴**

입력: `{ reference: "mem_1_tool-123_0", line_range: { start: 45, end: 55 } }`

```plaintext
[Lines 45-55 of 120]

  45|     { "id": 14, "name": "Carol", "role": "user" },
  46|     { "id": 15, "name": "Dana", "role": "user" },
  47|     { "id": 16, "name": "Eve", "role": "admin" },
  48|     { "id": 17, "name": "Frank", "role": "user" },
  49|     { "id": 18, "name": "Grace", "role": "user" },
  50|     { "id": 19, "name": "Hank", "role": "member" },
  51|     { "id": 20, "name": "Ivy", "role": "user" },
  52|     { "id": 21, "name": "Jack", "role": "user" },
  53|     { "id": 22, "name": "Kate", "role": "user" },
  54|     { "id": 23, "name": "Leo", "role": "user" },
  55|     { "id": 24, "name": "Mia", "role": "user" },
```

### 검색에 다른 도구 사용하기

`LocalFileStorage`를 사용하면 에이전트는 기존 도구(셸, grep, cat 등)로 파일 시스템에서 오프로드된 콘텐츠에 직접 접근할 수 있습니다.

```plaintext
grep -n "admin" ./artifacts/mem_1_tool-123_0
cat ./artifacts/mem_1_tool-123_0 | head -50
sed -n '45,55p' ./artifacts/mem_1_tool-123_0
```

`S3Storage`를 사용하면 에이전트는 AWS CLI를 사용할 수 있습니다.

```plaintext
aws s3 cp s3://my-agent-artifacts/tool-results/mem_1_tool-123_0 - | grep -n "admin"
aws s3 cp s3://my-agent-artifacts/tool-results/mem_1_tool-123_0 - | head -50
```

`InMemoryStorage`는 외부 접근 경로가 없으므로, 내장 검색 도구가 오프로드된 콘텐츠에 접근하는 유일한 방법입니다. 이 도구를 활성화한 상태로 유지하십시오.

에이전트가 이미 이러한 도구를 잘 알고 있고 복잡한 쿼리를 위해 서로 연결해 사용할 수 있으므로 이 방식이 더 나은 경우가 많습니다. 내장 검색 도구를 비활성화하고 에이전트 자신의 도구에 의존하려면 다음과 같이 합니다.
```python
from strands.storage import LocalFileStorage
from strands.vended_tools import shell
from strands.vended_plugins.context_offloader import ContextOffloader

agent = Agent(
    tools=[shell],
    plugins=[
        ContextOffloader(
            storage=LocalFileStorage("./artifacts/"),
            include_retrieval_tool=False,
        )
    ]
)
```
## 트레이드오프

-   **미리보기 대 전체 콘텐츠**: 에이전트는 전체 결과가 아니라 미리보기를 기반으로 추론합니다. 답이 큰 결과의 깊숙한 곳에 있다면 에이전트가 놓칠 수 있습니다. 사용 사례에 맞게 `preview_tokens`를 조정하여 컨텍스트 사용량과 정보 손실 사이의 균형을 맞추십시오. 에이전트가 오프로드된 전체 콘텐츠를 대체 수단으로 가져올 수 있도록 `retrieve_offloaded_content` 도구는 기본적으로 활성화되어 있습니다. 에이전트가 스토리지 백엔드에 직접 접근할 수 있는 도구(파일 리더, 셸 등)를 이미 가지고 있다면 `include_retrieval_tool=False`로 비활성화할 수 있습니다.
-   **스토리지 비용**: `S3Storage`는 S3 PUT/GET 및 스토리지 요금이 발생합니다. `LocalFileStorage`는 큰 결과가 나올 때마다 디스크에 씁니다.
-   **제거(Eviction)**: 오프로드된 항목은 기본적으로 20번의 에이전트 루프 사이클 후 삭제됩니다(`evict_after_cycles`로 설정 가능). 제거된 콘텐츠는 영구적으로 사라집니다. 에이전트가 많은 턴이 지난 후에도 오프로드된 콘텐츠를 다시 참조한다면 값을 늘리거나 `None`/`null`을 전달하여 제거를 비활성화하십시오.
-   **대화 관리를 대체하지 않음**: 이 플러그인은 개별적인 큰 결과를 처리합니다. 여러 턴에 걸친 전체 컨텍스트 증가를 처리하려면 여전히 `SlidingWindowConversationManager` 같은 대화 매니저가 필요합니다.

## 관련 페이지

- [Built-in Modes](../context-management/built-in-modes.md) (공유 태그 2개)
- [Context Estimation](../context-management/context-estimation.md) (공유 태그 2개)
- [Context management](../context-management.md) (공유 태그 2개)
- [Custom Strategies](../context-management/custom-strategies.md) (공유 태그 2개)
- [Strategy Presets](../context-management/presets.md) (공유 태그 2개)
- [Conversation Management](../agents/conversation-management.md) (공유 태그 2개)
- [Context Injector](context-injector.md) (공유 태그 1개)
- [Coherence evaluator](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/coherence_evaluator/) (공유 태그 1개)
- [Conciseness evaluator](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/conciseness_evaluator/) (공유 태그 1개)
- [Goal success rate evaluator](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/goal_success_rate_evaluator/) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_plugins/context_offloader/plugin.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_plugins/context_offloader/plugin.py)

