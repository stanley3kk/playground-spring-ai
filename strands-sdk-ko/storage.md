> 원문: https://strandsagents.com/docs/user-guide/sdk/storage/

# 스토리지

에이전트 상태를 재시작 후에도 유지하려면, 이를 필요로 하는 플러그인에 Storage 백엔드를 전달합니다. 백엔드는 한 번만 선택하면 되며, [Context Offloader](plugins/context-offloader.md)나 [메모리](memory/overview.md) 같은 사용 측 컴포넌트가 나머지를 처리합니다. 영속성 백엔드를 문서화하는 곳은 이 페이지 한 곳뿐입니다.

[세션 관리](agents/session-management.md)는 두 SDK 모두에서 같은 방식으로 Storage 백엔드를 조합합니다. TypeScript의 `SessionManager`와 Python의 권장 `SnapshotSessionManager`는 모두 전달받은 Storage 백엔드를 통해 스냅샷을 저장합니다. Python의 리포지토리 기반 매니저(`FileSessionManager`, `S3SessionManager`)는 예외입니다. 이들은 Storage 백엔드를 거치지 않고 스토리지를 직접 구성하며, 이 차이는 세션 관리 페이지에 설명되어 있습니다.

SDK는 세 가지 백엔드를 제공합니다. 데이터를 어디에 보관해야 하는지에 따라 선택하세요.

| 백엔드 | 데이터 위치 | 적합한 용도 |
| --- | --- | --- |
| `InMemoryStorage` | 프로세스 메모리 | 테스트, 수명이 짧은 에이전트 |
| `LocalFileStorage` | 로컬 파일 시스템 | 개발, 단일 머신 |
| `S3Storage` | Amazon S3 | 프로덕션, 다중 인스턴스 |

## 에이전트 수준 스토리지

가장 간단한 방법입니다. Agent에 스토리지 백엔드 하나를 전달하면 하위 시스템들이 그 백엔드에서 값을 가져와 사용합니다.
```python
from strands import Agent
from strands.session import SnapshotSessionManager
from strands.storage import S3Storage

storage = S3Storage("my-bucket", prefix="agents/prod/")

agent = Agent(
    storage=storage,
    session_manager=SnapshotSessionManager("my-session"),
    context_manager="auto",
)
```
세션 매니저와 컨텍스트 오프로더(context offloader)는 별도 연결 없이 같은 백엔드에서 읽습니다. 각 하위 시스템은 키를 자동으로 네임스페이스로 구분하므로(세션은 `session/`, 오프로드된 콘텐츠는 `offloader/`) 데이터가 충돌하지 않습니다.

## 플러그인별 스토리지

하위 시스템마다 다른 백엔드가 필요하다면 플러그인에 스토리지를 직접 전달합니다. 이렇게 하면 해당 플러그인에 한해 에이전트 수준 기본값이 재정의됩니다.
```python
from strands import Agent
from strands.session import SnapshotSessionManager
from strands.storage import InMemoryStorage, S3Storage
from strands.vended_plugins.context_offloader import ContextOffloader

agent = Agent(
    session_manager=SnapshotSessionManager(
        "my-session", storage=S3Storage("my-bucket")
    ),
    plugins=[ContextOffloader(storage=InMemoryStorage())],
)
```
## 우선순위

각 하위 시스템의 스토리지는 다음 순서로 결정됩니다.

1.  **명시적 지정**: 플러그인에 직접 전달한 스토리지
2.  **에이전트 수준**: 에이전트의 `storage` 파라미터(자동으로 네임스페이스가 적용됨)
3.  **폴백(Fallback)**: Context Offloader는 `InMemoryStorage`, Session Manager는 Python에서 `LocalFileStorage`, TypeScript에서는 오류

참고

Python `SessionManager`는 더 이상 사용되지 않으며(deprecated), 전달된 `Storage` 파라미터를 사용하지 않습니다. 에이전트 수준 스토리지를 활용하려면 Python에서는 `SnapshotSessionManager`를, TypeScript에서는 `SessionManager`를 사용하세요.

## 내장 백엔드

### InMemoryStorage

데이터가 프로세스 메모리에 보관됩니다. 필수 생성자 인자가 없습니다. 빠르고 별도 설정이 필요 없지만, 프로세스가 종료되면 사라집니다.
```python
from strands.storage import InMemoryStorage

storage = InMemoryStorage()
```
### LocalFileStorage

각 키는 기준 디렉터리 아래의 파일 하나가 됩니다. 쓰기는 원자적(atomic)으로 수행됩니다(임시 파일 작성 후 이름 변경).

| 파라미터 | 기본값 | 설명 |
| --- | --- | --- |
| `base_dir` | `"./.strands/"` | 루트 디렉터리 |
| `sandbox` | `None`/`undefined` | 선택적 [샌드박스](sandbox.md) |
```python
from strands.storage import LocalFileStorage

storage = LocalFileStorage("./my-data/")
```
생성 후에 `for_sandbox(sandbox)`로 샌드박스를 바인딩할 수도 있으며, 이 메서드는 샌드박스를 통해 동작하는 새 인스턴스를 반환합니다.

### S3Storage

데이터를 S3 버킷의 객체로 저장합니다. AWS SDK는 지연 로딩(lazy loading)되므로, `S3Storage`를 생성하지 않는 애플리케이션은 아무 비용도 부담하지 않습니다.

| 파라미터 | 기본값 | 설명 |
| --- | --- | --- |
| `bucket` | *(필수)* | S3 버킷 이름 |
| `prefix` | `""` | 키 접두사(버킷 내 네임스페이스) |
| `region_name` | `None`/`undefined` | AWS 리전 재정의 |
| `boto_session` | `None`/`undefined` | 미리 구성된 클라이언트 |
```python
from strands.storage import S3Storage

storage = S3Storage("my-bucket", prefix="agents/prod/")
```
#### 필요한 S3 권한

`S3Storage`가 사용하는 자격 증명에는 다음 권한이 필요합니다.

-   `s3:PutObject`: 데이터 생성 및 업데이트
-   `s3:GetObject`: 데이터 조회
-   `s3:DeleteObject`: 데이터 삭제
-   `s3:ListBucket`: 구성된 접두사 아래의 키 목록 조회

다음 정책은 버킷 하나에 대해 필요한 권한을 부여합니다.

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": ["s3:PutObject", "s3:GetObject", "s3:DeleteObject"],
      "Resource": "arn:aws:s3:::my-agent-sessions/*"
    },
    {
      "Effect": "Allow",
      "Action": "s3:ListBucket",
      "Resource": "arn:aws:s3:::my-agent-sessions"
    }
  ]
}
```

리전과 미리 구성된 클라이언트를 함께 전달할 수 없으므로, 둘 중 하나만 선택하세요.

## 커스텀 백엔드

네 개의 비동기 메서드(`write, read, delete, list`)를 구현하면, `Storage`를 받는 모든 곳에 해당 클래스를 전달할 수 있습니다. Python에서 `Storage`는 [프로토콜](https://strandsagents.com/docs/api/python/strands.storage.storage#Storage)이고, TypeScript에서는 [인터페이스](https://strandsagents.com/docs/api/typescript/Storage/)를 구현합니다.

커뮤니티 백엔드는 핵심 네 가지 외에 메서드를 추가할 수 있습니다(예: 벡터 유사도를 위한 `search`, DynamoDB 같은 데이터베이스를 위한 구조화된 쿼리). 기본적인 영속성만 필요한 플러그인은 표준 메서드 네 개를 사용하고, 더 풍부한 접근이 필요한 플러그인은 백엔드가 제공하는 추가 인터페이스가 있는지 확인해 사용할 수 있습니다.

에이전트 수준 스토리지를 사용하면 각 하위 시스템이 자동으로 자신만의 접두사(`session/`, `offloader/`) 아래로 키 범위를 한정하므로 충돌을 걱정할 필요가 없습니다. 에이전트 수준 스토리지를 사용하는 커스텀 플러그인을 작성한다면, 다음을 호출해

`storage.namespace('my-prefix/')`

자신만의 접두사를 확보하고 다른 하위 시스템과 겹치지 않게 하세요.

## 다음 단계

-   [검색 전략](storage/search-strategies.md): 저장된 콘텐츠에 키워드, BM25 또는 커스텀 검색을 연결합니다
-   [Context Offloader](plugins/context-offloader.md): 큰 도구 결과를 오프로드합니다
-   [세션 관리](agents/session-management.md): 재시작 후에도 대화를 유지합니다
-   [샌드박스](sandbox.md): Storage I/O를 샌드박스 환경으로 라우팅합니다

## 관련 페이지

- [검색 전략](storage/search-strategies.md) (공유 태그 1개)
- [대화 관리](agents/conversation-management.md) (공유 태그 1개)
- [세션 관리](bidi/session-management.md) (공유 태그 1개)
- [세션 간 상태 유지하기](agents/session-management.md) (공유 태그 1개)
- [상태 관리](agents/state.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/storage/storage.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/storage/storage.py)
- [harness-sdk/strands-py/src/strands/storage/in_memory_storage.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/storage/in_memory_storage.py)
- [harness-sdk/strands-py/src/strands/storage/local_file_storage.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/storage/local_file_storage.py)
- [harness-sdk/strands-py/src/strands/storage/s3_storage.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/storage/s3_storage.py)

