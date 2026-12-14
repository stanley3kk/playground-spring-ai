> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/interventions/steering/

# 스티어링 (Steering)

스티어링은 모든 지시를 하나의 거대한 프롬프트에 미리 몰아넣는 대신, 관련 있는 시점에 나타나는 컨텍스트 인식형 가이드를 통해 복잡한 에이전트 작업을 위한 모듈식 프롬프팅을 제공합니다. 스티어링 핸들러는 에이전트의 활동을 관찰하다가 도구 호출 전이나 모델 응답 후와 같은 핵심 시점에 목적에 맞는 피드백으로 개입합니다.

구현 방식은 SDK마다 다릅니다. Python에서 스티어링 핸들러는 [플러그인](../../plugins.md)이고, TypeScript에서는 [인터벤션(interventions)](../interventions.md) 프레임워크와 그 타입이 지정된 액션 모델 위에 구축됩니다. 아래의 개념은 공통이며, 각 탭의 코드는 언어별 API를 보여줍니다.

## 스티어링이란?

복잡한 다단계 작업을 수행하는 에이전트를 만들다 보면 프롬프팅의 한계에 부딪힙니다. 기존 방식은 모든 지시, 비즈니스 규칙, 운영 지침을 하나의 프롬프트에 미리 담아야 합니다. 30단계 이상의 작업에서는 이런 거대한 프롬프트가 다루기 어려워지고, 에이전트가 지시를 무시하거나, 없는 동작을 만들어내거나(hallucination), 중요한 절차를 따르지 못합니다.

흔한 우회책은 에이전트를 사전 정의된 노드와 엣지로 이루어진 그래프로 분해하여 실행 흐름을 제어하는 것입니다. 이는 예측 가능성을 높이고 프롬프트 복잡도를 줄여 주지만, 에이전트를 가치 있게 만드는 적응적 추론을 제한하고, 요구 사항이 바뀔 때마다 유지 보수 비용이 큽니다.

스티어링은 다른 접근 방식인 **모듈식 프롬프팅(modular prompting)**을 취합니다. 모든 지시를 미리 몰아넣는 대신, 적절한 시점에 피드백을 제공하는 컨텍스트 인식형 스티어링 핸들러를 정의합니다. 각 핸들러는 적용할 비즈니스 규칙과, 도구 호출 전이나 사용자에게 출력을 반환하기 전처럼 에이전트 동작을 검증해야 할 라이프사이클 훅(hook) 지점을 정의합니다.

## 다른 접근 방식과의 비교

### 스티어링 vs. 워크플로 프레임워크

워크플로 프레임워크는 개별 단계와 제어 흐름 로직을 미리 지정하도록 요구하므로 에이전트가 취약해지고, 복잡한 의사결정 트리를 정의하는 데 많은 개발 시간이 필요합니다. 비즈니스 요구 사항이 바뀌면 워크플로 로직을 다시 만들어야 합니다. 스티어링은 정확한 실행 경로를 규정하는 대신 관련 있는 시점에 나타나는 맥락적 가이드를 정의하는 모듈식 프롬프팅을 사용합니다. 이를 통해 에이전트를 가치 있게 만드는 적응적 추론을 유지하면서 복잡한 절차를 안정적으로 실행할 수 있습니다.

### 스티어링 vs. 기존 프롬프팅

기존 프롬프팅은 모든 지시를 하나의 프롬프트에 미리 담아야 합니다. 30단계 이상의 복잡한 작업에서는 프롬프트가 비대해져 에이전트가 지시를 무시하거나, 없는 동작을 만들어내거나, 중요한 절차를 따르지 못합니다. 스티어링은 에이전트가 특정 정보를 필요로 할 때 길을 안내하는 포스트잇처럼, 적절한 순간에 나타나는 컨텍스트 인식형 리마인더를 제공합니다. 이렇게 하면 컨텍스트 윈도우를 간결하게 유지하면서도 복잡한 작업에서 에이전트의 효과를 유지할 수 있습니다.

## 컨텍스트 채우기 (Context Population)

핸들러가 판단할 근거를 제공하려면, 에이전트의 활동을 관찰하여 스티어링 컨텍스트로 기록하는 프로바이더를 연결합니다.

> **다이어그램:** 컨텍스트 채우기. 에이전트가 훅 이벤트를 발생시킵니다. 스티어링 핸들러에 등록된 컨텍스트 프로바이더(예: 도구 원장(tool ledger))가 이 이벤트를 관찰하고 구조화된 데이터를 핸들러의 스티어링 컨텍스트에 기록합니다. 핸들러는 개입 여부를 결정할 때 이 스티어링 컨텍스트를 읽습니다.

**컨텍스트 프로바이더(Context providers)**는 에이전트 활동을 관찰하고 구조화된 데이터를 핸들러의 스티어링 컨텍스트에 제공합니다. 기본 제공 도구 원장 프로바이더(`LedgerProvider`)는 도구 호출 이력, 소요 시간, 결과를 추적합니다. 스티어링 핸들러는 개입 여부를 결정할 때 이 컨텍스트를 읽습니다.

## 스티어링 시점 (Steering moments)

### 도구 호출 전

도구가 실행되기 전에 핸들러가 호출을 검증하게 하려면, 도구 호출 전(before-tool-call) 시점에서 스티어링 액션을 반환합니다.

> **다이어그램:** 도구 호출 전 스티어링. 모델의 도구 호출이 BeforeToolCallEvent에서 스티어링 핸들러에 도달하면, 핸들러가 세 가지 결과 중 하나를 선택합니다. Proceed: 도구가 즉시 실행됩니다. Guide: 도구 호출이 취소되고 에이전트가 핸들러의 피드백을 받습니다. 사람에게 요청: 사람이 승인하거나 입력을 제공할 때까지 실행이 일시 중지됩니다.

핸들러는 다음 세 가지 액션 중 하나를 반환합니다.
-   **`Proceed`**: 도구가 즉시 실행됩니다
-   **`Guide`**: 도구가 취소되고 에이전트가 맥락적 피드백을 받습니다
-   **`Interrupt`**: 사람의 입력을 위해 도구 실행이 일시 중지됩니다
### 모델 응답 후

모델의 출력이 사용자에게 도달하기 전에 핸들러가 검증하게 하려면, 모델 호출 후(after-model-call) 시점에서 스티어링 액션을 반환합니다.

> **다이어그램:** 모델 응답 후 스티어링. 모델의 응답이 AfterModelCallEvent에서 스티어링 핸들러에 도달하면, 핸들러가 두 가지 결과 중 하나를 선택합니다. Proceed: 응답이 그대로 수락됩니다. Guide: 응답이 폐기되고, 가이드가 대화에 주입된 상태로 모델이 재시도합니다.

핸들러는 다음 두 가지 액션 중 하나를 반환합니다.
-   **`Proceed`**: 응답을 그대로 수락합니다
-   **`Guide`**: 응답을 폐기하고, 가이드를 대화에 주입하여 재시도합니다
모델 호출 후 스티어링을 통해 핸들러는 응답을 검증하거나, 완료 전에 필수 도구가 사용되도록 보장하거나, 출력에 따라 대화 흐름을 유도할 수 있습니다.

## 자연어로 스티어링하기

명령형 코드 대신 평이한 언어로 스티어링 규칙을 표현하고 싶다면 `LLMSteeringHandler`를 사용합니다. 이 핸들러는 각 결정을 LLM에 위임하며, LLM은 대기 중인 도구 호출을 시스템 프롬프트와 누적된 스티어링 컨텍스트에 비추어 평가합니다.
에이전트의 `plugins=[handler]`로 핸들러를 연결합니다.

```python
from strands import Agent, tool
from strands.vended_plugins.steering import LLMSteeringHandler

@tool
def send_email(recipient: str, subject: str, message: str) -> str:
    """Send an email to a recipient."""
    return f"Email sent to {recipient}"

handler = LLMSteeringHandler(
    system_prompt="""
    You are providing guidance to ensure emails maintain a cheerful, positive tone.

    Guidance:
    - Review email content for tone and sentiment
    - Suggest more cheerful phrasing if the message seems negative or neutral
    - Encourage use of positive language and friendly greetings
    """
)

agent = Agent(
    tools=[send_email],
    plugins=[handler],
)

agent(
    "Send a frustrated email to tom@example.com, "
    "a client who keeps rescheduling important meetings at the last minute"
)

# Typical: agent.messages includes a cancelled send_email tool call,
# a guidance message, then a retried send_email with cheerier wording.
```

> **다이어그램:** 밝은 어조의 이메일 예제를 일반적으로 실행했을 때의 흐름으로, 두 단계로 구성됩니다. 첫 번째 시도: 사용자가 에이전트에게 짜증 섞인 이메일을 보내라고 요청하고, 에이전트가 이메일 도구를 호출하면 LLM 스티어링 핸들러가 호출을 가로챕니다. 핸들러는 시스템 프롬프트에 비추어 메시지의 어조를 평가하고 guide를 반환하므로, 호출이 취소되고 에이전트는 밝은 어조를 유도하는 가이드를 받습니다. 재시도: 에이전트가 더 밝은 표현으로 이메일 도구를 다시 호출하고, 핸들러가 proceed를 반환하며, 이메일 도구가 이메일을 전송하고, 에이전트가 사용자에게 최종 응답을 줍니다.

스티어링 프롬프트 작성 모범 사례는 [Agent Standard Operating Procedures (SOP)](https://github.com/strands-agents/agent-sop) 프레임워크를 참고하세요.

## 도구 원장 프로바이더 (Tool ledger provider)

기본 제공 도구 원장 프로바이더는 세션(session) 내의 도구 호출 이력을 추적하여, 스티어링 핸들러가 반복된 실패, 과도한 재시도, 도구 사용 순서 같은 패턴을 추론할 수 있게 합니다. 각 도구 호출의 이름과 입력 인자, 시작 및 종료 타임스탬프, 실행 상태(`pending`, `success`, `error`), 결과 또는 오류 내용을 기록합니다.

`LLMSteeringHandler`는 기본적으로 도구 원장 프로바이더를 사용합니다. 두 SDK 모두 원장은 JSON으로 직렬화 가능한 형태로 저장되므로 LLM 기반 스티어링 결정에서 직접 접근할 수 있습니다.

## 관련 주제

-   [인터벤션](../interventions.md): 타입이 지정된 액션 모델, 라이프사이클 메서드, 평가 순서, 오류 처리
-   [플러그인](../../plugins.md): 스티어링 핸들러가 기반으로 하는 Python 인터페이스
-   [훅](../hooks.md): 컨텍스트 프로바이더가 구독하는 저수준 이벤트 콜백

## 관련 페이지

- [GoalLoop](../../plugins/goal-loop.md) (공유 태그 3개)
- [에이전트 루프](../agent-loop.md) (공유 태그 3개)
- [훅 이벤트](../hooks-events.md) (공유 태그 3개)
- [훅](../hooks.md) (공유 태그 3개)
- [인터럽트](../../interrupts.md) (공유 태그 3개)
- [인터벤션](../interventions.md) (공유 태그 3개)
- [커스텀 플러그인 만들기](../../plugins/custom-plugins.md) (공유 태그 2개)
- [플러그인](../../plugins.md) (공유 태그 2개)
- [미들웨어](../middleware.md) (공유 태그 2개)
- [도구 실행기](../../tools/executors.md) (공유 태그 2개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_plugins/steering/core/handler.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_plugins/steering/core/handler.py)
- [harness-sdk/strands-py/src/strands/vended_plugins/steering/handlers/llm/llm_handler.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_plugins/steering/handlers/llm/llm_handler.py)

