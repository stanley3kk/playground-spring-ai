> 원문: https://strandsagents.com/docs/user-guide/sdk/bidi/events/

# 이벤트 (Events)

스트림 이벤트를 사용하면 대화가 진행되는 동안 그에 맞춰 반응할 수 있습니다. `BidiAgent`는 새로운 콘텐츠를 전달하거나 상태 변화를 알리는 이벤트를 내보냅니다. 이벤트는 오디오 청크를 전달하거나, 트랜스크립트에 텍스트를 추가하거나, 응답의 시작 또는 끝을 표시하거나, 도구(tool) 결과를 보고할 수 있습니다.

애플리케이션은 이 이벤트를 소비하여 오디오를 재생하고, 텍스트를 표시하고, 진행 중인 작업을 추적합니다. 하나의 응답이 많은 이벤트를 만들 수 있으며, 사용자 트랜스크립트와 백그라운드 도구 결과는 독립적으로 도착할 수 있습니다. 이 모든 이벤트는 동일한 이벤트 스트림을 통해 흐릅니다.

## 이벤트 소비하기

에이전트를 시작한 후 `agent.receive()`로 이벤트를 읽습니다. 이벤트를 출력 스트림으로 전달하려면 에이전트 라이프사이클을 관리하고 각 이벤트를 설정된 모든 출력 스트림에 보내 주는 [`agent.run()`](io.md)을 사용하십시오.

타입이 지정된 속성에 접근하려면 `isinstance()`를 사용하고, 아니면 `type` 문자열을 확인하여 딕셔너리 필드를 읽습니다. 아래 예제는 텍스트 프롬프트를 보내고 첫 번째 모델 응답이 끝날 때까지 완성된 트랜스크립트를 출력하는 방식으로 두 방식을 모두 보여 줍니다.
**▶ Typed events**
```python
import asyncio

from strands.bidi.agent import BidiAgent
from strands.bidi.types import (
    BidiResponseStopEvent,
    BidiTranscriptBlockEvent,
)

async def main() -> None:
    async with BidiAgent() as agent:
        await agent.send("Say hello in one sentence.")

        async for event in agent.receive():
            if isinstance(event, BidiTranscriptBlockEvent):
                print(f"{event.role}: {event.transcript}")
            elif isinstance(event, BidiResponseStopEvent):
                break

asyncio.run(main())
```
**▶ Dictionary access**
```python
import asyncio

from strands.bidi.agent import BidiAgent

async def main() -> None:
    async with BidiAgent() as agent:
        await agent.send("Say hello in one sentence.")

        async for event in agent.receive():
            event_type = event.get("type")
            if event_type == "bidi_transcript_block":
                print(f"{event['role']}: {event['transcript']}")
            elif event_type == "bidi_response_stop":
                break

asyncio.run(main())
```
## 이벤트 계열

모델 어댑터는 연결 시작, 응답 경계, 콘텐츠 스트림, 바지인(barge-in) 신호, 도구 요청, 사용량 보고를 내보냅니다. 에이전트는 완성된 블록, 도구 결과, 재시작 알림, 연결 종료를 추가합니다.

어떤 이벤트가 나타나는지는 프로바이더 지원 여부와 설정에 따라 달라집니다. 전체 클래스 정의와 필드는 [이벤트 API 레퍼런스](https://strandsagents.com/docs/api/python/strands.bidi.types)를 참고하십시오.

### 연결

연결 이벤트를 사용하여 모델이 준비된 시점, 재시작이 다가오는 시점, 에이전트가 종료되는 시점을 추적합니다.

| 이벤트 | 의미 |
| --- | --- |
| [`BidiConnectionStartEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiConnectionStartEvent) | 모델 연결이 준비되었습니다. `connection_id`와 `model`을 포함합니다. |
| [`BidiConnectionWarningEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiConnectionWarningEvent) | 예약된 재시작이 다가오고 있습니다. `time_left_s`는 남은 시간을 추정한 값입니다. |
| [`BidiConnectionRestartEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiConnectionRestartEvent) | 에이전트가 연결을 교체하고 있습니다. `reason`은 예약된 재시작인지 타임아웃인지 나타냅니다. |
| [`BidiConnectionStopEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiConnectionStopEvent) | 에이전트가 종료되고 있습니다. `connection_id`를 포함합니다. |

### 응답

응답 이벤트를 사용하여 사용자 입력에 대한 모델 응답을 추적합니다. 개념적으로 `Agent`의 단일 호출과 유사합니다. 시작 이벤트와 중지 이벤트는 `response_id`로 짝을 맞추십시오.

| 이벤트 | 의미 |
| --- | --- |
| [`BidiResponseStartEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiResponseStartEvent) | 모델 응답이 시작됩니다. |
| [`BidiResponseStopEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiResponseStopEvent) | 응답의 출력이 끝납니다. 버퍼링된 오디오는 아직 재생 중일 수 있습니다. |

백그라운드 [도구 실행](#tool-execution)은 응답이 중지된 후에도 계속될 수 있으며, 도구 결과가 후속 모델 응답을 트리거할 수 있습니다.

### 오디오

오디오 이벤트를 사용하여 어시스턴트의 음성을 재생합니다. 하나의 오디오 스트림에 속한 이벤트는 같은 `content_id`를 공유합니다.

| 이벤트 | 의미 |
| --- | --- |
| [`BidiAudioStartEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiAudioStartEvent) | 오디오 스트림이 시작됩니다. |
| [`BidiAudioDeltaEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiAudioDeltaEvent) | 다음 오디오 청크가 base64로 인코딩되어 `audio`에 들어 있습니다. |
| [`BidiAudioStopEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiAudioStopEvent) | 오디오 스트림이 끝납니다. |

각 델타에는 오디오 `format`, `sample_rate`, `channels`도 포함됩니다. `BidiAudioStopEvent`가 도착했을 때 버퍼링된 오디오는 아직 재생 중일 수 있습니다. 재생 처리는 [`AudioIO`](io.md#audio-io)를 참고하십시오.

### 트랜스크립트

트랜스크립트 이벤트를 사용하여 사용자 또는 어시스턴트의 음성을 텍스트로 표시합니다. 각 이벤트에는 화자의 `role`(`"user"` 또는 `"assistant"`)과 스트림의 `content_id`가 포함됩니다.

| 이벤트 | 의미 |
| --- | --- |
| [`BidiTranscriptStartEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiTranscriptStartEvent) | 트랜스크립트 스트림이 시작됩니다. |
| [`BidiTranscriptDeltaEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiTranscriptDeltaEvent) | 다음 트랜스크립트 조각이 `delta`에 들어 있습니다. |
| [`BidiTranscriptStopEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiTranscriptStopEvent) | 트랜스크립트 스트림이 끝납니다. |
| [`BidiTranscriptBlockEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiTranscriptBlockEvent) | 완성된 트랜스크립트가 `transcript`에 들어 있습니다. |

### 텍스트

텍스트 이벤트는 어시스턴트가 작성한 출력에 사용합니다. 하나의 텍스트 스트림에 속한 이벤트는 같은 `content_id`를 공유합니다.

| 이벤트 | 의미 |
| --- | --- |
| [`BidiTextStartEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiTextStartEvent) | 텍스트 스트림이 시작됩니다. |
| [`BidiTextDeltaEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiTextDeltaEvent) | 다음 텍스트 조각이 `delta`에 들어 있습니다. |
| [`BidiTextStopEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiTextStopEvent) | 텍스트 스트림이 끝납니다. |
| [`BidiTextBlockEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiTextBlockEvent) | 완성된 텍스트가 `text`에 들어 있습니다. |

### 추론

추론 이벤트는 모델이 노출하는 추론 텍스트나 사고 요약에 사용합니다. 하나의 추론 스트림에 속한 이벤트는 같은 `content_id`를 공유합니다.

| 이벤트 | 의미 |
| --- | --- |
| [`BidiReasoningStartEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiReasoningStartEvent) | 추론 스트림이 시작됩니다. |
| [`BidiReasoningDeltaEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiReasoningDeltaEvent) | 다음 추론 조각이 `delta`에 들어 있습니다. |
| [`BidiReasoningStopEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiReasoningStopEvent) | 추론 스트림이 끝납니다. |
| [`BidiReasoningBlockEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiReasoningBlockEvent) | 완성된 추론이 `text`에 들어 있습니다. |

### 도구

도구 이벤트를 사용하여 요청, 중간 출력, 완료된 결과를 추적합니다.

| 이벤트 | 의미 |
| --- | --- |
| [`BidiToolUseBlocksEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiToolUseBlocksEvent) | 모델이 `tool_uses`에 담긴 도구 호출 그룹을 요청합니다. 각 호출에는 `toolUseId`, `name`, `input`이 포함됩니다. |
| `ToolStreamEvent` | 실행 중인 도구가 중간 출력을 내보냅니다. `tool_stream_event`에는 `tool_use`와 `data`가 들어 있습니다. |
| `ToolResultEvent` | 도구가 끝납니다. `tool_result`에는 `toolUseId`, `status`, 결과 `content`가 들어 있습니다. |
| `ToolResultMessageEvent` | 에이전트가 도구 그룹의 모든 결과를 기록(history)용 `message`에 저장합니다. |

### 바지인 (Barge-in)

[`BidiBargeInEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiBargeInEvent)는 오디오, 텍스트, 기타 콘텐츠를 포함한 모델 출력의 중단을 알립니다. `type` 외에 다른 필드는 없습니다. 중단된 출력에 대응하는 방법은 [바지인](#barge-in-1)을 참고하십시오.

### 사용량

[`BidiUsageEvent`](https://strandsagents.com/docs/api/python/strands.bidi.types#strands.bidi.types.BidiUsageEvent)를 사용하여 대화 중 토큰 사용량을 추적합니다. 각 이벤트는 추가로 사용된 `input_tokens`, `output_tokens`, `total_tokens`를 보고하므로, 이 값을 합산하면 대화 전체 사용량을 추적할 수 있습니다.

선택 필드인 `input_token_details`와 `output_token_details`는 프로바이더에 따라 모달리티, 캐시, 추론별 세부 내역을 제공합니다. 예제는 [토큰 사용량 추적](observability.md#tracking-token-usage)을 참고하십시오.

## 이벤트 순서

이벤트를 소비하거나 사용자 지정 모델을 구현할 때 다음 순서 규칙을 따르십시오. 다이어그램은 어시스턴트 트랜스크립트가 포함된 오디오 응답과 별도의 사용자 트랜스크립트를 보여 줍니다.

오디오 및 트랜스크립트 이벤트 순서 두 개의 열은 사용자 트랜스크립트와, 오디오 및 트랜스크립트 이벤트를 포함하는 어시스턴트 응답을 보여 줍니다. 각 콘텐츠 스트림은 자체 start, delta, stop 순서를 따릅니다. 트랜스크립트 블록은 트랜스크립트 stop 뒤에 옵니다. 모든 어시스턴트 콘텐츠는 응답 stop 전에 끝나며, 토큰 사용량은 그 바로 앞에 표시됩니다. Nova Sonic은 응답 경계 밖에서 사용량을 보고할 수 있습니다. 사용자 트랜스크립트는 독립적으로 끼어들 수 있으며, 같은 행에 정렬되어 있다고 해서 타이밍이 같다는 뜻은 아닙니다. 생명선(lifeline)의 끊김은 연결 종료 이벤트가 대화의 끝을 알리기 전까지 대화가 계속될 수 있음을 나타냅니다.사용자 트랜스크립트어시스턴트 응답BidiConnectionStartEventBidiConnectionStopEventBidiTranscriptStartEventBidiTranscriptDeltaEventBidiTranscriptStopEventBidiTranscriptBlockEventBidiResponseStartEventBidiAudioStartEventBidiTranscriptStartEventBidiAudioDeltaEventBidiTranscriptDeltaEventBidiAudioStopEventBidiTranscriptStopEventBidiTranscriptBlockEventBidiUsageEventBidiResponseStopEvent대화 계속

Nova Sonic 사용량 타이밍

[Amazon Bedrock Nova Sonic](models/bedrock.md)은 현재 응답 경계와 무관하게 사용량을 독립적으로 보고합니다. 사용량 이벤트는 응답 이전, 도중, 이후 어느 시점에도 도착할 수 있습니다.

사용자 트랜스크립트는 자체 라이프사이클을 가지며, 어시스턴트 응답 이전, 도중, 이후 어느 시점에도 시작하거나 끝날 수 있습니다. 같은 행에 정렬되어 있다고 해서 타이밍이 같다는 뜻은 아니며, 트랜스크립트 시작이 음성이 시작된 정확한 시점을 나타내지도 않습니다. 완성된 사용자 트랜스크립트를 기다리지 말고 어시스턴트 오디오와 도구 요청을 처리하십시오.

1.  **연결 시작.** `BidiConnectionStartEvent`는 해당 모델 연결의 출력보다 앞섭니다. `connection_id`로 연결을 추적하십시오. 하나의 연결에는 여러 응답이 있을 수 있습니다.
2.  **응답 시작.** `BidiResponseStartEvent`는 해당 응답의 어시스턴트 콘텐츠와 도구 요청보다 앞섭니다. 응답 start와 stop은 `response_id`로 짝을 맞추십시오.
3.  **콘텐츠 스트림.** 각 스트림은 start, 0개 이상의 delta, stop을 내보냅니다. 텍스트, 추론 및 기타 스트림은 표시된 오디오 및 트랜스크립트와 뒤섞일 수 있으며, 스트림은 시작한 순서와 다른 순서로 끝날 수 있습니다. 연결 내에서 고유한 `content_id`로 각 스트림을 추적하십시오. 하나의 응답에는 여러 스트림과 도구 그룹이 포함될 수 있습니다.
4.  **완성된 블록이 뒤따릅니다.** 에이전트는 콘텐츠 stop 뒤에 완성된 블록을 내보냅니다. 예를 들어 `BidiTextStopEvent` 뒤에 `BidiTextBlockEvent`가 옵니다. 사용자 지정 모델은 start, delta, stop 이벤트를 제공하고, 블록은 에이전트가 조립합니다. 오디오에는 완성된 블록 이벤트가 없습니다.
5.  **사용량이 보고됩니다.** `BidiUsageEvent`는 응답 stop 이전에 토큰 수를 제공합니다.
6.  **응답이 중지됩니다.** `BidiResponseStopEvent`는 해당 응답의 모든 어시스턴트 콘텐츠 stop과 완성된 블록 뒤에 옵니다. 사용자 트랜스크립트와 백그라운드 도구 결과는 이 경계와 무관합니다.
7.  **연결이 종료됩니다.** `BidiConnectionStopEvent`는 대화의 끝을 알리며, 이후 이벤트 이터레이터가 종료됩니다.

실시간 업데이트에는 델타를 사용하십시오. 완성된 블록에는 해당 스트림의 전체 텍스트가 들어 있으므로, 도착하면 표시 중이던 부분 텍스트를 교체하십시오. 이 콘텐츠가 대화 기록이 되는 방식은 [메시지](#messages)를 참고하십시오.

모델의 이벤트 순서는 유지되지만, 백그라운드 도구 결과와 재시작 알림이 그 사이에, 심지어 콘텐츠 stop과 해당 블록 사이에도 나타날 수 있습니다. 이벤트의 인접성이 아니라 식별자로 이벤트를 연관시키십시오.

중지, 연결 실패, 강제 재시작으로 인해 콘텐츠나 응답이 끝나지 않은 채로 남을 수 있습니다. 최종 콘텐츠 stop, 블록, 응답 stop 이벤트가 반드시 도착한다고 가정하지 말고 애플리케이션 상태를 정리하십시오.

### 도구 실행

도구 호출은 `toolUseId`로 추적하십시오. 결과는 순서와 다르게 도착하거나 다른 응답이 진행되는 도중에 도착할 수 있습니다. 이 예제에서는 도구 그룹이 이를 요청한 응답 이후에 끝납니다.

응답이 중지된 후에도 도구 실행은 계속될 수 있음 어시스턴트 응답이 동시에 실행되는 도구 그룹을 요청합니다. 도구는 중간 출력을 내보낼 수 있습니다. 이 예제에서는 도구가 끝나기 전에 응답이 중지됩니다. 각 도구는 결과를 내보내고, 이어서 에이전트가 모든 결과를 도구 결과 메시지에 기록합니다.어시스턴트 응답도구 실행BidiResponseStartEventBidiToolUseBlocksEventToolStreamEvent도구당 0개 이상BidiResponseStopEventToolResultEvent도구당 1개ToolResultMessageEvent모든 결과 기록됨요청된 도구 시작

1.  **그룹 요청.** `BidiToolUseBlocksEvent`에는 프로바이더 순서대로 완전한 호출이 들어 있습니다. 에이전트는 이를 동시에 시작합니다.
2.  **도구 출력 수신.** 도구는 `ToolStreamEvent`로 중간 출력을 내보낼 수 있습니다. 각 `ToolResultEvent`는 도구가 끝날 때마다 도착합니다.
3.  **결과 기록.** 모든 호출이 끝나면 `ToolResultMessageEvent`가 요청 순서대로 결과를 노출합니다. 이는 모델에 전달되었음이 아니라 기록(history)이 업데이트되었음을 확인해 줍니다.

`ToolResultEvent`로 보고되는 도구 오류는 `status: "error"`를 사용합니다. 도구 실행기를 벗어나는 실패는 `receive()`에서 예외로 발생합니다.

### 바지인

현재 모델 출력의 표시를 멈추면서 대화와 백그라운드 도구는 계속 진행하려면 `BidiBargeInEvent`를 사용하십시오. 아래 예제는 중단된 오디오를 보여 주지만, 같은 신호가 텍스트와 다른 출력에도 적용됩니다.

응답 중 바지인 바지인은 오디오, 텍스트 또는 기타 콘텐츠를 포함한 모델 출력이 중단되었음을 알립니다. 이 오디오 예제는 응답 시작, 오디오 시작, 오디오 델타 이벤트를 보여 주고, 이어서 BidiBargeInEvent, 오디오 stop, 응답 stop이 따릅니다. 오디오 출력의 경우 바지인이 도착하면 버퍼링된 오디오를 비우십시오. 바지인은 응답 시작과 응답 stop 사이에 발생해야 합니다.어시스턴트 응답BidiResponseStartEventBidiAudioStartEventBidiAudioDeltaEventBidiBargeInEventBidiAudioStopEventBidiResponseStopEvent

이벤트가 도착하는 즉시 버퍼링된 오디오를 비워서 재생이 바로 멈추도록 하십시오. [`AudioIO.output()`](io.md#audio-io)은 이를 자동으로 처리하며, 사용자 지정 출력 스트림은 자체 재생 큐를 직접 비워야 합니다.

### 연결 재시작

재시작 이벤트를 사용하여 연결 교체를 추적하고 중단된 턴을 식별합니다. 자동 재시작이 활성화되어 있으면 에이전트는 일정에 따라 또는 타임아웃 이후에 모델 연결을 교체할 수 있습니다. 교체 전에 `BidiConnectionRestartEvent`를 내보내고, 새 연결이 준비되면 `BidiConnectionStartEvent`를 내보냅니다.

예약된 재시작과 타임아웃 연결 재시작 두 가지 대안 경로가 교체 연결로 이어집니다. 예약된 재시작은 경고가 앞서며, 타임아웃 재시작에는 경고가 필요하지 않습니다. 어느 경로든 연결을 교체하기 전에 재시작 이벤트를 내보냅니다. 교체에 성공하면 새로운 연결 ID와 함께 연결 시작 이벤트를 내보냅니다.예약된 재시작타임아웃BidiConnectionWarningEventBidiConnectionRestartEventreason: "scheduled"BidiConnectionRestartEventreason: "timeout"BidiConnectionStartEvent새로운 connection\_id연결 교체

-   **예약된 재시작.** 경고는 `time_left_s`에 남은 시간을 추정해 알려 주며, 재시작 전에 대화 이벤트가 발생할 수 있습니다. 재시작 이벤트는 `reason: "scheduled"`이고 `timeout_error: None`입니다.
-   **타임아웃.** 경고는 필요하지 않습니다. 재시작 이벤트는 `reason: "timeout"`이며, `timeout_error`에는 모델의 `ConnectionTimeoutError`가 들어 있습니다.

`turn_interrupted`가 `True`이면 재시작이 진행 중인 응답이나 아직 답하지 않은 턴을 끊은 것입니다. 재생된 기록은 컨텍스트를 제공할 뿐 해당 턴에 대한 답변을 요청하지는 않으므로, 새 연결이 준비되면 사용자에게 알리거나 다른 프롬프트를 보내십시오.

애플리케이션이 완료되지 않은 콘텐츠 스트림을 추적한다면, 새 연결이 시작될 때 이를 활성 상태로 취급하지 마십시오. 표시를 위해 부분 콘텐츠는 유지할 수 있지만, 새 스트림은 별도로 취급하십시오. 백그라운드 도구는 재시작을 거쳐 계속 실행될 수 있습니다.

## 메시지

`BidiAgent`는 스트리밍 이벤트를 처리하면서 `agent.messages`에 대화 상태를 구성합니다. 각 텍스트, 추론, 트랜스크립트 스트림에 대해 `content_id`로 이벤트를 그룹화하여 별도의 메시지를 조립합니다.

1.  **Start.** 에이전트는 비어 있는 `content` 리스트와 `"pending"` 상태를 가진 자리 표시자(placeholder) 메시지를 추가합니다.
2.  **Delta.** 보류 중인 메시지는 비어 있는 상태로 두고, 내부 버퍼에 텍스트를 누적합니다.
3.  **Stop.** 누적된 콘텐츠로 자리 표시자를 채우고, `"complete"`로 표시한 뒤, 해당하는 완성된 블록 이벤트를 내보냅니다.

스트림 시작 시점에 각 메시지의 자리를 확보해 두므로, 스트림이 다른 순서로 끝나더라도 기록은 그 순서를 유지합니다. 하나의 응답이 여러 메시지를 만들 수 있습니다.

이렇게 스트리밍된 메시지에 대해 `message["metadata"]["custom"]["bidi"]`는 콘텐츠 `kind`(`"text"`, `"reasoning"`, `"transcript"`)와 완료 `status`를 기록합니다.

스트림이 중지되기 전에 연결이 끝나면 에이전트는 해당 메시지를 `"incomplete"`로 표시합니다. 텍스트와 추론은 부분 콘텐츠를 유지하며, 완료되지 않은 트랜스크립트에는 `[Transcript unavailable.]`가 들어갑니다. 에이전트는 완료되지 않은 스트림에 대해서는 완성된 블록을 내보내지 않습니다.

메시지 리스트에는 조립된 콘텐츠가 사용자 입력 및 도구 교환과 함께 저장됩니다.

| 콘텐츠 | 기록(history)에서의 표현 |
| --- | --- |
| 텍스트나 이미지로 보낸 사용자 입력 | 해당 블록을 담은 사용자 메시지. |
| 사용자 또는 어시스턴트 트랜스크립트 | `text` 블록을 담은 사용자 또는 어시스턴트 메시지. |
| 어시스턴트 텍스트 | `text` 블록을 담은 어시스턴트 메시지. |
| 추론 | `reasoningContent` 블록을 담은 어시스턴트 메시지. |
| 도구 활동 | `toolUse` 블록을 담은 어시스턴트 메시지와, 이와 짝을 이루는 `toolResult` 블록을 담은 사용자 메시지. |

오디오 청크는 기록에 저장되지 않습니다. 모델이 제공하는 경우 음성은 트랜스크립트 텍스트로 나타납니다.

도구 요청은 호출과 디스패치 확인 응답을 담은 교환을 추가합니다. 그룹의 모든 호출이 끝나면 에이전트는 같은 호출과 그 결과를 담은 두 번째 교환을 추가하고 `ToolResultMessageEvent`를 내보냅니다.

## 관련 페이지

- [BidiAgent](agent.md) (공통 태그 1개)
- [양방향 스트리밍](../bidi.md) (공통 태그 1개)
- [양방향 스트리밍 모델](models.md) (공통 태그 1개)
- [Google Gemini Live](models/google.md) (공통 태그 1개)
- [I/O 스트림](io.md) (공통 태그 1개)
- [입력 콘텐츠](content.md) (공통 태그 1개)
- [인터럽트](interrupts.md) (공통 태그 1개)
- [OpenAI Live](models/openai/live.md) (공통 태그 1개)
- [OpenAI Realtime](models/openai/realtime.md) (공통 태그 1개)
- [도구](tools.md) (공통 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/bidi/types/events.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/types/events.py)
- [harness-sdk/strands-py/src/strands/bidi/models/model.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/models/model.py)
- [harness-sdk/strands-py/src/strands/bidi/agent/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/agent.py)
- [harness-sdk/strands-py/src/strands/bidi/agent/loop.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/loop.py)
- [harness-sdk/strands-py/src/strands/bidi/agent/_blocks.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/_blocks.py)
- [harness-sdk/strands-py/src/strands/bidi/io/audio.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/io/audio.py)
- [harness-sdk/strands-py/src/strands/types/_events.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/types/_events.py)
