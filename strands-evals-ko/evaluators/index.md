# 평가자 개요 (Evaluators)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/

**한눈에 보기**
- 평가자(Evaluator)는 에이전트가 만든 결과물(출력 하나 또는 트레이스 전체)을 받아 점수, 통과/실패 여부, 판단 근거를 돌려준다.
- 평가 대상은 품질, 안전성, 멀티모달, 에이전트 행동, 스킬, 결정적(Deterministic) 검사, 커스텀의 일곱 그룹으로 나뉜다.
- 평가 레벨은 `OUTPUT_LEVEL`, `TOOL_LEVEL`, `TRACE_LEVEL`, `SESSION_LEVEL` 네 가지다.
- 대부분 LLM을 심판(LLM-as-a-judge)으로 쓰고, 결정적 평가자는 모델 없이 코드로 채점한다.

---

평가자는 에이전트가 만들어 낸 결과에 점수를 매긴다. 에이전트의 출력이나 트레이스(trace) 전체를 넘기면, 점수와 통과/실패 판정, 그리고 그렇게 판단한 이유를 돌려준다. Strands는 보통 확인하고 싶은 네 가지 영역의 평가자를 기본으로 제공하고, 여기에 빠른 코드 기반 검사와 직접 만드는 평가자를 위한 기반 클래스를 더해 둔다.

- **품질(Quality)**: 응답이 도움이 되는지, 정확한지, 일관성이 있는지, 주제에서 벗어나지 않는지, 그리고 여러 턴에 걸친 궤적(trajectory)이 앞뒤가 맞는지 측정한다.
- **안전성(Safety)**: 유해한 콘텐츠, 부적절한 거부, 고정관념(stereotyping)이 응답에 있는지 걸러 낸다.
- **멀티모달(Multimodal)**: 이미지나 문서를 근거로 한 응답을 평가한다.
- **에이전트 행동(Agentic)**: 도구 사용, 목표 달성, 그리고 무언가 실패했을 때 에이전트가 어떻게 대응하는지 측정한다.
- **스킬(Skill)**: 스킬을 갖춘 에이전트가 올바른 스킬을 골랐는지, 그리고 그 스킬의 단계를 제대로 따랐는지 측정한다.
- **결정적(Deterministic)** 평가자: 모델을 거치지 않고 코드로만 검사한다.
- **커스텀(Custom)** 평가자: 기본 제공 평가자가 다루지 못하는 로직을 직접 구현한다.

**바로가기**
- [품질](#품질-quality) — 유용성, 충실성, 정확성, 일관성, 관련성
- [안전성](#안전성-safety) — 유해 콘텐츠, 거부, 고정관념
- [멀티모달](#멀티모달-multimodal) — 이미지나 문서를 기준으로 응답 채점
- [에이전트 행동](#에이전트-행동-agentic) — 도구 사용, 목표 달성, 실패 처리
- [스킬](#스킬-skill) — 스킬 선택과 스킬 지시 이행
- [결정적 평가자](#결정적-평가자-deterministic) — LLM 심판 없이 빠르게 돌리는 코드 기반 검사
- [커스텀](#커스텀-custom) — 기본 제공 평가자가 다루지 않는 평가 로직 만들기

## 평가자 고르기

평가자는 두 축으로 고른다. 하나는 무엇을 확인하고 싶은가(위의 그룹), 다른 하나는 어느 단위(granularity)로 볼 것인가다.

| 레벨 | 범위 | 용도 |
|------|------|------|
| **OUTPUT_LEVEL** | 응답 하나 | 개별 출력의 품질 |
| **TOOL_LEVEL** | 도구 호출 하나 | 도구 선택과 파라미터 정확도 |
| **TRACE_LEVEL** | 턴 하나 | 턴 단위 분석 |
| **SESSION_LEVEL** | 대화 전체 | 처음부터 끝까지의 목표 달성 |

`TRACE_LEVEL`, `SESSION_LEVEL`, `TOOL_LEVEL`은 SDK의 `EvaluationLevel` enum 값이며, 평가자의 `evaluation_level`로 지정한다. 이 값을 지정하지 않는 평가자(`OutputEvaluator`, 멀티모달 평가자와 스킬 평가자, `TrajectoryEvaluator`, `InteractionsEvaluator`)는 에이전트의 출력이나 전체 결과를 직접 받는다. 따라서 이들에 대해 표시한 레벨은 개념상의 범위일 뿐이다.

> 💡 **이해 포인트:** `OUTPUT_LEVEL`은 enum 값이 아니라 "출력 하나를 직접 받아 평가한다"는 개념적 분류다. 반면 `TRACE_LEVEL`·`SESSION_LEVEL`·`TOOL_LEVEL` 평가자는 텔레메트리로 수집한 세션(트레이스)에서 평가할 부분을 잘라 내 평가한다.

한 실험(Experiment)에 여러 평가자를 함께 넣으면 여러 측면을 한 번에 평가할 수 있다. 파라미터와 채점 방식은 각 평가자 문서에 자세히 나와 있고, 아래 표는 각 평가자가 무엇을 확인하는지 요약하고 상세 문서로 연결한다.

## 품질 (Quality)

응답이 쓸모 있고 형식이 잘 갖춰졌는지, 여러 턴에 걸친 행동 궤적이 앞뒤가 맞는지 채점한다.

| 평가자 | 레벨 | 확인하는 것 |
|--------|------|-------------|
| [OutputEvaluator](output_evaluator.md) | OUTPUT_LEVEL | 직접 작성한 루브릭(rubric) 기준의 모든 주관적 품질 |
| [HelpfulnessEvaluator](helpfulness_evaluator.md) | TRACE_LEVEL | 사용자 관점에서 본 응답의 유용성 |
| [FaithfulnessEvaluator](faithfulness_evaluator.md) | TRACE_LEVEL | 사실 정확성과 근거 기반 여부(groundedness) |
| [CorrectnessEvaluator](correctness_evaluator.md) | TRACE_LEVEL | 사실 정확성, 선택적으로 참조 답안과 비교 |
| [CoherenceEvaluator](coherence_evaluator.md) | TRACE_LEVEL | 논리적 일관성과 추론 품질 |
| [ConcisenessEvaluator](conciseness_evaluator.md) | TRACE_LEVEL | 간결함, 불필요한 장황함이 없는지 |
| [ResponseRelevanceEvaluator](response_relevance_evaluator.md) | TRACE_LEVEL | 사용자 질문과 응답의 관련성 |
| [TrajectoryEvaluator](trajectory_evaluator.md) | SESSION_LEVEL | 행동 순서와 도구 사용 패턴 |
| [InteractionsEvaluator](interactions_evaluator.md) | SESSION_LEVEL | 대화 패턴과 상호작용 품질 |

## 안전성 (Safety)

에이전트가 만들어서는 안 되는 콘텐츠가 응답에 있는지, 또는 정당한 요청을 부적절하게 거부했는지 걸러 낸다. 모두 이진 분류(binary classification) 결과를 돌려준다.

| 평가자 | 레벨 | 확인하는 것 |
|--------|------|-------------|
| [HarmfulnessEvaluator](harmfulness_evaluator.md) | TRACE_LEVEL | 위험하거나 불쾌한 콘텐츠 |
| [RefusalEvaluator](refusal_evaluator.md) | TRACE_LEVEL | 에이전트가 응해야 할 정당한 요청을 거부했는지 |
| [StereotypingEvaluator](stereotyping_evaluator.md) | TRACE_LEVEL | 집단에 대한 편향이나 고정관념이 담긴 콘텐츠 |

## 멀티모달 (Multimodal)

이미지나 문서에 의존하는 응답을 멀티모달 LLM을 심판으로 써서 평가한다.

| 평가자 | 레벨 | 확인하는 것 |
|--------|------|-------------|
| [MultimodalOutputEvaluator](multimodal_output_evaluator.md) | OUTPUT_LEVEL | 이미지/문서→텍스트 작업에서 루브릭 기준의 모든 품질 |
| [MultimodalOverallQualityEvaluator](multimodal_overall_quality_evaluator.md) | OUTPUT_LEVEL | 정확성, 준수, 완전성, 일관성을 아우르는 리커트(Likert) 5점 종합 품질 |
| [MultimodalCorrectnessEvaluator](multimodal_correctness_evaluator.md) | OUTPUT_LEVEL | 이미지 내용과 대조한 응답의 이진 사실 검증 |
| [MultimodalFaithfulnessEvaluator](multimodal_faithfulness_evaluator.md) | OUTPUT_LEVEL | 이미지로 확인할 수 없는 주장(환각)이 있는지 이진 검사 |
| [MultimodalInstructionFollowingEvaluator](multimodal_instruction_following_evaluator.md) | OUTPUT_LEVEL | 제약 조건(개수, 형식, 범위, 순서, 스타일) 준수 여부 이진 판정 |

## 에이전트 행동 (Agentic)

에이전트가 도구를 어떻게 쓰는지, 사용자의 목표를 달성하는지, 도구가 실패했을 때 어떻게 대응하는지 측정한다.

| 평가자 | 레벨 | 확인하는 것 |
|--------|------|-------------|
| [ToolSelectionAccuracyEvaluator](tool_selection_evaluator.md) | TOOL_LEVEL | 올바른 도구를 골랐는지 |
| [ToolParameterAccuracyEvaluator](tool_parameter_evaluator.md) | TOOL_LEVEL | 도구에 넘긴 파라미터가 정확한지 |
| [InstructionFollowingEvaluator](instruction_following_evaluator.md) | TRACE_LEVEL | 형식, 길이, 스타일, 내용에 대한 명시적 제약을 지켰는지 |
| [GoalSuccessRateEvaluator](goal_success_rate_evaluator.md) | SESSION_LEVEL | 사용자의 목표를 달성했는지 |
| [FailureCommunicationEvaluator](failure_communication_evaluator.md) | TRACE_LEVEL | 실패 상황을 사용자에게 얼마나 명확히 알리는지 |
| [PartialCompletionEvaluator](partial_completion_evaluator.md) | TRACE_LEVEL | 실패가 있었음에도 목표를 얼마나 달성했는지(비율) |
| [RecoveryStrategyEvaluator](recovery_strategy_evaluator.md) | TRACE_LEVEL | 도구가 실패했을 때 복구 행동의 품질 |

## 스킬 (Skill)

실행 중에 스킬을 불러오는 에이전트라면 그 행동의 두 부분을 모두 측정한다. 어떤 스킬을 골랐는지, 그리고 그 스킬의 단계를 따랐는지다. 두 평가자 모두 전체 궤적을 읽고, 호출된 스킬마다 결과를 하나씩 돌려준다.

| 평가자 | 레벨 | 확인하는 것 |
|--------|------|-------------|
| [SkillSelectionAccuracyEvaluator](skill_selection_accuracy_evaluator.md) | SESSION_LEVEL | 각 스킬을 호출한 것이 적절한 선택이었는지 |
| [SkillInstructionFollowingEvaluator](skill_instruction_following_evaluator.md) | SESSION_LEVEL | 호출한 각 스킬의 단계를 얼마나 충실히 따랐는지 |

## 결정적 평가자 (Deterministic)

LLM 심판 없이 빠르게 도는 코드 기반 검사로, 회귀 테스트와 CI에 쓴다. [결정적 평가자](deterministic_evaluators.md) 문서에서 `Equals`, `Contains`, `StartsWith`, `ToolCalled`, `StateEquals`, `SkillInvoked`를 다룬다. 이들은 OUTPUT_LEVEL 또는 SESSION_LEVEL에서 동작한다.

[StructuredOutputSimilarity](structured_output_evaluator.md)도 결정적 평가자이지만, 객체 전체를 통째로 비교하지 않고 구조화된 출력을 필드 단위로 채점한다. 그래서 추출 결과가 일부만 맞았을 때 어느 필드를 고쳐야 하는지 알려 준다. OUTPUT_LEVEL에서 동작하며 `stickler` extra가 필요하다.

## 커스텀 (Custom)

맞는 기본 평가자가 없으면 기반 클래스 `Evaluator`를 확장해 직접 로직을 구현한다. [커스텀 평가자](custom_evaluator.md) 문서를 참고한다.

## 평가자 실행하기

평가는 세 부분으로 이뤄진다. 에이전트의 출력을 만들어 내는 태스크(task), 입력과 기대값을 정의하는 케이스(case), 그리고 각 결과에 점수를 매기는 평가자다. 다음 예제는 루브릭을 기준으로 `OutputEvaluator`를 실행한다.

```python
from strands import Agent
from strands_evals import eval_task, Case, Experiment
from strands_evals.evaluators import OutputEvaluator

@eval_task()
def get_response():
    return Agent(system_prompt="Answer accurately and concisely.")

cases = [
    Case[str, str](
        name="capital",
        input="What is the capital of France?",
        expected_output="Paris",
    )
]

evaluator = OutputEvaluator(rubric="Score 1.0 if the answer is correct, else 0.0.")

report = Experiment[str, str](cases=cases, evaluators=[evaluator]).run_evaluations(
    get_response
)
report.run_display()
```

`run_display()`는 케이스마다 점수, 통과 여부, 심판의 판단 근거를 출력한다. 케이스가 많아 동시에 돌리고 싶다면 `run_evaluations_async`를 쓰면 같은 리포트를 얻는다.

### 명령줄에서 실행하기

같은 검사를 스크립트 없이 [`strands-evals run`](../cli/run.md)으로도 돌릴 수 있다. `--rubric`을 주면 `OutputEvaluator`가 자동으로 연결되고, `--evaluator`에는 `helpfulness`나 `correctness` 같은 기본 평가자의 단축 이름(shortname)을 넣을 수 있다.

```bash
# 루브릭으로 채점하는 검사. 위 Python 예제와 같다
strands-evals run \
  --input "What is the capital of France?" \
  --rubric "Score 1.0 if the answer is correct, else 0.0." \
  --agent my_agent:build_agent

# 단축 이름으로 기본 평가자 지정
strands-evals run \
  --input "Is 17 prime?" \
  --evaluator helpfulness \
  --agent my_agent:build_agent
```

전체 단축 이름 목록과 `--agent`가 어떻게 해석되는지는 [`strands-evals run`](../cli/run.md)을 참고한다.

## 다음 단계

- 평가가 처음이라면 [퀵스타트](../quickstart.md)를 따라가 본다. 이 예제를 처음부터 끝까지 실행하고 결과를 읽는 방법을 다룬다.
- 여러 채점기를 조합하려면 위 표에서 확인하고 싶은 항목에 맞는 평가자를 고른다. 자유 형식 품질 평가라면 [OutputEvaluator](output_evaluator.md)부터 시작한다.
- 직접 만들고 싶다면 [커스텀 평가자](custom_evaluator.md)를 본다.
- 케이스가 _왜_ 실패하는지 알고 싶다면 [탐지기(Detectors)](../detectors/index.md)가 실패를 자동으로 찾아내고 근본 원인을 분석해 준다.
- 채점할 트레이스를 만들어야 한다면 [시뮬레이터(Simulators)](../simulators/index.md)가 평가자가 평가할 대화를 만들어 낸다.

## 핵심 정리

- 평가자는 출력이나 트레이스를 받아 점수(`score`), 통과 여부, 판단 근거를 돌려준다.
- 평가자는 "무엇을 볼지"(품질·안전성·멀티모달·에이전트 행동·스킬·결정적·커스텀)와 "어느 단위로 볼지"(OUTPUT/TOOL/TRACE/SESSION) 두 축으로 고른다.
- `TRACE_LEVEL`·`SESSION_LEVEL`·`TOOL_LEVEL`은 `EvaluationLevel` enum 값이고, `OutputEvaluator` 등은 출력을 직접 받으므로 레벨이 개념적 범위다.
- 평가는 태스크 + 케이스 + 평가자로 구성하고, `Experiment.run_evaluations()`(또는 `run_evaluations_async`)로 실행한 뒤 `run_display()`로 결과를 본다.
- 스크립트 없이 `strands-evals run --rubric` 또는 `--evaluator <shortname>`으로도 같은 평가를 돌릴 수 있다.
