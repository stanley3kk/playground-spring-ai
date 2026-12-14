> 원문: https://strandsagents.com/docs/user-guide/sdk/bidi/content/

# 양방향 스트리밍 입력 콘텐츠

`BidiAgent`에 사용자 입력을 텍스트, 이미지, 스트리밍 오디오로 전달할 수 있습니다. 텍스트와 이미지 블록은 하나의 완전한 사용자 메시지를 구성하고, 오디오 델타(delta)는 진행 중인 입력 스트림에 샘플을 추가합니다.

## 입력 전송

에이전트가 실행 중일 때 `agent.send()`로 입력을 전달합니다. 텍스트는 문자열 하나로 충분합니다.

```python
import asyncio

from strands.bidi.agent import BidiAgent
from strands.bidi.types import BidiResponseStopEvent

async def main() -> None:
    async with BidiAgent() as agent:
        await agent.send("Tell me about Lisbon.")

        async for event in agent.receive():
            if isinstance(event, BidiResponseStopEvent):
                break

asyncio.run(main())
```

`send()`는 입력을 보낸 직후 반환됩니다. 모델의 응답은 예제처럼 [`agent.receive()`](events.md#consume-events)로 별도로 읽어야 합니다.

[`BidiAgentInput`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiAgentInput)은 전송할 수 있는 형식을 정의합니다.

| 콘텐츠 | 허용되는 형식 |
| --- | --- |
| 텍스트 | 문자열, [`TextBlock`](https://strandsagents.com/docs/api/python/strands.types.content#strands.types.content.TextBlock) 또는 `{"text": ...}` |
| 이미지 | [`ImageBlock`](https://strandsagents.com/docs/api/python/strands.types.media#strands.types.media.ImageBlock) 또는 `{"image": ...}` |
| 스트리밍 오디오 | [`AudioDelta`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.AudioDelta) 또는 `{"audio_delta": ...}` |

문자열, 텍스트/이미지 블록 또는 그 딕셔너리 형태로 이루어진 비어 있지 않은 리스트를 전달하면 블록 순서를 유지한 채 하나의 사용자 메시지로 묶입니다.

연속 입력이 필요하면 [입력 스트림](io.md)을 `agent.run()`에 전달합니다. 스트림에서 한 번 읽을 때마다 위의 입력 형식 중 하나가 반환됩니다.

## 스트리밍 오디오

실시간 오디오는 텍스트 및 이미지 리스트와 별개로, 개별 [`AudioDelta`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.AudioDelta) 입력으로 전송합니다. 각 델타는 오디오 샘플 조각을 담고 있으며, 사용자의 턴(turn)을 명시적으로 끝내지 않습니다. 턴이 끝났는지는 모델 프로바이더가 판단합니다.

내장 모델은 설정된 입력 샘플링 레이트와 채널 수에 맞는 raw PCM 바이트를 요구합니다. 다음 예제는 비동기 오디오 소스의 청크를 실행 중인 에이전트로 전달합니다.

**▶ Typed content**
```python
from collections.abc import AsyncIterable

from strands.bidi.agent import BidiAgent
from strands.bidi.types import AudioDelta

async def send_audio(agent: BidiAgent, chunks: AsyncIterable[bytes]) -> None:
    async for chunk in chunks:
        await agent.send(AudioDelta(format="pcm", source={"bytes": chunk}))
```
**▶ Dictionaries**
```python
from collections.abc import AsyncIterable

from strands.bidi.agent import BidiAgent

async def send_audio(agent: BidiAgent, chunks: AsyncIterable[bytes]) -> None:
    async for chunk in chunks:
        await agent.send({
            "audio_delta": {"format": "pcm", "source": {"bytes": chunk}},
        })
```
마이크 입력의 경우 [`AudioIO`](io.md#audio-io)가 모델의 오디오 설정에 맞춰 이러한 델타를 생성합니다.

## 모델 메시지

애플리케이션은 `agent.send()`로 사용자 입력을 보내며, 에이전트는 이를 [`BidiModel.send()`](https://strandsagents.com/docs/api/python/strands.bidi.models#strands.bidi.models.BidiModel.send)에 맞게 준비합니다. 텍스트와 이미지는 타입이 지정된 블록의 순서 있는 리스트를 담은 [`BidiMessage`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiMessage)가 되고, 오디오 델타는 개별적으로 그대로 전달됩니다.

에이전트는 도구(tool) 결과를 모델에 돌려줄 때도 `BidiMessage`를 사용하며, 각 도구의 출력을 [`ToolResultBlock`](https://strandsagents.com/docs/api/python/strands.types.tools#strands.types.tools.ToolResultBlock)으로 묶어 전달합니다. 이 전달은 자동으로 처리되므로 도구 결과는 `BidiAgentInput`에 포함되지 않습니다. 도구 호출과 결과는 [도구 실행 이벤트](events.md#tool-execution)로 추적할 수 있습니다.

에이전트가 사용자 입력과 도구 결과를 스트림 이벤트로 조립된 콘텐츠와 함께 기록하는 방식은 [메시지](events.md#messages)를 참고하세요.

## 관련 페이지

- [BidiAgent](agent.md) (공유 태그 1개)
- [양방향 스트리밍](../bidi.md) (공유 태그 1개)
- [양방향 스트리밍 모델](models.md) (공유 태그 1개)
- [Google Gemini Live](models/google.md) (공유 태그 1개)
- [I/O 스트림](io.md) (공유 태그 1개)
- [인터럽트](interrupts.md) (공유 태그 1개)
- [OpenAI Live](models/openai/live.md) (공유 태그 1개)
- [OpenAI Realtime](models/openai/realtime.md) (공유 태그 1개)
- [스트림 이벤트](events.md) (공유 태그 1개)
- [도구](tools.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/bidi/agent/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/agent.py)
- [harness-sdk/strands-py/src/strands/bidi/types/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/types/agent.py)
- [harness-sdk/strands-py/src/strands/bidi/types/content.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/types/content.py)
- [harness-sdk/strands-py/src/strands/bidi/types/media.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/types/media.py)
- [harness-sdk/strands-py/src/strands/bidi/models/model.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/models/model.py)
- [harness-sdk/strands-py/src/strands/types/content.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/types/content.py)
- [harness-sdk/strands-py/src/strands/types/media.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/types/media.py)
