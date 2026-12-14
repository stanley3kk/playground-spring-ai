> 원문: https://strandsagents.com/docs/user-guide/sdk/bidi/models/openai/realtime/

# OpenAI Realtime

[OpenAI Realtime](https://developers.openai.com/api/docs/guides/realtime)은 음성과 함께 텍스트와 이미지도 지원하여 에이전트에 응답성 좋은 음성 대화를 제공합니다. 사용자는 컨텍스트를 공유하고, 응답에 끼어들고, 도구(tool)를 통해 에이전트에 작업을 요청할 수 있습니다.

[퀵스타트](../../quickstart.md)를 따라 듣고, 말하고, 도구를 호출하는 음성 에이전트를 만들어 보세요.

## 설치

OpenAI Realtime extra를 설치합니다.

```bash
pip install "strands-agents[bidi-openai]"
```

로컬 오디오 의존성과 장치 설정은 [오디오 I/O](../../io.md#audio-io)를 참고하세요.

## 자격 증명

[OpenAI API 키](https://platform.openai.com/settings/organization/api-keys)를 만들어 환경 변수로 설정합니다.

```bash
export OPENAI_API_KEY="your-api-key"
```

`OpenAIRealtimeModel`은 `OPENAI_API_KEY`를 자동으로 읽습니다. `api_key`를 통해 키를 직접 전달할 수도 있습니다. 조직 및 프로젝트 옵션은 [생성자 레퍼런스](https://strandsagents.com/docs/api/python/strands.bidi.models#strands.bidi.models.OpenAIRealtimeModel.__init__)를 참고하세요.

## 구성

Realtime 모델, 사용자 음성 전사(transcription), 출력 음성(voice)을 구성한 다음 모델을 `BidiAgent`에 전달합니다.

```python
from strands.bidi.agent import BidiAgent
from strands.bidi.models import OpenAIRealtimeModel

model = OpenAIRealtimeModel(
    model_id="gpt-realtime-2.1",
    transcription_model_id="gpt-transcribe",
    voice="coral",
)
agent = BidiAgent(model=model)
```

`transcription_model_id` 인자는 필수입니다. 사용자 음성 트랜스크립트에 사용할 [전사 모델](https://developers.openai.com/api/docs/models/gpt-transcribe)을 선택하거나, 전사를 끄려면 `None`을 전달하세요. Realtime 모델은 이 전사와 별개로 오디오를 직접 처리합니다.

OpenAI의 [음성 옵션](https://developers.openai.com/api/docs/guides/realtime-conversations#voice-options)에서 음성을 선택하세요. 이 어댑터는 오디오 입력과 출력 모두 24 kHz 모노 PCM을 요구합니다.

모든 생성자 옵션은 [`OpenAIRealtimeModel` API 레퍼런스](https://strandsagents.com/docs/api/python/strands.bidi.models#strands.bidi.models.OpenAIRealtimeModel.__init__)를 참고하세요.

### 세션 설정

대화를 맞춤 설정하려면 OpenAI의 [세션 설정](https://developers.openai.com/api/reference/resources/realtime/client-events)을 `params`로 전달합니다. 이 어댑터는 기본적으로 [서버 음성 활동 감지(server voice activity detection)](https://developers.openai.com/api/docs/guides/realtime-vad#server-vad)를 사용합니다. 다음 예제는 발화 종료를 감지하기 전에 800밀리초의 무음을 허용합니다.

```python
from strands.bidi.models import OpenAIRealtimeModel

model = OpenAIRealtimeModel(
    model_id="gpt-realtime-2.1",
    transcription_model_id="gpt-transcribe",
    params={"audio": {"input": {"turn_detection": {"silence_duration_ms": 800}}}},
)
```

`params` 안에서는 OpenAI의 필드 이름을 사용하세요. 중첩된 설정은 기본값과 병합되며, `params`는 `voice` 같은 직접 옵션보다 우선합니다. 턴 감지(turn detection), 자동 응답, 인터럽트(interruption)는 어댑터가 요구하므로 활성화된 상태로 유지하세요.

## 텍스트 출력

모델은 기본적으로 음성과 그 트랜스크립트를 생성합니다. 오디오 없이 텍스트만 생성하려면 `params`로 `output_modalities`를 설정합니다.

```python
from strands.bidi.models import OpenAIRealtimeModel

model = OpenAIRealtimeModel(
    model_id="gpt-realtime-2.1",
    transcription_model_id=None,
    params={"output_modalities": ["text"]},
)
```

이 구성을 사용하는 전체 터미널 대화 예제는 [콘솔 I/O](../../io.md#console-io)를 참고하세요.

## 연결 재시작

OpenAI는 Realtime 세션을 [60분](https://developers.openai.com/api/docs/guides/realtime-conversations)으로 제한합니다. 어댑터는 이 제한에 앞서 재연결할 시간을 확보하기 위해 50분 타임아웃을 사용합니다. 기본적으로 `BidiAgent`는 이 타임아웃보다 앞선 45분 후에 재시작을 예약합니다. 재시작할 때마다 새 세션을 열고, 텍스트, 완료된 트랜스크립트, 도구 호출과 결과를 포함한 대화 기록을 다시 전달합니다.

일정을 맞춤 설정하려면 `connection.restart_after_s`를 설정하세요. `timeout_s` 옵션은 어댑터의 타임아웃을 제어하며, 기본값은 최댓값인 3000초(50분)입니다. 전환할 시간을 확보하도록 예약된 재시작은 이 타임아웃보다 일찍 실행되게 유지하세요. 타이밍과 이벤트는 [연결 재시작](../../agent.md#connection-restarts)을 참고하세요.

## 관련 페이지

- [BidiAgent](../../agent.md) (공유 태그 1개)
- [양방향 스트리밍](../../../bidi.md) (공유 태그 1개)
- [양방향 스트리밍 모델](../../models.md) (공유 태그 1개)
- [Google Gemini Live](../google.md) (공유 태그 1개)
- [I/O 스트림](../../io.md) (공유 태그 1개)
- [입력 콘텐츠](../../content.md) (공유 태그 1개)
- [인터럽트](../../interrupts.md) (공유 태그 1개)
- [OpenAI Live](live.md) (공유 태그 1개)
- [스트림 이벤트](../../events.md) (공유 태그 1개)
- [도구](../../tools.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/bidi/models/openai/realtime.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/models/openai/realtime.py)
- [harness-sdk/strands-py/src/strands/bidi/models/configs.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/models/configs.py)
