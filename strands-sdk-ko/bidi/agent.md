> 원문: https://strandsagents.com/docs/user-guide/sdk/bidi/agent/

# BidiAgent

`BidiAgent`는 스트리밍 모델과의 라이브 대화를 관리합니다. 응답이 오가는 동안 모델 연결을 계속 열어 두고, 도구(tool)를 실행하며, 대화 히스토리를 유지합니다. 모델이 응답하거나 도구가 실행되는 동안에도 애플리케이션이 새로운 입력을 보낼 수 있습니다.

## 에이전트 만들기

에이전트를 만들 때 지침(instruction)과 도구를 구성합니다.

```python
from strands.bidi.agent import BidiAgent
from strands.vended_tools import notebook

agent = BidiAgent(
    system_prompt="You are a helpful assistant. Keep your answers brief.",
    tools=[notebook],
)
```

기본적으로 `BidiAgent`는 [Amazon Nova Sonic](models/bedrock.md)을 사용합니다. 모델 설정을 바꾸거나 [Google Gemini Live](models/google.md), [OpenAI Realtime](models/openai/realtime.md), 실험적인 [OpenAI Live](models/openai/live.md)를 선택하려면 `model`을 통해 모델 인스턴스를 전달하십시오. 생성자 옵션은 [`BidiAgent` API 레퍼런스](https://strandsagents.com/docs/api/python/strands.bidi.agent#strands.bidi.agent.BidiAgent.__init__)를 참고하십시오.

`BidiAgent`와 `Agent`는 `messages`와 등록된 도구 같은 공통 기능을 위해 [`LocalAgent`](https://strandsagents.com/docs/api/python/strands.types.agent#strands.types.agent.LocalAgent) 인터페이스를 공유합니다. 도구와 훅(hook)은 이 인터페이스를 사용해 두 에이전트 유형 모두와 함께 동작할 수 있습니다. 콜백 어노테이션은 [Hooks](hooks.md)를 참고하십시오.

## 보내기와 받기

에이전트를 생성하면 구성만 이루어지고, `async with`에 진입하면 모델 연결이 열립니다. 블록 안에서 `send()`는 모델 응답을 기다리지 않고 입력을 제출하며, `receive()`는 출력 이벤트가 도착하는 대로 하나씩 내줍니다(yield).

다음 예제는 텍스트 프롬프트를 보내고 완성된 응답을 출력한 뒤 대화를 종료합니다. 실행하기 전에 [OpenAI Realtime 설정](models/openai/realtime.md)을 따르십시오.

```python
import asyncio

from strands.bidi.agent import BidiAgent
from strands.bidi.models import OpenAIRealtimeModel
from strands.bidi.types import BidiResponseStopEvent, BidiTextBlockEvent

async def main() -> None:
    model = OpenAIRealtimeModel(
        model_id="gpt-realtime-2.1",
        transcription_model_id=None,
        params={"output_modalities": ["text"]},
    )
    async with BidiAgent(model=model) as agent:
        await agent.send("Tell me about Lisbon in one sentence.")

        async for event in agent.receive():
            if isinstance(event, BidiTextBlockEvent):
                print(event.text)
            elif isinstance(event, BidiResponseStopEvent):
                break

asyncio.run(main())
```

대화를 계속 이어 가려면 이벤트를 계속 소비하면서, 다른 코루틴이 `send()`로 입력을 공급하도록 하십시오. [Input Content](content.md)는 보낼 수 있는 형식을, [Stream Events](events.md)는 수신하는 이벤트와 그 순서를 설명합니다.

`agent.run()`이 이 교환을 대신 관리하게 할 수도 있습니다. `agent.run()`은 입력 스트림에서 읽고, 이벤트를 출력 스트림으로 전달하며, 에이전트를 시작하고 중지합니다. 기본 제공 스트림과 커스텀 통합은 [I/O Streams](io.md)를 참고하십시오.

## 대화 종료

`async with` 블록을 빠져나오면 `stop()`이 호출되어 백그라운드의 모델 및 도구 태스크를 취소하고 모델 연결을 닫습니다. `start()`와 `stop()`으로 라이프사이클을 명시적으로 관리할 수도 있습니다.

사용자가 중단을 요청할 때 대화를 끝내려면, 모델에게 `agent.cancel()`로 취소를 요청하는 도구를 제공하십시오.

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

에이전트는 도구 그룹(tool group)이 끝난 뒤에 이 요청을 처리하며, `receive()`를 종료시켜 이를 감싸는 `async with` 블록이 에이전트를 중지할 수 있게 합니다.

현재로서는 이것이 유일한 취소 체크포인트입니다. 도구 밖에서 한 요청도 도구 그룹이 끝날 때까지 보류됩니다. 추가 체크포인트가 계획되어 있습니다.

## 대화 히스토리

`messages`를 통해 새 에이전트에 대화 히스토리를 제공할 수 있습니다.

```python
from strands.bidi.agent import BidiAgent

agent = BidiAgent(
    messages=[
        {"role": "user", "content": [{"text": "I'm planning a trip to Lisbon."}]},
    ],
)
```

에이전트는 시작 시 초기 히스토리를 모델에 전송하고, 대화가 진행됨에 따라 `agent.messages`를 갱신합니다. 스트리밍된 콘텐츠와 도구 결과가 히스토리가 되는 방식은 [Messages](events.md#messages)를 참고하십시오.

## 연결 재시작

모델 프로바이더(model provider)는 스트리밍 연결을 열어 둘 수 있는 시간을 제한합니다. 각 연결은 라이브 세션(session) 안에서 연속적인 입력과 출력을 전달하는데, 이 연결은 대화가 아직 진행 중인 도중에 만료될 수 있습니다.

기본적으로 `BidiAgent`는 설정된 일정에 따라, 또는 연결 타임아웃이 발생한 뒤에 연결을 교체합니다. 교체 중에도 대화 히스토리를 보존하므로 여러 연결에 걸쳐 대화를 이어 갈 수 있습니다.

재시작 시점을 조정하려면 모델에 `restart_after_s`를 설정하십시오. 다음 예제는 Nova Sonic이 각 연결이 열린 지 6분 후에 재시작하도록 설정합니다.

```python
from strands.bidi.models import BedrockNovaSonicModel

model = BedrockNovaSonicModel(
    model_id="amazon.nova-2-5-sonic",
    connection={"restart_after_s": 360},
)
```

예약된 재시작은 진행하기 전에 턴 경계(turn boundary)를 잠시 기다립니다. 이 대기 시간과 새 연결을 여는 데 걸리는 시간을 위해, 프로바이더의 연결 제한보다 충분히 여유를 두십시오. 구성 레퍼런스는 [`ConnectionConfig`](https://strandsagents.com/docs/api/python/strands.bidi.models#strands.bidi.models.ConnectionConfig)를 참고하십시오.

모델 어댑터는 히스토리를 다시 재생하거나 서버 측 세션을 재개하는 방식으로 컨텍스트를 복원합니다. 연결이 교체되는 동안 `send()` 호출은 대기하며, 백그라운드 도구는 계속 실행될 수 있습니다.

전환 과정을 추적하려면 [`BidiConnectionRestartEvent`](events.md#connection-restarts)를 처리하십시오. 이 이벤트의 `reason`은 예약된 재시작인지 타임아웃인지를 나타내고, `turn_interrupted`는 재시작이 끝나지 않은 턴을 중단시켰는지를 나타냅니다. 재시작이 실패하면 오류가 `receive()` 또는 `run()`을 통해 전파됩니다.

## 관련 페이지

- [Bidirectional Streaming](../bidi.md) (공유 태그 1개)
- [Bidirectional Streaming Models](models.md) (공유 태그 1개)
- [Google Gemini Live](models/google.md) (공유 태그 1개)
- [I/O Streams](io.md) (공유 태그 1개)
- [Input Content](content.md) (공유 태그 1개)
- [Interrupts](interrupts.md) (공유 태그 1개)
- [OpenAI Live](models/openai/live.md) (공유 태그 1개)
- [OpenAI Realtime](models/openai/realtime.md) (공유 태그 1개)
- [Stream Events](events.md) (공유 태그 1개)
- [Tools](tools.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/bidi/agent/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/agent.py)
- [harness-sdk/strands-py/src/strands/bidi/agent/loop.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/loop.py)
- [harness-sdk/strands-py/src/strands/bidi/types/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/types/agent.py)
- [harness-sdk/strands-py/src/strands/bidi/models/configs.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/models/configs.py)
- [harness-sdk/strands-py/src/strands/types/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/types/agent.py)
