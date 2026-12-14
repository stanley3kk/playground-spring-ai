> 원문: https://strandsagents.com/docs/user-guide/sdk/bidi/models/openai/live/

# OpenAI Live

[OpenAI GPT-Live](https://developers.openai.com/api/docs/guides/live)는 에이전트에 끊김 없는 음성 대화를 제공합니다. Live 모델이 듣고 말하는 동안, 별도의 Responses 모델이 추론을 처리하고 `BidiAgent`가 실행할 도구(tool)를 선택합니다.

아래의 Live 구성을 사용해 [퀵스타트](../../quickstart.md)를 따라 음성 에이전트를 만들어 보세요.

## 설치

별도의 가상 환경에 OpenAI Live extra를 설치합니다.

```bash
pip install "strands-agents[bidi-openai-live]"
```

로컬 오디오 의존성과 장치 설정은 [오디오 I/O](../../io.md#audio-io)를 참고하세요.

## 자격 증명

선택한 Live 및 Responses 모델에 접근할 수 있는 [OpenAI API 키](https://platform.openai.com/settings/organization/api-keys)를 만든 뒤 환경 변수로 설정합니다.

```bash
export OPENAI_API_KEY="your-api-key"
```

`OpenAILiveModel`은 `OPENAI_API_KEY`를 자동으로 읽습니다. OpenAI 클라이언트 옵션은 `client_args`를 통해 전달합니다(예: `client_args={"api_key": "your-api-key"}`).

## 구성

음성에는 Live 모델을, 추론과 도구 사용에는 Responses 모델을 구성한 다음 프로바이더를 `BidiAgent`에 전달합니다.

```python
from strands.bidi.agent import BidiAgent
from strands.bidi.models import OpenAILiveModel

model = OpenAILiveModel(
    model_id="gpt-live-1",
    delegation_config={"type": "responses", "model_id": "gpt-6-luna"},
    voice="marin",
    audio_config={"sample_rate": 24000},
)
agent = BidiAgent(model=model)
```

두 모델 ID는 모두 필수입니다. 최상위 `model_id`는 음성 모델을 선택하고, `delegation_config["model_id"]`는 Responses 모델을 선택합니다. Responses 위임(delegation)만 지원됩니다.

OpenAI [음성(voice)](https://developers.openai.com/api/docs/guides/live-conversations#voice-options)을 선택하거나, `voice`를 생략하여 API 기본값을 사용할 수 있습니다. 입력과 출력은 24 kHz 모노 PCM16을 사용하며, 16 kHz를 사용하려면 `audio_config={"sample_rate": 16000}`으로 설정합니다. 사용자 지정 입력은 무음을 포함해 끊김 없이 계속 스트리밍해야 합니다.

모든 생성자 옵션은 [`OpenAILiveModel` API 레퍼런스](https://strandsagents.com/docs/api/python/strands.bidi.models#strands.bidi.models.OpenAILiveModel.__init__)를 참고하세요.

### 위임 설정

백엔드 추론과 출력은 `delegation_config`로 구성합니다.

```python
from strands.bidi.models import OpenAILiveModel

model = OpenAILiveModel(
    model_id="gpt-live-1",
    delegation_config={
        "type": "responses",
        "model_id": "gpt-6-luna",
        "max_output_tokens": 512,
        "reasoning": {"effort": "low"},
    },
)
```

`delegation_config["system_prompt"]`를 설정하면 백엔드 추론과 도구 사용에 에이전트의 시스템 프롬프트 대신 이 값이 사용됩니다. 설정하지 않으면 두 모델 모두 에이전트의 프롬프트를 사용합니다. 도구는 `BidiAgent`에 등록하세요.

텍스트 설정, 서비스 티어 등 기타 옵션은 [`OpenAILiveResponsesDelegationConfig`](https://strandsagents.com/docs/api/python/strands.bidi.models#strands.bidi.models.OpenAILiveResponsesDelegationConfig)와 OpenAI의 [Responses 위임 가이드](https://developers.openai.com/api/docs/guides/live-delegation)를 참고하세요.

## 연결 재시작

프로바이더는 OpenAI에 세션을 저장하고, 재시작 시 대화와 구성을 유지한 채 세션을 [포크(fork)](https://developers.openai.com/api/docs/guides/live-conversations#store-and-fork-a-session)합니다. 포크하려면 프로젝트 저장소가 활성화되어 있어야 하고 녹음이 완료(finalized)되어 있어야 하며, Zero Data Retention에서는 사용할 수 없습니다.

자동 재시작은 비활성화되어 있음

Live는 완료된 발화 턴(spoken turn)을 식별할 수 없으므로 자동 재시작은 기본적으로 비활성화되어 있습니다. 재시작 시 음성이 끊길 수 있음을 감수하고 활성화하려면 `connection={"auto_restart": True}`로 설정하세요. 스케줄링 옵션은 [연결 재시작](../../agent.md#connection-restarts)을 참고하세요.

## 호환성

[Strands 이벤트](../../events.md#event-ordering)를 처리할 때는 다음 차이점을 고려해야 합니다.

응답 중지(response stop)는 발화 완료를 의미하지 않음

Live에는 각 음성 응답의 끝을 표시하는 이벤트가 없습니다. 프로바이더는 새로운 백엔드 텍스트 스트림이나 도구 사용 그룹이 시작될 때 Strands 응답 경계를 만듭니다. 이런 전환이 없으면 세션이 닫힐 때까지 오디오 및 응답 스트림이 열린 상태로 남아 있을 수 있습니다.

`BidiResponseStopEvent`는 발화가 끝났음을 나타내지 않습니다. 재생 상태는 오디오 플레이어에서 추적하고, 첫 번째 응답 중지에서 대화를 종료하지 마세요.

-   **트랜스크립트:** API가 보내는 각 조각(fragment)은 문장의 일부만 담고 있더라도 완료된 트랜스크립트 블록이자 [히스토리 메시지](../../events.md#messages)가 됩니다. 백엔드 텍스트와 음성 트랜스크립트가 모두 히스토리에 들어갑니다.
-   **바지인(Barge-in):** 프로바이더는 `BidiBargeInEvent`를 발생시키지 않습니다. 사용자가 말할 때 Strands가 버퍼링된 오디오를 자동으로 지우거나 도구를 취소할 수 없습니다.
-   **사용량:** 토큰 사용량은 Responses 모델에 대해서만 집계됩니다. Live는 음성 길이를 초 단위로 보고하며, 이는 Strands 토큰 메트릭에 포함되지 않습니다. OpenAI의 [사용량 안내](https://developers.openai.com/api/docs/guides/live-conversations#usage-and-graceful-close)를 참고하세요.

## 관련 페이지

- [BidiAgent](../../agent.md) (공유 태그 1개)
- [양방향 스트리밍](../../../bidi.md) (공유 태그 1개)
- [양방향 스트리밍 모델](../../models.md) (공유 태그 1개)
- [Google Gemini Live](../google.md) (공유 태그 1개)
- [I/O 스트림](../../io.md) (공유 태그 1개)
- [입력 콘텐츠](../../content.md) (공유 태그 1개)
- [인터럽트](../../interrupts.md) (공유 태그 1개)
- [OpenAI Realtime](realtime.md) (공유 태그 1개)
- [스트림 이벤트](../../events.md) (공유 태그 1개)
- [도구](../../tools.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/bidi/models/openai/live.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/models/openai/live.py)
- [harness-sdk/strands-py/src/strands/bidi/models/openai/configs.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/models/openai/configs.py)
