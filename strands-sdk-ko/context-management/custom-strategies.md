> 원문: https://strandsagents.com/docs/user-guide/sdk/context-management/custom-strategies/

# 커스텀 전략 (Custom Strategies)

실험적 기능

Context Manager 전략 API는 실험적 기능이며 향후 버전에서 변경될 수 있습니다.

[기본 제공 모드](built-in-modes.md)가 맞지 않을 때는 커스텀 전략 파이프라인을 구성할 수 있습니다. 어떤 콘텐츠를 줄일지, 어떻게 줄일지, 각 전략이 언제 실행될지를 직접 정의합니다.

## 전략 파이프라인

전략은 순서가 있는 파이프라인으로 실행됩니다. 각 전략은 이전 전략의 출력을 입력으로 받으므로 순서가 곧 우선순위입니다. 두 전략이 같은 콘텐츠를 대상으로 하는 경우, 다음 전략의 임계값(threshold) 아래로 콘텐츠를 먼저 줄인 전략이 우선합니다.

SDK는 항상 마지막 단계로 긴급 잘라내기(emergency truncation) 전략을 추가합니다. 이 전략은 모든 사용자 전략이 실행된 뒤에도 컨텍스트 윈도우가 여전히 넘치는 경우에만 실행됩니다.
```python
from strands import Agent
from strands.experimental.context_manager import Offload

agent = Agent(
    context_manager={
        "strategies": [
            Offload.truncate("tool_results").when(
                threshold=2000,
            ),
            Offload.summarize("*").when(
                utilization=0.8,
                preserve_recent=4,
            ),
        ],
    },
)
```
참고

두 SDK 모두 `strategies` 키를 가진 설정 객체를 받습니다. `ContextManager`는 SDK가 내부적으로 생성합니다.

## Offload 빌더

`Offload` 네임스페이스는 세 가지 메서드를 제공합니다. 각 메서드는 전략 빌더를 반환하며, `.when()`을 체이닝하여 조건을 추가할 수 있습니다.

### Truncate

크기가 큰 콘텐츠를 앞부분/뒷부분(head/tail) 미리보기로 대체합니다. 원본 콘텐츠는 나중에 다시 가져올 수 있도록 스태시(stash)에 저장됩니다.
```python
from strands.experimental.context_manager import Offload

Offload.truncate(
    "tool_results",
    {"preview_tokens": 750},
).when(threshold=1500)
```
**Truncate 설정:**
| 파라미터 | 키 | 기본값 |
| --- | --- | --- |
| 미리보기 크기 | `preview_tokens` | 1,000 |
| 미리보기 모드 | `preview` | `"head_tail"` |
미리보기 모드: `"head"`, `"tail"`, `"head_tail"`.

### Summarize

콘텐츠를 LLM이 생성한 요약으로 대체합니다. 기본적으로 `agent.aux_model`을 사용합니다.
```python
from strands.experimental.context_manager import Offload

Offload.summarize("*").when(
    utilization=0.85,
    preserve_recent=4,
)
```
**Summarize 설정:**
| 파라미터 | 키 | 기본값 |
| --- | --- | --- |
| 모델 | `model` | `agent.aux_model` |
| 시스템 프롬프트 | `system_prompt` | 기본 제공 |
### Drop

일치하는 콘텐츠를 완전히 제거합니다. 미리보기도, 스태시 항목도 남지 않습니다.
```python
from strands.experimental.context_manager import Offload

Offload.drop("tool_results").when(preserve_recent=5)
```
## 조건 (Conditions)

`.when()`을 체이닝하여 전략이 실행되는 시점을 제어합니다. 전략의 세분성(granularity)은 메서드가 아니라 조건이 결정합니다.

| 조건 | 세분성 | 동작 |
| --- | --- | --- |
| `threshold`만 지정 | 블록 단위, 즉시(eager) | 메시지가 도착하는 즉시 이 토큰 크기를 넘는 각 블록에 적용 |
| `utilization`만 지정 | 메시지 단위, 배치 | 사용률이 초과되면 가장 오래된 메시지를 제거/요약 |
| 둘 다 지정 | 메시지 단위 | 임계값을 넘는 블록이 있는 메시지를 대상으로 하며, 사용률에 도달하면 실행 |
| `preserve_recent` | — | 건너뛸(유지할) 가장 최근의 일치 메시지 수 |

`preserve_recent`는 정수(절대 개수) 또는 0과 1 사이의 실수(일치하는 메시지의 비율. 예: `0.7`은 70%를 유지)를 받습니다.

### 블록 단위 예제

2,000 토큰을 넘는 개별 블록에 대해 즉시 실행합니다.
```python
from strands.experimental.context_manager import Offload

Offload.truncate("tool_results").when(threshold=2000)
```
### 메시지 단위 예제

윈도우가 85%에 도달하면 가장 오래된 메시지를 요약합니다.
```python
from strands.experimental.context_manager import Offload

Offload.summarize("*").when(
    utilization=0.85,
    preserve_recent=4,
)
```
### 조합 예제

1,500 토큰을 넘는 도구 결과를 대상으로 하되, 윈도우가 90%에 도달했을 때만 실행합니다.
```python
from strands.experimental.context_manager import Offload

Offload.truncate("tool_results").when(
    threshold=1500,
    utilization=0.9,
)
```
## 대상 (Targets)

대상은 전략이 적용될 콘텐츠를 지정합니다.
| 대상 | 값 |
| --- | --- |
| 모든 콘텐츠 | `"*"` |
| 도구 결과 | `"tool_results"` |
| 실패한 도구 결과 | `"tool_result_errors"` |
| 어시스턴트 텍스트 | `"assistant_text"` |
| 사용자 텍스트 | `"user_text"` |
| 특정 도구 | `["tool::bash", "tool::read_file"]` |
| 도구 제외 | `["!tool::bash"]` |
도구 이름 목록은 `tool::` 접두사를 사용합니다. 이름 앞에 `!`를 붙이면 해당 도구를 제외합니다(나열된 도구를 *제외한* 모든 도구에 적용).

## 스태시 (Stash)

스태시는 어떤 전략이 실행되기 전에, 도착한 모든 메시지 콘텐츠를 JSON으로 저장합니다. 잘라내거나 요약한 콘텐츠는 SDK가 기본으로 등록하는 `retrieve_context` 도구를 통해 필요할 때 다시 가져올 수 있습니다.

스태시는 기본적으로 인메모리 저장소를 사용합니다. `stash` 키로 설정합니다.

-   생략하거나 `true`를 전달하면 기본값(인메모리 저장소)을 사용합니다.
-   커스텀 스토리지 백엔드를 포함한 설정을 전달할 수 있습니다.
-   `false`를 전달하면 스태시를 완전히 비활성화합니다.
```python
from strands import Agent

# Disable stash and retrieval tool
agent = Agent(
    context_manager={
        "stash": False,
    },
)
```
## 긴급 잘라내기 (Emergency truncation)

모든 전략 파이프라인은 자동으로 추가되는 긴급 잘라내기 전략으로 끝납니다. 이 전략은 모든 사용자 전략이 실행된 뒤에도 컨텍스트 윈도우가 여전히 넘치는 경우에만 실행되며, 실행되면 헤드(head)가 아닌 메시지 중 가장 오래된 20%를 제거합니다.

긴급 잘라내기는 모든 메시지가 고정(pin)된 상태에서 넘치는 경우에도 복구할 수 있도록 고정된 메시지를 의도적으로 무시합니다. 일반 전략은 고정된 메시지를 존중합니다.

## 관련 페이지

- [기본 제공 모드](built-in-modes.md) (공유 태그 2개)
- [컨텍스트 추정](context-estimation.md) (공유 태그 2개)
- [컨텍스트 관리](../context-management.md) (공유 태그 2개)
- [전략 프리셋](presets.md) (공유 태그 2개)
- [Context Offloader](../plugins/context-offloader.md) (공유 태그 2개)
- [대화 관리](../agents/conversation-management.md) (공유 태그 2개)
- [Context Injector](../plugins/context-injector.md) (공유 태그 1개)
- [Coherence 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/coherence_evaluator/) (공유 태그 1개)
- [Conciseness 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/conciseness_evaluator/) (공유 태그 1개)
- [Goal success rate 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/goal_success_rate_evaluator/) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/_context_manager/strategies/offload/base.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/_context_manager/strategies/offload/base.py)
- [harness-sdk/strands-py/src/strands/_context_manager/strategies/offload/truncate.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/_context_manager/strategies/offload/truncate.py)
- [harness-sdk/strands-py/src/strands/_context_manager/strategies/offload/summarize.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/_context_manager/strategies/offload/summarize.py)

