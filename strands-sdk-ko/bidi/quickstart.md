> 원문: https://strandsagents.com/docs/user-guide/sdk/bidi/quickstart/

# 양방향 스트리밍 퀵스타트

이 가이드에서는 마이크로 듣고, 스피커로 말하며, 대화 중에 도구(tool)를 호출하는 음성 에이전트를 만듭니다. 에이전트에게 시간을 물어보고, 에이전트의 답변 도중에 끼어들어 말해 보고, 작별 인사로 대화를 끝내 봅니다.

예제는 Amazon Nova Sonic을 사용하며 Python 3.12 이상이 필요합니다. 마이크와 스피커(또는 헤드폰)도 필요합니다.

## SDK 설치

마이크와 스피커 접근은 PyAudio를 통하며, 이를 위해 PortAudio 시스템 라이브러리가 필요합니다.
**▶ macOS**
```bash
brew install portaudio
```
**▶ Linux (Debian/Ubuntu)**
```bash
sudo apt-get install portaudio19-dev
```
**▶ Windows**
PyAudio의 Windows 휠(wheel)에는 PortAudio가 포함되어 있으므로 별도로 설치할 것이 없습니다.
그다음 Nova Sonic, 로컬 오디오, 에코 제거(echo cancellation)를 지원하도록 SDK를 설치합니다.

```bash
pip install "strands-agents[bidi,bidi-io,bidi-pyaudio,bidi-aec]"
```

## 자격 증명 구성

Nova Sonic을 호출할 권한이 있는 [AWS 자격 증명](models/bedrock.md#credentials)을 설정한 다음 리전을 지정합니다.

```bash
export AWS_DEFAULT_REGION=us-east-1
```

## 에이전트 실행

다음 코드를 `voice_agent.py`로 저장합니다. 에이전트에는 두 가지 도구가 주어집니다. `get_current_time`은 컴퓨터의 시계를 읽고, `end_conversation`은 대화를 마칠 때 에이전트가 통화를 끊을 수 있게 합니다.

```python
import asyncio
from datetime import datetime

from strands import ToolContext, tool
from strands.bidi import BidiAgent
from strands.bidi.io import AudioIO
from strands.bidi.models import BedrockNovaSonicModel

@tool
def get_current_time() -> str:
    """Get the current date and time in the computer's local time zone."""
    return datetime.now().astimezone().isoformat(timespec="seconds")

@tool(context=True)
def end_conversation(tool_context: ToolContext[BidiAgent]) -> str:
    """End the conversation when the user says goodbye or asks to stop."""
    tool_context.agent.cancel()
    return "Ending the conversation."

async def main() -> None:
    agent = BidiAgent(
        model=BedrockNovaSonicModel(model_id="amazon.nova-2-5-sonic"),
        tools=[get_current_time, end_conversation],
        system_prompt="You are a friendly voice assistant. Keep replies short.",
    )
    # One AudioIO drives both the microphone and the speakers
    audio_io = AudioIO(audio_processor=True)
    await agent.run(inputs=[audio_io.input()], outputs=[audio_io.output()])

asyncio.run(main())
```

실행합니다.

```bash
python voice_agent.py
```

터미널에 `Speak…` 프롬프트가 표시됩니다. `AudioIO`는 마이크 입력을 에이전트로 스트리밍하고, 에이전트의 답변을 재생하며, 트랜스크립트와 도구 호출을 발생하는 즉시 출력합니다.

## 대화 해 보기

### 시간 물어보기

**"What time is it?"**라고 말해 보세요. 에이전트가 `get_current_time`을 호출하고 결과를 읽어 줄 수 있습니다. 터미널에 도구 호출이 표시되는 것도 볼 수 있습니다.

### 에이전트 말에 끼어들기

**"Tell me three things to do in Lisbon."**이라고 말합니다. 에이전트가 답하는 도중에 **"Actually, make that Paris."**라고 말해 보세요.

에이전트는 말하던 도중에 멈추고 파리로 전환해야 합니다. 이를 바지인(barge-in)이라고 합니다. 모델이 답변 위에 겹쳐 말하는 사용자의 목소리를 듣고 멈추며, `AudioIO`는 스피커 대기열에 남아 있는 오디오를 버려서 재생이 즉시 멈추게 합니다. 바지인이 발생했을 때 반응하는 방법은 [바지인](events.md#barge-in-1)을 참고하세요.

### 음성으로 대화 종료하기

**"Goodbye."**라고 말합니다. 에이전트가 `end_conversation`을 호출하고 연결을 닫으며 `run()`이 반환됩니다. 언제든 `Ctrl+C`를 눌러도 됩니다. 이때 Python이 `KeyboardInterrupt` 트레이스백을 출력하지만 정상 동작입니다.

## 열린 스피커의 에코 제거

헤드폰을 쓰지 않으면 마이크가 스피커에서 나오는 에이전트의 목소리를 함께 받아들이고, 모델은 이를 사용자가 끼어들어 말하는 것으로 인식합니다. 그러면 에이전트가 매번 답변을 몇 단어 말하다가 스스로 끊어 버립니다.

`audio_processor=True`가 이를 방지합니다. `AudioIO`는 모델이 듣기 전에 마이크 신호에서 자신이 재생한 오디오를 빼고, 노이즈 억제와 자동 이득 제어(AGC)도 적용합니다. 이 설정을 바꾸려면 [오디오 처리](io.md#audio-processing)를 참고하세요.

## 다른 프로바이더 사용

프로바이더의 extra를 설치하고 API 키를 설정합니다. 그런 다음 `voice_agent.py`에서 `BedrockNovaSonicModel` import를 해당 프로바이더의 import로 바꾸고, 새 모델을 `model=`로 `BidiAgent`에 전달합니다.
**▶ Google**
```bash
pip install "strands-agents[bidi-io,bidi-pyaudio,bidi-aec,bidi-google]"
export GOOGLE_API_KEY=your_api_key
```

```python
from strands.bidi.models import GoogleGeminiLiveModel

model = GoogleGeminiLiveModel(model_id="gemini-3.8-live")
```
**▶ OpenAI**
```bash
pip install "strands-agents[bidi-io,bidi-pyaudio,bidi-aec,bidi-openai]"
export OPENAI_API_KEY=your_api_key
```

```python
from strands.bidi.models import OpenAIRealtimeModel

# OpenAI transcribes your speech with a separate model; pass None to skip it
model = OpenAIRealtimeModel(
    model_id="gpt-realtime-2.1",
    transcription_model_id="gpt-transcribe",
)
```
## 다음 단계

-   [BidiAgent](agent.md): 에이전트를 구성하고 수명 주기(lifecycle)를 제어합니다.
-   [I/O 스트림](io.md): `AudioIO`를 조정하거나, `ConsoleIO`로 에이전트에 텍스트를 입력하거나, 브라우저를 연결합니다.
-   [스트림 이벤트](events.md): 트랜스크립트, 도구 결과, 바지인을 직접 처리합니다.

## 관련 페이지

- [에이전트 기반 선택하기](https://strandsagents.com/docs/user-guide/migrate/choosing-an-agent-foundation/) (공유 태그 1개)
- [시작하기](../quickstart/overview.md) (공유 태그 1개)
- [Python 퀵스타트](../quickstart/python.md) (공유 태그 1개)
- [Strands Box 퀵스타트](https://strandsagents.com/docs/user-guide/box/quickstart/) (공유 태그 1개)
- [Strands 평가 퀵스타트](https://strandsagents.com/docs/user-guide/evals-sdk/quickstart/) (공유 태그 1개)
- [Strands Shell 퀵스타트](https://strandsagents.com/docs/user-guide/shell/quickstart/) (공유 태그 1개)
- [TypeScript 퀵스타트](https://strandsagents.com/docs/user-guide/sdk/quickstart/typescript/) (공유 태그 1개)
- [AI 코딩 에이전트와 함께 Strands 사용하기](https://strandsagents.com/docs/user-guide/build-with-ai/) (공유 태그 1개)
- [BidiAgent](agent.md) (공유 태그 1개)
- [양방향 스트리밍](../bidi.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/bidi/agent/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/agent.py)
- [harness-sdk/strands-py/src/strands/bidi/io/audio.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/io/audio.py)
- [harness-sdk/strands-py/src/strands/bidi/models/bedrock.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/models/bedrock.py)
- [harness-sdk/strands-py/src/strands/tools/decorator.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/tools/decorator.py)
