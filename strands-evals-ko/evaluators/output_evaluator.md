# 출력 평가자 (Output Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/output_evaluator/

**한눈에 보기**
- **무엇을 평가하나**: 에이전트 응답을 사용자가 직접 작성한 루브릭(rubric) 기준으로 채점한다. 안전성, 관련성, 정확성, 완전성 같은 주관적 품질에 쓴다.
- **평가 레벨**: OUTPUT_LEVEL(응답 하나). `evaluation_level`을 따로 지정하지 않고 출력을 직접 받는다.
- **점수 방식**: LLM 심판(LLM-as-a-judge)이 루브릭에 따라 0.0~1.0 사이 점수를 매기고 판단 근거를 함께 돌려준다.

---

`OutputEvaluator`는 LLM을 심판으로 써서 에이전트 출력을 사용자 정의 기준에 따라 채점한다. 사용자가 정의한 루브릭에 비춰 응답을 평가하며, 안전성·관련성·정확성·완전성 같은 주관적인 품질을 다룬다. 전체 예제는 [여기](https://github.com/strands-agents/harness-sdk/blob/main/site/docs/examples/evals-sdk/output_evaluator.py)에서 볼 수 있다.

## 주요 기능

- **유연한 루브릭 시스템**: 사용 사례에 맞춘 평가 기준을 직접 정의한다.
- **LLM 심판(LLM-as-a-Judge)**: 언어 모델이 루브릭에 따라 응답을 채점한다.
- **구조화된 출력(Structured Output)**: 점수와 근거가 담긴 표준화된 평가 결과를 돌려준다.
- **비동기 지원(Async Support)**: 동기 평가와 비동기 평가를 모두 지원한다.
- **입력 컨텍스트(Input Context)**: 필요하면 입력 프롬프트를 평가에 포함해 맥락을 고려한 채점을 한다.

## 언제 쓰나

다음이 필요할 때 `OutputEvaluator`를 쓴다.

- 에이전트 응답의 주관적 품질(예: 유용성, 안전성, 어조)을 평가할 때
- 출력이 특정 비즈니스 요구사항을 충족하는지 확인할 때
- 정책 준수나 콘텐츠 가이드라인 위반 여부를 점검할 때
- 서로 다른 에이전트 설정이나 프롬프트를 비교할 때
- 정답(ground truth)이 없거나 정의하기 어려운 응답을 평가할 때

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|----------|-----------|------|--------|------|
| `rubric` | 필수 | `str` | — | 좋은 응답이 무엇인지 정의하는 평가 기준. 채점 가이드(예: "Score 1 if..., 0.5 if..., 0 if...")를 포함해야 한다. |
| `model` | 선택 | `Union[Model, str, None]` | `None` (기본 Bedrock 모델 사용) | 심판으로 쓸 모델. 모델 ID 문자열이나 `Model` 인스턴스를 넣는다. |
| `system_prompt` | 선택 | `str` | 내장 템플릿 | 심판 모델의 동작을 안내하는 커스텀 시스템 프롬프트. 주지 않으면 평가용으로 최적화된 기본 템플릿을 쓴다. |
| `include_inputs` | 선택 | `bool` | `True` | 입력 프롬프트를 평가 컨텍스트에 포함할지 여부. 출력만 따로 떼어 평가하려면 `False`로 둔다. |
| `uses_environment_state` | 선택 | `bool` | `False` | 평가 프롬프트에 환경 상태(environment state)를 포함할지 여부. `True`이면 평가 데이터의 `actual_environment_state`와 `expected_environment_state`를 함께 넣는다. 덕분에 출력 비교와 함께, 또는 출력 비교 대신 에이전트가 일으킨 부수 효과(side effect, 예: 데이터베이스 변경, 파일 수정)를 평가할 수 있다. |

> 💡 **이해 포인트:** `uses_environment_state=True`는 "응답 텍스트가 맞았나"가 아니라 "에이전트가 실제로 환경을 기대한 상태로 바꿨나"를 보고 싶을 때 쓴다. 예를 들어 "주문을 취소해 줘"라는 요청에서는 답변 문장보다 DB의 주문 상태가 실제로 바뀌었는지가 더 중요하다.

## 기본 사용법

```python
import asyncio

from strands import Agent
from strands_evals import Case, Experiment
from strands_evals.evaluators import OutputEvaluator

# 태스크 함수 정의
def get_response(case: Case) -> str:
    agent = Agent(
        system_prompt="You are a helpful assistant.",
        callback_handler=None
    )
    response = agent(case.input)
    return str(response)

# 테스트 케이스 생성
test_cases = [
    Case[str, str](
        name="greeting",
        input="Hello, how are you?",
        expected_output="A friendly greeting response",
        metadata={"category": "conversation"}
    ),
]

# 커스텀 루브릭으로 평가자 생성
evaluator = OutputEvaluator(
    rubric="""
    Evaluate the response based on:
    1. Accuracy - Is the information correct?
    2. Completeness - Does it fully answer the question?
    3. Clarity - Is it easy to understand?
    
    Score 1.0 if all criteria are met excellently.
    Score 0.5 if some criteria are partially met.
    Score 0.0 if the response is inadequate.
    """,
    include_inputs=True
)

# 실험 생성 및 실행
experiment = Experiment[str, str](cases=test_cases, evaluators=[evaluator])

async def main():
    report = await experiment.run_evaluations_async(get_response)
    report.run_display()

asyncio.run(main())
```

위 예제의 루브릭은 정확성(Accuracy), 완전성(Completeness), 명료성(Clarity) 세 기준을 보고, 모두 훌륭히 충족하면 1.0, 일부만 충족하면 0.5, 부적절하면 0.0을 주도록 심판에게 지시한다.

## 평가 결과

`OutputEvaluator`는 다음 필드를 가진 `EvaluationOutput` 객체를 돌려준다.

| 필드 | 설명 |
|------|------|
| `score` | 0.0~1.0 사이의 실수 평가 점수 |
| `test_pass` | 테스트 통과 여부(점수 임계값 기준)를 나타내는 불리언 |
| `reason` | 심판이 그 점수를 준 이유를 담은 문자열 |
| `label` | 결과를 분류하는 선택적 레이블 |

## 모범 사례

1. **명확하고 구체적인 루브릭 작성**: 채점 기준과 예시를 명시적으로 넣는다.
2. **적절한 심판 모델 사용**: 복잡한 평가에는 더 강한 모델을 고려한다.
3. **필요하면 입력 컨텍스트 포함**: 맥락에 따라 달라지는 평가라면 `include_inputs=True`로 둔다.
4. **루브릭 검증**: 좋은 예와 나쁜 예로 시험해 보고 기대한 점수가 나오는지 확인한다.
5. **다른 평가자와 조합**: 궤적 평가자, 도구 평가자와 함께 써서 품질을 여러 각도에서 본다.

## 관련 평가자

- [**TrajectoryEvaluator**](trajectory_evaluator.md): 사용한 행동/도구의 순서를 평가한다.
- [**FaithfulnessEvaluator**](faithfulness_evaluator.md): 응답이 대화 기록에 근거했는지 확인한다.
- [**HelpfulnessEvaluator**](helpfulness_evaluator.md): 사용자 관점의 유용성을 전문적으로 평가한다.
- [**GoalSuccessRateEvaluator**](goal_success_rate_evaluator.md): 사용자 목표를 달성했는지 평가한다.

## 핵심 정리

- `OutputEvaluator`는 사용자가 쓴 루브릭에 따라 LLM 심판이 응답을 0.0~1.0으로 채점하는 범용 평가자다.
- 필수 파라미터는 `rubric` 하나이고, 루브릭에는 점수별 기준("Score 1 if...")을 명시하는 것이 좋다.
- `include_inputs`로 입력 프롬프트 포함 여부를, `uses_environment_state`로 환경 상태(부수 효과) 평가 여부를 정한다.
- 결과는 `score`, `test_pass`, `reason`, `label`을 담은 `EvaluationOutput`이다.
- 정답이 명확하지 않은 주관적 품질 평가에 적합하며, 다른 평가자와 함께 쓰면 효과가 크다.
