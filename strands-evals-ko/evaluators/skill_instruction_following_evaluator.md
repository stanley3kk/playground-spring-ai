# 스킬 지시 준수 평가자 (Skill Instruction Following Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/skill_instruction_following_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 에이전트가 불러온 각 스킬의 단계(Step)를 얼마나 충실히 따랐는지 측정한다. 스킬 본문을 단계로 나누고, 궤적을 그 단계와 대조한다.
- **평가 레벨**: 에이전트 궤적 전체를 읽고, 불러온 스킬마다 `EvaluationOutput`을 하나씩 반환한다. 따를 지침이 없는 경우는 해당 없음 행으로 처리한다.
- **점수 방식**: 5단계 서열 척도(`0.0`, `0.25`, `0.5`, `0.75`, `1.0`). **Mostly Followed** 이상(`>= 0.75`)이어야 통과다.
- **판정 방식**: LLM 심판이 단계별 상태(covered, partial, skipped)와 궤적 증거를 근거로 등급을 매긴다.

`SkillInstructionFollowingEvaluator`는 에이전트가 불러온 각 스킬의 단계를 얼마나 충실히 따랐는지 측정한다. 스킬을 불러오는 것과 그 지침을 실행하는 것은 별개의 결정이다. 이 평가자는 불러온 스킬의 본문을 읽어 규정된 단계로 나누고, 궤적을 그 단계와 비교해 단계별 증거에 근거한 등급을 반환한다.

[SkillSelectionAccuracyEvaluator](skill_selection_accuracy_evaluator.md)가 "그 스킬을 고른 것이 옳았나"를 묻는다면, 이 평가자는 "그다음 에이전트가 스킬이 시킨 대로 했나"를 묻는다.

## 언제 사용하나

- 에이전트가 스킬을 불러온 뒤 실제로 그 단계를 따르는지 검증할 때
- 불러오기는 했지만 일부만 적용한 스킬을 찾을 때
- 지침 준수 판단을 구체적인 단계별 증거에 근거하게 하고 싶을 때
- 에이전트가 지침을 건너뛰거나 순서를 바꾸는 스킬을 디버깅할 때

## 평가 레벨

이 평가자는 에이전트 궤적 전체를 읽고, 불러온 스킬마다 `EvaluationOutput`을 하나씩 반환한다. 다음 경우에는 따를 지침이 없으므로 해당 없음(not-applicable) 행 하나를 반환하고, 그 행은 집계 점수에서 제외된다.

- 스킬을 하나도 부르지 않은 실행
- 하네스가 로드를 거부한 스킬
- 본문이 수집되지 않은 스킬
- 규정한 단계가 없는 스킬

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|---|---|---|---|---|
| `version` | 선택 | `str` | `"v0"` | `system_prompt`를 주지 않았을 때 쓰는 프롬프트 템플릿 버전. |
| `model` | 선택 | `Model \| str \| None` | `None` (기본 Bedrock 심판 모델 사용) | 심판으로 쓸 모델. 모델 ID 문자열이나 `Model` 인스턴스. |
| `system_prompt` | 선택 | `str \| None` | `None` (`version`에 해당하는 내장 템플릿 사용) | 심판 모델을 안내하는 사용자 정의 시스템 프롬프트. |
| `name` | 선택 | `str \| None` | `None` (클래스 이름 사용) | 보고서에서 평가자 태그로 쓰는 식별자. |

## 점수 체계

불러온 스킬마다 결과 하나씩, 5단계 서열(Ordinal) 등급을 쓴다.

| 레이블 | 점수 |
|-------|-------|
| Fully Followed | 1.0 |
| Mostly Followed | 0.75 |
| Partially Followed | 0.5 |
| Minimally Followed | 0.25 |
| Not Followed | 0.0 |

스킬의 단계는 규범적(Prescriptive)이므로, **Mostly Followed** 이상(`score >= 0.75`)이어야 통과한다. 열린 형태의 품질 심판들이 쓰는 중간값 기준보다 높은 기준이다. 각 등급은 단계별 상태(covered, partial, skipped)와 궤적 증거로 뒷받침되며, 이 내용은 결과의 `reason`에 남는다.

> 💡 **이해 포인트:** 단계별 상태는 각각 "다 수행함(covered)", "일부만 수행함(partial)", "건너뜀(skipped)"을 뜻한다. 예를 들어 세 단계 중 두 단계는 covered, 하나는 skipped라면 심판은 이 근거를 바탕으로 등급을 매기고, 그 판단 과정이 `reason`에 기록된다.

## 기본 사용법

> **주의: 세션 ID 트레이스 속성 필수**
> `StrandsInMemorySessionMapper`를 쓸 때는 에이전트 설정에 세션 ID 트레이스 속성을 넣어야 한다. 그래야 서로 다른 케이스의 스팬이 메모리 익스포터 안에서 섞이지 않는다.

```python
import asyncio

from strands import Agent, AgentSkills, Skill
from strands_evals import Case, Experiment
from strands_evals.evaluators import SkillInstructionFollowingEvaluator
from strands_evals.mappers import StrandsInMemorySessionMapper
from strands_evals.telemetry import StrandsEvalsTelemetry

telemetry = StrandsEvalsTelemetry().setup_in_memory_exporter()
memory_exporter = telemetry.in_memory_exporter

skills = [
    Skill(
        name="pdf-processing",
        description="Extract text and tables from PDF files.",
        instructions=(
            "1. Confirm the file exists.\n"
            "2. Extract each page's text.\n"
            "3. Return the text with page numbers."
        ),
    ),
]


def user_task_function(case: Case) -> dict:
    agent = Agent(
        plugins=[AgentSkills(skills=skills)],
        trace_attributes={
            "gen_ai.conversation.id": case.session_id,
            "session.id": case.session_id,
        },
        callback_handler=None,
    )
    agent_response = agent(case.input)

    finished_spans = memory_exporter.get_finished_spans()
    mapper = StrandsInMemorySessionMapper()
    session = mapper.map_to_session(finished_spans, session_id=case.session_id)

    return {"output": str(agent_response), "trajectory": session}


test_cases = [
    Case[str, str](
        name="pdf-task",
        input="Extract the text from quarterly-report.pdf",
    ),
]

evaluator = SkillInstructionFollowingEvaluator()
experiment = Experiment[str, str](cases=test_cases, evaluators=[evaluator])


async def main():
    report = await experiment.run_evaluations_async(user_task_function)
    report.run_display()


asyncio.run(main())
```

> 💡 **이해 포인트:** 예제의 스킬 `instructions`는 "파일 존재 확인 → 페이지별 텍스트 추출 → 페이지 번호와 함께 반환"이라는 번호 붙은 세 단계다. 평가자는 이 세 단계를 기준으로 궤적을 대조한다. 단계가 명확히 나뉘어 있을수록 판정 근거도 분명해진다.

## 평가 결과

각 `EvaluationOutput`에는 다음이 담긴다.

| 필드 | 값 |
|---|---|
| `score` | `1.0`, `0.75`, `0.5`, `0.25`, `0.0` 중 하나 |
| `test_pass` | 점수가 `0.75` 이상이면 `True` |
| `reason` | 스킬 이름, 심판의 근거, 커버리지 수치, 증거가 붙은 단계별 상태 |
| `label` | 5단계 등급(예: `"Mostly Followed"`) 또는 `not_applicable` |

## 무엇을 평가하나

불러온 스킬마다 심판은 스킬의 지침, 직렬화된 궤적, 에이전트의 최종 응답을 본다. 평가자는 YAML 프론트매터(Frontmatter)와, 하네스가 스킬 본문 뒤에 덧붙이는 런타임 블록을 제거한다. 그래서 심판은 하네스 메타데이터가 아니라 스킬 작성자가 쓴 단계를 기준으로 채점한다.

스킬 신호는 Strands `AgentSkills` 플러그인, Claude Code, Codex, Gemini CLI, OpenHands, Google ADK에서 인식하며, 에이전트가 디스크의 `SKILL.md`를 읽는 경우도 인식한다. 준수 여부를 채점하려면 궤적에 스킬 본문이 있어야 하므로, 등급을 믿기 전에 궤적이 스킬 지침을 수집했는지 확인한다.

## 관련 평가자

- [SkillSelectionAccuracyEvaluator](skill_selection_accuracy_evaluator.md): 각 스킬을 불러온 것이 옳은 선택이었는지 평가
- [SkillInvoked](deterministic_evaluators.md): 지정한 스킬이 호출되었는지 결정론적으로 확인
- [InstructionFollowingEvaluator](instruction_following_evaluator.md): 형식, 길이, 내용에 대한 명시적 제약 준수 평가

## 핵심 정리

- 불러온 스킬마다 그 단계를 얼마나 따랐는지를 Fully/Mostly/Partially/Minimally/Not Followed 5단계로 채점한다.
- 스킬 단계는 규범적이라 통과 기준이 `>= 0.75`(Mostly Followed 이상)로 높다.
- 등급은 단계별 상태(covered, partial, skipped)와 궤적 증거로 뒷받침되며 `reason`에 기록된다.
- 스킬 미호출, 로드 거부, 본문 미수집, 단계 없는 스킬은 `not_applicable`로 처리되어 평균에서 빠진다.
- 프론트매터와 하네스 런타임 블록은 제거하고 스킬 작성자의 단계만 기준으로 삼는다.
