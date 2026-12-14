# 실패 탐지 (Failure Detection)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/detectors/failure_detection/

**한눈에 보기**

- `detect_failures`는 에이전트 실행 `Session`을 LLM으로 분석해 환각, 도구 에러, 정책 위반, 반복 행동 같은 의미적 실패를 찾는다.
- 20개 이상의 카테고리로 이뤄진 실패 분류 체계(taxonomy)에 따라 스팬마다 실패를 분류하고, 신뢰도와 근거를 붙여 돌려준다.
- `confidence_threshold`(`LOW`/`MEDIUM`/`HIGH`)로 민감도를 조절한다.
- 컨텍스트 한도를 넘는 세션은 겹치는 청크로 나눠 분석한 뒤 병합한다.

---

`detect_failures`는 에이전트 실행 `Session`을 분석해 환각(hallucination), 도구 에러, 정책 위반, 반복 행동 등의 의미적 실패를 찾아낸다. LLM이 각 스팬(span)을 20개 이상의 카테고리로 된 실패 분류 체계에 비춰 평가하고, 스팬 위치·실패 카테고리·신뢰도·근거를 담은 구조화된 결과를 돌려준다.

## 주요 기능

- **20개 이상의 실패 카테고리**: 실행 에러, 환각, 도구 오용, 오케스트레이션 에러 등을 다룬다
- **신뢰도 기반 필터링**: `ConfidenceLevel.LOW`, `MEDIUM`, `HIGH` 임곗값으로 결과를 거른다
- **자동 청킹(chunking)**: 컨텍스트 한도를 넘는 세션은 토큰 수 기준으로 겹치는 청크로 나눠 각각 분석한 뒤 병합한다
- **견고한 파싱**: LLM 출력이 깨져도 우아하게 처리한다. 잘못된 청크는 프로그램을 죽이지 않고 빈 결과를 반환한다

## 언제 쓰는가

다음이 필요할 때 `detect_failures`를 쓴다.

- 에이전트 트레이스에서 **구체적인 실패 지점 식별**
- 표준화된 분류 체계로 **실패 분류**
- 신뢰도 임곗값으로 **심각도별 필터링**
- 실패 결과를 **근본 원인 분석**(`analyze_root_cause`)에 넘기기

탐지와 분석을 한 번에 하려면 [`diagnose_session`](diagnosis.md)을 쓴다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|----------|-----------|------|--------|------|
| `session` | 필수 | `Session` | – | 분석할 트레이스와 스팬을 담은 Session 객체 |
| `confidence_threshold` | 선택 | `ConfidenceLevel` | `ConfidenceLevel.LOW` | 결과에 포함할 최소 신뢰도. 숫자 임곗값으로 `LOW` = 0.5, `MEDIUM` = 0.75, `HIGH` = 0.9에 대응한다 |
| `model` | 선택 | `Model \| str \| None` | `None` (Bedrock의 Claude Sonnet 사용) | 분석에 쓸 모델. `Model` 인스턴스, Bedrock 모델 ID 문자열, 또는 기본값을 쓰는 `None`을 줄 수 있다 |

## 기본 사용법

```python
from strands_evals.detectors import detect_failures

# session은 트레이스 제공자나 인메모리 매퍼에서 얻은 Session 객체다
result = detect_failures(session)

print(f"Session: {result.session_id}")
print(f"Failures found: {len(result.failures)}")

for failure in result.failures:
    print(f"\nSpan: {failure.span_id}")
    for i, cat in enumerate(failure.category):
        print(f"  [{failure.confidence[i]:.0%}] {cat}")
        print(f"    {failure.evidence[i]}")
```

## 신뢰도로 필터링하기

`confidence_threshold`로 민감도를 조절한다.

```python
from strands_evals.detectors import ConfidenceLevel

# 높은 정밀도: LLM이 매우 확신하는 실패만 포함한다
result = detect_failures(session, confidence_threshold=ConfidenceLevel.HIGH)

# 중간: 정밀도(precision)와 재현율(recall)의 균형
result = detect_failures(session, confidence_threshold=ConfidenceLevel.MEDIUM)

# 낮음(기본값): LLM이 표시한 것을 모두 포함한다
result = detect_failures(session, confidence_threshold=ConfidenceLevel.LOW)
```

임곗값은 각 스팬 안에서 **카테고리 단위**로 적용된다. 예를 들어 한 스팬에 카테고리가 두 개(하나는 높은 신뢰도, 하나는 낮은 신뢰도) 있고 `confidence_threshold=ConfidenceLevel.HIGH`라면, 높은 신뢰도 카테고리만 남는다.

> 💡 **이해 포인트:** 즉 필터링은 "스팬 전체를 버릴지 말지"가 아니라 "스팬 안의 카테고리 하나하나를 남길지 말지"로 동작한다. 같은 스팬이라도 임곗값에 따라 붙는 카테고리 개수가 달라질 수 있다.

## 원격 트레이스와 함께 쓰기

트레이스 제공자(trace provider)와 조합하면 운영 중인 에이전트 세션을 분석할 수 있다.

```python
from strands_evals.providers import CloudWatchProvider
from strands_evals.detectors import detect_failures, ConfidenceLevel

provider = CloudWatchProvider(agent_name="my-agent", region="us-east-1")
data = provider.get_evaluation_data(session_id="session-123")

result = detect_failures(data.trajectory, confidence_threshold=ConfidenceLevel.MEDIUM)

for failure in result.failures:
    print(f"[{failure.category[0]}] {failure.evidence[0]}")
```

## 커스텀 모델

```python
from strands.models.bedrock import BedrockModel
from strands_evals.detectors import detect_failures

model = BedrockModel(model_id="global.anthropic.claude-sonnet-5")
result = detect_failures(session, model=model)
```

## 출력 구조

`detect_failures`는 `FailureOutput`을 반환한다.

```python
class FailureOutput(BaseModel):
    session_id: str
    failures: list[FailureItem]

class FailureItem(BaseModel):
    span_id: str          # 실패가 발생한 스팬
    category: list[str]   # 실패 분류
    confidence: list[float]  # 카테고리별 신뢰도 (0.0–1.0)
    evidence: list[str]   # 카테고리별 근거
```

한 스팬에 실패 카테고리가 여러 개 붙을 수 있다. `category`, `confidence`, `evidence` 리스트는 원소 단위로 정렬돼 있어서 `category[i]`는 `confidence[i]`, `evidence[i]`와 짝을 이룬다.

## 실패 카테고리

탐지기는 상위 카테고리별로 정리된 분류 체계를 쓴다.

| 상위 카테고리 | 카테고리 | 설명 |
|---------------|----------|------|
| **execution-error** | authentication, resource-not-found, service-errors, rate-limiting, formatting, timeout, resource-exhaustion, environment, tool-schema | 명시적인 에러 신호가 있는 런타임 실패 |
| **task-instruction** | non-compliance, problem-id | 지시를 따르지 않거나 올바른 접근 방식을 찾지 못함 |
| **incorrect-actions** | tool-selection, poor-information-retrieval, clarification, inappropriate-info-request | 잘못된 도구·잘못된 쿼리 사용, 불필요한 질문 |
| **context-handling-error** | context-handling-failures | 대화 컨텍스트나 상태를 잃어버림 |
| **hallucination** | hall-capabilities, hall-misunderstand, hall-usage, hall-history, hall-params, fabricate-tool-outputs | 정보·능력·도구 출력을 지어냄 |
| **repetitive-behavior** | repetition-tool, repetition-info, step-repetition | 정당한 이유 없이 행동·요청·워크플로 단계를 반복함 |
| **orchestration-related-errors** | reasoning-mismatch, goal-deviation, premature-termination, unaware-termination | 워크플로와 계획 수립의 실패 |
| **llm-output** | nonsensical | 형식이 깨졌거나 앞뒤가 맞지 않거나 내부 상태가 새어 나온 출력 |
| **configuration-mismatch** | tool-definition | 도구 설정이 실제 동작과 맞지 않음 |
| **coding-use-case-specific** | edge-case-oversights, dependency-issues | 코드 생성·수정 과정의 실패 |

## 청킹 동작 방식

세션이 모델의 컨텍스트 윈도(약 200K 토큰)를 넘으면 탐지기는 자동으로 청크 분석으로 전환한다.

1. **사전 점검(Pre-flight check)**: tiktoken으로 토큰 수를 추정해 안전 여유분(safety margin)과 비교한다
2. **분할(Split)**: 스팬을 토큰 수 기준 청크로 나누되, 문맥이 이어지도록 청크 사이에 5개 스팬을 겹친다
3. **분석(Analyze)**: 각 청크를 독립적으로 분석한다
4. **병합(Merge)**: `span_id` 기준으로 중복을 제거한다. 같은 스팬이 여러 청크에 나타나면 카테고리별로 가장 높은 신뢰도를 남긴다

사전 점검은 통과했는데 모델이 그래도 컨텍스트 에러를 반환하면, 탐지기가 이를 잡아서 청킹으로 재시도한다. 이 2중 구조 덕분에 가능하면 품질이 더 높은 직접(direct) 분석을 쓰고, 예외 상황도 매끄럽게 처리한다.

## 모범 사례

1. **`ConfidenceLevel.LOW`로 시작**해 잠재적 문제를 모두 본 다음, `MEDIUM`이나 `HIGH`로 올려 신뢰도 높은 결과에 집중한다
2. **`analyze_root_cause`와 함께 써서** 무엇이 실패했는지뿐 아니라 _왜_ 실패했는지도 파악한다
3. 다시 탐지하지 말고 **실패 결과를 RCA에 명시적으로 넘긴다**: `analyze_root_cause(session, failures=result.failures)`
4. 탐지와 RCA를 한 번에 하고 싶으면 **`diagnose_session`을 쓴다**

## 관련 문서

- [근본 원인 분석](root_cause_analysis.md): 실패가 왜 일어났는지 분석한다
- [세션 진단](diagnosis.md): 탐지 + RCA 통합 파이프라인
- [탐지기 개요](index.md): 탐지기 전반 안내
- [원격 트레이스 제공자](../how-to/trace_providers.md): 운영 백엔드에서 트레이스를 가져온다

## 핵심 정리

- `detect_failures(session)`은 스팬 단위로 실패를 찾아 `FailureOutput`(`session_id`, `failures`)을 돌려준다.
- `FailureItem`의 `category`·`confidence`·`evidence`는 인덱스로 짝지어진 리스트이며, 한 스팬에 여러 카테고리가 붙을 수 있다.
- `confidence_threshold`는 `LOW`=0.5, `MEDIUM`=0.75, `HIGH`=0.9이며 카테고리 단위로 필터링한다.
- 실패 분류 체계는 execution-error, hallucination, repetitive-behavior 등 10개 상위 카테고리로 구성된다.
- 약 200K 토큰을 넘는 세션은 5개 스팬이 겹치는 청크로 나눠 분석하고 `span_id` 기준으로 병합한다.
