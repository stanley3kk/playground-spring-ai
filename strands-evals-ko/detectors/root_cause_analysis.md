# 근본 원인 분석 (Root Cause Analysis)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/detectors/root_cause_analysis/

**한눈에 보기**

- `analyze_root_cause`는 탐지된 실패의 인과 사슬을 추적해 근본 원인과 그 여파를 구분한다.
- 인과 관계(1차/2차/3차), 전파 영향, 탐지 시점, 완료 상태를 분류하고, 수정 유형과 구체적인 권고를 내놓는다.
- 실패 목록을 넘기지 않으면 내부에서 `detect_failures`를 자동으로 호출한다.
- 큰 세션은 직접 분석 → 실패 경로 가지치기 → 청크 분석 후 병합의 3단계 전략으로 처리한다.

---

`analyze_root_cause`는 에이전트 실행 세션에서 탐지된 실패를 깊이 있게 인과 분석한다. 실패 사슬을 추적하고, 인과 관계를 분류하고(1차 vs 2차 vs 3차), 전파 영향을 평가하고, 실행 가능한 수정 권고를 만든다. 무엇이 실패했는지에 그치지 않고 왜 실패했고 어떻게 고칠지까지 알려 준다.

## 주요 기능

- **인과 사슬 분석**: 근본 원인과 그로 인해 뒤따라 생긴 결과(downstream effect)를 구분한다
- **전파 영향 평가**: 실패가 작업 중단, 품질 저하, 잘못된 경로를 일으켰는지, 아니면 국소적으로 억제됐는지 판단한다
- **수정 권고**: 수정을 시스템 프롬프트 변경, 도구 설명 수정, 기타 인프라 수정으로 분류한다
- **3단계 폴백 전략**: 직접 분석, 실패 경로 가지치기, 청크 분석 후 병합으로 큰 세션을 처리한다
- **자동 실패 탐지**: 실패 목록이 주어지지 않으면 `detect_failures`를 자동으로 호출한다

## 언제 쓰는가

다음이 필요할 때 `analyze_root_cause`를 쓴다.

- 세션 안 실패들 사이의 **인과 관계 이해**
- 탐지된 실패에 대한 **수정 권고 받기**
- **전파 영향 판단**: 실패가 연쇄적으로 번졌는가, 국소적으로 머물렀는가?
- 인과 관계에 따른 **수정 우선순위 결정**(1차 실패부터 고친다)

탐지와 분석을 한 번에 하려면 [`diagnose_session`](diagnosis.md)을 쓴다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|----------|-----------|------|--------|------|
| `session` | 필수 | `Session` | – | 분석할 트레이스와 스팬을 담은 Session 객체 |
| `failures` | 선택 | `list[FailureItem] \| None` | `None` | `detect_failures()`가 만든 실패 목록. `None`이면 `detect_failures()`를 자동 호출한다. 이미 실패 탐지를 돌렸다면 중복 작업을 피하도록 명시적으로 넘긴다 |
| `model` | 선택 | `Model \| str \| None` | `None` (Bedrock의 Claude Sonnet 사용) | 분석에 쓸 모델. `Model` 인스턴스, Bedrock 모델 ID 문자열, 또는 기본값을 쓰는 `None` |

## 기본 사용법

```python
from strands_evals.detectors import detect_failures, analyze_root_cause, ConfidenceLevel

# 1단계: 실패 탐지
failure_output = detect_failures(session, confidence_threshold=ConfidenceLevel.MEDIUM)

# 2단계: 근본 원인 분석 (다시 탐지하지 않도록 실패 목록을 넘긴다)
rca_output = analyze_root_cause(session, failures=failure_output.failures)

for rc in rca_output.root_causes:
    print(f"Failure span: {rc.failure_span_id}")
    print(f"  Root cause at: {rc.location}")
    print(f"  Causality: {rc.causality}")
    print(f"  Impact: {rc.propagation_impact}")
    print(f"  Explanation: {rc.root_cause_explanation}")
    print(f"  Fix type: {rc.fix_type}")
    print(f"  Recommendation: {rc.fix_recommendation}")
```

## 자동 탐지 모드

실패 목록을 주지 않으면 `analyze_root_cause`가 내부에서 `detect_failures`를 호출한다.

```python
from strands_evals.detectors import analyze_root_cause

# 먼저 실패를 자동 탐지한 다음 근본 원인을 분석한다
rca_output = analyze_root_cause(session)
```

일회성 분석에는 편리하지만, 이 경우 실패 탐지는 기본 설정(`confidence_threshold=ConfidenceLevel.LOW`)으로 실행된다. 더 세밀하게 제어하려면 실패 탐지를 따로 돌린다.

## 출력 구조

`analyze_root_cause`는 `RCAOutput`을 반환한다.

```python
class RCAOutput(BaseModel):
    root_causes: list[RCAItem]

class RCAItem(BaseModel):
    failure_span_id: str              # 이 항목이 설명하는 실패 스팬
    location: str                     # 근본 원인이 시작된 스팬
    causality: str                    # PRIMARY_FAILURE | SECONDARY_FAILURE | TERTIARY_FAILURE
    propagation_impact: list[str]     # 영향 유형 (아래 표 참고)
    failure_detection_timing: str     # 실행 중 실패가 드러난 시점
    completion_status: str            # 작업 전체의 완료 상태
    root_cause_explanation: str
    fix_type: str                     # SYSTEM_PROMPT_FIX | TOOL_DESCRIPTION_FIX | OTHERS
    fix_recommendation: str
```

> 💡 **이해 포인트:** `failure_span_id`는 "증상이 나타난 스팬"이고 `location`은 "원인이 시작된 스팬"이다. 둘이 다를 수 있다는 점이 RCA의 핵심이다. 예를 들어 앞 단계에서 잘못된 파라미터를 만들어 낸 것(location)이 뒤 단계의 도구 호출 에러(failure_span_id)를 일으킬 수 있다.

### 인과 관계 분류 (Causality)

| 값 | 의미 |
|----|------|
| `PRIMARY_FAILURE` | 다른 실패와 무관한, 문제의 최초 원인 |
| `SECONDARY_FAILURE` | 1차 실패의 직접적인 결과 |
| `TERTIARY_FAILURE` | 2차 실패가 다시 낳은 후속 결과 |
| `UNCLEAR` | 인과 관계를 판단할 컨텍스트가 부족함 |

### 전파 영향 (Propagation impact)

| 값 | 의미 |
|----|------|
| `TASK_TERMINATION` | 작업이 완전히 실패해 실행을 이어갈 수 없음 |
| `QUALITY_DEGRADATION` | 작업은 끝났지만 출력 품질이 떨어짐 |
| `INCORRECT_PATH` | 근본적으로 다른 전략을 택하게 만듦 |
| `STATE_CORRUPTION` | 에이전트가 상태를 잘못 이해하게 됨 |
| `NO_PROPAGATION` | 국소적으로 억제된 실패로, 1~2턴 안에 회복됨 |
| `UNCLEAR` | 영향을 판단할 수 없음 |

### 실패 탐지 시점 (Failure detection timing)

| 값 | 의미 |
|----|------|
| `IMMEDIATELY_AT_OCCURRENCE` | 실패가 발생하자마자 드러남 |
| `SEVERAL_STEPS_LATER` | 몇 단계가 더 진행된 뒤에 드러남 |
| `ONLY_AT_TASK_END` | 작업이 끝났을 때에야 드러남 |
| `SILENT_UNDETECTED` | 실행 중에 드러나지 않음 |

### 완료 상태 (Completion status)

| 값 | 의미 |
|----|------|
| `COMPLETE_SUCCESS` | 실패가 있었지만 작업은 성공적으로 완료됨 |
| `PARTIAL_SUCCESS` | 작업이 부분적으로 완료됨 |
| `COMPLETE_FAILURE` | 작업이 완전히 실패함 |

### 수정 유형 (Fix types)

| 값 | 언제 쓰는가 |
|----|-------------|
| `SYSTEM_PROMPT_FIX` | 에이전트 행동 문제, 지침 누락, 잘못된 추론 패턴 |
| `TOOL_DESCRIPTION_FIX` | 도구 파라미터 혼동, 불분명한 기능 설명, 제약 조건 문서화 누락 |
| `OTHERS` | 도구 구현 버그, API 에러, 인프라 문제 |

## 3단계 전략의 동작 방식

근본 원인 분석은 실패의 인과 맥락 전체를 이해해야 하는데, 세션이 크면 이것이 어렵다. 그래서 분석기는 점점 더 공격적으로 줄여 나가는 세 가지 전략을 차례로 쓴다.

### 1단계(Tier 1): 직접 분석

세션 전체와 실패 목록을 LLM에 한 번에 보낸다. 모델이 실행 컨텍스트 전체를 보므로 결과 품질이 가장 높다.

### 2단계(Tier 2): 실패 경로 가지치기

세션이 컨텍스트 한도를 넘으면, 실패 경로 위에 있는 스팬만 남기도록 세션을 가지치기한다.

- **조상(Ancestors)**: 루트에서 각 실패 스팬까지 이어지는 모든 스팬(인과 사슬)
- **자손(Descendants)**: 실패 하나당 최대 10개의 자식 스팬(후속 맥락)

이렇게 하면 인과 분석에 필요한 정보는 유지하면서 세션 크기가 보통 50~90% 줄어든다.

### 3단계(Tier 3): 청크 분석 후 병합

가지치기한 세션도 컨텍스트 한도를 넘으면 트레이스별 윈도로 나눈다.

1. 각 윈도를 독립적으로 분석한다
2. 모든 윈도의 결과를 전용 병합 프롬프트(merge prompt)로 합쳐, 중복을 없애고 결과 간 불일치를 조정한다

## 예제: 운영 트레이스 분석하기

```python
from strands_evals.providers import CloudWatchProvider
from strands_evals.detectors import detect_failures, analyze_root_cause, ConfidenceLevel

# CloudWatch에서 트레이스를 가져온다
provider = CloudWatchProvider(agent_name="booking-agent", region="us-east-1")
data = provider.get_evaluation_data(session_id="session-456")

# 탐지하고 분석한다
failures = detect_failures(data.trajectory, confidence_threshold=ConfidenceLevel.MEDIUM)
rca = analyze_root_cause(data.trajectory, failures=failures.failures)

# 수정 유형별로 권고를 묶는다
from collections import defaultdict
by_type = defaultdict(list)
for rc in rca.root_causes:
    by_type[rc.fix_type].append(rc.fix_recommendation)

for fix_type, recs in by_type.items():
    print(f"\n{fix_type}:")
    for rec in recs:
        print(f"  - {rec}")
```

## 모범 사례

1. 이미 `detect_failures`를 돌렸다면 **실패 목록을 명시적으로 넘긴다**: 중복 LLM 호출을 피한다
2. RCA 전 실패 탐지에는 **`ConfidenceLevel.MEDIUM`을 써서** 근본 원인 분석의 잡음을 줄인다
3. **1차 실패부터 고친다**: 근본 원인을 해결하면 2차·3차 실패는 함께 사라지는 경우가 많다
4. **수정 유형별로 권고를 묶어** 관련 변경을 한꺼번에 처리한다(예: 시스템 프롬프트 수정은 모아서 한 번에)
5. 전체 파이프라인을 한 번에 돌리고 싶으면 **`diagnose_session`을 쓴다**

## 관련 문서

- [실패 탐지](failure_detection.md): 근본 원인 분석 전에 실패를 찾는다
- [세션 진단](diagnosis.md): 탐지 + RCA 통합 파이프라인
- [탐지기 개요](index.md): 탐지기 전반 안내

## 핵심 정리

- `analyze_root_cause(session, failures=...)`는 `RCAOutput.root_causes`(`RCAItem` 목록)를 돌려준다.
- 각 항목은 인과 관계(`causality`), 전파 영향, 탐지 시점, 완료 상태, 수정 유형(`fix_type`), 권고(`fix_recommendation`)를 담는다.
- `failures`를 생략하면 `ConfidenceLevel.LOW` 기본 설정으로 `detect_failures`가 자동 실행된다.
- 큰 세션은 직접 분석 → 실패 경로 가지치기(조상 전부 + 실패당 자손 최대 10개) → 트레이스별 청크 분석 후 병합 순으로 처리한다.
- `PRIMARY_FAILURE`부터 고치고, 권고는 `fix_type`별로 묶어 처리하는 것이 효율적이다.
