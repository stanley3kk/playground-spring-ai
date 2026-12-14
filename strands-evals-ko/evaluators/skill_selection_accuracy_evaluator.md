# 스킬 선택 정확도 평가자 (Skill Selection Accuracy Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/skill_selection_accuracy_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 에이전트가 불러온(Invoke) 스킬 하나하나가 작업과 제공된 스킬 목록에 비추어 적절한 선택이었는지 평가한다. 결과가 아니라 "선택" 자체를 채점한다.
- **평가 레벨**: 에이전트 궤적 전체를 읽고, 불러온 스킬마다 `EvaluationOutput`을 하나씩 반환한다. 스킬을 하나도 부르지 않으면 해당 없음(not applicable) 행 하나를 반환한다.
- **점수 방식**: 이진. Yes(`1.0`) / No(`0.0`). 해당 없음 행(`not_applicable`)은 평균 계산에서 빠진다.
- **판정 방식**: LLM 심판이 작업, 스킬 카탈로그, 궤적, 최종 응답을 보고 판단한다.

`SkillSelectionAccuracyEvaluator`는 에이전트가 불러온 각 스킬이 적절한 선택이었는지 판단한다. 스킬(Skill)은 하네스(Harness, 에이전트를 실행하는 런타임 환경)가 실행 중에 에이전트에게 제공하는 지침 파일이고, 어떤 스킬을 불러올지(혹은 아예 부르지 않을지)는 에이전트가 정한다. 이 평가자는 에이전트가 불러오기로 한 스킬을 모두 살펴보고, 작업 내용과 제공된 스킬 목록을 고려할 때 그 스킬을 요청한 것이 타당했는지 심판 모델에게 묻는다.

이 평가자는 결과가 아니라 선택을 채점한다. 하네스가 스킬 로드를 거부해서 에이전트가 스킬을 받지 못했더라도, 그 스킬을 요청한 결정 자체는 옳았을 수 있다. 심판에게는 거부됐다고 감점하지 말고 이 기준으로 선택을 평가하라고 지시한다.

## 언제 사용하나

- 스킬을 갖춘 에이전트가 작업에 맞는 스킬을 고르는지 확인할 때
- 필요 없는데 스킬을 불러온 경우를 찾을 때
- 더 잘 맞는 스킬을 두고 엉뚱한 스킬을 고른 경우를 잡을 때
- 여러 작업에 걸쳐 스킬 선택을 디버깅할 때

모든 스킬을 사양한 것이 옳았는지는 개별 호출이 아니라 제공된 스킬 전체에 달린 문제라 세션 레벨의 질문이며, 이 평가자의 범위를 벗어난다.

## 평가 레벨

이 평가자는 에이전트 궤적 전체를 읽고, 불러온 스킬마다 `EvaluationOutput`을 하나씩 반환한다. 에이전트가 스킬 세 개를 불러오면 결과도 세 개를 받는다. 아무 스킬도 부르지 않은 실행은 평가할 선택이 없으므로 해당 없음(not-applicable) 행 하나를 반환하고, 이 행은 실패로 세지 않고 집계 점수에서 제외된다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|---|---|---|---|---|
| `version` | 선택 | `str` | `"v0"` | `system_prompt`를 주지 않았을 때 쓰는 프롬프트 템플릿 버전. |
| `model` | 선택 | `Model \| str \| None` | `None` (기본 Bedrock 심판 모델 사용) | 심판으로 쓸 모델. 모델 ID 문자열이나 `Model` 인스턴스. |
| `system_prompt` | 선택 | `str \| None` | `None` (`version`에 해당하는 내장 템플릿 사용) | 심판 모델을 안내하는 사용자 정의 시스템 프롬프트. |
| `name` | 선택 | `str \| None` | `None` (클래스 이름 사용) | 보고서에서 평가자 태그로 쓰는 식별자. |

## 점수 체계

불러온 스킬마다 결과 하나씩, 이진 채점 방식을 쓴다.

| 판정 | 점수 | 의미 |
|---|---|---|
| Yes | 1.0 | 그 스킬을 불러온 것은 적절한 선택이었다 |
| No | 0.0 | 그 스킬을 불러온 것은 정당하지 않거나, 다른 대안보다 덜 맞는 선택이었다 |
| `not_applicable` | — | 선택할 스킬이 없었다. 평균에서 제외된다 |

해당 없음 행은 `not_applicable` 레이블을 달고 평균에서 빠지므로, 선택할 스킬이 없던 실행 때문에 점수가 깎이지 않는다.

## 기본 사용법

> **주의: 세션 ID 트레이스 속성 필수**
> `StrandsInMemorySessionMapper`를 쓸 때는 에이전트 설정에 세션 ID 트레이스 속성을 넣어야 한다. 그래야 서로 다른 케이스의 스팬이 메모리 익스포터 안에서 섞이지 않는다.

```python
import asyncio

from strands import Agent, AgentSkills, Skill
from strands_evals import Case, Experiment
from strands_evals.evaluators import SkillSelectionAccuracyEvaluator
from strands_evals.mappers import StrandsInMemorySessionMapper
from strands_evals.telemetry import StrandsEvalsTelemetry

telemetry = StrandsEvalsTelemetry().setup_in_memory_exporter()
memory_exporter = telemetry.in_memory_exporter

skills = [
    Skill(
        name="pdf-processing",
        description="Extract text and tables from PDF files.",
        instructions="Open the PDF, extract each page's text, and return it.",
    ),
    Skill(
        name="spreadsheet-analysis",
        description="Summarize and analyze spreadsheet data.",
        instructions="Load the spreadsheet and compute the requested aggregates.",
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
        metadata={"expected_skill": "pdf-processing"},
    ),
]

evaluator = SkillSelectionAccuracyEvaluator()
experiment = Experiment[str, str](cases=test_cases, evaluators=[evaluator])


async def main():
    report = await experiment.run_evaluations_async(user_task_function)
    report.run_display()


asyncio.run(main())
```

> 💡 **이해 포인트:** 스킬은 `Skill(name, description, instructions)`로 정의하고, `AgentSkills(skills=...)` 플러그인으로 에이전트에 제공한다. 에이전트는 `description`을 보고 어떤 스킬을 불러올지 고르며, 이 평가자는 그 고른 결정이 타당했는지를 본다. 예제에서 PDF 추출 요청에 `pdf-processing`을 고르면 Yes, `spreadsheet-analysis`를 고르면 No가 나올 것이다.

## 평가 결과

각 `EvaluationOutput`에는 다음이 담긴다.

| 필드 | 값 |
|---|---|
| `score` | `1.0` (Yes) 또는 `0.0` (No) |
| `test_pass` | 점수가 `1.0`이면 `True` |
| `reason` | 스킬 이름과, 그 뒤에 이어지는 심판의 단계별 근거 |
| `label` | `"Yes"`, `"No"`, 또는 `not_applicable` |

## 무엇을 평가하나

불러온 스킬마다 심판은 작업, 하네스가 제공한 스킬 카탈로그, 직렬화된 궤적, 에이전트의 최종 응답을 본다. 하네스가 로드를 거부한 경우에는 거부 메시지도 함께 받는다. 하네스가 알지 못하는 이름을 요청한 것은, 유효하지만 마운트할 수 없었던 스킬을 요청한 것보다 나쁜 선택이기 때문이다.

스킬 신호(Skill Signal)는 Strands `AgentSkills` 플러그인, Claude Code, Codex, Gemini CLI, OpenHands, Google ADK에서 인식하며, 에이전트가 디스크의 `SKILL.md`를 읽는 경우도 인식한다. 스킬 호출 방식이 이 중 어디에도 해당하지 않는 하네스는 오류가 아니라 빈 결과를 낸다. 그러므로 점수를 믿기 전에 `strands_evals.extractors`의 `parse_available_skills(trajectory)`가 내 스킬을 반환하는지 먼저 확인한다.

## 관련 평가자

- [SkillInstructionFollowingEvaluator](skill_instruction_following_evaluator.md): 에이전트가 불러온 각 스킬의 단계를 따랐는지 평가
- [SkillInvoked](deterministic_evaluators.md): 지정한 스킬이 호출되었는지 결정론적으로 확인
- [ToolSelectionAccuracyEvaluator](tool_selection_evaluator.md): 올바른 도구를 선택했는지 평가

## 핵심 정리

- 불러온 스킬마다 "그 스킬을 고른 것이 타당했는가"를 Yes/No로 판정하며, 결과가 아니라 선택을 채점한다.
- 하네스가 로드를 거부해도 선택 자체가 옳았다면 감점하지 않는다. 다만 존재하지 않는 이름을 요청한 것은 더 나쁜 선택으로 본다.
- 스킬을 하나도 부르지 않은 실행은 `not_applicable` 행으로 처리되어 평균에서 빠진다. "모두 사양한 것이 옳았나"는 범위 밖이다.
- 지원하지 않는 하네스는 빈 결과를 내므로, `parse_available_skills(trajectory)`로 스킬이 인식되는지 먼저 확인한다.
- 스킬 단계를 실제로 따랐는지는 `SkillInstructionFollowingEvaluator`가 따로 평가한다.
