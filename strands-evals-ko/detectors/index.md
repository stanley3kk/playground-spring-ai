# 탐지기 개요 (Detectors)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/detectors/

**한눈에 보기**

- 탐지기(Detector)는 "에이전트가 **왜** 실패했는가?"에 답하는 도구다. 실행 트레이스를 분석해 실패를 찾고, 근본 원인을 밝히고, 구체적인 수정안을 내놓는다.
- 평가기(Evaluator)가 점수를 준다면, 탐지기는 진단을 준다.
- 제공되는 탐지기는 `detect_failures`(실패 탐지), `analyze_root_cause`(근본 원인 분석), `diagnose_session`(둘을 묶은 파이프라인) 세 가지다.
- `Experiment`에 `DiagnosisConfig`를 넘기면 실패한 케이스를 자동으로 진단할 수 있다.

---

탐지기는 실행 트레이스(trace)를 분석해 실패를 찾고, 근본 원인 분석(Root Cause Analysis, RCA)을 수행하고, 바로 적용할 수 있는 수정 권고를 만들어 **"내 에이전트는 왜 실패했나?"**라는 질문에 답한다. 평가기가 에이전트가 _잘 했는지_를 알려 준다면, 탐지기는 _무엇이 잘못됐고 어떻게 고치면 되는지_를 알려 준다.

탐지기는 `Session` 객체(트레이스 기반 평가기가 쓰는 것과 같은 트레이스 형식)를 입력으로 받는다. 그리고 LLM 기반 분석으로 단순한 에러 코드 너머의 의미적(semantic) 실패를 찾아낸다. 환각(hallucination), 도구 오용, 추론 붕괴, 정책 위반 등이 그 예다.

> 💡 **이해 포인트:** 에러 코드나 예외는 "명시적으로 터진" 실패만 잡는다. 반면 에이전트가 존재하지 않는 도구 결과를 지어내거나, 사용자의 지시를 무시하는 것처럼 겉보기엔 정상 실행된 것 같은 실패는 LLM이 트레이스의 의미를 읽어야 잡을 수 있다. 탐지기가 LLM을 쓰는 이유가 여기에 있다.

## 왜 탐지기가 필요한가

평가기는 점수를 준다. 탐지기는 진단을 준다.

**평가기만 쓸 때:**

- 어떤 케이스가 0.3 / 1.0점을 받았다는 사실만 알려 준다
- 어느 단계가 왜 실패했는지 설명하지 않는다
- 디버깅하려면 트레이스를 직접 뒤져 봐야 한다
- 무엇을 바꿔야 할지 제안하지 않는다

**평가기 + 탐지기를 함께 쓸 때:**

- 케이스에 점수를 매기는 _동시에_ 실패한 스팬(span)을 정확히 짚어 낸다
- 실패를 분류한다(환각, 도구 에러, 정책 위반 등)
- 실패 사이의 인과 사슬을 추적한다(1차 실패 vs 2차 실패)
- 구체적인 수정안을 권고한다(시스템 프롬프트 변경, 도구 설명 수정)

## 언제 탐지기를 쓰는가

다음과 같은 경우에 탐지기를 쓴다.

- **실패한 평가 디버깅**: 특정 테스트 케이스가 왜 실패하는지 파악할 때
- **실패 패턴 식별**: 여러 세션에 걸쳐 반복되는 문제(환각, 도구 오용)를 찾을 때
- **수정 권고 받기**: 시스템 프롬프트나 도구 설명을 어떻게 바꿀지 실행 가능한 제안이 필요할 때
- **근본 원인 분석 자동화**: 사람이 트레이스를 일일이 보는 대신 LLM 기반 진단으로 대체할 때
- **운영 중인 에이전트 모니터링**: 원격 제공자(remote provider)에서 가져온 트레이스로 체계적인 문제를 분석할 때

## 제공되는 탐지기

### 실패 탐지

**[`detect_failures`](failure_detection.md)**

| 항목 | 내용 |
|------|------|
| **목적** | 에이전트 실행 트레이스에서 의미적 실패를 찾는다 |
| **출력** | 스팬 위치, 카테고리, 신뢰도(confidence), 근거(evidence)를 담은 실패 목록 |
| **카테고리** | 환각, 실행 에러, 도구 오용, 반복 행동, 오케스트레이션 에러 등 약 20가지 실패 유형 |

### 근본 원인 분석

**[`analyze_root_cause`](root_cause_analysis.md)**

| 항목 | 내용 |
|------|------|
| **목적** | 탐지된 실패의 근본 원인을 밝힌다 |
| **출력** | 전파 영향(propagation impact), 수정 유형(fix type), 권고를 포함한 인과 분석 |
| **전략** | 큰 세션을 처리하기 위한 3단계 폴백(direct, pruned, chunked) |

### 세션 진단

**[`diagnose_session`](diagnosis.md)**

| 항목 | 내용 |
|------|------|
| **목적** | 실패 탐지와 근본 원인 분석을 하나의 파이프라인으로 실행한다 |
| **출력** | 실패, 근본 원인, 중복 제거된 권고를 합친 결과 |
| **통합** | `DiagnosisConfig`로 `Experiment`에 연결하면 실패 케이스를 자동 진단한다 |

## 간단한 예제

```python
from strands_evals.detectors import diagnose_session

# session은 트레이스 제공자나 인메모리 매퍼에서 얻은 Session 객체다
result = diagnose_session(session)

# 무엇이 실패했나?
for failure in result.failures:
    print(f"Span {failure.span_id}: {failure.category}")
    print(f"  Evidence: {failure.evidence}")

# 왜 실패했나?
for rc in result.root_causes:
    print(f"Root cause at {rc.location}: {rc.root_cause_explanation}")
    print(f"  Fix ({rc.fix_type}): {rc.fix_recommendation}")

# 중복 제거된 권고
for rec in result.recommendations:
    print(f"  - {rec}")
```

## 탐지기 vs 평가기

| 관점 | 평가기(Evaluators) | 탐지기(Detectors) |
|------|-------------------|-------------------|
| **질문** | "에이전트가 얼마나 잘 했나?" | "왜 실패했나?" |
| **출력** | 점수 + 통과/실패 | 실패 + 근본 원인 + 수정 권고 |
| **단위(Granularity)** | 케이스 단위 또는 세션 단위 | 스팬 단위 |
| **목적** | 품질 측정 | 문제 진단 |
| **활용** | 벤치마킹, 회귀 테스트 | 디버깅, 개선 |

**함께 쓰기:** 평가기로 에이전트에 점수를 매긴 뒤, 실패한 케이스에 탐지기를 돌려 무엇이 잘못됐고 어떻게 고칠지 파악한다. `Experiment` 클래스는 `DiagnosisConfig`를 통해 이 흐름을 기본으로 지원한다.

## 실험(Experiment)과 통합하기

탐지기는 평가 파이프라인에 바로 연결된다. `Experiment`에 `DiagnosisConfig`를 넘기면 실패한 케이스를 자동으로 진단한다.

```python
import asyncio

from strands_evals import Experiment, Case, DiagnosisConfig
from strands_evals.evaluators import GoalSuccessRateEvaluator
from strands_evals.detectors import DiagnosisTrigger

experiment = Experiment(
    cases=test_cases,
    evaluators=[GoalSuccessRateEvaluator()],
    diagnosis_config=DiagnosisConfig(trigger=DiagnosisTrigger.ON_FAILURE),
)

async def main():
    report = await experiment.run_evaluations_async(my_task)

    # 실패 케이스에 대한 권고 보기
    report.display(include_recommendations=True)

asyncio.run(main())
```

전체 통합 과정은 [세션 진단 가이드](diagnosis.md)에서 다룬다.

## 동작 방식

탐지기는 두 단계 분석 파이프라인을 쓴다. 원문의 다이어그램 내용을 글로 풀면 다음과 같다.

1. **세션 트레이스(`Session`)** 가 1단계로 들어간다.
2. **1단계 – 실패 탐지(`detect_failures`)**: 실패한 스팬을 찾는다.
3. 1단계에서 나온 실패 목록이 **2단계 – 근본 원인 분석(`analyze_root_cause`)** 으로 넘어가고, 여기서 실패가 왜 일어났는지 설명한다.
4. 실패와 근본 원인은 모두 하나의 **진단 결과(`DiagnosisResult`)** 에 담긴다. 이 결과에는 근본 원인에서 뽑아 중복을 제거한 수정 권고도 함께 들어 있다.

```
Session ──▶ [1단계] detect_failures ──(failures)──▶ [2단계] analyze_root_cause
                     │                                        │
                     └──────────────▶ DiagnosisResult ◀───────┘
                                     (failures, root_causes, recommendations)
```

두 단계 모두 LLM 컨텍스트 한도를 넘는 큰 세션을 자동 청킹(chunking)과 병합(merge) 전략으로 처리한다. 실패 탐지는 스팬을 서로 겹치는(overlapping) 청크로 나누고, 근본 원인 분석은 먼저 실패 경로만 남기도록 가지치기(pruning)한 뒤 트레이스별 윈도우로 나눈다.

## 다음 단계

- [실패 탐지](failure_detection.md): 에이전트 트레이스에서 무엇이 잘못됐는지 찾는다
- [근본 원인 분석](root_cause_analysis.md): 실패가 왜 일어났는지 이해한다
- [세션 진단](diagnosis.md): 전체 파이프라인을 실행하고 실험과 통합한다

## 관련 문서

- [시작하기](../quickstart.md): 첫 평가 실험을 구성한다
- [평가기 개요](../evaluators/index.md): 에이전트 성능에 점수를 매긴다
- [원격 트레이스 제공자](../how-to/trace_providers.md): 운영 백엔드에서 트레이스를 가져온다
- [AI Agent Failure Detection and Root Cause Analysis with Strands Evals](https://aws.amazon.com/blogs/machine-learning/ai-agent-failure-detection-and-root-cause-analysis-with-strands-evals/): 실패하는 에이전트에 탐지기를 적용하는 과정을 보여 주는 AWS Machine Learning 블로그 글

## 핵심 정리

- 평가기는 "얼마나 잘 했나"(점수)를, 탐지기는 "왜 실패했고 어떻게 고치나"(진단)를 알려 준다.
- 탐지기는 `Session` 객체를 입력으로 받아 LLM으로 환각·도구 오용·정책 위반 같은 의미적 실패를 스팬 단위로 찾는다.
- `detect_failures` → `analyze_root_cause`의 2단계 파이프라인이며, `diagnose_session`이 둘을 한 번에 실행한다.
- `Experiment`에 `DiagnosisConfig(trigger=DiagnosisTrigger.ON_FAILURE)`를 넘기면 실패 케이스만 자동 진단한다.
- 컨텍스트 한도를 넘는 큰 세션은 청킹·가지치기·병합으로 자동 처리된다.
