# 평가는 어떻게 동작하는가 (How evaluation works)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/how-evaluation-works/

**한눈에 보기**

- 모든 평가는 실험(Experiment), 케이스(Case), 태스크(Task), 평가자(Evaluator), 탐지기(Detector)라는 같은 부품으로 만들어진다.
- 평가자는 판단 범위에 따라 Output, `TOOL_LEVEL`, `TRACE_LEVEL`, `SESSION_LEVEL` 네 수준으로 나뉜다.
- Output 수준이 아닌 평가자는 태스크가 `Session`을 반환해야 하며, 이를 위해 `@eval_task(TracedHandler())`를 쓴다.
- 시뮬레이터(Simulator)는 채점 전에 상호작용을 만들어 내고, 탐지기는 채점 후에 실패 원인을 설명한다.

Strands Evals의 모든 평가는 같은 부품으로 만들어진다. 실험은 테스트하려는 케이스를 담는다. 케이스마다 태스크가 에이전트를 실행하고, 평가자가 그 결과에 점수를 매긴다. 선택적으로 탐지기가 실패한 실행을 읽고 무엇이 잘못됐는지 설명한다. 이 섹션의 나머지 문서는 각 부품을 자세히 다룬다.

## 평가를 이루는 요소

**실험(experiment)** 은 실제로 실행하는 단위다. 케이스 목록과 각 케이스에 적용할 평가자를 담고 있으며, 모든 케이스의 점수가 담긴 리포트를 만든다.

**케이스(case)** 는 테스트 하나를 기술한다. 에이전트에 보낼 입력과, 평가자가 비교 기준으로 쓰는 선택적 필드(`expected_output`, `expected_trajectory`, `expected_assertion` 등)를 담는다. 나중에 결과를 필터링하고 묶을 수 있도록 메타데이터(metadata)를 붙일 수도 있다.

**태스크(task)** 는 케이스의 입력으로 에이전트를 실행하고 결과를 반환하는 함수다. 결과에는 항상 출력이 들어 있고, 궤적(trajectory), 즉 에이전트가 실행 도중 무엇을 했는지에 대한 기록도 포함될 수 있다. 궤적은 두 가지 형태 중 하나다.

| 궤적 형태 | 설명 |
|-----------|------|
| 직접 만든 리스트 | 예: 호출한 도구 이름 목록 |
| `Session` | 모델 호출과 도구 호출의 전체 트레이스(trace) |

[`@eval_task` 데코레이터](how-to/eval_task.md)를 쓰면 태스크가 그냥 `Agent`를 반환하면 된다. 여기에 `TracedHandler`를 넘기면 `Session`도 함께 수집된다([트레이스 수집하기](how-to/eval_task.md#tracedhandler로-트레이스-수집하기) 참고).

**평가자(evaluator)** 는 케이스 하나의 결과에 점수를 매기고, 점수·통과/실패 여부·판단 근거(reasoning)를 반환한다. 대부분의 평가자는 모델을 심판(judge)으로 쓰며, 기본 모델 대신 다른 모델을 쓰려면 `model=`을 넘긴다. 나머지는 평범한 코드로 동작한다([결정적 평가자](evaluators/deterministic_evaluators.md) 참고).

**탐지기(detector)** 는 점수를 매기는 대신 실패를 설명한다. `Experiment(diagnosis_config=...)`로 진단(diagnosis)을 켜면, 탐지기가 실패한 케이스마다 `Session`을 읽고 무엇이 왜 잘못됐는지 보고한다([진단](detectors/diagnosis.md) 참고).

## 평가자가 채점하는 수준

평가자마다 실행의 어느 범위까지 판단하는지가 다르다. 출력 수준(Output-level) 평가자는 태스크가 반환한 것을 직접 읽는다. 즉 출력과, 평가자가 사용한다면 리스트 형태의 궤적이나 상호작용(interactions)까지 읽는다. 그 밖의 모든 내장 평가자는 `Session`을 읽으며, 평가자의 수준이 `Session`의 어느 부분을 판단할지 결정한다.

`Session`은 에이전트 호출(invocation) 한 번, 즉 턴(turn)마다 트레이스를 하나씩 갖고, 각 트레이스는 해당 턴의 모델 호출과 도구 실행에 대한 스팬(span)을 담는다.

> 💡 **이해 포인트:** 포함 관계로 보면 `Session` ⊃ 트레이스(턴 단위) ⊃ 스팬(모델 호출·도구 실행 단위)이다. 평가 수준은 이 중 어느 단위를 판단 대상으로 삼느냐의 차이다.

| 수준 | 판단 대상 | 예시 |
|------|-----------|------|
| Output | 최종 출력 | `OutputEvaluator` |
| `TOOL_LEVEL` | 각 도구 호출(맥락 포함) | `ToolSelectionAccuracyEvaluator` |
| `TRACE_LEVEL` | 가장 최근 턴(맥락 포함) | `HelpfulnessEvaluator` |
| `SESSION_LEVEL` | 대화 전체 | `GoalSuccessRateEvaluator` |

Output은 설정값이 아니라 개념이다. 출력 수준 평가자는 `evaluation_level`을 설정하지 않은 채로 둔다. `TOOL_LEVEL`, `TRACE_LEVEL`, `SESSION_LEVEL`은 `EvaluationLevel` 열거형(enum)의 값이다. 도구 수준 평가자는 도구 호출마다 결과를 하나씩 반환하므로, 모든 호출이 통과해야 케이스가 통과하고 점수는 평균값이 된다.

도구·트레이스·세션 수준 평가자는 태스크가 `Session`을 반환해야 한다. 태스크에 `@eval_task(TracedHandler())`를 붙여 `Session`을 수집한다. 이것이 없으면 이 평가자들은 점수 0과 `Evaluator error`라는 사유(reason)로 해당 케이스를 실패 처리한다.

한 실험에서 평가자를 여러 개 조합할 때는 보통 의도적으로 수준을 섞는다. 빠른 출력 검사 하나에 실행 전체를 읽는 검사를 더하는 식이다. [평가자 개요](evaluators/index.md)에 모든 내장 평가자와 그 수준이 정리되어 있다.

## 시뮬레이터와 탐지기의 자리

채점 단계의 앞뒤에 각각 하나씩 부품이 있다.

**시뮬레이터(simulator)** 는 평가자가 필요로 하는 상호작용을 만들어 낸다. 프롬프트 하나로는 턴 하나만 얻지만, 실제 에이전트는 주고받는 대화를 마주한다. [시뮬레이터](simulators/index.md)는 사용자 역할을 하거나 에이전트가 호출하는 도구를 대신해 주므로, 사람이 개입하지 않고도 멀티턴(multi-turn) 동작에 점수를 매길 수 있다.

**탐지기(detector)** 는 실패를 설명한다. 평가자는 어떤 실행이 0.2점을 받았다고 알려 주지만, [탐지기](detectors/index.md)는 그 실행의 `Session`을 읽고 일이 틀어진 스팬을 찾아 근본 원인을 제시한다. 탐지기는 실험에 `DiagnosisConfig`를 넘길 때만 동작한다. 기본적으로는 실패한 케이스만 진단하며, `trigger=DiagnosisTrigger.ALWAYS`로 설정하면 모든 케이스를 진단한다. 채점은 실행이 실패했는지(*whether*)를 알려 주고, 진단은 왜(*why*) 실패했는지를 알려 준다.

## 전체 흐름

케이스 하나에 대한 흐름은 왼쪽에서 오른쪽으로 진행된다. 태스크가 출력과 궤적을 만들고, 평가자가 이를 채점하고, 진단이 켜져 있으면 케이스가 실패했을 때 탐지기가 진단한다.

```mermaid
flowchart LR
    C["케이스(Case)<br/>입력 + 기대 결과"] --> T["태스크(Task)<br/>에이전트 실행"]
    T -->|"출력 + (선택) 궤적"| E["평가자(Evaluators)<br/>채점"]
    E -->|"실패 시 (선택)"| D["탐지기(Detectors)<br/>Session을 읽고 원인 진단"]
```

> 원문의 다이어그램은 이미지로 제공되며, 위 Mermaid 그림은 그 설명(alt text)을 바탕으로 다시 그린 것이다. 실험은 이 흐름을 모든 케이스에 대해 반복한다.

실험은 모든 케이스에 대해 이 과정을 반복한 뒤, 점수를 모아 리포트로 만든다. 이 리포트는 출력하거나 저장할 수 있고, 이후 실행 결과와 비교할 수도 있다.

## 다음 단계

- [빠른 시작](quickstart.md)에서 이 흐름을 처음부터 끝까지 실행한다.
- [평가자 개요](evaluators/index.md)에서 채점기를 고른다.
- [탐지기](detectors/index.md)로 실패한 실행을 진단한다.
- [시뮬레이터](simulators/index.md)로 멀티턴 실행을 구동한다.

## 핵심 정리

- 실험은 케이스 목록과 평가자를 담고, 케이스마다 태스크 실행 → 평가자 채점 → (선택) 탐지기 진단을 거쳐 리포트를 만든다.
- 케이스는 입력과 `expected_output`, `expected_trajectory`, `expected_assertion` 같은 비교 기준, 메타데이터를 담는다.
- 평가자 수준은 Output / `TOOL_LEVEL` / `TRACE_LEVEL` / `SESSION_LEVEL`이며, Output 외에는 `Session`이 필요하다(`@eval_task(TracedHandler())`). 없으면 점수 0, `Evaluator error`로 실패한다.
- 도구 수준 평가자는 모든 도구 호출이 통과해야 통과이고, 점수는 호출별 점수의 평균이다.
- 시뮬레이터는 채점 전에 멀티턴 상호작용을 만들고, 탐지기는 `DiagnosisConfig`가 있을 때 실패 원인(기본은 실패 케이스만, `DiagnosisTrigger.ALWAYS`면 전부)을 진단한다.
