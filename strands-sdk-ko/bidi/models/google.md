> 원문: https://strandsagents.com/docs/user-guide/sdk/bidi/models/google/

# Google Gemini Live

[Google Gemini Live](https://ai.google.dev/gemini-api/docs/live)는 음성과 함께 텍스트와 이미지를 지원하는 다국어 음성 대화를 에이전트에 제공합니다. 사용자는 컨텍스트를 공유하고, 응답 도중에 끼어들 수 있으며, 도구(tool)를 통해 에이전트에게 작업을 요청할 수 있습니다.

[빠른 시작](../quickstart.md)을 따라 듣고, 말하고, 도구를 호출하는 음성 에이전트를 만들어 보세요.

## 설치

Google Gemini Live extra를 설치합니다.

```bash
pip install "strands-agents[bidi-google]"
```

로컬 오디오 의존성과 장치 설정은 [오디오 I/O](../io.md#audio-io)를 참고하세요.

## 자격 증명(Credentials)

[Google AI Studio](https://aistudio.google.com/app/apikey)에서 API 키를 만들고 환경 변수로 설정합니다.

```bash
export GOOGLE_API_KEY="your-api-key"
```

`GoogleGeminiLiveModel`은 `GOOGLE_API_KEY`를 자동으로 읽습니다. `client_args={"api_key": "your-api-key"}`로 키를 직접 전달할 수도 있습니다. 다른 클라이언트 옵션은 [Google GenAI 클라이언트 레퍼런스](https://googleapis.github.io/python-genai/genai.html#genai.client.Client)를 참고하세요.

## 설정

Gemini Live 모델, 출력 음성, 입력 오디오를 설정한 다음 모델을 `BidiAgent`에 전달합니다.

```python
from strands.bidi.agent import BidiAgent
from strands.bidi.models import GoogleGeminiLiveModel

model = GoogleGeminiLiveModel(
    model_id="gemini-3.8-live",
    voice="Kore",
    audio={"input": {"sample_rate": 48000}},
)
agent = BidiAgent(model=model)
```

Google의 [음성 옵션](https://ai.google.dev/gemini-api/docs/live-guide#change-voice-and-language)에서 음성을 선택하세요. 오디오는 모노 PCM을 사용하며, 입력은 기본값이 16 kHz이고 출력은 24 kHz로 고정입니다. 입력 소스에 맞게 `audio.input.sample_rate`를 설정하세요. Gemini는 필요에 따라 입력 오디오를 리샘플링합니다. 어댑터는 사용자 음성과 모델 응답 모두에 대해 트랜스크립트를 활성화합니다.

모든 생성자 옵션은 [`GoogleGeminiLiveModel` API 레퍼런스](https://strandsagents.com/docs/api/python/strands.bidi.models#strands.bidi.models.GoogleGeminiLiveModel.__init__)를 참고하세요.

### 세션 설정

대화를 사용자 정의하려면 Google의 [`LiveConnectConfig` 설정](https://googleapis.github.io/python-genai/genai.html#genai.types.LiveConnectConfig)을 `params`로 전달합니다. Gemini는 기본적으로 [자동 음성 활동 감지](https://ai.google.dev/gemini-api/docs/live-guide#configure-automatic-vad)를 사용합니다. 다음 예제는 발화 종료를 감지하기 전에 800밀리초의 무음을 허용합니다.

```python
from strands.bidi.models import GoogleGeminiLiveModel

model = GoogleGeminiLiveModel(
    model_id="gemini-3.8-live",
    params={
        "realtime_input_config": {
            "automatic_activity_detection": {"silence_duration_ms": 800},
        },
    },
)
```

`params` 안에서는 Google GenAI SDK의 snake\_case 필드 이름을 사용합니다. 중첩된 설정은 기본값과 병합되며, `params`는 `voice` 같은 직접 옵션보다 우선합니다.

## 연결 재시작

Gemini는 연결당 [약 10분](https://ai.google.dev/gemini-api/docs/live-session#maximum-session-duration)으로 제한합니다. 기본적으로 `BidiAgent`는 9분 후에 재시작을 예약합니다. 어댑터는 [세션 재개(session resumption)](https://ai.google.dev/gemini-api/docs/live-session#session-resumption)를 사용해 서버 측의 동일한 대화에 다시 연결합니다. 세션 재개를 사용할 수 없거나 실패하면 새 세션을 열고, 완료된 트랜스크립트를 포함해 대화 기록의 텍스트를 다시 전달합니다.

어댑터는 기본적으로 [컨텍스트 윈도우 압축](https://ai.google.dev/gemini-api/docs/live-session#context-window-compression)도 활성화하므로, 대화 기록이 늘어나도 세션을 계속 이어갈 수 있습니다. 재시작 일정을 사용자 정의하려면 `connection.restart_after_s`를 설정하세요. 타이밍과 이벤트는 [연결 재시작](../agent.md#connection-restarts)을 참고하세요.

## 관련 페이지

- [BidiAgent](../agent.md) (공유 태그 1개)
- [양방향 스트리밍](../../bidi.md) (공유 태그 1개)
- [양방향 스트리밍 모델](../models.md) (공유 태그 1개)
- [I/O 스트림](../io.md) (공유 태그 1개)
- [입력 콘텐츠](../content.md) (공유 태그 1개)
- [인터럽트](../interrupts.md) (공유 태그 1개)
- [OpenAI Live](openai/live.md) (공유 태그 1개)
- [OpenAI Realtime](openai/realtime.md) (공유 태그 1개)
- [스트림 이벤트](../events.md) (공유 태그 1개)
- [도구](../tools.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/bidi/models/google.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/models/google.py)
- [harness-sdk/strands-py/src/strands/bidi/models/configs.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/models/configs.py)
