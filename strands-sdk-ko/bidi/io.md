> 원문: https://strandsagents.com/docs/user-guide/sdk/bidi/io/

# I/O 스트림

I/O 스트림은 사용자 입력을 `BidiAgent`에 전달하고, 에이전트의 출력을 애플리케이션에 전달합니다. 입력 스트림은 키보드, 마이크, WebSocket 같은 소스에서 텍스트, 이미지, 오디오를 읽습니다. 출력 스트림은 에이전트의 이벤트를 처리하여 오디오를 재생하거나, 텍스트를 표시하거나, 인터페이스를 갱신합니다.

[`agent.run()`](https://strandsagents.com/docs/api/python/strands.bidi.agent#strands.bidi.agent.BidiAgent.run)으로 이 스트림들을 연결하면 에이전트와 스트림이 시작됩니다. `inputs`와 `outputs` 리스트에는 각각 여러 스트림을 담을 수 있습니다. 에이전트는 각 입력을 독립적으로 읽고 모든 이벤트를 모든 출력으로 보내며, 각 출력은 처리할 이벤트를 스스로 선택합니다.

한 번의 실행(run)은 여러 번의 모델 응답에 걸칠 수 있습니다. 다음 예제는 입력 스트림과 출력 스트림을 연결하고, 30초 타임아웃으로 대화를 종료합니다.

```python
import asyncio

from strands.bidi.agent import BidiAgent
from strands.bidi.types import InputStream, OutputStream

async def run_conversation(
    input_stream: InputStream,
    output_stream: OutputStream,
) -> None:
    agent = BidiAgent()
    try:
        await asyncio.wait_for(
            agent.run(inputs=[input_stream], outputs=[output_stream]),
            timeout=30,
        )
    except asyncio.TimeoutError:
        pass
```

타임아웃이 만료되면 `asyncio.wait_for()`가 실행을 취소합니다. 에이전트와 스트림이 멈출 때까지 기다린 뒤 `TimeoutError`를 발생시킵니다.

사용자가 중지 버튼을 누르거나 클라이언트의 연결이 끊어질 때 애플리케이션에서 `run()`을 실행 중인 태스크를 취소할 수도 있습니다. 사용자가 도구를 통해 대화를 끝낼 수 있게 하려면 [음성으로 대화 종료하기](quickstart.md#end-the-conversation-by-voice)를 참고하세요.

다음 섹션에서는 오디오 및 터미널 상호작용을 위해 Strands의 내장 `AudioIO`와 `ConsoleIO`를 사용하는 방법을 보여 줍니다.

## 오디오 I/O

[`AudioIO`](https://strandsagents.com/docs/api/python/strands.bidi.io#strands.bidi.io.AudioIO)를 사용하면 마이크 오디오를 캡처하고 어시스턴트의 음성을 스피커로 재생합니다. 터미널에 음성 트랜스크립트와 도구 호출 이름을 표시하며, 중단된 재생을 멈추는 방식으로 [끼어들기(barge-in)](events.md#barge-in-1)를 자동으로 처리합니다.

[PortAudio](quickstart.md#install-the-sdk)를 설치한 다음, 오디오 I/O를 지원하도록 SDK를 설치합니다.

```bash
pip install "strands-agents[bidi,bidi-io,bidi-pyaudio,bidi-aec]"
```

`AudioIO` 인스턴스를 만들고 해당 입력 및 출력 스트림을 `run()`에 전달합니다.

```python
import asyncio

from strands.bidi.agent import BidiAgent
from strands.bidi.io import AudioIO

async def main() -> None:
    agent = BidiAgent()
    audio_io = AudioIO(audio_processor=True)

    try:
        await asyncio.wait_for(
            agent.run(inputs=[audio_io.input()], outputs=[audio_io.output()]),
            timeout=30,
        )
    except asyncio.TimeoutError:
        pass

asyncio.run(main())
```

음성 및 오디오 설정은 모델에서 구성하며, `AudioIO`는 캡처와 재생에 해당 구성을 사용합니다. 장치 설정과 기타 I/O 옵션은 [`AudioIO` API 레퍼런스](https://strandsagents.com/docs/api/python/strands.bidi.io#strands.bidi.io.AudioIO.__init__)를 참고하세요.

### 오디오 처리

`audio_processor=True`를 설정하면 마이크에 에코 제거(echo cancellation), 노이즈 억제, 자동 이득 제어(automatic gain control)가 적용됩니다. 에코 제거는 열린 스피커를 통해 에이전트가 자신의 목소리를 듣지 않도록 합니다. 이 처리에는 `bidi-aec` extra가 필요합니다.

에코 제거를 사용하려면 같은 `AudioIO` 인스턴스의 입력 및 출력 스트림을 사용하세요. 처리에는 모노 마이크 오디오가 필요하며, 에코 제거에는 모노 재생도 필요합니다.

헤드셋을 사용할 때 에코 제거를 끄는 것처럼 처리 방식을 맞춤 설정하려면 [`AudioProcessorConfig`](https://strandsagents.com/docs/api/python/strands.bidi.io#strands.bidi.io.AudioProcessorConfig)를 `audio_processor`로 전달하세요.

## 콘솔 I/O

`ConsoleIO`를 사용하면 메시지를 입력하고, 텍스트, 추론(reasoning), 음성 트랜스크립트, 도구 호출 이름을 표시할 수 있습니다.

이 예제는 텍스트 출력을 사용하는 [OpenAI Realtime](models/openai/realtime.md)을 사용합니다. 터미널 및 모델 의존성을 설치합니다.

```bash
pip install "strands-agents[bidi-openai,bidi-io]"
```

`OPENAI_API_KEY`를 API 키로 설정한 다음 실행합니다.

```python
import asyncio

from strands.bidi.agent import BidiAgent
from strands.bidi.io import ConsoleIO
from strands.bidi.models import OpenAIRealtimeModel

async def main() -> None:
    model = OpenAIRealtimeModel(
        model_id="gpt-realtime-2.1",
        transcription_model_id=None,
        params={"output_modalities": ["text"]},
    )
    agent = BidiAgent(model=model)
    console_io = ConsoleIO(placeholder="Type a message…")

    try:
        await asyncio.wait_for(
            agent.run(inputs=[console_io.input()], outputs=[console_io.output()]),
            timeout=30,
        )
    except asyncio.TimeoutError:
        pass

asyncio.run(main())
```

Enter를 누르면 메시지가 전송됩니다. `ConsoleIO`는 모델이 내보내는 텍스트와 트랜스크립트를 표시합니다.

입력 힌트를 맞춤 설정하려면 `placeholder`를 사용하세요. `show_text`, `show_reasoning`, `show_transcript`, `show_tools` 옵션은 모두 기본값이 `True`이며, 해당 내용을 숨기려면 옵션을 `False`로 설정하세요. 구성 레퍼런스는 [`ConsoleIOConfig`](https://strandsagents.com/docs/api/python/strands.bidi.io#strands.bidi.io.ConsoleIOConfig)를 참고하세요.

### 입력과 음성을 함께 사용하기

같은 대화에서 입력과 음성을 함께 사용하려면 `ConsoleIO`를 `AudioIO`와 공유하고 두 입력 스트림을 모두 등록합니다.

```python
import asyncio

from strands.bidi.agent import BidiAgent
from strands.bidi.io import AudioIO, ConsoleIO

async def main() -> None:
    agent = BidiAgent()
    console_io = ConsoleIO(placeholder="Type or speak…")
    audio_io = AudioIO(console=console_io)

    try:
        await asyncio.wait_for(
            agent.run(
                inputs=[console_io.input(), audio_io.input()],
                outputs=[audio_io.output()],
            ),
            timeout=30,
        )
    except asyncio.TimeoutError:
        pass

asyncio.run(main())
```

`audio_io.output()`은 재생과 공유 콘솔 표시를 모두 처리하므로, 해당 대상에 대해서는 이것만 유일한 출력으로 등록하세요.

## 커스텀 I/O

비동기 callable로 직접 만든 입력 소스와 출력 대상을 `run()`에 연결할 수 있습니다.

-   입력 callable은 인자를 받지 않으며, 호출할 때마다 하나의 [`BidiAgentInput`](content.md#send-input)을 반환합니다.
-   출력 callable은 하나의 [`BidiOutputEvent`](events.md)를 받아 처리할 이벤트를 선택합니다.

다음 FastAPI 예제는 텍스트 출력으로 구성한 [OpenAI Realtime](models/openai/realtime.md)을 사용하여 WebSocket 클라이언트와 텍스트 메시지를 주고받습니다.

서버 및 모델 의존성을 설치합니다.

```bash
pip install "strands-agents[bidi-openai]" fastapi "uvicorn[standard]"
```

`OPENAI_API_KEY`를 API 키로 설정한 다음, 아래 코드를 `server.py`로 저장합니다.

```python
from fastapi import FastAPI, WebSocket, WebSocketDisconnect

from strands.bidi.agent import BidiAgent
from strands.bidi.models import OpenAIRealtimeModel
from strands.bidi.types import BidiOutputEvent, BidiTextBlockEvent

app = FastAPI()

@app.websocket("/conversation")
async def conversation(websocket: WebSocket) -> None:
    await websocket.accept()
    model = OpenAIRealtimeModel(
        model_id="gpt-realtime-2.1",
        transcription_model_id=None,
        params={"output_modalities": ["text"]},
    )
    agent = BidiAgent(model=model)

    async def send_text(event: BidiOutputEvent) -> None:
        if isinstance(event, BidiTextBlockEvent):
            await websocket.send_text(event.text)

    try:
        await agent.run(
            inputs=[websocket.receive_text],
            outputs=[send_text],
        )
    except WebSocketDisconnect:
        pass
```

`uvicorn server:app --reload`로 서버를 시작한 뒤, WebSocket 클라이언트를 `ws://localhost:8000/conversation`에 연결합니다. `Say hello.` 같은 메시지를 보내면 완성된 텍스트 응답을 받습니다. 클라이언트 연결을 끊으면 실행이 종료되고 에이전트가 정리됩니다.

텍스트를 도착하는 대로 표시하거나 오디오를 재생하려면 출력 callable에서 해당하는 [스트림 이벤트](events.md)를 처리하세요. 에이전트는 각 이벤트에 대해 모든 출력이 끝나기를 기다리므로, 오디오는 재생 큐에 넣고 바로 반환하세요. 끼어들기가 발생하면 큐에 쌓인 오디오를 비우세요.

설정이나 정리가 필요한 스트림은 [`InputStream`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.InputStream) 또는 [`OutputStream`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.OutputStream)을 상속하고 `__call__()`을 구현하세요. 에이전트가 시작된 후 리소스를 준비하려면 `start(agent)`를, 리소스를 해제하려면 `stop()`을 오버라이드하세요.

시작 또는 처리에 실패하면 `run()`은 남은 태스크를 취소하고, 스트림과 에이전트를 중지한 뒤 오류를 전파합니다. 부분적으로만 설정된 상태에서 호출되어도 안전하도록 `stop()`을 구현하세요.

## 관련 페이지

- [BidiAgent](agent.md) (공유 태그 1개)
- [양방향 스트리밍](../bidi.md) (공유 태그 1개)
- [양방향 스트리밍 모델](models.md) (공유 태그 1개)
- [Google Gemini Live](models/google.md) (공유 태그 1개)
- [입력 콘텐츠](content.md) (공유 태그 1개)
- [인터럽트](interrupts.md) (공유 태그 1개)
- [OpenAI Live](models/openai/live.md) (공유 태그 1개)
- [OpenAI Realtime](models/openai/realtime.md) (공유 태그 1개)
- [스트림 이벤트](events.md) (공유 태그 1개)
- [도구](tools.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/bidi/agent/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/agent.py)
- [harness-sdk/strands-py/src/strands/bidi/types/io.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/types/io.py)
- [harness-sdk/strands-py/src/strands/bidi/io/audio.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/io/audio.py)
- [harness-sdk/strands-py/src/strands/bidi/io/configs.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/io/configs.py)
- [harness-sdk/strands-py/src/strands/bidi/io/console/_io.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/io/console/_io.py)
- [harness-sdk/strands-py/src/strands/bidi/_audio/processor.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/_audio/processor.py)
