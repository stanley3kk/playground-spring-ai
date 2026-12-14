> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/conversation-management/

# 대화 관리

대화 매니저(conversation manager)는 대화가 길어짐에 따라 에이전트의 컨텍스트 윈도우를 모델의 토큰 한도 안에 유지하며, 여전히 중요한 메시지는 보존하면서 오래된 메시지를 잘라내거나 요약합니다. 대화 매니저는 에이전트 루프(agent loop) 안에서 실행되므로, 메시지가 쌓이는 동안 컨텍스트 관리가 자동으로 이루어집니다.

이 페이지에서는 내장 대화 매니저와 직접 작성하는 방법을 다룹니다. 매니저를 직접 구성하는 대신 합리적인 기본값을 바로 적용하고 싶다면 [컨텍스트 윈도우 관리](../context-management.md)부터 시작하세요. 여기서 설명하는 매니저는 그 아래에서 동작하는 메커니즘입니다.

## 내장 대화 매니저

히스토리를 어떻게 잘라낼지에 따라 대화 매니저를 선택하세요. 각 매니저는 서로 다른 전략으로 `ConversationManager` 인터페이스를 구현합니다. 내장된 세 가지 중 하나를 사용합니다.

-   [**NullConversationManager**](#nullconversationmanager): 대화 히스토리를 수정하지 않습니다
-   [**SlidingWindowConversationManager**](#slidingwindowconversationmanager): 고정된 개수의 최근 메시지를 유지합니다(기본 매니저)
-   [**SummarizingConversationManager**](#summarizingconversationmanager): 오래된 메시지를 요약해 컨텍스트를 보존합니다

또는 요구 사항에 맞는 [매니저를 직접 만들](#creating-a-conversationmanager) 수도 있습니다.

### NullConversationManager

[`NullConversationManager`](https://strandsagents.com/docs/api/python/strands.agent.conversation_manager.null_conversation_manager#NullConversationManager)는 대화 히스토리를 수정하지 않는 간단한 구현입니다. 이를 명시적으로 전달하면 기본값인 [`SlidingWindowConversationManager`](#slidingwindowconversationmanager)가 꺼지고 전체 대화 히스토리가 유지됩니다. 다음과 같은 경우에 유용합니다.

-   컨텍스트 한도를 넘지 않는 짧은 대화
-   디버깅 목적
-   컨텍스트를 직접 관리하려는 경우

참고

`conversation_manager`를 생략하거나 (`conversation_manager=None`를 전달하면) 기본 슬라이딩 윈도우가 선택됩니다. 이것은 잘라내기를 비활성화하는 것이 **아닙니다**. 전체 히스토리를 유지하려면 `NullConversationManager` 인스턴스를 명시적으로 전달하세요.
```python
from strands import Agent
from strands.agent.conversation_manager import NullConversationManager

agent = Agent(
    conversation_manager=NullConversationManager()
)
```
### SlidingWindowConversationManager

[`SlidingWindowConversationManager`](https://strandsagents.com/docs/api/python/strands.agent.conversation_manager.sliding_window_conversation_manager#SlidingWindowConversationManager)는 고정된 개수의 최근 메시지를 유지하는 슬라이딩 윈도우 전략을 구현합니다. `conversation_manager`를 지정하지 않으면 Agent 클래스가 사용하는 기본 대화 매니저입니다. 이를 끄고 전체 히스토리를 유지하려면 [`NullConversationManager`](#nullconversationmanager)를 전달하세요.
```python
from strands import Agent
from strands.agent.conversation_manager import SlidingWindowConversationManager

# Create a conversation manager with custom window size
conversation_manager = SlidingWindowConversationManager(
    window_size=20,  # Maximum number of messages to keep
    should_truncate_results=True, # Enable truncating the tool result when a message is too large for the model's context window
)

agent = Agent(
    conversation_manager=conversation_manager
)
```
`SlidingWindowConversationManager`의 주요 기능은 다음과 같습니다.

-   **윈도우 크기 유지**: 메시지 수가 한도를 초과하면 윈도우에서 메시지를 자동으로 제거합니다.
    
-   **끊긴(dangling) 메시지 정리**: 유효한 대화 상태를 유지하기 위해 불완전한 메시지 시퀀스를 제거합니다.
    
-   **오버플로 시 잘라내기**: 컨텍스트 윈도우 오버플로가 발생하면, 요청이 모델의 컨텍스트 윈도우에 들어갈 때까지 히스토리에서 가장 오래된 메시지부터 잘라냅니다.
    
-   **도구 결과 잘라내기 설정 가능**: 메시지가 컨텍스트 윈도우 한도를 초과할 때 도구 결과를 잘라낼지 여부를 켜거나 끌 수 있습니다. 활성화되어 있으면(기본값, `should_truncate_results=True`) 도구 결과가 있는 가장 오래된 메시지부터 먼저 잘라내므로, 최근 컨텍스트가 가능한 한 오래 보존됩니다. 잘라내기는 콘텐츠 타입에 따라 달라집니다.
    
    -   텍스트 페이로드는 앞부분과 뒷부분을 유지하고 그 사이를 `<truncated chars="N"/>` 마커로 구분합니다.
    -   이미지, 비디오, 바이너리 문서, 지나치게 큰 JSON은 타입이 표시된 플레이스홀더로 대체됩니다(예: `[image: png, source: bytes, 12345 bytes]`).
    -   도구 결과의 원래 `status`와 `error` 필드는 유지됩니다.
    
    비활성화하면 전체 결과가 보존되지만 더 많은 과거 메시지가 제거될 수 있습니다. 전체 콘텐츠를 외부에 보존하는 선제적 대안은 [Context Offloader](../plugins/context-offloader.md) 플러그인을 참고하세요.
    
-   **턴 단위 관리(Per-Turn Management)**: 에이전트 루프 실행이 끝날 때만이 아니라 실행 중에도 선제적으로 컨텍스트 관리를 적용할 수 있습니다(선택 사항).
    
-   **메시지 고정(Message Pinning)**: 컨텍스트를 줄이는 동안 특정 메시지가 잘려 나가지 않도록 보호합니다. [메시지 고정](#message-pinning)을 참고하세요.
    
-   **선제적 압축(Proactive Compression)**: `proactiveCompression: true` 또는 `proactiveCompression: { compressionThreshold: 0.7 }`을 전달하면, 예상 입력 토큰이 설정 가능한 임계값을 초과할 때 모델 호출 전에 컨텍스트 축소를 트리거합니다. [선제적 컨텍스트 압축](#proactive-context-compression)을 참고하세요.
    

**턴 단위 관리(Per-Turn Management)**:

기본적으로 `SlidingWindowConversationManager`는 에이전트 루프가 완료된 후에만 컨텍스트 관리를 적용합니다. `per_turn` 매개변수를 사용하면 실행 중에도 선제적으로 컨텍스트를 관리할 수 있으며, 도구 호출이 많은 장시간 실행 에이전트 루프에 유용합니다.
```python
from strands import Agent
from strands.agent.conversation_manager import SlidingWindowConversationManager

# Apply management before every model call
conversation_manager = SlidingWindowConversationManager(
    per_turn=True,  # Apply management before each model call
)

# Or apply management every N model calls
conversation_manager = SlidingWindowConversationManager(
    per_turn=3,  # Apply management every 3 model calls
)

agent = Agent(
    conversation_manager=conversation_manager
)
```
`per_turn` 매개변수는 다음 값을 받습니다.

-   `False`(기본값): 에이전트 루프가 완료된 후에만 관리를 적용합니다
-   `True`: 모든 모델 호출 전에 관리를 적용합니다
-   정수 `N`(0보다 커야 함): N번의 모델 호출마다 관리를 적용합니다

### SummarizingConversationManager

[`SummarizingConversationManager`](https://strandsagents.com/docs/api/python/strands.agent.conversation_manager.summarizing_conversation_manager#SummarizingConversationManager)(Python) / [`SummarizingConversationManager`](https://strandsagents.com/docs/api/typescript/SummarizingConversationManager/)(TypeScript)는 오래된 메시지를 버리는 대신 요약합니다. 토큰 한도를 지키면서도 이전 턴의 핵심 내용을 컨텍스트에 유지합니다.
구성 매개변수:

-   **`summary_ratio`** (float, 기본값: 0.3): 컨텍스트를 줄일 때 요약하여 대체할 가장 오래된 메시지의 비율(0.1에서 0.8 사이로 제한됨)
-   **`preserve_recent_messages`** (int, 기본값: 10): 항상 유지할 최근 메시지의 최소 개수
-   **`summarization_agent`** (Agent, 선택 사항): 요약을 생성하는 사용자 지정 에이전트. 제공하지 않으면 메인 에이전트 인스턴스를 사용합니다. `summarization_system_prompt`와 함께 사용할 수 없습니다.
-   **`summarization_system_prompt`** (str, 선택 사항): 요약에 사용할 사용자 지정 시스템 프롬프트. 제공하지 않으면 핵심 주제, 사용된 도구, 기술 정보에 초점을 맞춘 구조화된 글머리 기호 요약을 3인칭으로 작성하는 기본 프롬프트를 사용합니다. `summarization_agent`와 함께 사용할 수 없습니다.

**기본 사용법:**
기본적으로 `SummarizingConversationManager`는 요약에 `agent.aux_model`을 사용합니다.

```python
from strands import Agent
from strands.agent.conversation_manager import SummarizingConversationManager

agent = Agent(
    conversation_manager=SummarizingConversationManager()
)
```

요약 비율과 보존할 메시지 수 같은 매개변수를 조정하여 동작을 사용자 지정할 수도 있습니다.
```python
from strands import Agent
from strands.agent.conversation_manager import SummarizingConversationManager

# Create the summarizing conversation manager with default settings
conversation_manager = SummarizingConversationManager(
    summary_ratio=0.3,  # Summarize and replace the oldest 30% of messages when context reduction is needed
    preserve_recent_messages=10,  # Always keep 10 most recent messages
)

agent = Agent(
    conversation_manager=conversation_manager
)
```
**도메인별 요약을 위한 사용자 지정 시스템 프롬프트:**

사용자의 도메인이나 사용 사례에 맞게 요약을 조정하는 사용자 지정 시스템 프롬프트를 제공하여 요약 동작을 사용자 지정할 수 있습니다.
```python
from strands import Agent
from strands.agent.conversation_manager import SummarizingConversationManager

# Custom system prompt for technical conversations
custom_system_prompt = """
You are summarizing a technical conversation. Create a concise bullet-point summary that:
- Focuses on code changes, architectural decisions, and technical solutions
- Preserves specific function names, file paths, and configuration details
- Omits conversational elements and focuses on actionable information
- Uses technical terminology appropriate for software development

Format as bullet points without conversational language.
"""

conversation_manager = SummarizingConversationManager(
    summarization_system_prompt=custom_system_prompt
)

agent = Agent(
    conversation_manager=conversation_manager
)
```
**사용자 지정 요약 에이전트를 이용한 고급 구성:**
고급 사용 사례에서는 요약을 처리할 사용자 지정 `summarization_agent`를 제공하세요. 사용자 지정 에이전트를 사용하면 (더 빠르거나 저렴한 모델처럼) 다른 모델을 쓰거나, 요약 중에 도구를 실행하거나, 도메인에 특화된 요약 로직을 적용할 수 있습니다. 이 에이전트는 자체 시스템 프롬프트, 도구, 모델 구성을 가지고 있어 사용 사례가 의존하는 컨텍스트를 보존하는 요약을 생성합니다.

```python
from strands import Agent
from strands.agent.conversation_manager import SummarizingConversationManager
from strands.models import AnthropicModel

# Create a cheaper, faster model for summarization tasks
summarization_model = AnthropicModel(
    model_id="claude-haiku-4-5-20251001",  # More cost-effective for summarization
    max_tokens=1000,
    params={"temperature": 0.1}  # Low temperature for consistent summaries
)
custom_summarization_agent = Agent(model=summarization_model)

conversation_manager = SummarizingConversationManager(
    summary_ratio=0.4,
    preserve_recent_messages=8,
    summarization_agent=custom_summarization_agent
)

agent = Agent(
    conversation_manager=conversation_manager
)
```

#### 주요 기능

-   **컨텍스트 윈도우 관리**: 토큰 한도를 초과하면 컨텍스트를 자동으로 줄입니다
-   **구조화된 요약**: 글머리 기호 요약을 사용해 오래된 턴의 핵심 정보를 포착합니다
-   **도구 쌍 보존**: 요약 중에도 도구 사용(tool use) 메시지와 결과 메시지 쌍을 함께 유지합니다
-   **메시지 고정**: 컨텍스트를 줄이는 동안 특정 메시지가 요약되지 않도록 보호합니다. [메시지 고정](#message-pinning)을 참고하세요.
-   **동작 설정 가능**: 위의 매개변수로 요약 동작을 조정합니다
-   **안전한 폴백**: 요약 실패를 우아하게 처리합니다

## 메시지 고정(Message Pinning)

메시지 고정은 컨텍스트를 줄이는 동안 특정 메시지가 제거되지 않도록 보호합니다. 고정된 메시지는 슬라이딩 윈도우 잘라내기와 요약 모두에서 살아남으므로, 시스템 프롬프트나 핵심 지침, 대화 길이와 관계없이 대화에 남아 있어야 하는 주요 결정을 보존하는 데 유용합니다.

메시지는 메시지 객체에 `metadata.custom.pinned = true`를 설정하여 고정합니다. SDK는 선언적 구성(`pin_first` / `pinFirst`)과 프로그래밍 방식 제어를 위한 런타임 유틸리티 함수를 모두 제공합니다.

### `pin_first`로 초기 메시지 보호하기

`SlidingWindowConversationManager`와 `SummarizingConversationManager` 모두 처음 N개의 메시지를 제거되지 않도록 영구적으로 보호하는 `pin_first`(Python) / `pinFirst`(TypeScript) 매개변수를 받습니다. 모든 컨텍스트 축소 과정에서 시스템 프롬프트나 초기 지침을 보존하는 가장 간단한 방법입니다.
```python
from strands import Agent
from strands.agent.conversation_manager import SlidingWindowConversationManager

agent = Agent(
    conversation_manager=SlidingWindowConversationManager(
        window_size=40,
        pin_first=1,
    )
)
```

같은 매개변수가 `SummarizingConversationManager`에서도 동작합니다.

```python
from strands.agent.conversation_manager import SummarizingConversationManager

agent = Agent(
    conversation_manager=SummarizingConversationManager(
        pin_first=2,
    )
)
```

고정 메타데이터는 첫 번째 컨텍스트 축소 중에 기록되며 영구적으로 유지되어, 이후의 모든 축소 과정에서 해당 메시지를 보호합니다.

## 선제적 컨텍스트 압축(Proactive Context Compression)

기본적으로 대화 매니저는 반응형(reactive)입니다. 모델이 컨텍스트 윈도우 오버플로 오류로 요청을 거부한 후에야 컨텍스트를 줄입니다. 선제적 압축은 예상 입력 토큰 수가 모델 컨텍스트 윈도우의 설정 가능한 임계값을 초과할 때 모델 호출 전에 컨텍스트 축소를 트리거하여, 불필요한 왕복과 출력 토큰 부족(starvation)을 피합니다.

### 선제적 압축 활성화
내장 대화 매니저 중 어느 것에든 `proactive_compression`을 전달합니다. 기본 임계값 0.7을 사용하려면 `True`를 쓰고, 0과 1 사이의 사용자 지정 `compression_threshold` 비율을 지정하려면 dict를 전달합니다. 예를 들어 `0.7`은 모델 컨텍스트 윈도우의 70%가 사용되었을 때 압축을 트리거합니다.

**SlidingWindowConversationManager 사용 시:**

```python
from strands import Agent
from strands.agent.conversation_manager import SlidingWindowConversationManager

agent = Agent(
    conversation_manager=SlidingWindowConversationManager(
        window_size=50,
        proactive_compression={"compression_threshold": 0.7},
    ),
)
```

**SummarizingConversationManager 사용 시:**

```python
from strands import Agent
from strands.agent.conversation_manager import SummarizingConversationManager

agent = Agent(
    conversation_manager=SummarizingConversationManager(
        proactive_compression=True,
    ),
)
```

`proactive_compression`이 없으면 반응형 오버플로 복구만 사용됩니다.

### 동작 방식

각 모델 호출 전에 에이전트는 예상 입력 토큰 수를 추정하여 `BeforeModelCallEvent`에 첨부합니다. 선제적 압축이 구성되어 있으면 대화 매니저는 이 추정값을 모델의 `contextWindowLimit`과 비교합니다.

```plaintext
if projectedInputTokens / contextWindowLimit >= compressionThreshold:
    reduce()  // proactively compress context
```

각 대화 매니저는 선제적 압축에도 반응형 오버플로 복구와 동일한 축소 로직을 사용합니다. 선제적 압축은 최선 노력(best-effort) 방식이므로, `reduce()`가 예외를 던지거나 `false`를 반환하면 오류는 무시되고 모델 호출은 정상적으로 진행됩니다.

`BeforeModelCallEvent`는 도구 사용 사이클 내의 호출을 포함한 모든 모델 호출 전에 트리거되므로, 루프 내 자동 압축이 가능합니다. 에이전트가 한 번의 호출에서 다섯 번 도구를 호출하고 세 번째와 네 번째 호출 사이에 컨텍스트가 임계값을 넘어서면, 네 번째 호출 전에 압축이 트리거됩니다.

SDK가 토큰을 추정하고, 컨텍스트 윈도우 한도를 결정하고, 사용률을 계산하는 방식은 [컨텍스트 추정](../context-management/context-estimation.md)을 참고하세요.

## ConversationManager 만들기
사용자 지정 대화 매니저를 만들려면 세 가지 핵심 요소로 구성된 [`ConversationManager`](https://strandsagents.com/docs/api/python/strands.agent.conversation_manager.conversation_manager#ConversationManager) 인터페이스를 구현하세요.

1.  [`apply_management`](https://strandsagents.com/docs/api/python/strands.agent.conversation_manager.conversation_manager#ConversationManager.apply_management): 이 메서드는 각 이벤트 루프 사이클이 완료된 후 대화 히스토리를 관리하기 위해 호출됩니다. 도구 결과와 어시스턴트 응답으로 수정되었을 수 있는 메시지 배열에 관리 전략을 적용하는 역할을 합니다. 에이전트는 각 사용자 입력을 처리하고 응답을 생성한 후 이 메서드를 자동으로 실행합니다.
    
2.  [`reduce_context`](https://strandsagents.com/docs/api/python/strands.agent.conversation_manager.conversation_manager#ConversationManager.reduce_context): 이 메서드는 (보통 토큰 한도 때문에) 모델의 컨텍스트 윈도우를 초과했을 때 호출됩니다. 필요할 때 윈도우 크기를 줄이는 구체적인 전략을 구현합니다. 에이전트는 컨텍스트 윈도우 오버플로 예외를 만나면 이 메서드를 호출하여, 재시도하기 전에 구현체가 대화 히스토리를 잘라낼 기회를 줍니다.
    
3.  `removed_message_count`: 대화 매니저는 이 속성을 추적하며, [세션 관리](session-management.md)는 이를 사용해 세션 저장소에서 메시지를 효율적으로 로드합니다. 이 값은 매니저가 에이전트의 메시지에서 제거한 사용자 또는 모델의 메시지 수를 나타내며, 요약 등을 통해 매니저가 추가한 메시지는 포함하지 않습니다.
    
4.  `register_hooks`(선택 사항): [훅](hooks.md)과 통합하려면 이 메서드를 오버라이드하세요. 이를 통해 모델 호출 전에 컨텍스트를 잘라내는 것과 같은 선제적 컨텍스트 관리 패턴이 가능해집니다. 오버라이드할 때는 항상 `super().register_hooks`를 호출하세요.
    

참고용 예제로 [SlidingWindowConversationManager](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/agent/conversation_manager/sliding_window_conversation_manager.py) 구현을 참고하세요.

    
    

## 관련 페이지

- [내장 모드](../context-management/built-in-modes.md) (공유 태그 2개)
- [컨텍스트 추정](../context-management/context-estimation.md) (공유 태그 2개)
- [컨텍스트 관리](../context-management.md) (공유 태그 2개)
- [사용자 지정 전략](../context-management/custom-strategies.md) (공유 태그 2개)
- [전략 프리셋](../context-management/presets.md) (공유 태그 2개)
- [Context Offloader](../plugins/context-offloader.md) (공유 태그 2개)
- [검색 전략](../storage/search-strategies.md) (공유 태그 1개)
- [스토리지](../storage.md) (공유 태그 1개)
- [Context Injector](../plugins/context-injector.md) (공유 태그 1개)
- [일관성 평가기](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/coherence_evaluator/) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/agent/conversation_manager/conversation_manager.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/agent/conversation_manager/conversation_manager.py)
- [harness-sdk/strands-py/src/strands/agent/conversation_manager/sliding_window_conversation_manager.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/agent/conversation_manager/sliding_window_conversation_manager.py)
- [harness-sdk/strands-py/src/strands/agent/conversation_manager/summarizing_conversation_manager.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/agent/conversation_manager/summarizing_conversation_manager.py)

