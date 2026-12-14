# 원격 트레이스 평가 (Evaluating Remote Traces)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/how-to/trace_providers/

**한눈에 보기**

- 트레이스 프로바이더(Trace Provider)는 관측성 백엔드에서 에이전트 실행 데이터를 가져와 평가 파이프라인이 쓰는 형식으로 바꾼다.
- 프로덕션·스테이징 에이전트를 다시 실행하지 않고 기존 트레이스에 평가자를 돌릴 수 있다.
- CloudWatch, Langfuse, OpenSearch 프로바이더를 제공하며, 모두 `get_evaluation_data(session_id)` 하나로 동작한다.
- 세션 매퍼(Session Mapper)는 원시 스팬을 `Session`으로 바꾸는 역할을 하며, LangChain·OpenInference용 매퍼와 자동 감지 함수가 있다.

---

트레이스 프로바이더는 관측성(observability) 백엔드에서 에이전트 실행 데이터를 가져와 평가 파이프라인이 기대하는 형식으로 변환한다. 덕분에 프로덕션이나 스테이징 에이전트의 트레이스에 대해, 에이전트를 다시 실행하지 않고 평가자(Evaluator)를 돌릴 수 있다.

## 제공되는 프로바이더

| 프로바이더 | 백엔드 | 인증 |
|----------|---------|------|
| `CloudWatchProvider` | AWS CloudWatch Logs (Bedrock AgentCore 런타임 로그) | AWS 자격 증명 (boto3) |
| `LangfuseProvider` | Langfuse | API 키 |
| `OpenSearchProvider` | OpenSearch (자체 호스팅 또는 Amazon OpenSearch Service) | 기본 인증(Basic auth) 또는 SigV4 |

## 설치

`boto3`가 핵심 의존성이라 CloudWatch 프로바이더는 별도 설치 없이 바로 쓸 수 있다.

```bash
pip install strands-agents-evals
```

Langfuse 프로바이더를 쓰려면 선택 의존성 `langfuse` extra를 설치한다.

```bash
pip install strands-agents-evals[langfuse]
```

OpenSearch 프로바이더를 쓰려면 선택 의존성 `opensearch` extra를 설치한다.

```bash
pip install strands-agents-evals[opensearch]
```

## CloudWatch 프로바이더

`CloudWatchProvider`는 CloudWatch Logs Insights를 쿼리해 Bedrock AgentCore 런타임 로그 그룹에서 OpenTelemetry 로그 레코드를 가져온다.

### 설정

```python
from strands_evals.providers import CloudWatchProvider

# 방법 1: 로그 그룹을 직접 지정한다
provider = CloudWatchProvider(
    log_group="/aws/bedrock-agentcore/runtimes/my-agent-abc123-DEFAULT",
    region="us-east-1",
)

# 방법 2: 에이전트 이름으로 로그 그룹을 찾는다
provider = CloudWatchProvider(agent_name="my-agent", region="us-east-1")
```

`log_group`과 `agent_name` 중 하나는 반드시 지정해야 한다. `agent_name`을 쓰면 프로바이더가 `describe_log_groups`를 호출해 런타임 로그 그룹을 자동으로 찾는다.

`region` 파라미터는 지정하지 않으면 `AWS_REGION` 환경 변수, 그다음 `AWS_DEFAULT_REGION`, 마지막으로 `us-east-1` 순으로 대체값을 쓴다.

### 구성 옵션

| 파라미터 | 기본값 | 설명 |
|-----------|---------|-------------|
| `region` | `AWS_REGION` 환경 변수 | CloudWatch 클라이언트가 쓸 AWS 리전 |
| `log_group` | `None` | CloudWatch 로그 그룹 전체 경로 |
| `agent_name` | `None` | 로그 그룹을 찾는 데 쓸 에이전트 이름 |
| `lookback_days` | `30` | 며칠 전까지 트레이스를 검색할지 |
| `query_timeout_seconds` | `60.0` | Logs Insights 쿼리를 기다리는 최대 초 |

## Langfuse 프로바이더

`LangfuseProvider`는 Langfuse Python SDK로 트레이스와 관측 데이터(observation)를 가져와, 평가용 타입 스팬(typed span)으로 변환한다.

### 설정

```python
from strands_evals.providers import LangfuseProvider

# 기본적으로 환경 변수 LANGFUSE_PUBLIC_KEY / LANGFUSE_SECRET_KEY를 읽는다
provider = LangfuseProvider()

# 또는 자격 증명을 직접 넘긴다
provider = LangfuseProvider(
    public_key="pk-...",
    secret_key="sk-...",
    host="https://us.cloud.langfuse.com",
)
```

### 구성 옵션

| 파라미터 | 기본값 | 설명 |
|-----------|---------|-------------|
| `public_key` | `LANGFUSE_PUBLIC_KEY` 환경 변수 | Langfuse 공개 API 키 |
| `secret_key` | `LANGFUSE_SECRET_KEY` 환경 변수 | Langfuse 비밀 API 키 |
| `host` | `LANGFUSE_HOST` 환경 변수 또는 `https://us.cloud.langfuse.com` | Langfuse API 호스트 URL |
| `timeout` | `120` | 요청 타임아웃(초) |

## OpenSearch 프로바이더

`OpenSearchProvider`는 [opensearch-genai-observability-sdk-py](https://github.com/opensearch-project/genai-observability-sdk-py)를 사용해 OpenSearch에서 에이전트 트레이스를 가져온다. 자체 호스팅 OpenSearch 클러스터와 Amazon OpenSearch Service 모두에서 동작한다.

### 설정

```python
from strands_evals.providers import OpenSearchProvider

# 기본 인증 (자체 호스팅)
provider = OpenSearchProvider(
    host="https://localhost:9200",
    auth=("admin", "password"),
    verify_certs=False,
)

# SigV4 인증 (Amazon OpenSearch Service)
from opensearchpy import RequestsAWSV4SignerAuth
import boto3

credentials = boto3.Session().get_credentials()
auth = RequestsAWSV4SignerAuth(credentials, "us-east-1", "es")
provider = OpenSearchProvider(
    host="https://my-domain.us-east-1.es.amazonaws.com",
    auth=auth,
)
```

> **참고 (OpenSearch로 트레이스 보내기):** [OpenSearch](https://opensearch.org/)는 OTLP로 전송된 OpenTelemetry 트레이스를 저장하고 시각화할 수 있다. 자체 관리형과 관리형 배포의 설정 방법은 [OpenSearch Observability: Send Data](https://observability.opensearch.org/docs/send-data/) 가이드를 보거나, 바로 [Ingest Your First Traces](https://observability.opensearch.org/docs/get-started/quickstart/first-traces/)로 가면 된다.

### 구성 옵션

| 파라미터 | 기본값 | 설명 |
|-----------|---------|-------------|
| `host` | `https://localhost:9200` | OpenSearch 엔드포인트 URL |
| `index` | `otel-v1-apm-span-*` | 스팬 문서의 인덱스 패턴 |
| `auth` | `None` | 기본 인증용 `(username, password)` 튜플, 또는 SigV4용 `RequestsAWSV4SignerAuth` |
| `verify_certs` | `True` | TLS 인증서 검증 여부 |

## 원격 트레이스로 평가 실행하기

모든 프로바이더는 메서드가 하나뿐인 같은 `TraceProvider` 인터페이스를 구현한다.

```python
data = provider.get_evaluation_data(session_id="my-session-id")
# data["output"]     -> str (에이전트의 최종 응답)
# data["trajectory"] -> Session (트레이스와 스팬)
```

프로바이더가 돌려준 데이터를 태스크 함수로 감싸면 표준 `Experiment` 파이프라인에 그대로 넣을 수 있다.

```python
import asyncio

from strands_evals import Case, Experiment
from strands_evals.evaluators import CoherenceEvaluator, OutputEvaluator
from strands_evals.providers import CloudWatchProvider

provider = CloudWatchProvider(log_group="/aws/...", region="us-east-1")

def task(case: Case) -> dict:
    return provider.get_evaluation_data(case.input)

cases = [
    Case(
        name="session_1",
        input="my-session-id",
        expected_output="any",
    ),
]

evaluators = [
    OutputEvaluator(
        rubric="Score 1.0 if the output is coherent. Score 0.0 otherwise."
    ),
    CoherenceEvaluator(),
]

experiment = Experiment(cases=cases, evaluators=evaluators)

async def main():
    report = await experiment.run_evaluations_async(task)
    print(f"{report.overall_score:.2f} - {report.reasons}")

asyncio.run(main())
```

`LangfuseProvider`나 `OpenSearchProvider`도 같은 패턴으로 쓴다. 프로바이더 초기화 부분만 바꾸면 된다.

> 💡 **이해 포인트:** 이 패턴에서 `Case.input`에는 에이전트에게 보낼 질문이 아니라 **세션 ID**가 들어간다. 태스크 함수는 에이전트를 실행하는 대신 그 세션 ID로 이미 기록된 트레이스를 가져온다.

## 오류 처리

트레이스를 가져올 수 없으면 프로바이더는 구체적인 예외를 던진다.

```python
from strands_evals.providers import SessionNotFoundError, ProviderError

try:
    data = provider.get_evaluation_data("unknown-session")
except SessionNotFoundError:
    print("No traces found for that session")
except ProviderError:
    print("Provider unreachable or query failed")
```

| 예외 | 발생 상황 |
| --- | --- |
| `SessionNotFoundError` | 해당 세션의 트레이스를 찾지 못함 |
| `ProviderError` | 프로바이더에 연결할 수 없거나 쿼리가 실패함 |
| `TraceProviderError` | 위 두 예외의 공통 부모 클래스 |

두 예외 모두 `TraceProviderError`를 상속하므로, 이것 하나로 한꺼번에 처리할 수도 있다.

```python
from strands_evals.providers import TraceProviderError

try:
    data = provider.get_evaluation_data(session_id)
except TraceProviderError as e:
    print(f"Failed to retrieve traces: {e}")
```

## 세션 매퍼

세션 매퍼(Session Mapper)는 원시 텔레메트리 스팬을 평가자가 소비하는 `Session` 형식으로 변환한다. 프로바이더가 백엔드에서 트레이스를 가져오는 일을 맡는다면, 매퍼는 변환 로직을 맡는다. 매퍼를 직접 쓰는 경우는 보통 메모리 내 스팬(in-memory span)이나 서드파티 계측 라이브러리를 다룰 때다.

### 제공되는 매퍼

| 매퍼 | 용도 |
|--------|----------|
| `StrandsInMemorySessionMapper` | Strands Harness SDK의 메모리 내 스팬 (로컬 평가의 기본값) |
| `LangChainOtelSessionMapper` | OpenTelemetry로 계측된 LangChain 앱 |
| `OpenInferenceSessionMapper` | OpenInference로 계측된 앱 (예: Arize Phoenix) |

CloudWatch Logs 레코드는 매퍼 대신 `CloudWatchProvider`를 쓴다. 프로바이더가 레코드를 가져오는 일과 변환을 한 번에 처리한다.

### 자동 감지

OTEL 스팬에 어떤 매퍼를 써야 할지 모르겠다면 `detect_otel_mapper`를 쓴다.

```python
from strands_evals.mappers import detect_otel_mapper

# 스팬 속성을 보고 알맞은 매퍼 클래스를 반환한다
MapperClass = detect_otel_mapper(spans)
mapper = MapperClass()
session = mapper.map_to_session(spans, session_id="my-session")
```

`detect_otel_mapper`는 인스턴스가 아니라 클래스를 반환하므로, 한 번 생성한 뒤 `map_to_session`을 호출한다.

### LangChain OTEL 매퍼

Traceloop 등 OTEL 기반 계측 도구로 계측한 LangChain 애플리케이션에 쓴다.

```python
from strands_evals.mappers import LangChainOtelSessionMapper

mapper = LangChainOtelSessionMapper()
session = mapper.map_to_session(span_dicts, session_id="my-session")
```

이 매퍼는 `traceloop.entity.name` 같은 LangChain 전용 스팬 속성을 인식해 평가용 `Session` 형식으로 매핑한다.

### OpenInference 매퍼

OpenInference(Arize Phoenix, LlamaIndex 등이 사용)로 계측한 애플리케이션에 쓴다.

```python
from strands_evals.mappers import OpenInferenceSessionMapper

mapper = OpenInferenceSessionMapper()
session = mapper.map_to_session(span_dicts, session_id="my-session")
```

이 매퍼는 `openinference.span.kind` 같은 OpenInference 시맨틱 규약(semantic conventions)을 인식해 적절히 변환한다.

## 커스텀 프로바이더 구현하기

`TraceProvider`를 상속하고 `get_evaluation_data`를 구현하면 어떤 관측성 백엔드와도 연동할 수 있다.

```python
from strands_evals.providers import TraceProvider
from strands_evals.types.evaluation import TaskOutput

class MyProvider(TraceProvider):
    def get_evaluation_data(self, session_id: str) -> TaskOutput:
        # 1. 백엔드에서 트레이스를 가져온다
        # 2. Trace, Span 타입으로 구성된 Session 객체로 변환한다
        # 3. 에이전트의 최종 응답을 추출한다
        return TaskOutput(output="final response", trajectory=session)
```

반환하는 `TaskOutput`에는 다음이 들어 있어야 한다.

| 필드 | 내용 |
| --- | --- |
| **`output`** | 에이전트의 최종 응답 텍스트 |
| **`trajectory`** | 타입 스팬(`AgentInvocationSpan`, `InferenceSpan`, `ToolExecutionSpan`)을 담은 `Trace` 객체들로 구성된 `Session` 객체 |

## 관련 문서

- [시작하기(Getting Started)](../quickstart.md): 첫 평가 실험 설정
- [출력 평가자(Output Evaluator)](../evaluators/output_evaluator.md): 에이전트 응답 품질 평가
- [궤적 평가자(Trajectory Evaluator)](../evaluators/trajectory_evaluator.md): 도구 사용과 실행 경로 평가
- [유용성 평가자(Helpfulness Evaluator)](../evaluators/helpfulness_evaluator.md): 에이전트 유용성 평가

## 핵심 정리

- 트레이스 프로바이더는 관측성 백엔드에서 트레이스를 가져와, 에이전트 재실행 없이 평가할 수 있게 한다.
- `CloudWatchProvider`(기본 포함), `LangfuseProvider`(`[langfuse]` extra), `OpenSearchProvider`(`[opensearch]` extra)를 제공한다.
- 모든 프로바이더는 `get_evaluation_data(session_id)`로 `output`과 `trajectory`를 돌려주며, 태스크 함수로 감싸 `Experiment`에 넣는다.
- 예외는 `SessionNotFoundError`와 `ProviderError`이고, 둘 다 `TraceProviderError`로 한 번에 잡을 수 있다.
- 세션 매퍼는 원시 스팬을 `Session`으로 바꾸며, `detect_otel_mapper`로 알맞은 매퍼를 자동 선택할 수 있다.
- `TraceProvider`를 상속해 `TaskOutput`을 반환하면 커스텀 백엔드도 연동할 수 있다.
