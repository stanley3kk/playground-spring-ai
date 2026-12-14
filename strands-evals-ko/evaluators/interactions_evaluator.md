# 상호작용 평가자 (Interactions Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/interactions_evaluator/

**한눈에 보기**
- **무엇을 평가하나**: 멀티 에이전트 시스템이나 복잡한 워크플로에서 에이전트/구성요소 사이의 상호작용을 한 단계씩 평가한다. 의존 관계, 메시지 흐름, 전체 순서를 고려한다.
- **평가 레벨**: 개념상 SESSION_LEVEL. `evaluation_level`을 지정하지 않고 태스크가 돌려준 `interactions`를 직접 받는다.
- **점수 방식**: LLM 심판이 상호작용마다 0.0~1.0 점수를 매겨, 상호작용 수만큼의 `EvaluationOutput` 리스트를 돌려준다. 노드별로 다른 루브릭을 줄 수 있다.

---

`InteractionsEvaluator`는 멀티 에이전트 시스템이나 복잡한 워크플로에서 에이전트 또는 구성요소 사이의 상호작용을 평가하도록 설계됐다. 각 상호작용을 단계별로 평가하면서 의존 관계(dependency), 메시지 흐름, 상호작용의 전체 순서를 함께 고려한다.

## 주요 기능

- **상호작용 단위 평가(Interaction-Level Evaluation)**: 순서 안의 상호작용 하나하나를 평가한다.
- **멀티 에이전트 지원**: 멀티 에이전트 시스템과 워크플로 평가를 위해 설계됐다.
- **노드별 루브릭(Node-Specific Rubrics)**: 노드/에이전트마다 다른 평가 기준을 줄 수 있다.
- **순차 컨텍스트(Sequential Context)**: 슬라이딩 윈도(sliding window)로 상호작용 간 컨텍스트를 유지한다.
- **의존 관계 추적(Dependency Tracking)**: 상호작용 사이의 의존 관계를 고려한다.
- **비동기 지원**: 동기 평가와 비동기 평가를 모두 지원한다.

## 언제 쓰나

다음이 필요할 때 `InteractionsEvaluator`를 쓴다.

- 멀티 에이전트 시스템의 상호작용을 평가할 때
- 여러 구성요소에 걸친 워크플로 실행을 평가할 때
- 에이전트 간 메시지 전달을 검증할 때
- 복잡한 시스템에서 의존 관계가 제대로 처리되는지 확인할 때
- 에이전트 오케스트레이션(orchestration)에서 상호작용 품질을 추적할 때
- 멀티 에이전트 간 협업 문제를 디버깅할 때

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|----------|-----------|------|--------|------|
| `rubric` | 필수 | `str \| dict[str, str]` | — | 평가 기준. 모든 노드에 쓸 문자열 하나, 또는 노드 이름을 각 노드 전용 루브릭에 대응시킨 딕셔너리를 넣는다. |
| `interaction_description` | 선택 | `dict \| None` | `None` | 사용 가능한 상호작용을 기술한 딕셔너리. `update_interaction_description()`으로 실행 중에 갱신할 수 있다. |
| `model` | 선택 | `Union[Model, str, None]` | `None` (기본 Bedrock 모델 사용) | 심판으로 쓸 모델. 모델 ID 문자열이나 `Model` 인스턴스를 넣는다. |
| `system_prompt` | 선택 | `str` | 내장 템플릿 | 심판 모델의 동작을 안내하는 커스텀 시스템 프롬프트 |
| `include_inputs` | 선택 | `bool` | `True` | 입력을 평가 컨텍스트에 포함할지 여부 |

## 상호작용 구조

각 상호작용에는 다음 키가 있어야 한다.

| 키 | 설명 |
|----|------|
| `node_name` | 관련된 에이전트/구성요소의 이름 |
| `dependencies` | 이 상호작용이 의존하는 노드 목록 |
| `messages` | 이 상호작용에서 주고받은 메시지 |

## 기본 사용법

```python
import asyncio

from strands_evals import Case, Experiment
from strands_evals.evaluators import InteractionsEvaluator

# 상호작용 목록을 돌려주는 태스크 함수 정의
def multi_agent_task(case: Case) -> dict:
    # 멀티 에이전트 워크플로 실행
    # ...
    
    # 상호작용 반환
    interactions = [
        {
            "node_name": "planner",
            "dependencies": [],
            "messages": "Created execution plan"
        },
        {
            "node_name": "executor",
            "dependencies": ["planner"],
            "messages": "Executed plan steps"
        },
        {
            "node_name": "validator",
            "dependencies": ["executor"],
            "messages": "Validated results"
        }
    ]
    
    return {
        "output": "Task completed",
        "interactions": interactions
    }

# 테스트 케이스 생성
test_cases = [
    Case[str, str](
        name="workflow-1",
        input="Process data pipeline",
        expected_interactions=[
            {"node_name": "planner", "dependencies": [], "messages": "Plan created"},
            {"node_name": "executor", "dependencies": ["planner"], "messages": "Executed"},
            {"node_name": "validator", "dependencies": ["executor"], "messages": "Validated"}
        ],
        metadata={"category": "workflow"}
    ),
]

# 모든 노드에 같은 루브릭을 쓰는 평가자 생성
evaluator = InteractionsEvaluator(
    rubric="""
    Evaluate the interaction based on:
    1. Correct node execution order
    2. Proper dependency handling
    3. Clear message communication
    
    Score 1.0 if all criteria are met.
    Score 0.5 if some issues exist.
    Score 0.0 if interaction is incorrect.
    """
)

# 또는 노드별 루브릭 사용
evaluator = InteractionsEvaluator(
    rubric={
        "planner": "Evaluate if planning is thorough and logical",
        "executor": "Evaluate if execution follows the plan correctly",
        "validator": "Evaluate if validation is thorough"
    }
)

# 평가 실행
experiment = Experiment[str, str](cases=test_cases, evaluators=[evaluator])

async def main():
    report = await experiment.run_evaluations_async(multi_agent_task)
    report.run_display()

asyncio.run(main())
```

태스크 함수는 `output`과 `interactions`를 담은 딕셔너리를 돌려주고, 케이스의 `expected_interactions`에 기대하는 상호작용 순서를 넣는다. 루브릭은 문자열 하나(노드 실행 순서, 의존 관계 처리, 메시지 명확성을 공통 기준으로 사용) 또는 노드별 딕셔너리(planner는 계획의 철저함, executor는 계획 준수, validator는 검증의 철저함) 중 하나를 고른다.

## 평가 결과

`InteractionsEvaluator`는 상호작용마다 하나씩, `EvaluationOutput` 객체의 **리스트**를 돌려준다. 각 객체의 필드는 다음과 같다.

| 필드 | 설명 |
|------|------|
| `score` | 각 상호작용에 대한 0.0~1.0 사이의 실수 |
| `test_pass` | 해당 상호작용이 통과했는지 나타내는 불리언 |
| `reason` | 평가에 대한 단계별 근거 |
| `label` | 결과를 분류하는 선택적 레이블 |

마지막 상호작용의 평가에는 앞선 모든 상호작용의 컨텍스트가 들어간다.

## 평가 대상

평가자는 상호작용마다 다음을 살펴본다.

1. **현재 상호작용**: 노드 이름, 의존 관계, 메시지
2. **기대 순서**: 기대하는 상호작용 순서의 개요
3. **관련 기대 상호작용**: 현재 위치 주변의 기대 상호작용 윈도
4. **이전 평가**: 앞선 상호작용의 평가 컨텍스트(뒤쪽 상호작용일 때)
5. **최종 출력**: 전체 출력(마지막 상호작용일 때만)

> 💡 **이해 포인트:** 상호작용마다 전체 기대 목록을 통째로 넣지 않고 현재 위치 주변만 잘라 보여 주는 것이 "슬라이딩 윈도"다. 상호작용이 길어져도 심판의 컨텍스트가 지나치게 커지지 않게 하면서, 이전 평가 결과를 이어 받아 순서상의 맥락은 유지한다.

## 모범 사례

1. **상호작용 구조를 명확히 정의**: 상호작용마다 `node_name`, `dependencies`, `messages`를 일관되게 넣는다.
2. **노드별 루브릭 사용**: 에이전트 유형마다 맞춤 평가 기준을 준다.
3. **의존 관계 추적**: 어떤 노드가 어떤 노드에 의존하는지 분명히 적는다.
4. **설명 갱신**: `update_interaction_description()`으로 사용 가능한 상호작용에 대한 컨텍스트를 제공한다.
5. **순서 테스트**: 다양한 상호작용 패턴을 담은 테스트 케이스를 넣는다.

## 자주 쓰는 패턴

### 패턴 1: 선형 워크플로

입력 검증 → 처리 → 출력 포맷 순으로 한 줄로 이어지는 흐름이다.

```python
interactions = [
    {"node_name": "input_validator", "dependencies": [], "messages": "Input validated"},
    {"node_name": "processor", "dependencies": ["input_validator"], "messages": "Data processed"},
    {"node_name": "output_formatter", "dependencies": ["processor"], "messages": "Output formatted"}
]
```

### 패턴 2: 병렬 실행

코디네이터가 작업을 나누고, 두 워커가 병렬로 처리한 뒤, 집계기가 두 워커 모두에 의존해 결과를 모은다.

```python
interactions = [
    {"node_name": "coordinator", "dependencies": [], "messages": "Tasks distributed"},
    {"node_name": "worker_1", "dependencies": ["coordinator"], "messages": "Task 1 completed"},
    {"node_name": "worker_2", "dependencies": ["coordinator"], "messages": "Task 2 completed"},
    {"node_name": "aggregator", "dependencies": ["worker_1", "worker_2"], "messages": "Results aggregated"}
]
```

### 패턴 3: 조건부 흐름

분석 결과에 따라 의사결정 노드가 진행 여부를 정하고, 실행기가 그 결정에 따라 움직인다.

```python
interactions = [
    {"node_name": "analyzer", "dependencies": [], "messages": "Analysis complete"},
    {"node_name": "decision_maker", "dependencies": ["analyzer"], "messages": "Decision: proceed"},
    {"node_name": "executor", "dependencies": ["decision_maker"], "messages": "Action executed"}
]
```

## 예시 시나리오

### 시나리오 1: 성공한 멀티 에이전트 워크플로

```python
# 태스크: 주제를 조사하고 요약하기
interactions = [
    {
        "node_name": "researcher",
        "dependencies": [],
        "messages": "Found 5 relevant sources"
    },
    {
        "node_name": "analyzer",
        "dependencies": ["researcher"],
        "messages": "Extracted key points from sources"
    },
    {
        "node_name": "writer",
        "dependencies": ["analyzer"],
        "messages": "Created summary of the topic"
    }
]
# 평가: 각 상호작용을 품질과 의존 관계 준수 여부로 채점
```

### 시나리오 2: 의존 관계 실패

```python
# 태스크: 데이터 파이프라인 처리
interactions = [
    {
        "node_name": "validator",
        "dependencies": [],
        "messages": "Validation skipped"  # data_loader에 의존해야 함
    },
    {
        "node_name": "processor",
        "dependencies": ["validator"],
        "messages": "Processing failed"
    }
]
# 평가: 의존 관계를 잘못 처리했으므로 낮은 점수
```

## 자주 겪는 문제와 해결

| 문제 | 증상 | 해결 |
|------|------|------|
| 1. 상호작용 키 누락 | 상호작용에 필수 키(`node_name`, `dependencies`, `messages`)가 빠져 있다. | 모든 상호작용에 세 필드를 모두 넣는다. |
| 2. 잘못된 의존 관계 지정 | 의존 관계가 실제 실행 순서와 맞지 않는다. | 의존 관계 목록이 워크플로를 정확히 반영하는지 확인한다. |
| 3. 루브릭 키 불일치 | 노드별 루브릭 딕셔너리에 일부 노드의 키가 없다. | 루브릭 딕셔너리에 모든 노드 이름을 넣거나, 문자열 루브릭 하나를 쓴다. |

## 활용 사례

- **사례 1: 멀티 에이전트 오케스트레이션** — 여러 전문 에이전트 사이의 협업을 평가한다.
- **사례 2: 워크플로 검증** — 여러 단계로 된 복잡한 워크플로의 실행을 평가한다.
- **사례 3: 에이전트 인계(handoff) 품질** — 에이전트 간 정보 전달의 품질을 측정한다.
- **사례 4: 의존 관계 준수** — 에이전트가 선언된 의존 관계를 지키는지 확인한다.

## 관련 평가자

- [**TrajectoryEvaluator**](trajectory_evaluator.md): 도구 호출 순서를 평가한다(단일 에이전트).
- [**GoalSuccessRateEvaluator**](goal_success_rate_evaluator.md): 전체 목표 달성 여부를 평가한다.
- [**OutputEvaluator**](output_evaluator.md): 최종 출력 품질을 평가한다.
- [**HelpfulnessEvaluator**](helpfulness_evaluator.md): 개별 응답의 유용성을 평가한다.

## 핵심 정리

- `InteractionsEvaluator`는 멀티 에이전트/워크플로의 상호작용을 하나씩 평가해, 상호작용마다 `EvaluationOutput`을 담은 리스트를 돌려준다.
- 각 상호작용은 `node_name`, `dependencies`, `messages` 세 키를 반드시 가져야 한다.
- `rubric`은 공통 문자열 하나 또는 노드별 딕셔너리로 줄 수 있으며, 딕셔너리라면 모든 노드 이름을 키로 넣어야 한다.
- 슬라이딩 윈도와 이전 평가 컨텍스트로 순서상의 맥락을 유지하고, 마지막 상호작용 평가에는 최종 출력도 들어간다.
- 단일 에이전트의 도구 순서는 `TrajectoryEvaluator`, 에이전트 간 협업은 `InteractionsEvaluator`로 본다.
