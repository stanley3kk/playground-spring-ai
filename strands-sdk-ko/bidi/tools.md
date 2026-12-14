> 원문: https://strandsagents.com/docs/user-guide/sdk/bidi/tools/

# 도구(Tools)

`BidiAgent`에 도구를 제공하면 대화 중에 정보를 조회하거나, 서비스를 호출하거나, 작업을 수행할 수 있습니다. 도구는 `Agent`에서와 동일하게 정의하며, 언제 호출할지는 모델이 결정합니다.

도구 실행은 대화와 나란히 진행됩니다. 도구가 작업하는 동안에도 사용자는 계속 말할 수 있고, 결과는 이후의 응답 중에 도착할 수 있습니다.

참고

`BidiAgent`는 아직 [도구 인터럽트](interrupts.md)를 지원하지 않습니다.

## 도구 등록

`BidiAgent(tools=...)`에 도구를 전달합니다. 다음 타이머는 대화를 막지 않고 대기하기 위해 `asyncio.sleep()`을 사용합니다.

```python
import asyncio

from strands import tool
from strands.bidi.agent import BidiAgent

@tool
async def set_timer(seconds: int) -> str:
    """Start a timer and report when it finishes.

    Args:
        seconds: Number of seconds to wait.
    """
    await asyncio.sleep(seconds)
    return f"Your {seconds}-second timer has finished."

agent = BidiAgent(tools=[set_timer])
```

대화 중에 타이머를 요청하면 모델이 이 도구를 호출할 수 있습니다. 타이머가 대기하는 동안에도 계속 질문할 수 있습니다.

도구 설명, 입력 스키마, 그 밖의 도구 정의 방법은 [커스텀 도구 만들기](../tools/custom-tools.md)를 참고하세요. [MCP 도구](../tools/mcp-tools.md)도 사용할 수 있습니다. 에이전트가 실행되는 동안 컨텍스트 매니저로 클라이언트를 열어 둔 상태로 유지하고, `client.list_tools_sync()`를 `tools`로 전달하세요.

## 동시 실행

모델이 여러 도구를 함께 요청하면 하나의 그룹으로 동시에 실행됩니다. 에이전트는 그룹 내 모든 도구가 끝나면 그 결과를 모델에 전송합니다.

도구가 실행되는 동안에도 대화는 계속될 수 있고, 모델이 추가 도구를 요청할 수도 있습니다. 새 그룹은 각각 독립적으로 실행되므로, 앞선 그룹이 끝나기 전에 결과를 반환할 수 있습니다. 실행 중인 도구는 [끼어들기(barge-in)](events.md#barge-in-1)가 발생해도 계속 실행됩니다.

대화의 응답성을 유지하려면 타이머가 `asyncio.sleep()`을 사용하는 것처럼 `async def` 도구에서 비동기 I/O를 사용하세요. `@tool` 데코레이터는 동기 함수를 워커 스레드에서 실행합니다.

## 대화 종료

도구는 대화가 끝나는 시점을 제어할 수도 있습니다. 아래 `end_conversation`은 `ToolContext`를 사용해 사용자가 중단을 요청하면 [`cancel()`](https://strandsagents.com/docs/api/python/strands.bidi.agent#strands.bidi.agent.BidiAgent.cancel)을 호출합니다.

```python
from strands import ToolContext, tool
from strands.bidi.agent import BidiAgent

@tool(context=True)
def end_conversation(tool_context: ToolContext[BidiAgent]) -> str:
    """End the conversation when the user asks to stop or says goodbye."""
    tool_context.agent.cancel()
    return "Ending conversation."

agent = BidiAgent(tools=[end_conversation])
```

독스트링(docstring)은 모델이 언제 이 도구를 호출할지 판단하는 데 도움이 되는 도구 설명이 됩니다. 모델이 인식하길 원하는 예시 문구나 요청 종류로 독스트링을 맞춤 설정할 수 있습니다.

모델이 이 도구를 호출하면, 도구가 속한 그룹이 끝나고 그 결과가 기록된 뒤에 취소가 적용됩니다.

`agent.run()`과 함께 이 도구를 사용하는 전체 예제는 [퀵스타트](quickstart.md#end-the-conversation-by-voice)를 참고하세요.

## 관련 페이지

- [BidiAgent](agent.md) (공유 태그 1개)
- [양방향 스트리밍](../bidi.md) (공유 태그 1개)
- [양방향 스트리밍 모델](models.md) (공유 태그 1개)
- [커스텀 모델 프로바이더 만들기](../model-providers/custom_model_provider.md) (공유 태그 1개)
- [Google Gemini Live](models/google.md) (공유 태그 1개)
- [I/O 스트림](io.md) (공유 태그 1개)
- [입력 콘텐츠](content.md) (공유 태그 1개)
- [인터럽트](interrupts.md) (공유 태그 1개)
- [OpenAI Live](models/openai/live.md) (공유 태그 1개)
- [OpenAI Realtime](models/openai/realtime.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/bidi/agent/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/agent.py)
- [harness-sdk/strands-py/src/strands/bidi/agent/loop.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/loop.py)
- [harness-sdk/strands-py/src/strands/tools/decorator.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/tools/decorator.py)
- [harness-sdk/strands-py/src/strands/types/tools.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/types/tools.py)
