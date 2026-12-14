# 궤적 평가자 (Trajectory Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/trajectory_evaluator/

**한눈에 보기**
- **무엇을 평가하나**: 에이전트가 작업을 수행하며 거친 행동/도구 호출의 순서(궤적, trajectory)가 목표에 이르는 적절한 경로였는지 평가한다.
- **평가 레벨**: 개념상 SESSION_LEVEL. `evaluation_level`을 지정하지 않고 태스크가 돌려준 `trajectory`를 직접 받는다.
- **점수 방식**: LLM 심판이 루브릭에 따라 0.0~1.0으로 채점하며, 정확 일치/순서 일치/순서 무관 일치를 확인하는 내장 채점 도구를 활용한다.

---

`TrajectoryEvaluator`는 에이전트가 작업을 수행하는 동안 실행한 행동이나 도구 호출의 순서를 채점한다. 에이전트가 목표에 도달하기까지 적절한 경로를 따랐는지 평가하며, 여러 단계의 추론과 도구 사용 패턴을 다룬다. 전체 예제는 [여기](https://github.com/strands-agents/harness-sdk/blob/main/site/docs/examples/evals-sdk/trajectory_evaluator.py)에서 볼 수 있다.

## 주요 기능

- **행동 순서 평가(Action Sequence Evaluation)**: 수행한 행동의 순서와 적절성을 평가한다.
- **도구 사용 분석(Tool Usage Analysis)**: 올바른 도구를 골라 썼는지 평가한다.
- **내장 채점 도구(Built-in Scoring Tools)**: 정확 일치, 순서 일치, 순서 무관 일치를 확인하는 보조 도구가 들어 있다.
- **유연한 루브릭 시스템**: 궤적 평가 기준을 직접 정의한다.
- **LLM 심판**: 언어 모델이 궤적을 평가한다.
- **비동기 지원**: 동기 평가와 비동기 평가를 모두 지원한다.

## 언제 쓰나

다음이 필요할 때 `TrajectoryEvaluator`를 쓴다.

- 에이전트가 수행한 도구 호출이나 행동의 순서를 평가할 때
- 에이전트가 기대한 워크플로나 절차를 따르는지 확인할 때
- 도구를 올바른 순서로 쓰는지 평가할 때
- 같은 문제를 푸는 서로 다른 에이전트 전략을 비교할 때
- 여러 단계로 된 과정에서 중요한 단계를 건너뛰지 않는지 확인할 때
- 추론 사슬(reasoning chain)과 의사결정 패턴을 평가할 때

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|----------|-----------|------|--------|------|
| `rubric` | 필수 | `str` | — | 궤적을 평가하는 기준. 어떤 행동 순서가 좋은지 명시해야 한다. |
| `trajectory_description` | 선택 | `dict \| None` | `None` | 사용 가능한 궤적 유형(예: 도구 설명)을 기술한 딕셔너리. `update_trajectory_description()`으로 실행 중에 갱신할 수 있다. |
| `model` | 선택 | `Union[Model, str, None]` | `None` (기본 Bedrock 모델 사용) | 심판으로 쓸 모델. 모델 ID 문자열이나 `Model` 인스턴스를 넣는다. |
| `system_prompt` | 선택 | `str` | 내장 템플릿 | 심판 모델의 동작을 안내하는 커스텀 시스템 프롬프트 |
| `include_inputs` | 선택 | `bool` | `True` | 입력 프롬프트를 평가 컨텍스트에 포함할지 여부 |

## 내장 채점 도구

`TrajectoryEvaluator`에는 심판이 쓸 수 있는 보조 도구 세 개가 들어 있다.

| 도구 | 판정 방식 |
|------|-----------|
| `exact_match_scorer` | 실제 궤적이 기대 궤적과 정확히 일치하는지 확인한다. |
| `in_order_match_scorer` | 기대한 행동이 순서대로 나타나는지 확인한다(중간에 다른 행동이 끼어도 된다). |
| `any_order_match_scorer` | 기대한 행동이 모두 들어 있는지 확인한다(순서는 상관없다). |

이 도구들은 심판이 궤적 일치 여부를 바탕으로 일관된 채점 결정을 내리도록 돕는다.

> 💡 **이해 포인트:** 기대 궤적이 `["A", "B"]`이고 실제 궤적이 `["A", "C", "B"]`라면 `exact_match_scorer`는 불일치, `in_order_match_scorer`는 일치(A가 B보다 먼저 나옴), `any_order_match_scorer`도 일치(A, B가 모두 있음)로 본다.

## 추출기(Extractor)로 컨텍스트 넘침 막기

추출기를 쓰면 평가 컨텍스트를 과도하게 채우지 않고 도구 사용 정보만 뽑아낼 수 있다. `tools_use_extractor` 모듈이 이런 용도의 유틸리티 함수를 제공한다.

### 사용 가능한 추출 함수

#### `extract_agent_tools_used_from_messages(agent_messages)`

에이전트 메시지 기록에서 도구 사용 정보를 추출한다. 사용한 도구의 이름, 입력, 결과를 담은 리스트를 돌려준다.

```python
from strands_evals.extractors import tools_use_extractor

# 에이전트 메시지에서 도구 추출
trajectory = tools_use_extractor.extract_agent_tools_used_from_messages(
    agent.messages
)
# 반환값: [{"name": "tool_name", "input": {...}, "tool_result": "..."}, ...]
```

#### `extract_agent_tools_used_from_metrics(agent_result)`

에이전트 실행 결과에서 호출 횟수와 시간 정보를 포함한 도구 사용 메트릭을 추출한다.

```python
# 에이전트 메트릭에서 도구 추출
tools_metrics = tools_use_extractor.extract_agent_tools_used_from_metrics(
    agent_result
)
# 반환값: [{"name": "tool_name", "call_count": 3, "success_count": 3, ...}, ...]
```

#### `extract_tools_description(agent, is_short=True)`

에이전트의 도구 레지스트리에서 도구 설명을 추출한다. 궤적 설명을 실행 중에 갱신할 때 쓴다.

```python
# 도구 설명 추출
tool_descriptions = tools_use_extractor.extract_tools_description(
    agent, 
    is_short=True  # 전체 설정이 아닌 설명만 반환
)
# 반환값: {"tool_name": "tool description", ...}

# 도구 설명으로 평가자 갱신
evaluator.update_trajectory_description(tool_descriptions)
```

## 기본 사용법

```python
import asyncio

from strands import Agent, tool
from strands_evals import Case, Experiment
from strands_evals.evaluators import TrajectoryEvaluator
from strands_evals.extractors import tools_use_extractor
from strands_evals.types import TaskOutput

# 도구 정의
@tool
def search_database(query: str) -> str:
    """Search the database for information."""
    return f"Results for: {query}"

@tool
def format_results(data: str) -> str:
    """Format search results for display."""
    return f"Formatted: {data}"

# 태스크 함수 정의
def get_response(case: Case) -> dict:
    agent = Agent(
        tools=[search_database, format_results],
        system_prompt="Search and format results.",
        callback_handler=None
    )
    response = agent(case.input)
    
    # 추출기로 궤적을 효율적으로 얻기
    trajectory = tools_use_extractor.extract_agent_tools_used_from_messages(
        agent.messages
    )
    
    # 컨텍스트 넘침을 막기 위해 도구 설명으로 평가자 갱신
    evaluator.update_trajectory_description(
        tools_use_extractor.extract_tools_description(agent)
    )
    
    return TaskOutput(
        output=str(response),
        trajectory=trajectory
    )

# 기대 궤적을 포함한 테스트 케이스 생성
test_cases = [
    Case[str, str](
        name="search-and-format",
        input="Find information about Python",
        expected_trajectory=["search_database", "format_results"],
        metadata={"category": "search"}
    ),
]

# 평가자 생성
evaluator = TrajectoryEvaluator(
    rubric="""
    The trajectory should follow the correct sequence:
    1. Search the database first
    2. Format the results second
    
    Score 1.0 if the sequence is correct.
    Score 0.5 if tools are used but in wrong order.
    Score 0.0 if wrong tools are used or steps are missing.
    """,
    include_inputs=True
)

# 평가 실행
experiment = Experiment[str, str](cases=test_cases, evaluators=[evaluator])

async def main():
    report = await experiment.run_evaluations_async(get_response)
    report.run_display()

asyncio.run(main())
```

이 예제에서 태스크 함수는 `TaskOutput(output=..., trajectory=...)`을 돌려주고, 케이스의 `expected_trajectory`에는 기대하는 도구 이름 순서를 넣는다. 루브릭은 순서가 맞으면 1.0, 도구는 썼지만 순서가 틀리면 0.5, 잘못된 도구를 쓰거나 단계가 빠지면 0.0을 주도록 정의한다.

## 컨텍스트 넘침 방지

도구 호출이 많거나 도구 설정이 복잡한 궤적을 평가할 때는 추출기를 써서 평가 컨텍스트를 감당할 수 있는 크기로 유지한다.

```python
def task_with_many_tools(case: Case) -> dict:
    agent = Agent(
        tools=[tool1, tool2, tool3, tool4, tool5],  # 도구가 많은 경우
        callback_handler=None
    )
    response = agent(case.input)
    
    # 짧은 설명만 추출(넘침 방지)
    tool_descriptions = tools_use_extractor.extract_tools_description(
        agent, 
        is_short=True  # 전체 설정이 아닌 설명만
    )
    evaluator.update_trajectory_description(tool_descriptions)
    
    return TaskOutput(output=str(response), trajectory=tools_use_extractor.extract_agent_tools_used_from_messages(agent.messages))
```

## 평가 결과

`TrajectoryEvaluator`는 다음 필드를 가진 `EvaluationOutput` 객체를 돌려준다.

| 필드 | 설명 |
|------|------|
| `score` | 궤적 품질을 나타내는 0.0~1.0 사이의 실수 |
| `test_pass` | 궤적이 평가를 통과했는지 나타내는 불리언 |
| `reason` | 심판의 판단 근거를 담은 문자열 |
| `label` | 결과를 분류하는 선택적 레이블 |

## 모범 사례

1. **추출기 사용**: 궤적 정보는 항상 `tools_use_extractor` 함수로 효율적으로 추출한다.
2. **설명을 실행 중에 갱신**: 추출한 도구 설명으로 `update_trajectory_description()`을 호출한다.
3. **궤적은 간결하게**: 컨텍스트 넘침을 막기 위해 꼭 필요한 정보(예: 도구 이름)만 추출한다.
4. **기대 궤적을 명확히 정의**: 기대하는 행동의 순서를 정확히 명시한다.
5. **알맞은 일치 방식 선택**: 필요에 따라 정확 일치, 순서 일치, 순서 무관 일치 중에서 고른다.

## 자주 쓰는 패턴

### 패턴 1: 워크플로 검증

인증 → 입력 검증 → 요청 처리 → 로그 기록 순서를 모두 지켰는지 본다. 모든 단계가 순서대로 있으면 1.0, 하나라도 빠지면 0.0이다.

```python
evaluator = TrajectoryEvaluator(
    rubric="""
    Required workflow:
    1. Authenticate user
    2. Validate input
    3. Process request
    4. Log action
    
    Score 1.0 if all steps present in order.
    Score 0.0 if any step is missing.
    """
)
```

### 패턴 2: 효율성 평가

불필요한 단계가 얼마나 있는지에 따라 점수를 나눈다(최소 단계 1.0, 일부 중복 0.7, 중복 많음 0.4, 비효율적 접근 0.0).

```python
evaluator = TrajectoryEvaluator(
    rubric="""
    Evaluate efficiency:
    - Minimum necessary steps: Score 1.0
    - Some redundant steps: Score 0.7
    - Many redundant steps: Score 0.4
    - Inefficient approach: Score 0.0
    """
)
```

### 패턴 3: 메트릭을 활용한 분석

궤적과 함께 메트릭도 추출해 추가 분석(예: 전체 도구 호출 횟수)에 쓴다.

```python
def task_with_metrics(case: Case) -> dict:
    agent = Agent(tools=[...], callback_handler=None)
    response = agent(case.input)
    
    # 궤적과 메트릭을 모두 얻기
    trajectory = tools_use_extractor.extract_agent_tools_used_from_messages(agent.messages)
    metrics = tools_use_extractor.extract_agent_tools_used_from_metrics(response)
    
    # 메트릭으로 추가 분석
    print(f"Total tool calls: {sum(m['call_count'] for m in metrics)}")
    
    return TaskOutput(output=str(response), trajectory=trajectory)
```

## 관련 평가자

- [**OutputEvaluator**](output_evaluator.md): 최종 출력의 품질을 평가한다.
- [**ToolParameterAccuracyEvaluator**](tool_parameter_evaluator.md): 도구 파라미터가 올바른지 평가한다.
- [**ToolSelectionAccuracyEvaluator**](tool_selection_evaluator.md): 올바른 도구를 골랐는지 평가한다.
- [**GoalSuccessRateEvaluator**](goal_success_rate_evaluator.md): 전체 목표를 달성했는지 평가한다.

## 핵심 정리

- `TrajectoryEvaluator`는 에이전트의 도구 호출/행동 순서를 루브릭 기준으로 LLM 심판이 0.0~1.0으로 채점한다.
- 태스크는 `TaskOutput(output=..., trajectory=...)`을 돌려주고, 케이스에는 `expected_trajectory`를 넣는다.
- 심판은 `exact_match_scorer`, `in_order_match_scorer`, `any_order_match_scorer` 세 내장 도구로 일치 여부를 판단한다.
- `tools_use_extractor`의 함수들(`extract_agent_tools_used_from_messages`, `extract_agent_tools_used_from_metrics`, `extract_tools_description`)로 필요한 정보만 뽑아 컨텍스트 넘침을 막는다.
- `update_trajectory_description()`으로 도구 설명을 평가자에 실행 중에 전달한다.
