# 사용자 정의 평가자 (Custom Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/custom_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 내장 평가자로 부족할 때, 기본 `Evaluator` 클래스를 상속해 도메인에 맞는 평가 로직을 직접 만든다.
- **평가 레벨**: 직접 정한다. 케이스당 결과 하나를 내도 되고, 도구 호출마다 결과를 내는 다중 레벨 평가도 만들 수 있다.
- **점수 방식**: 직접 정한다. 다만 `score`는 `0.0`~`1.0` 사이 실수로 유지하고, 결과는 항상 `EvaluationOutput` 리스트로 반환한다.
- **구현 요점**: `evaluate`만 필수로 구현하면 된다. `evaluate_async`는 기본 구현이 있어 진짜 비동기 처리가 필요할 때만 재정의한다.

Strands Evals SDK에서는 기본 `Evaluator` 클래스를 상속해 사용자 정의 평가자(Custom Evaluator)를 만들 수 있다. 이를 통해 고유한 요구 사항에 맞춘 도메인 특화 평가 로직을 구현한다. 전체 예제는 [GitHub](https://github.com/strands-agents/harness-sdk/blob/main/site/docs/examples/evals-sdk/custom_evaluator.py)에서 볼 수 있다.

## 언제 만드나

다음과 같은 경우 사용자 정의 평가자를 만든다.

- 내장 평가자로는 요구 사항을 충족할 수 없을 때
- 도메인에 특화된 평가 로직이 필요할 때
- 외부 평가 서비스를 연동하고 싶을 때
- 독자적인 채점 알고리즘이 필요할 때
- 특정한 데이터 처리나 분석이 필요할 때

## 기본 Evaluator 클래스

모든 평가자는 평가의 뼈대를 제공하는 기본 `Evaluator` 클래스를 상속한다. `evaluate`를 구현하면 된다. 기본 클래스가 `asyncio.to_thread`로 `evaluate`를 스레드에서 실행하는 기본 `evaluate_async`를 제공하므로, `evaluate_async`는 네이티브 비동기 경로(예: 비동기 LLM 호출)가 있을 때만 재정의한다.

```python
from strands_evals.evaluators import Evaluator
from strands_evals.types.evaluation import EvaluationData, EvaluationOutput
from typing_extensions import TypeVar

InputT = TypeVar("InputT")
OutputT = TypeVar("OutputT")

class CustomEvaluator(Evaluator[InputT, OutputT]):
    def __init__(self, custom_param: str):
        super().__init__()
        self.custom_param = custom_param

    def evaluate(self, evaluation_case: EvaluationData[InputT, OutputT]) -> list[EvaluationOutput]:
        """Synchronous evaluation implementation."""
        # 여기에 평가 로직을 작성한다
        pass
```

> 💡 **이해 포인트:** `Evaluator[InputT, OutputT]`의 두 타입 변수는 케이스 입력 타입과 출력 타입이다. `Case[str, str]`, `Experiment[str, str]`처럼 실험 쪽 타입과 맞춰 쓰면 타입 검사기가 도움을 준다.

## 구현할 메서드

| 메서드 | 필수 여부 | 파라미터 | 반환값 | 설명 |
|---|---|---|---|---|
| `evaluate(evaluation_case: EvaluationData) -> list[EvaluationOutput]` | 필수 | `evaluation_case`: 입력, 출력, 기대값, 궤적을 담고 있다 | 점수와 근거를 담은 `EvaluationOutput` 객체 리스트 | 하위 클래스가 반드시 구현해야 하는 유일한 메서드. 기본 `evaluate`는 `NotImplementedError`를 던진다. |
| `evaluate_async(evaluation_case: EvaluationData) -> list[EvaluationOutput]` | 선택 | `evaluate()`와 같다 | `evaluate()`와 같다 | 기본 클래스가 `asyncio.to_thread`로 `evaluate`에 위임하는 기본 구현을 제공하므로, 동기 `evaluate`만 있는 평가자도 비동기 경로에서 그대로 동작한다. 비동기 LLM 호출처럼 진짜 비동기 작업을 돌릴 때 재정의한다. |

## EvaluationData 구조

`evaluation_case` 파라미터는 다음을 제공한다.

| 필드 | 설명 |
|---|---|
| `input` | 태스크에 들어간 입력 |
| `actual_output` | 에이전트가 실제로 낸 출력 |
| `expected_output` | 기대 출력(제공한 경우) |
| `actual_trajectory` | 실행 궤적(수집한 경우) |
| `expected_trajectory` | 기대 궤적(제공한 경우) |
| `actual_interactions` | 에이전트 간 상호작용(해당하는 경우) |
| `expected_interactions` | 기대 상호작용(제공한 경우) |

## EvaluationOutput 구조

평가자는 다음 필드를 가진 `EvaluationOutput` 객체를 반환해야 한다.

| 필드 | 설명 |
|---|---|
| `score` | `0.0`~`1.0` 사이 실수 |
| `test_pass` | 통과/실패를 나타내는 불리언 |
| `reason` | 평가를 설명하는 문자열 |
| `label` | 범주형 레이블(선택) |

## 예제: 간단한 사용자 정의 평가자

출력 길이가 허용 범위 안에 있는지 확인하는 평가자다.

```python
from strands_evals.evaluators import Evaluator
from strands_evals.types.evaluation import EvaluationData, EvaluationOutput
from typing_extensions import TypeVar

InputT = TypeVar("InputT")
OutputT = TypeVar("OutputT")

class LengthEvaluator(Evaluator[InputT, OutputT]):
    """Evaluates if output length is within acceptable range."""
    
    def __init__(self, min_length: int, max_length: int):
        super().__init__()
        self.min_length = min_length
        self.max_length = max_length
    
    def evaluate(self, evaluation_case: EvaluationData[InputT, OutputT]) -> list[EvaluationOutput]:
        output_text = str(evaluation_case.actual_output)
        length = len(output_text)
        
        if self.min_length <= length <= self.max_length:
            score = 1.0
            test_pass = True
            reason = f"Output length {length} is within acceptable range [{self.min_length}, {self.max_length}]"
        else:
            score = 0.0
            test_pass = False
            reason = f"Output length {length} is outside acceptable range [{self.min_length}, {self.max_length}]"
        
        return [EvaluationOutput(score=score, test_pass=test_pass, reason=reason)]
    
    async def evaluate_async(self, evaluation_case: EvaluationData[InputT, OutputT]) -> list[EvaluationOutput]:
        # 간단한 평가자라면 비동기 버전에서 동기 버전을 그대로 호출해도 된다
        return self.evaluate(evaluation_case)
```

> 💡 **이해 포인트:** 위에서 설명했듯 기본 클래스가 `evaluate_async`를 제공하므로, 이 예제의 `evaluate_async` 재정의는 사실 생략해도 동작한다.

## 예제: LLM 기반 사용자 정의 평가자

응답의 어조(Tone)를 LLM 심판으로 평가하는 평가자다. 심판 에이전트가 `structured_output_model=EvaluationOutput`으로 결과를 바로 `EvaluationOutput` 형태로 반환하게 한다.

```python
from strands import Agent
from strands_evals.evaluators import Evaluator
from strands_evals.types.evaluation import EvaluationData, EvaluationOutput
from typing_extensions import TypeVar

InputT = TypeVar("InputT")
OutputT = TypeVar("OutputT")

class ToneEvaluator(Evaluator[InputT, OutputT]):
    """Evaluates the tone of agent responses."""
    
    def __init__(self, expected_tone: str, model: str | None = None):
        super().__init__()
        self.expected_tone = expected_tone
        self.model = model
    
    def evaluate(self, evaluation_case: EvaluationData[InputT, OutputT]) -> list[EvaluationOutput]:
        judge = Agent(
            model=self.model,
            system_prompt=f"""
            Evaluate if the response has a {self.expected_tone} tone.
            Score 1.0 if tone matches perfectly.
            Score 0.5 if tone is partially appropriate.
            Score 0.0 if tone is inappropriate.
            """,
            callback_handler=None
        )
        
        prompt = f"""
        Input: {evaluation_case.input}
        Response: {evaluation_case.actual_output}

        Evaluate the tone of the response.
        """

        agent_result = judge(prompt, structured_output_model=EvaluationOutput)
        return [agent_result.structured_output]

    async def evaluate_async(self, evaluation_case: EvaluationData[InputT, OutputT]) -> list[EvaluationOutput]:
        judge = Agent(
            model=self.model,
            system_prompt=f"""
            Evaluate if the response has a {self.expected_tone} tone.
            Score 1.0 if tone matches perfectly.
            Score 0.5 if tone is partially appropriate.
            Score 0.0 if tone is inappropriate.
            """,
            callback_handler=None
        )
        
        prompt = f"""
        Input: {evaluation_case.input}
        Response: {evaluation_case.actual_output}

        Evaluate the tone of the response.
        """

        agent_result = await judge.invoke_async(prompt, structured_output_model=EvaluationOutput)
        return [agent_result.structured_output]
```

> 💡 **이해 포인트:** 이 예제는 `evaluate_async`를 재정의할 만한 경우다. `judge.invoke_async(...)`로 심판 호출 자체를 비동기로 하기 때문이다. 기본 구현에 맡기면 동기 `evaluate`가 스레드에서 실행된다.

## 예제: 지표 기반 사용자 정의 평가자

필수 키워드가 출력에 들어 있는지 비율로 채점하는 평가자다.

```python
from strands_evals.evaluators import Evaluator
from strands_evals.types.evaluation import EvaluationData, EvaluationOutput
from typing_extensions import TypeVar
import re

InputT = TypeVar("InputT")
OutputT = TypeVar("OutputT")

class KeywordPresenceEvaluator(Evaluator[InputT, OutputT]):
    """Evaluates if required keywords are present in output."""
    
    def __init__(self, required_keywords: list[str], case_sensitive: bool = False):
        super().__init__()
        self.required_keywords = required_keywords
        self.case_sensitive = case_sensitive
    
    def evaluate(self, evaluation_case: EvaluationData[InputT, OutputT]) -> list[EvaluationOutput]:
        output_text = str(evaluation_case.actual_output)
        if not self.case_sensitive:
            output_text = output_text.lower()
            keywords = [k.lower() for k in self.required_keywords]
        else:
            keywords = self.required_keywords
        
        found_keywords = [kw for kw in keywords if kw in output_text]
        missing_keywords = [kw for kw in keywords if kw not in output_text]
        
        score = len(found_keywords) / len(keywords) if keywords else 1.0
        test_pass = score == 1.0
        
        if test_pass:
            reason = f"All required keywords found: {found_keywords}"
        else:
            reason = f"Missing keywords: {missing_keywords}. Found: {found_keywords}"
        
        return [EvaluationOutput(
            score=score,
            test_pass=test_pass,
            reason=reason,
            label=f"{len(found_keywords)}/{len(keywords)} keywords"
        )]
    
    async def evaluate_async(self, evaluation_case: EvaluationData[InputT, OutputT]) -> list[EvaluationOutput]:
        return self.evaluate(evaluation_case)
```

점수는 찾은 키워드 수 / 전체 키워드 수이고, 모두 찾았을 때(`1.0`)만 통과한다. `label`에 `"2/3 keywords"` 같은 요약을 넣어 보고서에서 한눈에 볼 수 있게 했다.

## 사용자 정의 평가자 사용하기

```python
import asyncio

from strands_evals import Case, Experiment

# 테스트 케이스 생성
test_cases = [
    Case[str, str](
        name="test-1",
        input="Write a professional email",
        metadata={"category": "email"}
    ),
]

# 사용자 정의 평가자 사용
evaluator = ToneEvaluator(expected_tone="professional")

# 평가 실행
experiment = Experiment[str, str](cases=test_cases, evaluators=[evaluator])

async def main():
    report = await experiment.run_evaluations_async(task_function)
    report.run_display()

asyncio.run(main())
```

> 💡 **이해 포인트:** 원문 예제에서 `task_function`은 따로 정의되어 있지 않다. 실제로 돌리려면 케이스를 받아 에이전트 응답을 반환하는 함수를 직접 정의해야 한다. 예를 들어 [결정론적 평가자](deterministic_evaluators.md) 문서의 `get_response`처럼 `Agent(callback_handler=None)`를 만들어 `str(agent(case.input))`을 반환하는 형태면 된다.

## 모범 사례

1. **기본 Evaluator를 상속한다**: 항상 `Evaluator` 클래스를 확장한다.
2. **`evaluate`를 구현한다**: `evaluate_async`는 네이티브 비동기 경로가 있을 때만 재정의한다. 그렇지 않으면 상속받은 기본 구현으로 충분하다.
3. **리스트를 반환한다**: 항상 `EvaluationOutput` 객체 리스트를 반환한다.
4. **근거를 명확히 쓴다**: `reason` 필드에 자세한 설명을 넣는다.
5. **점수 범위를 지킨다**: 점수는 `0.0`~`1.0` 사이로 유지한다.
6. **경계 사례를 처리한다**: 데이터가 없거나 형식이 잘못된 경우를 고려한다.
7. **파라미터를 문서화한다**: 평가자가 무엇을 기대하는지 명확히 적는다.
8. **충분히 테스트한다**: 다양한 테스트 케이스로 평가자를 검증한다.

## 고급: 다중 레벨 평가

궤적 안의 도구 호출마다 결과를 하나씩 내는 식으로, 여러 레벨에서 평가할 수 있다.

```python
class MultiLevelEvaluator(Evaluator[InputT, OutputT]):
    """Evaluates at multiple levels (e.g., per tool call)."""
    
    def evaluate(self, evaluation_case: EvaluationData[InputT, OutputT]) -> list[EvaluationOutput]:
        results = []
        
        # 궤적의 도구 호출을 하나씩 평가한다
        if evaluation_case.actual_trajectory:
            for tool_call in evaluation_case.actual_trajectory:
                # 이 도구 호출을 평가한다
                score = self._evaluate_tool_call(tool_call)
                results.append(EvaluationOutput(
                    score=score,
                    test_pass=score >= 0.5,
                    reason=f"Tool call evaluation: {tool_call}"
                ))
        
        return results
    
    def _evaluate_tool_call(self, tool_call):
        # 도구 호출 평가 로직을 작성한다
        return 1.0
```

> 💡 **이해 포인트:** 반환 타입이 리스트인 이유가 여기에 있다. `ToolSelectionAccuracyEvaluator` 같은 내장 도구 레벨 평가자도 도구 호출마다 `EvaluationOutput`을 하나씩 담은 리스트를 반환한다.

## 관련 문서

- [**OutputEvaluator**](output_evaluator.md): 사용자 정의 루브릭을 쓰는 LLM 기반 출력 평가
- [**TrajectoryEvaluator**](trajectory_evaluator.md): 순서 기반 평가
- [**Evaluator 기본 클래스**](https://github.com/strands-agents/evals/blob/main/src/strands_evals/evaluators/evaluator.py#L19): 핵심 평가자 인터페이스

## 핵심 정리

- 사용자 정의 평가자는 `Evaluator[InputT, OutputT]`를 상속하고 `evaluate`만 구현하면 된다. 기본 `evaluate`는 `NotImplementedError`를 던진다.
- `evaluate_async`는 기본 클래스가 `asyncio.to_thread`로 `evaluate`에 위임하므로, 비동기 LLM 호출처럼 진짜 비동기 작업이 있을 때만 재정의한다.
- 입력은 `EvaluationData`(`input`, `actual_output`, `expected_output`, 궤적, 상호작용), 출력은 항상 `EvaluationOutput` 리스트다.
- 규칙 기반(길이), LLM 기반(어조), 지표 기반(키워드 비율), 다중 레벨(도구 호출별) 등 원하는 방식으로 채점할 수 있다.
- 점수는 `0.0`~`1.0`으로 유지하고, `reason`에 근거를 자세히 남긴다.
