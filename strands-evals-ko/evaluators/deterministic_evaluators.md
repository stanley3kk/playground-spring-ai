# 결정론적 평가자 (Deterministic Evaluators)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/deterministic_evaluators/

**한눈에 보기**

- **무엇을 평가하나**: LLM 심판 없이 코드만으로 출력, 궤적(Trajectory), 환경 상태(Environment State)를 정확히 검사한다.
- **평가 레벨**: 평가자에 따라 다르다. 출력 평가자(`Equals`, `Contains`, `StartsWith`), 궤적 평가자(`ToolCalled`, `SkillInvoked`), 환경 상태 평가자(`StateEquals`)로 나뉜다.
- **점수 방식**: 검사 통과 여부에 따른 결정론적 점수. 같은 입력이면 항상 같은 점수가 나온다(`SkillInvoked`는 성공 시 `1.0`, 아니면 `0.0`).
- **쓰임새**: 회귀 테스트, CI/CD 파이프라인, 평가 기준이 객관적이고 명확한 경우.

결정론적 평가자(Deterministic Evaluator)는 LLM 심판 없이 코드 기반으로 빠르게 평가한다. 출력, 궤적, 환경 상태를 정확하게 검사하므로 회귀 테스트, CI/CD 파이프라인, 그리고 평가 기준이 객관적이고 잘 정의된 경우에 잘 맞는다.

## 주요 기능

- **LLM 불필요**: 순수 코드 기반 평가라 빠르고 비용이 들지 않는다.
- **결정론적 결과**: 같은 입력은 항상 같은 점수를 낸다.
- **여러 검사 유형**: 출력 일치, 도구 호출 검증, 상태 비교.
- **비동기 지원**: 모든 평가자가 동기, 비동기 평가를 지원한다.

## 사용 가능한 평가자

한눈에 보면 다음과 같다.

| 분류 | 평가자 | 검사 내용 |
|---|---|---|
| 출력 | `Equals` | `actual_output`이 기대값과 같은가 |
| 출력 | `Contains` | `actual_output`에 부분 문자열이 들어 있는가 |
| 출력 | `StartsWith` | `actual_output`이 접두어로 시작하는가 |
| 궤적 | `ToolCalled` | 궤적에서 특정 도구가 호출되었는가 |
| 궤적 | `SkillInvoked` | 궤적에서 특정 스킬이 호출(로드 성공)되었는가 |
| 환경 상태 | `StateEquals` | 이름 붙은 환경 상태가 기대값과 같은가 |

### 출력 평가자

#### `Equals`

`actual_output`이 기대값과 같은지 확인한다.

```python
from strands_evals.evaluators import Equals

# 명시한 값과 비교
evaluator = Equals(value="Paris")

# 또는 케이스의 expected_output과 비교 (value가 None일 때)
evaluator = Equals()
```

| 파라미터 | 필수 여부 | 설명 |
|---|---|---|
| `value` | 선택 | 기대값. `None`이면 평가 케이스의 `expected_output`을 쓴다. |

#### `Contains`

`actual_output`에 부분 문자열이 들어 있는지 확인한다.

```python
from strands_evals.evaluators import Contains

evaluator = Contains(value="Paris", case_sensitive=False)
```

| 파라미터 | 필수 여부 | 기본값 | 설명 |
|---|---|---|---|
| `value` | 필수 | — | 찾을 부분 문자열. |
| `case_sensitive` | 선택 | `True` | 대소문자를 구분할지 여부. |

#### `StartsWith`

`actual_output`이 특정 접두어로 시작하는지 확인한다.

```python
from strands_evals.evaluators import StartsWith

evaluator = StartsWith(value="The capital", case_sensitive=False)
```

| 파라미터 | 필수 여부 | 기본값 | 설명 |
|---|---|---|---|
| `value` | 필수 | — | 확인할 접두어. |
| `case_sensitive` | 선택 | `True` | 대소문자를 구분할지 여부. |

### 궤적 평가자

#### `ToolCalled`

궤적에서 특정 도구가 호출되었는지 확인한다. 리스트 형태의 궤적과 `Session` 객체 모두에서 동작한다.

```python
from strands_evals.evaluators import ToolCalled

evaluator = ToolCalled(tool_name="calculator")
```

| 파라미터 | 필수 여부 | 설명 |
|---|---|---|
| `tool_name` | 필수 | 확인할 도구 이름. |

#### `SkillInvoked`

궤적에서 특정 스킬이 호출되었는지 확인한다. 로드가 거부된 경우는 에이전트가 스킬을 받지 못했으므로 호출로 치지 않는다. 스킬 신호는 Strands `AgentSkills` 플러그인과 여러 다른 하네스에서 인식한다(전체 목록은 [스킬 평가자](skill_selection_accuracy_evaluator.md) 참고).

```python
from strands_evals.evaluators import SkillInvoked

evaluator = SkillInvoked(skill_name="pdf-processing")
```

| 파라미터 | 필수 여부 | 설명 |
|---|---|---|
| `skill_name` | 필수 | 확인할 스킬 이름. |

지정한 스킬의 로드 성공이 확인되면 `1.0`, 아니면 `0.0`이다. `reason`에는 스킬을 아예 요청하지 않은 경우와, 요청했지만 로드에 실패한 경우가 구분되어 적힌다.

### 환경 상태 평가자

#### `StateEquals`

이름 붙은 환경 상태가 기대값과 일치하는지 확인한다. 도구를 쓰는 에이전트가 올바른 부수 효과(Side Effect)를 만들었는지 검증할 때 유용하다.

```python
from strands_evals.evaluators import StateEquals

# 명시한 값과 비교
evaluator = StateEquals(name="temperature", value=72.0)

# 또는 케이스의 expected_environment_state와 비교
evaluator = StateEquals(name="temperature")
```

| 파라미터 | 필수 여부 | 설명 |
|---|---|---|
| `name` | 필수 | 확인할 환경 상태의 이름. |
| `value` | 선택 | 기대값. `None`이면 평가 케이스의 `expected_environment_state`를 쓴다. |

> 💡 **이해 포인트:** 예를 들어 온도 조절 도구를 쓰는 에이전트라면, 응답 문장이 아니라 실제로 바뀐 상태값(`temperature`)이 72.0인지를 확인하는 식이다. 에이전트가 "바꿨습니다"라고 말만 하고 실제로는 바꾸지 않은 경우를 잡을 수 있다.

## 사용 예제

```python
import asyncio

from strands import Agent
from strands_evals import Case, Experiment
from strands_evals.evaluators import Equals, Contains, ToolCalled

cases = [
    Case(
        name="capital-check",
        input="What is the capital of France?",
        expected_output="Paris"
    )
]

# 여러 결정론적 검사를 조합
evaluators = [
    Contains(value="Paris", case_sensitive=False),
    Contains(value="France", case_sensitive=False),
]

def get_response(case: Case) -> str:
    agent = Agent(callback_handler=None)
    return str(agent(case.input))

experiment = Experiment(cases=cases, evaluators=evaluators)

async def main():
    report = await experiment.run_evaluations_async(get_response)
    report.run_display()

asyncio.run(main())
```

> 💡 **이해 포인트:** 결정론적 평가자는 응답 문자열만 보면 되므로, 태스크 함수가 텔레메트리나 궤적 없이 `str`만 반환해도 된다. 반면 `ToolCalled`, `SkillInvoked`처럼 궤적을 보는 평가자를 쓸 때는 태스크 함수가 궤적도 함께 반환해야 한다.

## LLM 평가자와 함께 쓰기

결정론적 평가자는 LLM 기반 평가자와 잘 어울린다. 빠른 정확 검사와 섬세한 품질 판단을 함께 쓸 수 있다.

```python
from strands_evals.evaluators import Contains, HelpfulnessEvaluator, CorrectnessEvaluator

evaluators = [
    Contains(value="Paris"),              # 빠른 결정론적 검사
    CorrectnessEvaluator(),               # LLM 기반 정확성
    HelpfulnessEvaluator(),               # LLM 기반 유용성
]
```

## 모범 사례

1. **회귀 테스트에 쓴다**: 빠르고 API 호출이 필요 없어 CI/CD에 이상적이다.
2. **LLM 평가자와 함께 쓴다**: 결정론적 검사로 1차 거르고, 섬세한 평가는 LLM 평가자에 맡긴다.
3. **대소문자 구분**: 대소문자가 중요하지 않으면 `case_sensitive=False`를 쓴다.
4. **상태 검증**: 에이전트가 도구로 외부 상태를 바꾼다면 `StateEquals`를 쓴다.

## 관련 평가자

- [**StructuredOutputSimilarity**](structured_output_evaluator.md): 구조화된 출력을 필드별로 채점한다. 객체 전체를 비교하는 `Equals`가 너무 거칠 때 쓴다.
- [**OutputEvaluator**](output_evaluator.md): 사용자 정의 루브릭을 쓰는 LLM 기반 출력 평가
- [**TrajectoryEvaluator**](trajectory_evaluator.md): LLM 기반 궤적 평가
- [**CustomEvaluator**](custom_evaluator.md): 직접 평가 로직을 만든다

## 핵심 정리

- 결정론적 평가자는 LLM 없이 코드만으로 검사하므로 빠르고, 비용이 없고, 결과가 항상 같다.
- 출력(`Equals`, `Contains`, `StartsWith`), 궤적(`ToolCalled`, `SkillInvoked`), 환경 상태(`StateEquals`) 세 갈래로 나뉜다.
- `Equals`와 `StateEquals`는 `value`를 생략하면 케이스의 `expected_output` / `expected_environment_state`를 기대값으로 쓴다.
- `SkillInvoked`는 로드 성공만 호출로 인정하며, `reason`에서 "요청 안 함"과 "요청했지만 로드 실패"를 구분한다.
- CI/CD 회귀 테스트의 1차 관문으로 쓰고, 섬세한 판단은 LLM 평가자와 조합한다.
