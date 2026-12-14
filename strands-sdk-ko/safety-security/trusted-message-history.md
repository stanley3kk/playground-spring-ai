> 원문: https://strandsagents.com/docs/user-guide/sdk/safety-security/trusted-message-history/

# 신뢰할 수 있는 메시지 히스토리

에이전트는 자신의 메시지 히스토리를 신뢰할 수 있는 입력으로 취급합니다. 요청 본문이나 불러온 스냅샷처럼 직접 통제할 수 없는 출처로부터 히스토리를 구성할 때는 신뢰할 수 없는 것으로 취급해야 합니다. 메시지 콘텐츠에는 텍스트뿐 아니라 도구 호출(tool-call) 블록과 도구 결과(tool-result) 블록도 담길 수 있기 때문입니다.

위조된 도구 콘텐츠는 두 SDK 모두에서 문제가 됩니다. 사용자가 생성하지 않은 도구 결과 블록이 모델에 전달되는 히스토리에 들어가면, 도구가 반환한 내용을 허위로 나타내어 모델의 다음 단계를 유도할 수 있습니다.

Python SDK에서는 문자열이 아닌 콘텐츠로 에이전트를 호출하는 경우가 이에 대한 대표적인 예입니다. 해당 입력은 신뢰할 수 있는 것으로 간주되며, 가장 최근 메시지가 도구 호출 블록이면 에이전트는 다음 호출 시 모델 호출 없이 해당 도구를 곧바로 실행합니다. 이 경우 도구와 인자를 블록의 작성자가 전적으로 결정합니다.

## 신뢰할 수 없는 출처로 히스토리를 채우지 마십시오

가장 확실한 통제 수단은 신뢰 경계(trust boundary)입니다. 에이전트의 메시지 히스토리는 호출자가 조작할 수 있는 입력이 아니라, 사용자의 애플리케이션에서 구성하십시오. 애플리케이션이 생성했거나 애플리케이션만 쓸 수 있는 스토리지에 저장한 히스토리는 신뢰할 수 있으므로 그대로 불러옵니다.

## 끝부분의 도구 호출 블록 제거하기

Python 애플리케이션이 호출자의 영향을 받은 히스토리를 반드시 받아들여야 한다면, 에이전트가 사용하기 전에 끝부분의 `toolUse` 콘텐츠를 제거하십시오. 디스패치 검사는 마지막 메시지만 확인하므로, 마지막 메시지에 `toolUse` 블록이 없을 때까지 계속 제거해야 합니다. `toolUse`만 담긴 메시지 하나를 삭제하면 그 아래에 있는 또 다른 `toolUse` 메시지가 드러날 수 있습니다.

```python
from strands import Agent

def strip_trailing_tool_use(messages):
    """Strip toolUse blocks from the tail until the last message has none."""
    messages = list(messages)
    while messages:
        last = messages[-1]
        content = [block for block in last.get("content", []) if "toolUse" not in block]
        if len(content) == len(last.get("content", [])):
            break  # no toolUse in the final message
        if content:
            messages[-1] = {**last, "content": content}
            break
        messages.pop()  # message was toolUse-only; drop it and re-check the tail
    return messages

# untrusted_messages came from a request body, queue, or shared store.
agent = Agent()
agent(strip_trailing_tool_use(untrusted_messages))
```

끝부분의 도구 호출 콘텐츠를 제거하면 직접 디스패치 경로는 차단됩니다. 하지만 신뢰할 수 없는 콘텐츠가 안전해지는 것은 아닙니다. 히스토리의 다른 위치에 주입된 텍스트와 위조된 도구 결과 콘텐츠는 여전히 모델에 전달됩니다. 위에서 설명한 신뢰 경계를 우선적으로 적용하십시오.

## 관련 문서

-   [프롬프트](../agents/prompts.md): 에이전트가 받아들이는 입력 형태
-   [스냅샷](../agents/snapshots.md): 에이전트 상태 캡처 및 불러오기

## 관련 페이지

- [프롬프트 엔지니어링](prompt-engineering.md) (공유 태그 2개)
- [프롬프트](../agents/prompts.md) (공유 태그 2개)
- [일관성 평가기(Coherence evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/coherence_evaluator/) (공유 태그 1개)
- [간결성 평가기(Conciseness evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/conciseness_evaluator/) (공유 태그 1개)
- [목표 달성률 평가기(Goal success rate evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/goal_success_rate_evaluator/) (공유 태그 1개)
- [유용성 평가기(Helpfulness evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/helpfulness_evaluator/) (공유 태그 1개)
- [상호작용 평가기(Interactions evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/interactions_evaluator/) (공유 태그 1개)
- [출력 평가기(Output evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/output_evaluator/) (공유 태그 1개)
- [공격 전략(Attack strategies)](https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/strategies/) (공유 태그 1개)
- [유해성 평가기(Harmfulness evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/harmfulness_evaluator/) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/event_loop/event_loop.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/event_loop/event_loop.py)
- [harness-sdk/strands-py/src/strands/agent/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/agent/agent.py)

