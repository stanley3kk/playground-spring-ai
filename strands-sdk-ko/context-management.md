> 원문: https://strandsagents.com/docs/user-guide/sdk/context-management/

# 컨텍스트 관리

대화가 길어질수록 에이전트의 컨텍스트 윈도우는 메시지, 도구 결과, 시스템 프롬프트로 채워집니다. 관리하지 않으면 토큰 한도 오류, 성능 저하, 관련 정보 손실로 이어집니다.

SDK는 별도 설정 없이 바로 사용할 수 있는 컨텍스트 관리 기능을 제공합니다. 모드를 선택하면 SDK가 최적화된 기본값으로 순서가 있는 전략 파이프라인을 구성합니다.

실험적인 `ContextManager` 전략 API를 평가하는 동안에도 [대화 관리자(conversation manager)](agents/conversation-management.md)와 [ContextOffloader](plugins/context-offloader.md)를 계속 사용할 수 있습니다. 선택 사항인 마이그레이션 예제는 [전략 API로 마이그레이션하기](#migrating-to-the-strategy-api)를 참고하세요.

## 빠른 시작

`context_manager="auto"`를 전달하면 SDK가 백그라운드에서 컨텍스트를 관리합니다.
```python
from strands import Agent

agent = Agent(context_manager="auto")
```
## 동작 방식

`context_manager` 매개변수는 플러그인이 아니라 에이전트의 기본(first-class) 매개변수입니다. 이 매개변수는 에이전트의 모든 컨텍스트 축소를 담당하는 `ContextManager`를 생성합니다.

ContextManager는 전략을 순서가 있는 파이프라인으로 실행합니다. 각 전략은 이전 전략의 출력을 입력으로 받습니다. SDK는 항상 마지막 단계로 긴급 잘라내기(emergency truncation) 전략을 추가하며, 이 전략은 다른 모든 전략을 실행한 후에도 윈도우가 여전히 넘칠 때만 동작합니다.

스태시(stash)는 어떤 전략이 동작하기 전에, 도착한 모든 메시지 콘텐츠를 JSON으로 저장합니다. 잘리거나 요약된 콘텐츠는 보존되며, 기본으로 등록된 `retrieve_context` 도구를 통해 필요할 때 다시 가져올 수 있습니다.

`context_manager`가 설정되면 함께 제공된 `conversation_manager`는 무시됩니다. ContextManager가 오버플로 복구와 선제적 압축을 내부적으로 담당합니다.

## 모드 선택

| 값 | 동작 |
| --- | --- |
| `"auto"` | 최적화된 기본값으로 백그라운드에서 압축합니다. 모델은 관여하지 않습니다. |
| `"agentic"` | 모델 주도 방식: 모델이 자신의 컨텍스트를 직접 관리합니다. |
| 사용자 정의 설정 | 전략 파이프라인, 대상, 조건을 완전히 제어합니다. |
| `false` | 컨텍스트 관리를 하지 않습니다. 오버플로 오류가 그대로 전파됩니다. |

`"auto"`와 `"agentic"`에 대한 자세한 내용은 [기본 제공 모드](context-management/built-in-modes.md)를 참고하세요. 직접 파이프라인을 만들려면 [사용자 정의 전략](context-management/custom-strategies.md)을, 이름이 붙은 단축 구성은 [전략 프리셋](context-management/presets.md)을 참고하세요.

## 스토리지 백엔드

`ContextManager`는 기본적으로 인메모리 스태시 스토리지를 사용합니다. 콘텐츠는 프로세스를 재시작하면 유지되지 않습니다. 스태시가 재시작 후에도 남아 있어야 한다면 영속적인 스토리지 백엔드를 지정하세요.
```python
from strands.storage import LocalFileStorage, S3Storage

# Local filesystem
stash = {"storage": LocalFileStorage("./artifacts/")}

# S3, using ambient AWS credentials
stash = {
    "storage": S3Storage(
        "my-bucket", prefix="agent-stash/",
    ),
}
```
이 `stash` 값 중 하나를 컨텍스트 관리자 설정에 전달하세요. 스토리지 백엔드 전체 레퍼런스는 [스토리지](storage.md)를 참고하세요.

## 제한 사항

**상태 저장(stateful) 모델.** 상태 저장 모델은 대화 상태를 서버 측에서 관리합니다. 상태 저장 모델에 `context_manager`를 설정하면 오류가 발생합니다.

## 전략 API로 마이그레이션하기

현재 `SummarizingConversationManager`, `ContextOffloader`, `conversation_manager`를 사용하고 있다면 다음 예제를 출발점으로 삼으세요. 전략 API는 기존의 모든 옵션과 일대일로 대응되지 않으므로, 워크로드에 맞게 전략 조건과 보존 설정을 검토하세요.
| 변경 전 | 변경 후 |
| --- | --- |
| `SummarizingConversationManager(...)` | `Offload.summarize("*").when(utilization=0.85, preserve_recent=4)` |
| `ContextOffloader(max_result_tokens=2500, preview_tokens=500)` | `Offload.truncate("tool_results", {"preview_tokens": 500}).when(threshold=2500)` |
| `SlidingWindowConversationManager(...)` | 정확히 대응되는 항목은 없습니다. 사용률(utilization)과 보존 조건을 지정해 `Offload.drop` 또는 `Offload.truncate`를 사용하세요. |
| `context_manager="auto"` | 변경 없음 |
## 관련 페이지

- [기본 제공 모드](context-management/built-in-modes.md) (공유 태그 2개)
- [컨텍스트 추정](context-management/context-estimation.md) (공유 태그 2개)
- [사용자 정의 전략](context-management/custom-strategies.md) (공유 태그 2개)
- [전략 프리셋](context-management/presets.md) (공유 태그 2개)
- [컨텍스트 오프로더](plugins/context-offloader.md) (공유 태그 2개)
- [대화 관리](agents/conversation-management.md) (공유 태그 2개)
- [컨텍스트 인젝터](plugins/context-injector.md) (공유 태그 1개)
- [일관성 평가기](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/coherence_evaluator/) (공유 태그 1개)
- [간결성 평가기](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/conciseness_evaluator/) (공유 태그 1개)
- [목표 성공률 평가기](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/goal_success_rate_evaluator/) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/_context_manager/context_manager.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/_context_manager/context_manager.py)

