> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/hooks-events/

# 훅 이벤트(Hook events)

훅(hook) 콜백은 특정 이벤트 타입을 구독하고, 에이전트 실행 중 해당 이벤트가 발생할 때 실행됩니다. 이 페이지는 모든 이벤트에 대한 레퍼런스로, 라이프사이클 전반에서 각 이벤트가 언제 발생하는지, 이벤트 타입의 전체 목록, 그리고 에이전트 동작을 바꾸기 위해 수정할 수 있는 속성을 다룹니다. 콜백을 작성하고 등록하는 방법은 [훅](hooks.md)을 참고하세요.

## 훅 이벤트 라이프사이클

### 단일 에이전트 라이프사이클

다음 다이어그램은 도구가 호출되는 일반적인 에이전트 호출에서 훅 이벤트가 언제 발생하는지 보여 줍니다.
> **다이어그램:** Python에서 단일 에이전트 호출의 훅 이벤트. 각 단계는 이벤트를 발생 순서대로 묶어 보여 줍니다. 요청 시작: BeforeInvocationEvent, 이어서 사용자 프롬프트에 대한 MessageAddedEvent. 그다음 에이전트 루프. 모델 호출: BeforeModelCallEvent, AfterModelCallEvent, 이어서 모델 메시지에 대한 MessageAddedEvent. 모델이 도구 호출을 하면 도구 실행이 진행됩니다. BeforeToolsEvent, 그다음 각 도구 호출마다 BeforeToolCallEvent와 AfterToolCallEvent, 이어서 AfterToolsEvent와 도구 결과에 대한 MessageAddedEvent가 발생하며, 이 결과는 다음 모델 호출을 위해 모델로 돌아갑니다. 모델이 도구 호출을 하지 않으면 루프가 종료되어 요청이 끝나며 AfterInvocationEvent가 발생합니다.
### 멀티 에이전트 라이프사이클

다음 다이어그램은 오케스트레이터 실행 중 멀티 에이전트 훅 이벤트가 언제 발생하는지 보여 줍니다.
> **다이어그램:** Python의 멀티 에이전트 훅 이벤트. 각 단계는 이벤트를 발생 순서대로 묶어 보여 줍니다. 초기화는 오케스트레이터가 초기화될 때 한 번 발생합니다: MultiAgentInitializedEvent. 그다음 각 호출마다 다음이 발생합니다. 호출 시작: BeforeMultiAgentInvocationEvent. 노드 실행: 오케스트레이터가 실행하는 모든 노드에 대해 BeforeNodeCallEvent와 AfterNodeCallEvent가 발생하며, 다음 노드에서 반복됩니다. 호출 종료: AfterMultiAgentInvocationEvent.
### 사용 가능한 이벤트
| 이벤트 | 설명 |
| --- | --- |
| `AgentInitializedEvent` | 에이전트가 생성되어 에이전트 생성자 끝에서 초기화를 마쳤을 때 발생합니다. |
| `BeforeInvocationEvent` | 새로운 에이전트 호출 요청이 시작될 때 발생합니다 |
| `AfterInvocationEvent` | 성공 또는 실패와 관계없이 에이전트 요청이 끝날 때 발생합니다. 역순 콜백 순서를 사용합니다 |
| `MessageAddedEvent` | 에이전트의 대화 기록에 메시지가 추가될 때 발생합니다 |
| `BeforeModelCallEvent` | 추론을 위해 모델이 호출되기 전에 발생합니다 |
| `AfterModelCallEvent` | 모델 호출이 완료된 후 발생합니다. 역순 콜백 순서를 사용합니다 |
| `BeforeToolsEvent` | 도구들이 일괄(batch)로 실행되기 전에 발생합니다 |
| `BeforeToolCallEvent` | 도구가 호출되기 전에 발생합니다 |
| `AfterToolCallEvent` | 도구 호출이 완료된 후 발생합니다. 역순 콜백 순서를 사용합니다 |
| `AfterToolsEvent` | 도구들이 일괄로 실행된 후 발생합니다. 역순 콜백 순서를 사용합니다 |
| `MultiAgentInitializedEvent` | 멀티 에이전트 오케스트레이터가 초기화될 때 발생합니다 |
| `BeforeMultiAgentInvocationEvent` | 오케스트레이터 실행이 시작되기 전에 발생합니다 |
| `AfterMultiAgentInvocationEvent` | 오케스트레이터 실행이 완료된 후 발생합니다. 역순 콜백 순서를 사용합니다 |
| `BeforeNodeCallEvent` | 개별 노드 실행이 시작되기 전에 발생합니다 |
| `AfterNodeCallEvent` | 개별 노드 실행이 완료된 후 발생합니다. 역순 콜백 순서를 사용합니다 |

## 이벤트 속성

의도하지 않은 수정을 막기 위해 대부분의 이벤트 속성은 읽기 전용입니다. 다만 일부 속성은 수정하여 에이전트 동작에 영향을 줄 수 있습니다.
-   [`AfterModelCallEvent`](https://strandsagents.com/docs/api/python/strands.hooks.events#AfterModelCallEvent)
    
    -   `retry` - 모델 호출의 재시도를 요청합니다. [모델 호출 재시도](hooks.md#model-call-retry)를 참고하세요.
-   [`BeforeToolsEvent`](https://strandsagents.com/docs/api/python/strands.hooks.events#BeforeToolsEvent)
    
    -   `cancel` - 메시지와 함께 일괄 처리의 모든 도구 호출을 취소합니다. [도구 호출 횟수 제한](hooks.md#limit-tool-counts)을 참고하세요.
-   [`BeforeToolCallEvent`](https://strandsagents.com/docs/api/python/strands.hooks.events#BeforeToolCallEvent)
    
    -   `cancel_tool` - 메시지와 함께 도구 실행을 취소합니다. [도구 호출 횟수 제한](hooks.md#limit-tool-counts)을 참고하세요.
    -   `selected_tool` - 실행할 도구를 교체합니다. [도구 가로채기](hooks.md#tool-interception)를 참고하세요.
    -   `tool_use` - 실행 전에 도구 파라미터를 수정합니다. [고정 도구 인자](hooks.md#fixed-tool-arguments)를 참고하세요.
-   [`AfterToolCallEvent`](https://strandsagents.com/docs/api/python/strands.hooks.events#AfterToolCallEvent)
    
    -   `result` - 도구 결과를 수정합니다. [결과 수정](hooks.md#result-modification)을 참고하세요.
    -   `retry` - 도구 호출의 재시도를 요청합니다. [도구 호출 재시도](hooks.md#tool-call-retry)를 참고하세요.
    -   `exception` *(읽기 전용)* - 도구가 예외를 발생시켰다면 원래 예외이고, 아니면 `None`입니다. [예외 처리](hooks.md#exception-handling)를 참고하세요.
-   [`AfterToolsEvent`](https://strandsagents.com/docs/api/python/strands.hooks.events#AfterToolsEvent)
    
    -   `end_turn` - 도구 일괄 처리 후 모델을 다시 호출하지 않고 에이전트 루프를 중단합니다. 기본 최종 어시스턴트 메시지를 쓰려면 `True`를, 최종 어시스턴트 메시지로 쓸 문자열을, 또는 최종 어시스턴트 메시지 콘텐츠로 직접 쓸 콘텐츠 블록 리스트를 설정합니다. 반환되는 결과의 `stop_reason`은 `"end_turn"`입니다.
-   [`AfterInvocationEvent`](https://strandsagents.com/docs/api/python/strands.hooks.events#AfterInvocationEvent)
    
    -   `resume` - 새 입력으로 후속 에이전트 호출을 트리거합니다. [호출 재개](hooks.md#invocation-resume)를 참고하세요.
    
    
    
    
    
    
    
    
## 다음 단계

-   [훅](hooks.md)에서 이 이벤트들에 대한 콜백을 작성하고 등록하세요.
-   [플러그인](../plugins.md)으로 여러 콜백을 하나로 묶으세요.
-   전체 메서드 문서는 Agent API 레퍼런스를 참고하세요: [Python](https://strandsagents.com/docs/api/python/strands.agent.agent) | [TypeScript](https://strandsagents.com/docs/api/typescript/Agent/)

## 관련 페이지

- [에이전트 루프](agent-loop.md) (공유 태그 3개)
- [훅](hooks.md) (공유 태그 3개)
- [인터럽트](../interrupts.md) (공유 태그 3개)
- [스티어링](interventions/steering.md) (공유 태그 3개)
- [인터벤션](interventions.md) (공유 태그 3개)
- [커스텀 플러그인 만들기](../plugins/custom-plugins.md) (공유 태그 2개)
- [플러그인](../plugins.md) (공유 태그 2개)
- [미들웨어](middleware.md) (공유 태그 2개)
- [도구 실행기](../tools/executors.md) (공유 태그 2개)
- [GoalLoop](../plugins/goal-loop.md) (공유 태그 2개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/hooks/events.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/hooks/events.py)

