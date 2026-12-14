> 원문: https://strandsagents.com/docs/user-guide/sdk/context-management/presets/

# 전략 프리셋

이름이 붙은 전략 프리셋은 미리 구성된 `Offload` 전략의 단축 표현입니다. 전략을 직접 만드는 대신 `strategies` 배열에 프리셋 이름 문자열을 전달하면 됩니다.

프리셋이 펼쳐지는 내용은 내부 기본값이며, 튜닝이 개선됨에 따라 릴리스 간에 바뀔 수 있습니다. 안정적인 규약은 프리셋의 *이름*입니다. 구성을 고정해야 한다면 `Offload.*` 전략을 직접 사용하세요.

## 사용 가능한 프리셋
| 프리셋 | 이름 | 설명 |
| --- | --- | --- |
| 선제적 요약(Proactive summarization) | `"proactive_summarization"` | 컨텍스트 윈도우가 용량의 70%에 도달하면 가장 오래된 메시지의 30%를 요약합니다. |
| 대용량 도구 오프로딩(Large tool offloading) | `"large_tool_offloading"` | 2,500 토큰을 초과하는 개별 도구 결과를 메시지 도착 즉시(eagerly) 1,000 토큰 미리보기로 잘라냅니다. |
| 오버플로 방지(Overflow protection) | `"overflow_protection"` | 컨텍스트 윈도우가 가득 차면 가장 오래된 메시지를 잘라내며, 가장 최근 메시지 4개는 유지합니다. |
| 오래된 도구 결과 정리(Stale tool cleanup) | `"stale_tool_cleanup"` | 5개 메시지보다 오래된 도구 결과를 삭제합니다. |
## 프리셋 사용하기

`strategies` 배열에 프리셋 이름 문자열을 전달합니다.
```python
from strands import Agent

agent = Agent(
    context_manager={
        "strategies": [
            "proactive_summarization",
            "large_tool_offloading",
        ],
    },
)
```
## 프리셋과 커스텀 전략 함께 사용하기

이름이 붙은 프리셋과 `Offload` 전략을 같은 배열에서 조합할 수 있습니다. 순서가 중요합니다. 전략은 파이프라인으로 실행되며, 각 전략은 이전 전략의 출력을 입력으로 받습니다.
```python
from strands import Agent
from strands.experimental.context_manager import Offload

agent = Agent(
    context_manager={
        "strategies": [
            "large_tool_offloading",
            Offload.summarize("*").when(
                utilization=0.9,
                preserve_recent=2,
            ),
        ],
    },
)
```
프리셋이 큰 도구 결과를 즉시 처리하고, 커스텀 요약 전략이 나머지 콘텐츠를 사용률 90%에서 압축합니다.

## 관련 페이지

- [내장 모드](built-in-modes.md) (공유 태그 2개)
- [컨텍스트 추정](context-estimation.md) (공유 태그 2개)
- [컨텍스트 관리](../context-management.md) (공유 태그 2개)
- [커스텀 전략](custom-strategies.md) (공유 태그 2개)
- [Context Offloader](../plugins/context-offloader.md) (공유 태그 2개)
- [대화 관리](../agents/conversation-management.md) (공유 태그 2개)
- [Context Injector](../plugins/context-injector.md) (공유 태그 1개)
- [Coherence 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/coherence_evaluator/) (공유 태그 1개)
- [Conciseness 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/conciseness_evaluator/) (공유 태그 1개)
- [Goal success rate 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/goal_success_rate_evaluator/) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/_context_manager/presets.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/_context_manager/presets.py)

