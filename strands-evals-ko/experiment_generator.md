# 실험 생성기 (Experiment generator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/experiment_generator/

**한눈에 보기**

- `ExperimentGenerator`는 에이전트의 도구와 작업 설명을 받아 LLM으로 테스트 케이스를 생성하고, 기본 평가자용 루브릭도 만들어 준다.
- 생성 방법은 컨텍스트에서, 처음부터(주제 목록에서), 기존 실험을 본떠서, 기존 실험을 확장하는 네 가지다.
- 케이스는 쉬움 ~30% / 보통 ~50% / 어려움 ~20%로 난이도가 자동 분배된다.
- 루브릭 자동 생성은 `OutputEvaluator`, `TrajectoryEvaluator`, `InteractionsEvaluator`만 지원한다.
- CLI에서는 `strands-evals generate`로 같은 생성기를 쓴다.

평가 스위트는 필요하지만 케이스를 하나하나 손으로 쓰고 싶지 않을 때 `ExperimentGenerator`가 대신 써 준다. 에이전트의 도구와 작업에 대한 설명을 주면, LLM을 사용해 테스트 케이스를 생성하고, 여러 주제와 난이도에 걸쳐 분배하며, 기본 평가자에 쓸 채점 루브릭을 붙여 줄 수도 있다.

다음과 같은 경우에 쓴다.

- 케이스를 손으로 쓰지 않고 평가 실험의 초안을 빠르게 만들고 싶을 때
- 케이스를 여러 주제나 시나리오에 분산하고 싶을 때([커버리지를 위한 주제 계획](topic_planning.md) 참고)
- 기본 평가자용 루브릭을 자동으로 생성하고 싶을 때
- 기존 실험에 새 케이스를 추가하거나, 한 작업의 실험을 비슷한 작업에 맞게 변형하고 싶을 때
- 커스텀 입력·출력·궤적 타입을 쓰고, 케이스를 병렬로 생성하고 싶을 때

## 기본 사용법

### 컨텍스트로부터 간단히 생성하기

```python
import asyncio
from strands_evals.generators import ExperimentGenerator
from strands_evals.evaluators import OutputEvaluator

# 생성기 초기화
generator = ExperimentGenerator[str, str](
    input_type=str,
    output_type=str,
    include_expected_output=True
)

# 컨텍스트로부터 실험 생성
async def generate_experiment():
    experiment = await generator.from_context_async(
        context="""
        Available tools:
        - calculator(expression: str) -> float: Evaluate mathematical expressions
        - current_time() -> str: Get current date and time
        """,
        task_description="Math and time assistant",
        num_cases=5,
        evaluator=OutputEvaluator
    )
    return experiment

# 생성 실행
experiment = asyncio.run(generate_experiment())
print(f"Generated {len(experiment.cases)} test cases")
```

생성된 케이스를 다양하고 서로 겹치지 않는 주제에 분배하려면(`num_topics`를 넘기거나 `TopicPlanner`로 주제를 명시적으로 계획), [커버리지를 위한 주제 계획](topic_planning.md)을 참고한다.

> 💡 **이해 포인트:** `evaluator=OutputEvaluator`처럼 인스턴스가 아니라 **클래스**를 넘긴다. 생성기가 이 클래스에 맞는 루브릭을 생성해 평가자를 만들어 실험에 붙인다.

### 명령줄에서 생성하기

[`strands-evals generate`](cli/generate.md) 하위 명령이 같은 생성기를 감싸고 있으므로, 스크립트를 쓰지 않고도 실험 초안을 만들 수 있다.

```bash
# 주제 없이: 컨텍스트 설명으로 10개 케이스 생성
strands-evals generate \
  --context "$(cat tools.txt)" \
  --task-description "Math and time assistant" \
  --num-cases 10 \
  --evaluator OutputEvaluator \
  -o experiments/generated.json

# 주제 사용: 15개 케이스를 계획된 3개 주제에 분배
strands-evals generate \
  --context "$(cat tools.txt)" \
  --task-description "Customer service assistant" \
  --num-cases 15 \
  --num-topics 3 \
  --evaluator TrajectoryEvaluator \
  -o experiments/generated.json
```

CLI는 `--experiment`로 기존 실험 파일을 확장할 수도 있다. 전체 플래그는 [`strands-evals generate`](cli/generate.md)를 참고한다.

## 생성 방법

| 방법 | 메서드 | 용도 |
|------|--------|------|
| 1. 컨텍스트에서 | `from_context_async` | 케이스가 참조할 구체적인 컨텍스트(도구 설명 등)로 생성 |
| 2. 처음부터 | `from_scratch_async` | 주제 목록과 작업 설명만으로 생성 |
| 3. 기존 실험에서 | `from_experiment_async` | 기존 실험을 본떠 새 작업용 실험 생성 |
| 4. 기존 실험 갱신 | `update_current_experiment_async` | 기존 실험에 케이스(와 루브릭) 추가 |

### 1. 컨텍스트에서 생성

테스트 케이스가 참조해야 할 구체적인 컨텍스트를 바탕으로 실험을 생성한다.

```python
async def generate_from_context():
    experiment = await generator.from_context_async(
        context="Agent with weather API and location tools",
        task_description="Weather information assistant",
        num_cases=10,
        num_topics=2,  # 선택: 주제별로 분배
        evaluator=OutputEvaluator
    )
    return experiment
```

### 2. 처음부터 생성

주제 목록과 작업 설명으로 실험을 생성한다.

```python
async def generate_from_scratch():
    experiment = await generator.from_scratch_async(
        topics=["product search", "order tracking", "returns"],
        task_description="E-commerce customer service",
        num_cases=12,
        evaluator=TrajectoryEvaluator
    )
    return experiment
```

### 3. 기존 실험에서 생성

기존 실험에서 착안한 새 실험을 만든다.

```python
async def generate_from_experiment():
    # 기존 실험 불러오기
    source_experiment = Experiment.from_file("original_experiment.json")

    # 새 작업을 위한 비슷한 실험 생성
    new_experiment = await generator.from_experiment_async(
        source_experiment=source_experiment,
        task_description="New task with similar structure",
        num_cases=8,
        extra_information="Additional context about tools and capabilities"
    )
    return new_experiment
```

### 4. 기존 실험 갱신

기존 실험에 테스트 케이스를 추가해 확장한다.

```python
async def update_experiment():
    source_experiment = Experiment.from_file("current_experiment.json")
    
    updated_experiment = await generator.update_current_experiment_async(
        source_experiment=source_experiment,
        task_description="Enhanced task description",
        num_cases=5,  # 새 케이스 5개 추가
        context="Additional context for new cases",
        add_new_cases=True,
        add_new_rubric=True
    )
    return updated_experiment
```

> 💡 **이해 포인트:** `add_new_cases`는 새 케이스를 추가할지, `add_new_rubric`은 루브릭을 새로 생성할지를 정한다. 기존 루브릭을 유지하려면 `add_new_rubric=False`로 둔다(아래 전체 예제 참고).

## 구성 옵션

### 입력·출력 타입

생성될 테스트 케이스의 구조를 설정한다.

```python
from typing import Dict, List

# 복합 타입
generator = ExperimentGenerator[Dict[str, str], List[str]](
    input_type=Dict[str, str],
    output_type=List[str],
    include_expected_output=True,
    include_expected_trajectory=True,
    include_metadata=True
)
```

### 병렬 생성

테스트 케이스를 동시에 몇 개까지 생성할지 조절한다.

```python
generator = ExperimentGenerator[str, str](
    input_type=str,
    output_type=str,
    max_parallel_num_cases=20  # 최대 20개 케이스를 병렬로 생성
)
```

### 커스텀 프롬프트

커스텀 프롬프트로 생성 동작을 바꾼다.

```python
generator = ExperimentGenerator[str, str](
    input_type=str,
    output_type=str,
    case_system_prompt="Custom prompt for case generation...",
    rubric_system_prompt="Custom prompt for rubric generation...",
)
```

두 프롬프트 모두 기본값은 `strands_evals.generators.prompt_template.prompt_templates`에 있는 내장 템플릿이다.

이 문서에 등장한 `ExperimentGenerator` 생성자 파라미터를 정리하면 다음과 같다.

| 파라미터 | 설명 |
|----------|------|
| `input_type` | 케이스 입력 타입 |
| `output_type` | 케이스 출력 타입 |
| `include_expected_output` | 기대 출력(`expected_output`)을 생성할지 여부 |
| `include_expected_trajectory` | 기대 궤적(`expected_trajectory`)을 생성할지 여부 |
| `include_metadata` | 메타데이터를 생성할지 여부 |
| `max_parallel_num_cases` | 병렬로 생성할 최대 케이스 수 |
| `case_system_prompt` | 케이스 생성용 시스템 프롬프트 |
| `rubric_system_prompt` | 루브릭 생성용 시스템 프롬프트 |

## 전체 예제: 다단계 데이터셋 생성

```python
import asyncio
from strands_evals.generators import ExperimentGenerator
from strands_evals.evaluators import OutputEvaluator, TrajectoryEvaluator

async def build_dataset():
    # 궤적 지원을 켠 생성기 초기화
    generator = ExperimentGenerator[str, str](
        input_type=str,
        output_type=str,
        include_expected_output=True,
        include_expected_trajectory=True,
        include_metadata=True
    )
    
    # 1단계: 주제 계획을 사용해 초기 실험 생성
    print("Step 1: Generating initial experiment...")
    experiment = await generator.from_context_async(
        context="""
        Multi-agent system with:
        - Research agent: Searches and analyzes information
        - Writing agent: Creates content and summaries
        - Review agent: Validates and improves outputs
        
        Tools available:
        - web_search(query: str) -> str
        - summarize(text: str) -> str
        - fact_check(claim: str) -> bool
        """,
        task_description="Research and content creation assistant",
        num_cases=15,
        num_topics=3,  # Research, Writing, Review
        evaluator=TrajectoryEvaluator
    )
    
    print(f"Generated {len(experiment.cases)} cases across 3 topics")
    
    # 2단계: 커버리지를 넓히기 위해 케이스 추가
    print("\nStep 2: Expanding experiment...")
    expanded_experiment = await generator.update_current_experiment_async(
        source_experiment=experiment,
        task_description="Research and content creation with edge cases",
        num_cases=5,
        context="Focus on error handling and complex multi-step scenarios",
        add_new_cases=True,
        add_new_rubric=False  # 기존 루브릭 유지
    )
    
    print(f"Expanded to {len(expanded_experiment.cases)} total cases")
    
    # 3단계: 생성된 루브릭으로 두 번째 LLM 심판 평가자를 추가한다.
    # construct_evaluator_async는 기본 평가자 클래스만 받는다
    # (OutputEvaluator, TrajectoryEvaluator, InteractionsEvaluator).
    print("\nStep 3: Adding output-quality evaluator...")
    output_eval = await generator.construct_evaluator_async(
        prompt="Evaluate output quality for research and content creation tasks",
        evaluator=OutputEvaluator
    )
    expanded_experiment.evaluators.append(output_eval)

    # 기본 평가자가 아닌 경우(예: HelpfulnessEvaluator)는 직접 인스턴스를 만든다:
    # expanded_experiment.evaluators.append(HelpfulnessEvaluator())

    # 4단계: 실험 저장
    expanded_experiment.to_file("research_dataset")
    print("\nDataset saved to ./research_dataset.json")

    return expanded_experiment

# 다단계 생성 실행
experiment = asyncio.run(build_dataset())

# 결과 확인
print(f"\nFinal experiment:")
print(f"- Total cases: {len(experiment.cases)}")
print(f"- Evaluators: {len(experiment.evaluators)}")
print(f"- Categories: {set(c.metadata.get('category', 'unknown') for c in experiment.cases if c.metadata)}")
```

흐름을 정리하면 다음과 같다.

1. 주제 3개로 나눠 케이스 15개를 생성하고 `TrajectoryEvaluator`용 루브릭을 만든다.
2. 오류 처리와 복잡한 다단계 시나리오에 초점을 맞춘 케이스 5개를 추가한다(루브릭은 유지).
3. `construct_evaluator_async`로 출력 품질용 `OutputEvaluator`를 하나 더 만들어 붙인다.
4. `research_dataset.json`으로 저장한다.

## 난이도 수준

생성기는 테스트 케이스를 자동으로 여러 난이도에 분배한다.

| 난이도 | 비율 | 내용 |
|--------|------|------|
| Easy | 약 30% | 기본적이고 단순한 시나리오 |
| Medium | 약 50% | 표준적인 복잡도 |
| Hard | 약 20% | 복잡한 시나리오, 엣지 케이스 |

## 지원하는 평가자

생성기는 다음 기본 평가자에 대해 루브릭을 자동으로 만들 수 있다.

| 평가자 | 평가 대상 |
|--------|-----------|
| `OutputEvaluator` | 출력 품질 |
| `TrajectoryEvaluator` | 도구 사용 순서 |
| `InteractionsEvaluator` | 대화 상호작용 |

그 밖의 평가자를 쓸 때는 `evaluator=None`을 넘기거나 `Evaluator()`를 자리 표시자(placeholder)로 쓴다.

## 모범 사례

### 1. 풍부한 컨텍스트 제공

```python
# 좋은 예: 자세한 컨텍스트
context = """
Agent capabilities:
- Tool 1: search_database(query: str) -> List[Result]
  Returns up to 10 results from knowledge base
- Tool 2: analyze_sentiment(text: str) -> Dict[str, float]
  Returns sentiment scores (positive, negative, neutral)
  
Agent behavior:
- Always searches before answering
- Cites sources in responses
- Handles "no results" gracefully
"""

# 덜 효과적인 예: 모호한 컨텍스트
context = "Agent with search and analysis tools"
```

도구의 시그니처와 반환값, 에이전트의 행동 규칙까지 적어 줄수록 생성되는 케이스가 구체적이 된다.

### 2. 큰 데이터셋에는 주제 계획 사용

```python
# 15개 이상 케이스라면 주제 계획을 사용한다
experiment = await generator.from_context_async(
    context=context,
    task_description=task,
    num_cases=20,
    num_topics=4  # 다양한 커버리지 확보
)
```

### 3. 반복하며 확장

```python
# 작게 시작
initial = await generator.from_context_async(
    context=context,
    task_description=task,
    num_cases=5
)

# 테스트하고 다듬기
# ... 평가 실행 ...

# 발견한 내용을 바탕으로 확장
expanded = await generator.update_current_experiment_async(
    source_experiment=initial,
    task_description=task,
    num_cases=10,
    context="Focus on areas where initial cases showed weaknesses"
)
```

### 4. 중간 결과 저장

```python
# 생성 단계마다 저장
experiment.to_file(f"experiment_v{version}")
```

## 자주 쓰는 패턴

### 패턴 1: 평가 스위트 초안 만들기

```python
async def bootstrap_evaluation():
    generator = ExperimentGenerator[str, str](str, str)
    
    experiment = await generator.from_context_async(
        context="Your agent context here",
        task_description="Your task here",
        num_cases=10,
        num_topics=2,
        evaluator=OutputEvaluator
    )
    
    experiment.to_file("initial_suite")
    return experiment
```

### 패턴 2: 기존 실험 변형

```python
async def adapt_for_new_task():
    source = Experiment.from_file("existing_experiment.json")
    generator = ExperimentGenerator[str, str](str, str)
    
    adapted = await generator.from_experiment_async(
        source_experiment=source,
        task_description="New task description",
        num_cases=len(source.cases),
        extra_information="New context and tools"
    )
    
    return adapted
```

### 패턴 3: 점진적 확장

```python
async def expand_incrementally():
    experiment = Experiment.from_file("current.json")
    generator = ExperimentGenerator[str, str](str, str)
    
    # 엣지 케이스 추가
    experiment = await generator.update_current_experiment_async(
        source_experiment=experiment,
        task_description="Focus on edge cases",
        num_cases=5,
        context="Error handling, boundary conditions",
        add_new_cases=True,
        add_new_rubric=False
    )
    
    # 성능 관련 케이스 추가
    experiment = await generator.update_current_experiment_async(
        source_experiment=experiment,
        task_description="Focus on performance",
        num_cases=5,
        context="Large inputs, complex queries",
        add_new_cases=True,
        add_new_rubric=False
    )
    
    return experiment
```

## 문제 해결

### 문제: 생성된 케이스가 서로 너무 비슷하다

**해결**: 주제 수를 늘려 주제 계획을 사용한다.

```python
experiment = await generator.from_context_async(
    context=context,
    task_description=task,
    num_cases=20,
    num_topics=5  # 주제 다양성 확대
)
```

### 문제: 케이스가 기대한 복잡도와 맞지 않는다

**해결**: 더 자세한 컨텍스트와 예시를 제공한다.

```python
context = """
Detailed context with:
- Specific tool descriptions
- Expected behavior patterns
- Example scenarios
- Edge cases to consider
"""
```

### 문제: 루브릭 생성이 실패한다

**해결**: 루브릭을 직접 지정하거나 자동 생성을 건너뛴다.

```python
# 방법 1: 커스텀 루브릭 제공
evaluator = OutputEvaluator(rubric="Your custom rubric here")
experiment = Experiment(cases=cases, evaluators=[evaluator])

# 방법 2: 평가자 없이 생성
experiment = await generator.from_context_async(
    context=context,
    task_description=task,
    num_cases=10,
    evaluator=None  # 루브릭 자동 생성 안 함
)
```

## 관련 문서

- [빠른 시작 가이드](quickstart.md): Strands Evals 시작하기
- [`strands-evals generate`](cli/generate.md): 명령줄에서 실험 생성
- [커버리지를 위한 주제 계획](topic_planning.md): `TopicPlanner`로 케이스를 주제별로 분배
- [Output Evaluator](evaluators/output_evaluator.md): 출력 평가
- [Trajectory Evaluator](evaluators/trajectory_evaluator.md): 궤적 평가
- [데이터셋 관리](how-to/experiment_management.md): 데이터셋 관리와 정리
- [직렬화](how-to/serialization.md): 실험 저장과 불러오기

## 핵심 정리

- `ExperimentGenerator[입력타입, 출력타입]`은 컨텍스트·작업 설명으로부터 LLM이 케이스와 루브릭을 생성하게 한다.
- 생성 메서드는 `from_context_async`, `from_scratch_async`, `from_experiment_async`, `update_current_experiment_async` 네 가지다.
- 루브릭 자동 생성(및 `construct_evaluator_async`)은 `OutputEvaluator`, `TrajectoryEvaluator`, `InteractionsEvaluator`만 지원하며, 그 외는 `evaluator=None`으로 생성한 뒤 직접 인스턴스를 붙인다.
- 난이도는 Easy ~30%, Medium ~50%, Hard ~20%로 자동 분배된다.
- 컨텍스트를 자세히 쓰고, 15개 이상이면 `num_topics`를 쓰고, 작게 시작해 확장하며 단계마다 `to_file()`로 저장한다.
