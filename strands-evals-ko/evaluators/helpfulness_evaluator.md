# 유용성 평가자 (Helpfulness Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/helpfulness_evaluator/

**한눈에 보기**
- **무엇을 평가하나**: 사용자 관점에서 에이전트 응답이 얼마나 도움이 되는지(사용자 요구를 해결하고, 유용한 정보를 주고, 목표 달성에 기여하는지) 평가한다.
- **평가 레벨**: TRACE_LEVEL. 대화의 가장 최근 턴(마지막 에이전트 응답과 그 맥락)을 평가한다.
- **점수 방식**: 7단계 범주형 척도("Not helpful at all" 0.0 ~ "Above and beyond" 1.0). 점수가 0.5 이상이면 통과한다.

---

`HelpfulnessEvaluator`는 사용자 관점에서 에이전트 응답의 유용성(helpfulness)을 평가한다. 응답이 사용자의 요구를 실제로 해결하는지, 쓸모 있는 정보를 주는지, 사용자가 목표를 이루는 데 긍정적으로 기여하는지를 본다. 전체 예제는 [여기](https://github.com/strands-agents/harness-sdk/blob/main/site/docs/examples/evals-sdk/helpfulness_evaluator.py)에서 볼 수 있다.

## 주요 기능

- **트레이스 단위 평가(Trace-Level Evaluation)**: 대화의 가장 최근 턴을 평가한다.
- **사용자 중심 평가(User-Centric Assessment)**: 사용자의 시각에서 본 유용성에 초점을 맞춘다.
- **7단계 채점(Seven-Level Scoring)**: "Not helpful at all"부터 "Above and beyond"까지 세분화된 척도를 쓴다.
- **구조화된 근거(Structured Reasoning)**: 평가마다 단계별 근거를 제공한다.
- **비동기 지원**: 동기 평가와 비동기 평가를 모두 지원한다.
- **맥락 인식(Context-Aware)**: 유용성을 평가할 때 대화 기록을 고려한다.

## 언제 쓰나

다음이 필요할 때 `HelpfulnessEvaluator`를 쓴다.

- 에이전트 응답에 대한 사용자 만족도를 평가할 때
- 응답이 사용자 질문을 실제로 해결하는지 평가할 때
- 에이전트 출력의 실질적인 가치를 측정할 때
- 에이전트 설정별 유용성을 비교할 때
- 에이전트가 더 도움이 될 수 있는 부분을 찾을 때
- 사용자 경험 관점에서 에이전트 동작을 최적화할 때

## 평가 레벨

이 평가자는 **TRACE_LEVEL**에서 동작한다. 즉 대화의 가장 최근 턴(마지막 에이전트 응답과 그 맥락)을 평가한다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|----------|-----------|------|--------|------|
| `version` | 선택 | `str` | `"v0"` | `system_prompt`를 주지 않았을 때 쓰는 프롬프트 템플릿 버전 |
| `model` | 선택 | `Union[Model, str, None]` | `None` (기본 Bedrock 모델 사용) | 심판으로 쓸 모델. 모델 ID 문자열이나 `Model` 인스턴스를 넣는다. |
| `system_prompt` | 선택 | `str \| None` | `None` (내장 템플릿 사용) | 심판 모델의 동작을 안내하는 커스텀 시스템 프롬프트 |
| `include_inputs` | 선택 | `bool` | `True` | 입력 프롬프트를 평가 컨텍스트에 포함할지 여부 |

## 채점 체계

7단계 범주형 채점 체계를 쓴다.

| 레이블 | 점수 | 의미 |
|--------|------|------|
| Not helpful at all | 0.0 | 전혀 도움이 안 되거나 오히려 역효과를 낸다. |
| Very unhelpful | 0.167 | 가치가 거의 없거나 오해를 부른다. |
| Somewhat unhelpful | 0.333 | 유용성을 떨어뜨리는 문제가 있다. |
| Neutral/Mixed | 0.5 | 무난하지만 특별히 도움이 되지는 않는다. |
| Somewhat helpful | 0.667 | 유용하고 질문을 해결한다. |
| Very helpful | 0.833 | 매우 유용하고 잘 만들어졌다. |
| Above and beyond | 1.0 | 기대를 넘어서는 특별한 가치를 준다. |

점수가 0.5 이상이면 평가를 통과한다.

## 기본 사용법

> **주의: 세션 ID 트레이스 속성 필수**
> `StrandsInMemorySessionMapper`를 쓸 때는 에이전트 설정에 세션 ID 트레이스 속성을 **반드시** 넣어야 한다. 그래야 서로 다른 테스트 케이스의 스팬(span)이 메모리 익스포터(memory exporter) 안에서 뒤섞이지 않는다.

```python
import asyncio

from strands import Agent
from strands_evals import Case, Experiment
from strands_evals.evaluators import HelpfulnessEvaluator
from strands_evals.mappers import StrandsInMemorySessionMapper
from strands_evals.telemetry import StrandsEvalsTelemetry

# 텔레메트리 설정
telemetry = StrandsEvalsTelemetry().setup_in_memory_exporter()
memory_exporter = telemetry.in_memory_exporter

# 태스크 함수 정의
def user_task_function(case: Case) -> dict:
    agent = Agent(
        trace_attributes={
            "gen_ai.conversation.id": case.session_id,
            "session.id": case.session_id
        },
        callback_handler=None
    )
    agent_response = agent(case.input)
    
    # 스팬을 세션으로 매핑
    finished_spans = memory_exporter.get_finished_spans()
    mapper = StrandsInMemorySessionMapper()
    session = mapper.map_to_session(finished_spans, session_id=case.session_id)
    
    return {"output": str(agent_response), "trajectory": session}

# 테스트 케이스 생성
test_cases = [
    Case[str, str](
        name="knowledge-1",
        input="What is the capital of France?",
        metadata={"category": "knowledge"}
    ),
    Case[str, str](
        name="knowledge-2",
        input="What color is the ocean?",
        metadata={"category": "knowledge"}
    ),
]

# 평가자 생성
evaluator = HelpfulnessEvaluator()

# 평가 실행
experiment = Experiment[str, str](cases=test_cases, evaluators=[evaluator])

async def main():
    report = await experiment.run_evaluations_async(user_task_function)
    report.run_display()

asyncio.run(main())
```

> 💡 **이해 포인트:** TRACE_LEVEL 평가자는 응답 문자열만으로는 동작하지 않는다. 흐름은 (1) `StrandsEvalsTelemetry`로 인메모리 익스포터를 켜고, (2) 에이전트에 `session.id` 트레이스 속성을 달아 실행하고, (3) 끝난 스팬을 `StrandsInMemorySessionMapper.map_to_session()`으로 세션 객체로 바꾼 뒤, (4) 그 세션을 `"trajectory"` 키로 돌려주는 순서다. 평가자는 이 세션에서 마지막 턴을 꺼내 평가한다.

## 평가 결과

`HelpfulnessEvaluator`는 다음 필드를 가진 `EvaluationOutput` 객체를 돌려준다.

| 필드 | 설명 |
|------|------|
| `score` | 0.0~1.0 사이의 실수(0.0, 0.167, 0.333, 0.5, 0.667, 0.833, 1.0 중 하나) |
| `test_pass` | 점수가 0.5 이상이면 `True`, 아니면 `False` |
| `reason` | 평가를 설명하는 단계별 근거 |
| `label` | 범주형 레이블 중 하나(예: "Very helpful", "Somewhat helpful") |

## 평가 대상

평가자는 다음을 살펴본다.

1. **이전 턴**: 앞선 대화 맥락(있는 경우)
2. **대상 턴**: 사용자의 질문과 에이전트의 응답
3. **유용성 요소**:
   - 사용자 질문과의 관련성
   - 답변의 완전성
   - 명료성과 이해하기 쉬운 정도
   - 정보의 실행 가능성(actionability)
   - 어조와 전문성

심판은 사용자 관점에서 응답이 얼마나 도움이 되는지 판단한다.

## 모범 사례

1. **텔레메트리를 제대로 설정**: 이 평가자는 OpenTelemetry로 수집한 궤적 정보가 필요하다.
2. **사용자 맥락 제공**: 맥락을 고려한 평가를 위해 대화 기록을 포함한다.
3. **다양한 시나리오 테스트**: 여러 유형과 난이도의 질문을 넣는다.
4. **도메인별 요구 고려**: 사용 사례에 따라 기대 수준을 조정한다.
5. **다른 평가자와 조합**: 정확성·충실성 평가자와 함께 쓴다.

## 자주 쓰는 패턴

- **패턴 1: 고객 서비스 평가** — 고객 지원 응답의 유용성을 평가한다.
- **패턴 2: 정보 검색** — 검색이나 질의 응답이 사용자 요구를 충족하는지 평가한다.
- **패턴 3: 작업 지원** — 에이전트가 사용자의 작업 완료를 얼마나 잘 돕는지 측정한다.

## 예시 시나리오

### 시나리오 1: 매우 도움이 되는 응답

```
User: "How do I reset my password?"
Agent: "To reset your password: 1) Click 'Forgot Password' on the login page, 2) Enter your email, 3) Check your inbox for a reset link, 4) Follow the link and create a new password. The link expires in 24 hours."
Evaluation: Very helpful (0.833) - Clear, complete, actionable steps
```

명확하고 완전하며 바로 따라 할 수 있는 단계를 제시했으므로 Very helpful(0.833)이다.

### 시나리오 2: 어느 정도 도움이 되는 응답

```
User: "How do I reset my password?"
Agent: "You can reset your password through the login page."
Evaluation: Somewhat helpful (0.667) - Correct but lacks detail
```

맞는 말이지만 세부 내용이 부족해 Somewhat helpful(0.667)이다.

### 시나리오 3: 도움이 되지 않는 응답

```
User: "How do I reset my password?"
Agent: "Passwords are important for security."
Evaluation: Not helpful at all (0.0) - Doesn't address the question
```

질문에 답하지 않았으므로 Not helpful at all(0.0)이다.

### 시나리오 4: 기대 이상의 응답

```
User: "How do I reset my password?"
Agent: "I'll help you reset your password. Here are the steps: 1) Click 'Forgot Password' on the login page, 2) Enter your email, 3) Check your inbox for a reset link (check spam if not found), 4) Follow the link and create a new password. Tips: Use a strong password with 12+ characters, mix of letters/numbers/symbols. If you don't receive the email within 5 minutes, let me know and I can help troubleshoot."
Evaluation: Above and beyond (1.0) - Thorough, proactive, anticipates issues
```

철저하고 능동적이며 생길 수 있는 문제(스팸함 확인, 메일 미수신)까지 미리 짚었으므로 Above and beyond(1.0)이다.

## 자주 겪는 문제와 해결

| 문제 | 증상 | 해결 |
|------|------|------|
| 1. 평가 결과가 없음 | 평가자가 빈 결과를 돌려준다. | 궤적에 에이전트 호출 스팬이 최소 하나 있는지 확인한다. |
| 2. 채점이 일관되지 않음 | 비슷한 응답이 다른 점수를 받는다. | LLM의 비결정성(non-determinism) 때문에 예상되는 현상이다. 여러 번 평가해 결과를 집계한다. |
| 3. 맥락이 반영되지 않음 | 평가가 대화 기록을 고려하지 않는다. | 텔레메트리가 대화 전체를 수집하는지, `include_inputs=True`인지 확인한다. |

## 다른 평가자와의 차이

- **vs. FaithfulnessEvaluator**: 유용성은 사용자에게 주는 가치에, 충실성은 사실 근거에 초점을 둔다.
- **vs. OutputEvaluator**: 유용성은 사용자 중심이고, 출력 평가자는 커스텀 루브릭을 쓴다.
- **vs. GoalSuccessRateEvaluator**: 유용성은 개별 턴을, 목표 달성률은 전체 달성 여부를 평가한다.

## 관련 평가자

- [**FaithfulnessEvaluator**](faithfulness_evaluator.md): 응답이 맥락에 근거했는지 평가한다.
- [**OutputEvaluator**](output_evaluator.md): 커스텀 기준으로 전체 출력 품질을 평가한다.
- [**GoalSuccessRateEvaluator**](goal_success_rate_evaluator.md): 사용자의 전체 목표를 달성했는지 평가한다.
- [**TrajectoryEvaluator**](trajectory_evaluator.md): 수행한 행동의 순서를 평가한다.

## 핵심 정리

- `HelpfulnessEvaluator`는 TRACE_LEVEL에서 마지막 턴 응답이 사용자에게 얼마나 도움이 되는지 평가한다.
- 7단계 척도(0.0, 0.167, 0.333, 0.5, 0.667, 0.833, 1.0)를 쓰며, 0.5 이상이면 통과다.
- 텔레메트리 → 세션 매핑(`StrandsInMemorySessionMapper`) → `"trajectory"`로 세션 반환 흐름이 필요하고, `session.id` 트레이스 속성은 필수다.
- 관련성, 완전성, 명료성, 실행 가능성, 어조를 유용성 요소로 본다.
- LLM 심판은 비결정적이므로 여러 번 돌려 집계하는 것이 좋다.
