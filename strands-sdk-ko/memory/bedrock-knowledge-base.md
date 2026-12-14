> 원문: https://strandsagents.com/docs/user-guide/sdk/memory/bedrock-knowledge-base/

# Bedrock Knowledge Base 스토어

`BedrockKnowledgeBaseStore`는 [Amazon Bedrock Knowledge Bases](https://docs.aws.amazon.com/bedrock/latest/userguide/knowledge-base.html)를 기반으로 하는 [`MemoryStore`](managing-memory.md#stores)입니다.

이미 설정해 둔 지식 베이스(knowledge base)에 스토어를 연결합니다. 스토어에 지식 베이스 ID와 데이터 소스를 설정하십시오([데이터 소스 유형과 쓰기 가능 여부](#data-source-types-and-writability) 참고). 지식 베이스 ID만 지정한 스토어는 읽기 전용입니다. 스토어는 [Amazon Bedrock 모델 프로바이더](../model-providers/amazon-bedrock.md)와 동일하게 표준 AWS 자격 증명 체인으로 Bedrock에 접근합니다.

관리형(managed) 지식 베이스와 벡터(vector) 지식 베이스를 모두 지원합니다. 스토어는 연결된 유형을 감지하여 그에 맞게 Retrieve 요청을 구성하므로, 동일한 설정이 두 유형 모두에서 동작합니다(이 감지에 필요한 권한은 [필요한 IAM 권한](#required-iam-permissions)을 참고하십시오). 관리형 지식 베이스는 ACL을 인식하는 데이터 소스를 가질 수 있습니다. 문서별 접근을 구성하려면 [액세스 제어 목록](#access-control-lists)을 참고하십시오.
```python
from strands import Agent
from strands.memory import MemoryManager
from strands.vended_memory_stores import BedrockKnowledgeBaseStore

store = BedrockKnowledgeBaseStore(
    name="docs",
    description="Company documentation and policies.",
    config={"knowledge_base_id": "KB123"},
)

agent = Agent(memory_manager=MemoryManager(stores=[store]))
```
[`add_memory` 도구](managing-memory.md#memory-tools)나 [자동 추출](managing-memory.md#automatic-extraction)을 통해 메모리를 기록하려면, 스토어를 쓰기 가능으로 표시하고 수집(ingestion)을 허용하는 데이터 소스를 지정하십시오.
```python
from strands.vended_memory_stores import BedrockKnowledgeBaseStore

store = BedrockKnowledgeBaseStore(
    name="preferences",
    description="User preferences and stable facts.",
    writable=True,
    config={
        "knowledge_base_id": "KB123",
        "data_source_type": "CUSTOM",
        "data_source_id": "DS456",
    },
)
```
## 구성

### 스코프와 네임스페이스

`scope`는 하나의 지식 베이스 안에서 문서를 격리합니다. 모든 쓰기에 `scope_metadata_key`(기본값 `'namespace'`) 아래에 스탬프로 기록되고, 검색 시에는 메타데이터 필터로 적용됩니다. `name`과 달리 스코프는 라우팅 식별자가 아니므로 `MemoryManager`가 어떤 스토어를 대상으로 삼는지에는 영향을 주지 않습니다. 테넌트별 격리가 필요하면 스코프마다 스토어를 하나씩 생성하십시오. 스토어들이 연결을 공유하므로 비용이 적게 듭니다.

### 스토어 구성

바깥쪽 `BedrockKnowledgeBaseStoreConfig`는 스토어별 식별과 동작, 그리고 [공통 `MemoryStore` 필드](managing-memory.md#stores)(`name`, `description`, `max_search_results`, `writable`, `extraction`)를 담습니다.

| 필드 | 용도 |
| --- | --- |
| `config` | 지식 베이스 연결(아래 참고). `scope`만 다른 여러 스토어에서 하나를 재사용합니다. |
| `scope` | 문서를 격리하는 논리적 네임스페이스. 검색 시 메타데이터 필터로 적용되고 쓰기 시 스탬프로 기록됩니다. |
| `filter` | 명시적 검색 필터. 검색 시 자동 생성된 스코프 필터를 재정의합니다. |
| `access_control_list` | 모든 쓰기에 스탬프로 기록되는 문서 수준 ACL 항목. 데이터 소스에서 ACL 인식이 활성화된 경우 필수입니다. [액세스 제어 목록](#access-control-lists)을 참고하십시오. |
| `min_score` | 결과가 충족해야 하는 점수 하한. 점수가 높을수록 더 잘 일치하는 유사도 기반 지식 베이스에 사용합니다. [점수로 필터링](#filtering-by-score)을 참고하십시오. |
| `max_score` | 결과가 초과해서는 안 되는 점수 상한. 점수가 낮을수록 더 잘 일치하는 거리 기반 지식 베이스에 사용합니다. [점수로 필터링](#filtering-by-score)을 참고하십시오. |

### 연결 구성

안쪽 `BedrockKnowledgeBaseConfig`는 재사용 가능한 연결입니다. 어떤 지식 베이스와 데이터 소스를 사용하는지, 그리고 이들에 접근하는 데 쓰는 클라이언트를 지정합니다.

| 필드 | 용도 |
| --- | --- |
| `knowledge_base_id` | 질의하고 수집할 Bedrock Knowledge Base. 필수입니다. |
| `knowledge_base_type` | 지식 베이스 유형(`'MANAGED'`, `'VECTOR'`, `'KENDRA'`, `'SQL'`). 제공하면 초기화 중 `GetKnowledgeBase` 호출을 건너뜁니다. 생략하면 자동으로 감지합니다. |
| `data_source_type` | `'CUSTOM'`, `'S3'`, `'OTHER'`. 스토어에 쓸 수 있는지와 쓰는 방식을 결정합니다. |
| `data_source_id` | 수집 대상 데이터 소스. 쓰기에 필수입니다. |
| `s3` | S3 수집 설정(`bucket`, `prefix`). 데이터 소스 유형이 `'S3'`일 때 필수입니다. |
| `scope_metadata_key` | 스코프 필터링에 사용하는 메타데이터 속성 키. 기본값은 `'namespace'`입니다. |
| `runtime_client / agent_client` | 미리 생성한 AWS 클라이언트. 생략하면 표준 자격 증명 체인으로 기본 클라이언트를 생성합니다(에이전트 클라이언트는 첫 쓰기 시점에 지연 생성). |
| `region_name` | 스토어가 생성하는 기본 클라이언트에 대한 AWS 리전 힌트. 생략하면 boto3가 리전을 직접 결정합니다. 직접 주입한 클라이언트(`runtime_client` / `agent_client` / `s3.client`)에는 무시됩니다. |

연결이 별도의 객체이므로 한 번만 만들어 두고 스토어마다 `name`과 `scope`만 바꾸면 됩니다. 이는 하나의 지식 베이스 위에서 각 테넌트에 격리된 네임스페이스를 저렴하게 제공하는 방법입니다.
```python
from strands.vended_memory_stores import BedrockKnowledgeBaseStore

# Build the connection once, vary only name and scope per store.
connection = {
    "knowledge_base_id": "KB123",
    "data_source_type": "CUSTOM",
    "data_source_id": "DS456",
}

alice = BedrockKnowledgeBaseStore(name="alice", writable=True, scope="user-alice", config=connection)
bob = BedrockKnowledgeBaseStore(name="bob", writable=True, scope="user-bob", config=connection)
```
## 데이터 소스 유형과 쓰기 가능 여부

직접 수집을 허용하는 데이터 소스에만 쓸 수 있습니다. 스토어는 사용자가 명시적으로 선택했고 *그리고* 백엔드가 수집을 지원할 때에만 쓰기 가능합니다. 즉, 스토어가 쓰기 가능으로 표시되어 있고 데이터 소스 유형이 `'CUSTOM'` 또는 `'S3'`여야 합니다.

| 데이터 소스 유형 | 쓰기 가능 | 쓰기 동작 방식 |
| --- | --- | --- |
| `CUSTOM` | 예 | 콘텐츠를 인라인 텍스트로 수집하며, 스코프와 메타데이터는 인라인 속성으로 첨부합니다. |
| `S3` | 예 | 콘텐츠를 구성된 `s3` 버킷에 업로드하고 해당 객체를 수집합니다. `s3` 구성이 필요합니다. |
| `OTHER` | 아니요 | Confluence, SharePoint, Salesforce, Web, SQL/Redshift처럼 자체 소스에서 동기화되거나 질의 전용인 외부 백엔드. 읽기 전용입니다. |
| 생략 | 아니요 | 읽기 전용입니다. |

쓰기 가능한 `CUSTOM` 스토어에는 데이터 소스 ID가 필요합니다. 쓰기 가능한 `S3` 스토어에는 데이터 소스 ID와 `s3` 구성이 필요합니다.
```python
from strands.vended_memory_stores import BedrockKnowledgeBaseStore

store = BedrockKnowledgeBaseStore(
    name="preferences",
    writable=True,
    config={
        "knowledge_base_id": "KB123",
        "data_source_type": "S3",
        "data_source_id": "DS789",
        "s3": {"bucket": "my-agent-memories", "prefix": "memories/"},
    },
)
```
### S3 쓰기 동작 방식

S3 문서는 메타데이터를 인라인으로 담을 수 없으므로, 스코프나 메타데이터가 있으면 한 번의 쓰기로 두 개의 객체가 생성됩니다. 하나는 `.txt` 객체로 저장되는 콘텐츠이고, 다른 하나는 그 옆에 놓이는 `<object-key>.metadata.json` 사이드카입니다(S3 객체에 속성을 첨부하는 Bedrock의 규칙). 업로드는 트랜잭션이 아니므로 이후 단계가 실패하면 이미 업로드된 객체는 수집되지 않은 채 버킷에 남습니다. 이 객체는 이후 동기화에서 수집될 수도 있고, 별도로 정리할 수도 있습니다.

쓰기는 데이터 소스가 스캔하도록 구성된 위치와 상관없이 해당 객체를 직접 수집합니다. 이후 데이터 소스 동기화는 인덱스를 스캔 위치에 맞춰 조정하므로, 그 위치 밖에 기록된 메모리는 삭제된 것으로 간주되어 제거됩니다. 이 데이터 소스에 대해 주기적으로 동기화를 실행한다면, 직접 수집된 메모리가 동기화에서 살아남도록 데이터 소스가 스캔하는 버킷과 프리픽스(`s3` 구성)에 업로드하십시오.

## 검색과 수집

`search`는 Bedrock Retrieve API를 실행하여 관련성 순으로 정렬된 항목을 반환하고, `add`는 새 콘텐츠를 수집하고 그 문서 ID를 반환합니다.
```python
from strands.memory.types import SearchOptions
from strands.vended_memory_stores import BedrockKnowledgeBaseStore

store = BedrockKnowledgeBaseStore(
    name="preferences",
    writable=True,
    config={
        "knowledge_base_id": "KB123",
        "data_source_type": "CUSTOM",
        "data_source_id": "DS456",
    },
)

results = await store.search("what are my preferences?", SearchOptions(max_search_results=5))
for entry in results:
    print(entry.content, entry.metadata.get("_relevance_score"))

# add returns the new document's id (a UUID for CUSTOM, an s3:// URI for S3)
result = await store.add("User prefers aisle seats", {"category": "travel"})
print(result.document_id)
```
검색 결과 개수 상한은 호출이나 스토어에서 지정하지 않으면 기본값 `10`입니다. 이 `10` 기본값은 스토어에 대한 직접 호출에만 적용됩니다. `MemoryManager` 도구나 그 검색 메서드를 통해 접근하는 경우에는 매니저가 호출별 상한을 대신 제공합니다. 두 경로 모두에서 값을 고정하려면 스토어에 `max_search_results`를 설정하십시오.

각 항목의 `metadata`에는 문서 자체의 속성과 함께 예약된 합성 키 두 개가 포함됩니다. `_relevance_score`(Bedrock 관련성 점수)와 `_source_location`(검색 위치)입니다. `scope`를 설정하면 검색은 자동으로 해당 네임스페이스로 필터링되며, 명시적 `filter`는 스코프에서 파생된 필터를 재정의합니다. 이 비대칭은 의도된 것입니다. 명시적 `filter`는 검색에만 영향을 주고, 쓰기는 항상 `scope`로 범위를 지정합니다.

`add`가 반환하는 문서 ID는 `CUSTOM` 문서의 경우 생성된 UUID이고, `S3`의 경우 업로드된 객체의 `s3://` URI입니다. 쓰기에는 데이터 소스 ID(S3 데이터 소스에는 `s3` 구성도)가 필요하며, 구성이 없거나 읽기 전용인 상태에서 쓰면 예외가 발생합니다.

수집은 최종적 일관성(eventually consistent)을 따릅니다. 쓰기가 성공했다고 해서 콘텐츠를 즉시 검색할 수 있다는 의미는 아닙니다.

### 점수로 필터링

반환되는 결과에 점수 제한을 적용하려면 스토어에 `min_score` 또는 `max_score`를 설정하십시오. 유사도 기반 지식 베이스에서는 `min_score`를 사용해 하한 이상인 결과만 유지합니다. 거리 기반 지식 베이스에서는 `max_score`를 사용해 상한 이하인 결과만 유지합니다.

점수 지표는 지식 베이스 뒤에 있는 벡터 스토어의 속성입니다. 필터링은 검색 후에 적용되므로, 검색 결과가 `max_search_results`보다 적거나 기준을 통과하는 항목이 없으면 하나도 반환되지 않을 수 있습니다. 점수가 없는 결과는 유지됩니다.

## 추출

대화에서 메모리를 캡처하려면 쓰기 가능한 스토어에서 [자동 추출](managing-memory.md#automatic-extraction)을 활성화하십시오. 기본적으로 5턴마다 실행되며, 에이전트 자신의 모델을 사용하는 `ModelExtractor`로 클라이언트 측에서 사실을 추출합니다.
```python
from strands.vended_memory_stores import BedrockKnowledgeBaseStore

store = BedrockKnowledgeBaseStore(
    name="preferences",
    writable=True,
    extraction=True,
    config={
        "knowledge_base_id": "KB123",
        "data_source_type": "CUSTOM",
        "data_source_id": "DS456",
    },
)
```
실행 주기를 바꾸거나, 추출기를 교체하거나, 서버 측에서 추출하려면 메모리 페이지의 [자동 추출](managing-memory.md#automatic-extraction)을 참고하십시오.

## 필요한 IAM 권한

스토어가 사용하는 자격 증명은 스토어가 호출하는 Bedrock 작업을 허용해야 하며, S3 데이터 소스를 사용하는 경우 S3 쓰기도 허용해야 합니다.

-   `bedrock:Retrieve` - 검색용.
-   `bedrock:GetKnowledgeBase` - 지식 베이스 유형을 감지하기 위해 초기화 시 한 번 호출되고 이후 메모이제이션됩니다. 구성에 `knowledge_base_type`을 제공하면 필요하지 않습니다.
-   `bedrock:IngestKnowledgeBaseDocuments` - 쓰기용(`CUSTOM` 및 `S3`).
-   `s3:PutObject` - `S3` 데이터 소스에 쓸 때 필요하며, 구성된 버킷과 프리픽스에 대해 허용해야 합니다.

다음은 `CUSTOM` 데이터 소스를 기반으로 하는 쓰기 가능한 스토어의 IAM 정책 예시입니다.

```json
{
    "Version": "2012-10-17",
    "Statement": [
        {
            "Effect": "Allow",
            "Action": [
                "bedrock:Retrieve",
                "bedrock:GetKnowledgeBase",
                "bedrock:IngestKnowledgeBaseDocuments"
            ],
            "Resource": "arn:aws:bedrock:*:*:knowledge-base/KB123"
        }
    ]
}
```

`S3` 데이터 소스에는 스토어가 업로드하는 버킷과 프리픽스에 대한 `s3:PutObject`를 추가하십시오.

```json
{
    "Effect": "Allow",
    "Action": "s3:PutObject",
    "Resource": "arn:aws:s3:::my-agent-memories/memories/*"
}
```

## 액세스 제어 목록

관리형 지식 베이스 데이터 소스는 [ACL 인식](https://docs.aws.amazon.com/bedrock/latest/userguide/kb-managed-acl.html)을 활성화할 수 있으며, 이 경우 수집되는 모든 문서에 누가 검색할 수 있는지를 지정하는 액세스 제어 목록이 있어야 합니다. 모든 쓰기에 항목을 제공하려면 스토어에 `access_control_list`를 설정하십시오.
```python
from strands.vended_memory_stores import BedrockKnowledgeBaseStore

store = BedrockKnowledgeBaseStore(
    name="policies",
    writable=True,
    scope="hr",
    access_control_list=[
        {"access": "ALLOW", "name": "alice@example.com", "type": "USER"},
    ],
    config={
        "knowledge_base_id": "KB123",
        "data_source_type": "CUSTOM",
        "data_source_id": "DS456",
    },
)
```
각 항목은 `access`(`'ALLOW'` 또는 `'DENY'`), `name`(사용자의 이메일), `type`(`'USER'`)을 지정합니다. 거부(Deny)가 허용(Allow)보다 우선합니다. 이 항목은 `CUSTOM`과 `S3` 쓰기 모두에 적용됩니다. `CUSTOM` 경로에서 인라인 ACL을 사용하려면 메타데이터 속성이 최소 하나 필요합니다(`scope`가 이를 충족합니다). 하나도 없으면 스토어가 안내 메시지와 함께 예외를 발생시킵니다.

데이터 소스에서 ACL 인식이 활성화되어 있는데 `access_control_list`가 설정되지 않은 경우, 스토어는 해당 필드를 가리키는 명확한 오류를 표시합니다.

## 관련 문서

-   [메모리](overview.md) - 이 스토어가 연결되는 `MemoryManager` 개념과, 이를 통해 활성화되는 도구, 추출, 주입을 설명합니다.
-   [Amazon Bedrock](../model-providers/amazon-bedrock.md) - Bedrock 모델 프로바이더와 공유하는 자격 증명 및 리전 설정.

## 관련 페이지

- [가드레일](../safety-security/guardrails.md) (공유 태그 2개)
- [Bedrock Nova Sonic](../bidi/models/bedrock.md) (공유 태그 2개)
- [Amazon Nova](../model-providers/amazon-nova.md) (공유 태그 2개)
- [Amazon Bedrock AgentCore Runtime에 Strands Agents 배포하기](../deploy/deploy_to_bedrock_agentcore.md) (공유 태그 2개)
- [Amazon Bedrock AgentCore Runtime에 Python 배포하기](../deploy/deploy_to_bedrock_agentcore/python.md) (공유 태그 2개)
- [Amazon Bedrock AgentCore Runtime에 TypeScript 배포하기](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_bedrock_agentcore/typescript/) (공유 태그 2개)
- [AgentCore 평가](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/agentcore_evaluation_dashboard/) (공유 태그 2개)
- [에이전트가 기억하는 내용 제어하기](managing-memory.md) (공유 태그 1개)
- [파일 메모리 스토어](file-memory-store.md) (공유 태그 1개)
- [에이전트에 장기 메모리 부여하기](overview.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_memory_stores/bedrock_knowledge_base/store.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_memory_stores/bedrock_knowledge_base/store.py)

