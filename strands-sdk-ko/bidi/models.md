> 원문: https://strandsagents.com/docs/user-guide/sdk/bidi/models/

# 양방향 스트리밍 모델

`BidiAgent`는 실시간(realtime) 모델과 통신합니다. 실시간 모델은 Nova Sonic, Gemini Live, OpenAI 같은 호스팅형 음성 대 음성(speech-to-speech) 서비스로, 대화 전체 동안 하나의 연결을 열어 두고 응답하는 중에도 계속 입력을 듣습니다. 코드에서는 모델 프로바이더(model provider) 클래스가 이 서비스를 대신합니다. 프로바이더 클래스는 연결을 열고 서비스의 스트리밍 프로토콜을 Strands 이벤트로 변환하므로, 도구(tool), 훅(hook), I/O 스트림, 이벤트 처리가 공통 인터페이스를 공유합니다. 지원하는 이벤트는 프로바이더마다 다릅니다.

실시간 모델은 표준 `Agent`가 사용하는 모델과는 별개의 계열이며, 각 프로바이더 클래스는 `BidiAgent`에서만 동작합니다.

## 지원 프로바이더

| 프로바이더 | 모델 클래스 | 입력 | 연결 제한 |
| --- | --- | --- | --- |
| [Amazon Nova Sonic](models/bedrock.md) | `BedrockNovaSonicModel` | [오디오, 텍스트](https://docs.aws.amazon.com/nova/latest/nova2-userguide/using-conversational-speech.html) | [8분](https://docs.aws.amazon.com/nova/latest/nova2-userguide/using-conversational-speech.html) |
| [Google Gemini Live](models/google.md) | `GoogleGeminiLiveModel` | [오디오, 텍스트, 이미지](https://ai.google.dev/gemini-api/docs/live) | [약 10분](https://ai.google.dev/gemini-api/docs/live-session) |
| [OpenAI Realtime](models/openai/realtime.md) | `OpenAIRealtimeModel` | [오디오, 텍스트, 이미지](https://developers.openai.com/api/docs/guides/realtime-conversations) | [60분](https://developers.openai.com/api/docs/guides/realtime-conversations) |
| [OpenAI Live](models/openai/live.md) | `OpenAILiveModel` | 오디오, 텍스트, 이미지 | [참고 사항 확인](models/openai/live.md#connection-restarts) |

각 프로바이더 페이지에서 자격 증명, 클라이언트 옵션, 해당 모델에 특화된 동작을 다룹니다.

## 구성

모든 프로바이더는 동일한 핵심 옵션을 받으므로, 프로바이더를 바꿔도 구성의 형태가 유지됩니다.

| 옵션 | 용도 |
| --- | --- |
| `model_id` | 프로바이더의 모델 식별자입니다. 필수입니다. |
| `voice` | 모델이 말할 때 사용하는 음성입니다. 음성 이름은 프로바이더마다 다릅니다. |
| `params` | temperature나 턴 감지(turn detection) 같은 프로바이더 고유의 세션 설정입니다. |
| `connection` | 연결 재시작 타이밍입니다. [연결 제한](#connection-limits)을 참고하세요. |

지원되는 경우 `params`는 설정을 프로바이더 자체 API로 그대로 전달합니다. 필드 이름과 대소문자는 해당 프로바이더의 문서를 따르며, 각 프로바이더 페이지에 링크가 있습니다.

```python
from strands.bidi.models import BedrockNovaSonicModel

model = BedrockNovaSonicModel(
    model_id="amazon.nova-2-5-sonic",
    voice="tiffany",
    params={"inferenceConfiguration": {"temperature": 0.7}},
)
```

나중에 구성을 변경하려면 `update_config()`를 호출합니다. 새 값은 이미 진행 중인 연결이 아니라 다음에 연결이 열릴 때 적용됩니다.

## 오디오

모델의 오디오 구성을 사용해 캡처와 재생을 설정합니다. 내장 프로바이더는 [`AudioCapable`](https://strandsagents.com/docs/api/python/strands.bidi.models#strands.bidi.models.AudioCapable)을 구현하며, 이는 `get_audio_config()`를 제공합니다. 이 메서드는 각 스트림의 샘플링 레이트, 채널 수, 인코딩을 담은 `input`과 `output` 설정을 따로 반환합니다.

[`AudioIO`](io.md#audio-io)는 이 설정을 자동으로 읽습니다. 커스텀 [I/O 스트림](io.md#custom-io)도 이 설정을 읽어 오디오 캡처와 재생을 구성할 수 있습니다. 내장 프로바이더는 모노 PCM을 사용하며, 샘플링 레이트와 구성 옵션은 프로바이더마다 다릅니다. 지원되는 설정은 각 프로바이더 페이지를 참고하세요.

## 연결 제한

실시간 서비스는 하나의 연결이 열려 있을 수 있는 시간을 제한합니다([지원 프로바이더](#supported-providers) 참고). 자동 재시작을 활성화하면 에이전트는 구성된 일정에 따라, 가능하면 턴과 턴 사이의 구간에서 연결을 재시작하고 새 연결에서 대화를 이어 갑니다. 프로바이더는 재시작 중에도 컨텍스트를 유지합니다. 예를 들면 다음과 같습니다.

-   **히스토리 재생(History replay)**: Nova Sonic과 OpenAI Realtime은 새 연결을 열고 대화 히스토리를 전달받습니다.
-   **세션 재개(Session resumption)**: Gemini Live는 [세션 재개](models/google.md#connection-restarts)를 통해 동일한 서버 측 세션에 다시 연결하며, 재개할 수 없으면 히스토리 재생으로 대체합니다.

각 프로바이더는 고유한 기본 재시작 타이밍을 가지며, `connection` 옵션으로 이를 재정의하거나 자동 재시작을 끌 수 있습니다. 재시작 순서와 이때 발생하는 이벤트는 [연결 재시작](agent.md#connection-restarts)을 참고하세요.

## 커스텀 프로바이더

Strands가 아직 지원하지 않는 실시간 모델에 연결하려면 `BidiModel`을 상속합니다. 프로바이더는 연결을 열고 닫고, 사용자 입력과 도구 결과를 전송하며, 모델이 응답하는 동안 [이벤트 순서](events.md#event-ordering)에 설명된 순서대로 Strands 이벤트를 생성(yield)합니다. 규약은 [`BidiModel` API 레퍼런스](https://strandsagents.com/docs/api/python/strands.bidi.models#strands.bidi.models.BidiModel)를, 동작하는 예시는 `strands/bidi/models/`의 내장 프로바이더를 참고하세요.

## 관련 페이지

- [BidiAgent](agent.md) (공유 태그 1개)
- [양방향 스트리밍](../bidi.md) (공유 태그 1개)
- [Google Gemini Live](models/google.md) (공유 태그 1개)
- [I/O 스트림](io.md) (공유 태그 1개)
- [입력 콘텐츠](content.md) (공유 태그 1개)
- [인터럽트](interrupts.md) (공유 태그 1개)
- [OpenAI Live](models/openai/live.md) (공유 태그 1개)
- [OpenAI Realtime](models/openai/realtime.md) (공유 태그 1개)
- [스트림 이벤트](events.md) (공유 태그 1개)
- [도구](tools.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/bidi/models/model.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/models/model.py)
- [harness-sdk/strands-py/src/strands/bidi/models/configs.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/models/configs.py)
