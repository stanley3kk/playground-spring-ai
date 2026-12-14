> 원문: https://strandsagents.com/docs/user-guide/sdk/plugins/goal-loop/

# Goal Loop

에이전트의 응답이 반환되기 전에 일정한 품질 기준을 충족해야 할 때는 `GoalLoop`가 재시도 루프를 처리합니다. 각 호출 후 응답을 검증하고, 실패하면 피드백을 사용자 메시지로 되돌려 보내 에이전트를 다시 호출합니다. 이 과정은 검증을 통과하거나, 최대 시도 횟수에 도달하거나, 타임아웃이 경과할 때까지 계속됩니다.

## 문제

단일 패스(single-pass) 에이전트 응답은 기준에 미치지 못하는 경우가 많습니다. 지나치게 장황하거나, 형식이 틀리거나, 추론이 불완전하거나, 테스트 스위트를 통과하지 못하는 경우입니다. 에이전트 호출을 수동 재시도 루프로 감쌀 수도 있지만, 그러면 타임아웃 로직, 시도 횟수 추적, 피드백 주입, 상태 관리를 매번 다시 구현해야 합니다.

GoalLoop는 이 모든 것을 플러그인으로 처리합니다. "완료"의 의미를 정의하고 에이전트에 연결하면, 기존 훅(hook) 라이프사이클 안에서 재시도 루프가 자동으로 실행됩니다.

## 동작 방식

> **다이어그램:** GoalLoop의 재시도 사이클입니다. 프롬프트가 에이전트로 전달되어 응답이 생성됩니다. GoalLoop는 이 응답을 검증기(validator)에 전달하며, 검증기는 기본 제공 judge 에이전트이거나 직접 작성한 함수입니다. 검증기가 응답을 실패 처리하고 예산이 남아 있으면, 그 피드백이 새 사용자 메시지로 에이전트에 전달되어 에이전트가 다시 응답합니다. 루프는 검증기가 통과시키거나, 시도 횟수 제한 또는 타임아웃이 소진되면 종료되며, 어느 경우든 마지막 응답이 반환됩니다. 타임아웃은 각 시도가 끝난 직후 검증 전에 확인되므로, 늦게 도착한 응답은 검증 없이 반환됩니다.

1.  에이전트가 프롬프트를 처리하고 응답을 생성합니다.
2.  GoalLoop가 마지막 어시스턴트 메시지를 추출하고 검증기를 실행합니다.
3.  검증기가 통과시키면 루프는 "satisfied" 결과로 종료됩니다.
4.  검증기가 실패시키고 예산이 남아 있으면, GoalLoop가 피드백을 새 사용자 메시지로 주입하고 에이전트를 다시 호출합니다.
5.  시도 횟수 제한 또는 타임아웃이 소진되면 재시도 없이 루프가 종료됩니다.

## 시작하기

자연어 목표 문자열을 전달합니다. GoalLoop는 호스트 에이전트의 `aux_model`을 사용하는 내부 judge 에이전트를 만들어, 각 응답을 목표에 비추어 평가하고 실패 시 구조화된 피드백을 반환합니다.
```python
from strands import Agent
from strands.vended_plugins.goal import GoalLoop

concise = GoalLoop(
    goal="At most 3 sentences, accessible to a 10-year-old, "
         "no jargon.",
    max_attempts=3,
)

agent = Agent(plugins=[concise])
result = agent("Explain how rainbows form.")
print(concise.last_result(agent))

# Typical output:
# GoalResult(passed=True, stop_reason='satisfied', attempts=[...])
```
## 프로그래밍 방식 검증기

언어 모델이 필요 없는 검사(단어 수, 스키마 적합성, 테스트 스위트 종료 코드)에는 `goal`로 함수를 전달합니다. 이 경우 judge 에이전트는 완전히 건너뜁니다.

검증기는 마지막 어시스턴트 메시지와 호스트 에이전트를 받으며, 다음 중 하나를 반환합니다.

-   `true` / `false` (축약형: 피드백 없이 통과 또는 실패)
-   `passed`와 선택적 `feedback`을 가진 dict/객체
-   `ValidationOutcome` 인스턴스
```python
from strands.vended_plugins.goal import GoalLoop

def word_count_validator(response, agent):
    text = " ".join(
        block["text"]
        for block in response["content"]
        if "text" in block
    )
    words = len(text.split())
    if words <= 50:
        return True
    return {
        "passed": False,
        "feedback": f"Too long ({words} words). Cap at 50.",
    }

plugin = GoalLoop(
    goal=word_count_validator,
    max_attempts=5,
    timeout=30.0,
)
```
비동기 검증기도 사용할 수 있습니다. 검증기 내부에서 테스트 스위트를 실행하거나, 외부 API를 호출하거나, 어떤 I/O든 await할 수 있습니다.
```python
import asyncio
from strands.vended_plugins.goal import GoalLoop

async def tests_pass(response, agent):
    proc = await asyncio.create_subprocess_exec(
        "pytest", "--tb=short",
        stdout=asyncio.subprocess.PIPE,
        stderr=asyncio.subprocess.PIPE,
    )
    stdout, stderr = await proc.communicate()
    if proc.returncode == 0:
        return True
    output = (stdout.decode() + stderr.decode())[-4000:]
    return {
        "passed": False,
        "feedback": f"pytest exited {proc.returncode}.\n{output}",
    }

plugin = GoalLoop(goal=tests_pass, max_attempts=10)
```
## 설정 레퍼런스
| 파라미터 | 기본값 | 설명 |
| --- | --- | --- |
| `goal` | *(필수)* | 자연어 문자열(내부 에이전트가 평가) 또는 호출 가능한(callable) 검증기 |
| `max_attempts` | `inf` | 중단하기 전 최대 시도 횟수 |
| `timeout` | `inf` | 전체 실행에 대한 실제 경과 시간(wall-clock) 예산, **초** 단위 |
| `judge` | `None` | 자연어 judge용 선택적 `model` 및 `system_prompt`를 담은 `JudgeConfig` |
| `preserve_context` | `True` | 재시도 간 대화 기록 유지 |
| `resume_prompt_template` | *(기본 제공)* | 재시도 메시지를 만드는 `Callable[[str | None], str | list[ContentBlock]]` |
| `name` | `"strands:goal-loop"` | 플러그인 이름 (에이전트마다 고유해야 함) |
시도 횟수 제한과 타임아웃을 모두 제한 없이(기본값) 두면, 플러그인은 생성 시점에 경고합니다. 무한 루프를 방지하려면 프로덕션에서는 최소 하나의 제한을 설정하세요.

## 고급 사용법

### 결과 확인

호출이 완료된 후 플러그인에서 결과를 가져오면 전체 시도 이력을 확인할 수 있습니다.
```python
result = plugin.last_result(agent)
if result and not result.passed:
    print(f"Stopped after {len(result.attempts)} attempts")
    print(f"Reason: {result.stop_reason}")
    for attempt in result.attempts:
        print(f"  #{attempt.attempt}: {attempt.feedback}")
```
결과는 첫 실행이 완료되기 전과 실행이 진행 중인 동안에는 `None`입니다. 새로운 호출이 시작될 때마다 초기화됩니다.

### 상태 비저장 재시도 (Stateless Retries)

기본적으로 에이전트는 이전 시도와 검증기의 피드백을 볼 수 있어, 이전 작업을 토대로 개선할 수 있습니다. 컨텍스트 유지를 비활성화하면 에이전트의 전체 세션(session) 상태(메시지, 시스템 프롬프트, 모델 상태)가 첫 번째 모델 호출 직전에 캡처한 스냅샷으로 복원됩니다. 각 재시도는 원래 입력과 최신 피드백만 보는 새로운 상태로 시작합니다. 이전 시도가 모델에 도움이 되기보다 혼란을 줄 때 사용하세요.
```python
plugin = GoalLoop(
    goal=tests_pass,
    max_attempts=10,
    preserve_context=False,
)
```
스냅샷은 에이전트 상태(`state`)를 의도적으로 제외합니다. 다른 플러그인(속도 제한기, 비용 추적기)이 변경 사항이 시도 간에 유지되는 것에 의존하기 때문입니다.

### 커스텀 Judge 설정

`goal`이 문자열이면 GoalLoop는 호스트 에이전트의 `aux_model`을 사용해 judge 에이전트를 만듭니다. 비용과 동작을 조정하려면 모델이나 시스템 프롬프트를 오버라이드하세요.
```python
from strands.models.bedrock import BedrockModel
from strands.vended_plugins.goal import GoalLoop, JudgeConfig

plugin = GoalLoop(
    goal="Response must cite at least two sources.",
    max_attempts=3,
    judge=JudgeConfig(
        model=BedrockModel(model_id="us.amazon.nova-lite-v1:0"),
    ),
)
```
### 커스텀 재개 프롬프트 (Resume Prompt)

각 재시도 전에 피드백이 주입되는 방식을 오버라이드합니다. 템플릿은 공백을 제거한 피드백 문자열(검증기가 피드백을 주지 않은 경우 `None`)을 받아 사용자 메시지 콘텐츠를 반환합니다.
```python
def start_over_prompt(feedback):
    if not feedback:
        return "That didn't pass. Start over from scratch with a different approach."
    return (
        f"Validation failed:\n{feedback}\n\n"
        "Do NOT edit your previous response. Start over from scratch "
        "and take a completely different approach."
    )

plugin = GoalLoop(
    goal="...",
    max_attempts=3,
    resume_prompt_template=start_over_prompt,
)
```
### 커스텀 Judge 만들기

judge 프리미티브(primitive)는 함수 검증기에서 사용할 수 있도록 export되어 있습니다. 동일한 트랜스크립트 형식을 재사용하면서 커스텀 모델이나 프롬프트로 직접 judge를 만들 수 있습니다.
```python
from strands.vended_plugins.goal import (
    GoalLoop,
    build_judge_prompt,
    JUDGE_SYSTEM_PROMPT,
    JudgeOutcome,
)

async def custom_judge(response, agent):
    from strands import Agent as JudgeAgent
    from strands.models.bedrock import BedrockModel

    judge = JudgeAgent(
        model=BedrockModel(model_id="us.amazon.nova-lite-v1:0"),
        callback_handler=None,
        system_prompt=JUDGE_SYSTEM_PROMPT,
        structured_output_model=JudgeOutcome,
    )
    prompt = build_judge_prompt("Be concise.", agent.messages)
    result = await judge.invoke_async(prompt)
    outcome = result.structured_output
    return {"passed": outcome.passed, "feedback": outcome.feedback}

plugin = GoalLoop(goal=custom_judge, max_attempts=3)
```
## 제한 사항

-   **에이전트당 하나의 GoalLoop.** 두 번째 인스턴스를 연결하면 초기화 시 예외가 발생합니다. 여러 제약 조건은 대신 하나의 검증기 함수로 합치세요.
-   **타임아웃은 스트림 도중이 아니라 시도 사이에 확인됩니다.** 진행 중인 모델 호출은 타임아웃이 작동하기 전에 끝까지 실행되므로, 실제 경과 시간이 예산을 한 번의 시도 시간만큼 초과할 수 있습니다.
-   **자연어 judge 비용.** 실패한 각 시도마다 새로운 judge 에이전트 호출이 발생합니다. 비용에 민감한 워크로드에서는 `judge.model`로 더 저렴한 모델을 사용하거나 프로그래밍 방식 검증기로 전환하세요.

## 관련 페이지

- [스티어링](../agents/interventions/steering.md) (공유 태그 3개)
- [커스텀 플러그인 만들기](custom-plugins.md) (공유 태그 2개)
- [플러그인](../plugins.md) (공유 태그 2개)
- [에이전트 루프](../agents/agent-loop.md) (공유 태그 2개)
- [훅 이벤트](../agents/hooks-events.md) (공유 태그 2개)
- [훅](../agents/hooks.md) (공유 태그 2개)
- [인터럽트](../interrupts.md) (공유 태그 2개)
- [멀티 에이전트 시스템의 인터럽트](../interrupts-multi-agent.md) (공유 태그 2개)
- [인터벤션](../agents/interventions.md) (공유 태그 2개)
- [지시 따르기 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/instruction_following_evaluator/) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_plugins/goal/plugin.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_plugins/goal/plugin.py)
- [harness-sdk/strands-py/src/strands/vended_plugins/goal/judge.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_plugins/goal/judge.py)

