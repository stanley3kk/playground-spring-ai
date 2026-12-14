> 원문: https://strandsagents.com/docs/user-guide/sdk/bidi/observability/

# 옵저버빌리티 (Observability)

`BidiAgent` 세션(session)은 요청/응답 방식의 에이전트와 구조가 다릅니다. 하나의 연결이 여러 모델 응답, 도구 호출, 그리고 경우에 따라 재시작까지 아우르며, 응답은 모델이 끝냈기 때문이 아니라 사용자가 끼어들었기(barge-in) 때문에 종료될 수도 있습니다. 이 페이지는 양방향 스트리밍에 특화된 트레이스, 메트릭, 로그를 다룹니다. 모든 Strands 에이전트가 공유하는 트레이싱, 메트릭, 로깅 개념은 [트레이스](../observability-evaluation/traces.md), [메트릭](../observability-evaluation/metrics.md), [로그](../observability-evaluation/logs.md)를 참고하세요.

## 트레이싱 활성화

트레이싱 설정은 비스트리밍 에이전트와 동일합니다. [트레이스](../observability-evaluation/traces.md)에 설명된 대로 OpenTelemetry를 구성하면 세션 스팬(span)이 자동으로 생성됩니다.

OpenTelemetry 의존성 설치

아래의 Bedrock Nova Sonic 예제를 실행하고 OTEL 데이터를 내보내려면 두 extra를 모두 설치하세요.

```shell
pip install 'strands-agents[bidi,otel]'
```

```python
import asyncio

from strands.bidi.agent import BidiAgent
from strands.bidi.types import BidiConnectionStartEvent
from strands.bidi.models import BedrockNovaSonicModel
from strands.telemetry import StrandsTelemetry

strands_telemetry = StrandsTelemetry()
strands_telemetry.setup_otlp_exporter()     # Send spans to an OTLP endpoint
strands_telemetry.setup_console_exporter()  # Print spans to stdout

async def main():
    agent = BidiAgent(
        model=BedrockNovaSonicModel(model_id="amazon.nova-2-5-sonic"),
        system_prompt="You are a helpful voice assistant.",
        name="Voice Assistant",
    )

    # The session span opens on entry and closes on exit. The connection start
    # event confirms the provider connection is established and traced.
    async with agent:
        async for event in agent.receive():
            if isinstance(event, BidiConnectionStartEvent):
                break

asyncio.run(main())
```

엔드포인트와 헤더는 표준 OpenTelemetry 환경 변수에서 가져옵니다.

```bash
# Specify a custom OTLP endpoint
export OTEL_EXPORTER_OTLP_ENDPOINT="http://collector.example.com:4318"

# Set default OTLP headers
export OTEL_EXPORTER_OTLP_HEADERS="key1=value1,key2=value2"
```

## 트레이스 구조

세션 스팬은 응답, 연결, 재시작, 도구 스팬의 부모입니다. 기록 중인 활성 스팬이 없으면 새 트레이스를 시작합니다. `BidiAgent`가 계측된 요청이나 커스텀 스팬 내부에서 실행되면, 세션 스팬은 그 기존 트레이스에 합류합니다.

> **다이어그램:** 시간 축에 따라 배치한 양방향 스트리밍 트레이스. 에이전트 이름으로 명명된 bidi_session 스팬이 세션 전체를 포괄합니다. 나머지 모든 스팬은 그 직접 자식입니다. 시작 부분의 bidi_connect, 그 다음 bidi_response와, 해당 응답 중에 시작되어 다음 bidi_response까지 이어지는, 도구 이름으로 명명된 execute_tool 스팬이 있습니다. 그 뒤에 세션 중간에 발생할 수 있는 bidi_connection_restart가 나타나며, 재시작 이후에는 새 연결에서 bidi_response 스팬이 이어집니다. 도구 스팬은 응답이 아니라 세션의 자식이므로, 도구 스팬이 앞뒤 응답과 겹칠 수 있습니다.

| 스팬 | 범위 |
| --- | --- |
| `bidi_session` | 에이전트 시작부터 에이전트 종료까지의 전체 세션 |
| `bidi_connect` | 모델 연결 수립 |
| `bidi_response` | 모델의 응답 1회 |
| `execute_tool` | 도구 호출 1회 |
| `bidi_connection_restart` | 재시작. 재시작 타이머에 의해 선제적으로, 또는 프로바이더 타임아웃 이후 반응적으로 발생 |

두 스팬 이름에는 대상을 식별하는 접미사가 붙습니다. `bidi_session <agent name>`과 `execute_tool <tool name>`입니다. 응답 ID는 스팬 이름이 아닌 속성(attribute)입니다. 이렇게 하면 턴마다 서로 다른 스팬 이름이 생기는 것을 막아, 대부분의 트레이싱 백엔드에서 발생하는 집계 파편화를 피할 수 있습니다.

모델이 도구 호출이 실행되는 동안에도 오디오를 계속 스트리밍할 수 있으므로, 응답 스팬과 도구 스팬은 실제 시간상 겹칠 수 있습니다. 도구 스팬은 도구를 요청한 응답이 아니라 세션의 자식입니다.

## 수집되는 속성 (Captured attributes)

모든 스팬에는 `gen_ai.event.start_time`, `gen_ai.event.end_time`, 그리고 비스트리밍 에이전트와 동일하게 `strands-agents`로 설정된 `gen_ai.system`이 포함됩니다. 최신 시맨틱 컨벤션에서는 `gen_ai.provider.name`이 `gen_ai.system`을 대체합니다.

| 스팬 | 속성 | 설명 |
| --- | --- | --- |
| 세션 | `gen_ai.operation.name` | `bidi_session` |
| 세션 | `gen_ai.agent.name` | 에이전트 이름. 기본값은 `Strands Agents` |
| 세션 | `gen_ai.request.model` | 프로바이더가 제공하는 경우 모델 ID |
| 세션 | `gen_ai.agent.tools` | 에이전트에 등록된 도구 이름의 JSON 배열 |
| 세션 | `gen_ai.system_instructions` | 시스템 프롬프트. 마스킹(redaction) 정책의 적용을 받음 |
| 세션 | `gen_ai.usage.input_tokens` | 세션 전체에 걸쳐 누적된 입력 토큰 |
| 세션 | `gen_ai.usage.output_tokens` | 세션 전체에 걸쳐 누적된 출력 토큰 |
| 세션 | `gen_ai.usage.total_tokens` | 세션 전체에 걸쳐 누적된 총 토큰 |
| 세션 | `gen_ai.usage.cache_read.input_tokens` | 세션 전체에서 읽은 캐시된 입력 토큰 |
| 연결 | `gen_ai.operation.name` | `bidi_connect` |
| 연결 | `gen_ai.request.model` | 프로바이더가 제공하는 경우 모델 ID |
| 응답 | `gen_ai.operation.name` | `bidi_response` |
| 응답 | `gen_ai.response.id` | 프로바이더가 부여한 응답 식별자 |
| 응답 | `gen_ai.server.time_to_first_audio` | 응답 시작부터 첫 오디오 청크까지의 밀리초 |
| 재시작 | `gen_ai.operation.name` | `bidi_connection_restart` |
| 재시작 | `gen_ai.bidi.restart_reason` | 반응적 경로에서는 `timeout`, 선제적 경로에서는 `scheduled` |
| 재시작 | `gen_ai.bidi.restart_error_message` | 반응적 재시작을 유발한 타임아웃 메시지(있는 경우) |

캐시 읽기 수는 시맨틱 컨벤션 이름인 `gen_ai.usage.cache_read.input_tokens`를 사용합니다. `OTEL_SEMCONV_STABILITY_OPT_IN="gen_ai_latest_experimental"`로 최신 컨벤션을 선택하지 않으면, 더 이상 권장되지 않는(deprecated) 별칭 `gen_ai.usage.cache_read_input_tokens`가 함께 내보내집니다. 이 설정은 `gen_ai.system`도 `gen_ai.provider.name`으로 바꿉니다. 공통 속성 집합은 트레이스 페이지의 [수집되는 속성](../observability-evaluation/traces.md#captured-attributes)을 참고하세요.

세션 토큰 수는 세션 스팬이 닫힐 때 기록됩니다. 아직 열려 있는 세션에는 사용량 속성이 없습니다. 값이 0인 사용량 속성은 생략되므로, 캐시 읽기 속성이 없다는 것은 양수의 캐시 읽기 수가 관찰되지 않았다는 뜻일 뿐, "보고되지 않음"과 "0으로 보고됨"을 구분하지는 못합니다.

프로바이더 설정이 느린 원인을 진단하려면 `bidi_connect`를 사용하세요. 설정이 실패하면 연결 스팬과 세션 스팬이 모두 오류 상태로 닫히고 예외가 호출자에게 전달됩니다.

`gen_ai.server.time_to_first_audio`는 첫 오디오 청크에서 한 번만 기록됩니다. 텍스트만 있는 응답에는 이 속성이 없습니다. 모델 스트림 오류는 응답 스팬을 오류 상태로 닫습니다. 턴 도중에 세션을 종료해도 응답 스팬이 닫히며, 이것 자체는 오류가 아닙니다.

재시작 스팬은 이전 연결에서 새 연결로 교체되는 구간을 포괄합니다. 이 구간 동안 전송은 연결 게이트가 다시 열릴 때까지 대기합니다. 재시작의 성공 여부는 `gen_ai.bidi.restart_error_message`의 유무가 아니라 스팬 상태로 판단하세요. 상태 `OK`는 에이전트가 연결을 재시작했고 세션이 계속되었음을 의미하며, 이는 유발 원인이 된 타임아웃 메시지를 가진 반응적 재시작에서도 마찬가지입니다.

도구 호출은 비스트리밍 에이전트와 동일한 `execute_tool <tool name>` 스팬과 속성을 사용합니다. [도구 수준 속성](../observability-evaluation/traces.md#tool-level-attributes)을 참고하세요.

### 바지인(Barge-in) 이벤트

바지인은 세션 스팬의 `bidi_barge_in` 이벤트로 기록됩니다.

바지인 횟수를 세려면 세션 스팬의 `bidi_barge_in` 이벤트를 조회하세요. 이벤트를 세션에 두면 응답 스팬 사이에 발생한 바지인도 포착됩니다. 감지 및 재생 동작은 [Barge-in](events.md#barge-in-1)을 참고하세요.

## 로컬에서 스팬 확인

콘솔 익스포터는 스팬이 생성되고 있는지 확인하는 가장 빠른 방법입니다. 두 개의 도구를 등록하고 바지인이 포함된 세션은 다음과 같은 세션 스팬을 생성하며, 리소스 블록은 생략했습니다.

세션 스팬 예시

```json
{
    "name": "bidi_session Voice Assistant",
    "context": {
        "trace_id": "0xef368de68111d713160d6d38e7a305ff",
        "span_id": "0xa11b2c3d4e5f6789",
        "trace_state": "[]"
    },
    "kind": "SpanKind.INTERNAL",
    "parent_id": null,
    "start_time": "2026-08-10T13:27:25.500000Z",
    "end_time": "2026-08-10T13:27:30.900000Z",
    "status": {
        "status_code": "OK"
    },
    "attributes": {
        "gen_ai.event.start_time": "2026-08-10T13:27:25.500001+00:00",
        "gen_ai.operation.name": "bidi_session",
        "gen_ai.system": "strands-agents",
        "gen_ai.agent.name": "Voice Assistant",
        "gen_ai.request.model": "amazon.nova-2-5-sonic",
        "gen_ai.agent.tools": "[\"get_weather\", \"calculator\"]",
        "gen_ai.system_instructions": "You are a helpful voice assistant.",
        "gen_ai.event.end_time": "2026-08-10T13:27:30.900000+00:00",
        "gen_ai.usage.input_tokens": 120,
        "gen_ai.usage.output_tokens": 64,
        "gen_ai.usage.total_tokens": 184
    },
    "events": [
        {
            "name": "bidi_barge_in",
            "timestamp": "2026-08-10T13:27:28.100000Z",
            "attributes": {}
        }
    ],
    "links": []
}
```

`gen_ai.usage.cache_read.input_tokens`는 양수의 캐시 읽기 수가 관찰되지 않았으므로 여기서 생략되었습니다. 값이 0인 사용량 속성은 내보내지지 않으므로, 속성이 없다는 것만으로는 "보고되지 않음"과 "0으로 보고됨"을 구분할 수 없습니다. 같은 세션 내의 말하기 턴 하나는 다음과 같은 자식 응답 스팬을 생성합니다.

응답 스팬 예시

```json
{
    "name": "bidi_response",
    "context": {
        "trace_id": "0xef368de68111d713160d6d38e7a305ff",
        "span_id": "0xce2958bc052dcc39",
        "trace_state": "[]"
    },
    "kind": "SpanKind.INTERNAL",
    "parent_id": "0xa11b2c3d4e5f6789",
    "start_time": "2026-08-10T13:27:26.709677Z",
    "end_time": "2026-08-10T13:27:26.830163Z",
    "status": {
        "status_code": "OK"
    },
    "attributes": {
        "gen_ai.event.start_time": "2026-08-10T13:27:26.709679+00:00",
        "gen_ai.operation.name": "bidi_response",
        "gen_ai.system": "strands-agents",
        "gen_ai.response.id": "resp_01",
        "gen_ai.event.end_time": "2026-08-10T13:27:26.830133+00:00",
        "gen_ai.server.time_to_first_audio": 120
    },
    "events": [],
    "links": []
}
```

로컬 트레이스 시각화는 Jaeger와 콘솔 익스포터 설정을 다루는 공통 [로컬 개발 환경 설정](../observability-evaluation/traces.md#local-development-setup)을 따르세요. 그 밖의 OpenTelemetry 호환 백엔드는 [시각화 및 분석](../observability-evaluation/traces.md#visualization-and-analysis)을 참고하세요.

## 세션 메트릭

`BidiAgent`는 메트릭 요약 객체를 생성하지 않습니다. 바지인 및 재시작 횟수는 훅(hook)을 통해, 토큰 사용량은 이벤트 스트림을 통해 얻고, 응답 지연 시간은 트레이스 스팬에 기록됩니다.

### 바지인과 재시작 횟수 집계

훅 프로바이더를 등록하여 세션 상태 카운터를 누적합니다.

```python
import logging

from strands.bidi.hooks import (
    BidiAfterConnectionRestartEvent,
    BidiBargeInEvent,
)
from strands.hooks import HookProvider, HookRegistry

logger = logging.getLogger(__name__)

class SessionStats(HookProvider):
    """Counts barge-ins and restarts over the life of a session."""

    def __init__(self) -> None:
        self.barge_ins = 0
        self.restarts = 0

    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(BidiBargeInEvent, self.on_barge_in)
        registry.add_callback(BidiAfterConnectionRestartEvent, self.on_restart)

    def on_barge_in(self, event: BidiBargeInEvent) -> None:
        self.barge_ins += 1
        logger.info("reason=<%s> | user barged in", event.reason)

    def on_restart(self, event: BidiAfterConnectionRestartEvent) -> None:
        if event.exception is None:
            self.restarts += 1
```

에이전트를 생성할 때 `hooks=[SessionStats()]`로 전달합니다. `BidiAfterConnectionRestartEvent.exception`은 재시작이 성공하면 `None`이므로, 위의 검사는 성공한 복구를 집계합니다. 바지인 횟수가 증가한다면 보통 음성 인터페이스에 비해 응답이 길다는 뜻입니다. 재시작 횟수가 증가한다면 세션이 프로바이더 타임아웃 조건에 자주 도달한다는 뜻입니다. 라이프사이클 이벤트의 전체 목록은 [훅](hooks.md)에 있습니다.

### 토큰 사용량 추적

대화 중 사용량을 추적하려면 `BidiUsageEvent`의 카운트를 합산합니다. 각 이벤트는 추가로 사용된 토큰을 보고하며, 모달리티, 캐시, 추론(reasoning)에 대한 입력/출력 세부 정보가 선택적으로 포함됩니다.

```python
from strands.bidi.agent import BidiAgent
from strands.bidi.types import BidiUsageEvent

async def track_session(agent: BidiAgent) -> None:
    total_tokens = 0
    async for event in agent.receive():
        if isinstance(event, BidiUsageEvent):
            total_tokens += event.total_tokens
            print(
                f"input={event.input_tokens} output={event.output_tokens} "
                f"total={event.total_tokens} session_total={total_tokens}"
            )
            print(f"input details={event.input_token_details}")
            print(f"output details={event.output_token_details}")
```

세부 속성은 프로바이더가 세부 내역을 제공하지 않으면 빈 딕셔너리를 반환합니다. 카테고리는 서로 겹치거나 불완전할 수 있으므로 합계에는 주 토큰 수를 사용하세요. 전체 이벤트 레퍼런스는 [이벤트](events.md)를 참고하세요.

## 로깅

에이전트 루프는 자체 상태 전이를 `DEBUG` 수준으로 로깅합니다. 도구 호출이 실행되지 않는 것처럼 보이는 등 트레이스로는 설명되지 않는 동작을 진단하려면 이를 활성화하세요.

```python
import logging

logging.getLogger("strands.bidi").setLevel(logging.DEBUG)
logging.basicConfig(
    format="%(levelname)s | %(name)s | %(message)s",
    handlers=[logging.StreamHandler()],
)
```

세션이 시작되고, 도구를 호출하고, 종료되는 경우 다음과 같이 로깅됩니다.

```plaintext
DEBUG | strands.bidi.agent.agent | context_manager=<enter> | starting agent
DEBUG | strands.bidi.agent.agent | agent starting
DEBUG | strands.bidi.agent.loop | agent loop starting
DEBUG | strands.bidi.agent.loop | model task starting
DEBUG | strands.bidi.agent.loop | tool_name=<get_weather> | tool execution starting
DEBUG | strands.bidi.agent.agent | context_manager=<exit> | stopping agent
DEBUG | strands.bidi.agent.loop | agent loop stopping
```

대화 1분이면 수천 개의 청크가 생기므로 오디오와 트랜스크립트 청크는 로깅되지 않습니다. 로그 수준, 포매터, 핸들러 설정은 [로그](../observability-evaluation/logs.md)를 참고하세요.

## 고급 설정

### 시스템 프롬프트 마스킹

`gen_ai.system_instructions`는 기본적으로 시스템 프롬프트를 원문 그대로 담고 있습니다. 마스킹은 비스트리밍 에이전트에 적용되는 것과 동일한 허용 목록(allowlist)을 통해 선택적으로 적용되며, 최신 시맨틱 컨벤션을 활성화할 때 사용하는 것과 같은 `OTEL_SEMCONV_STABILITY_OPT_IN` 변수로 설정합니다([수집되는 속성](#captured-attributes) 참고).

```bash
# Redact all sensitive attributes, including the system prompt
export OTEL_SEMCONV_STABILITY_OPT_IN="gen_ai_unredacted_attributes="

# Redact everything sensitive except the system prompt
export OTEL_SEMCONV_STABILITY_OPT_IN="gen_ai_unredacted_attributes=gen_ai.system_instructions"
```

`gen_ai_unredacted_attributes` 토큰이 있으면, 목록에 이름이 없는 민감한 속성은 `[REDACTED]`로 내보내집니다. 토큰을 생략하면 모든 것이 마스킹되지 않으며, 이것이 기본값입니다. `gen_ai.system_instructions`는 이 정책의 적용을 받는 유일한 bidi 전용 속성입니다. 여러 속성 이름은 `;`로 구분하여 나열합니다(예: `gen_ai_unredacted_attributes=gen_ai.system_instructions;gen_ai.input.messages`). 쉼표는 `OTEL_SEMCONV_STABILITY_OPT_IN` 자체의 opt-in 토큰을 구분하며, 허용 목록 안의 항목을 구분하지 않습니다.

### 샘플링 제어

세션 전체가 하나의 트레이스이므로, 음성 세션은 같은 수의 사용자 턴을 처리하는 채팅 에이전트보다 훨씬 적은 트레이스를 생성합니다. 표준 OpenTelemetry 변수로 트레이스 수준에서 샘플링하세요.

```bash
# Example: Sample 50% of traces
export OTEL_TRACES_SAMPLER="traceidratio"
export OTEL_TRACES_SAMPLER_ARG="0.5"
```

모든 bidi 스팬이 하나의 트레이스에 속하므로, 트레이스 수준 샘플링 결정은 세션과 그 자식 스팬을 함께 유지하거나 함께 버립니다. 세션이 기존 트레이스 안에서 실행되면 그 트레이스의 샘플링 결정을 상속합니다.

## 프로바이더별 차이

각 프로바이더는 응답마다 하나의 스팬을 내보냅니다. 사용량 세부 정보는 프로바이더마다 다릅니다.

| 프로바이더 | 응답 스팬 | 비고 |
| --- | --- | --- |
| Bedrock Nova Sonic | 응답당 하나 | 응답 스팬 안에 사용자 트랜스크립트를 포함합니다. 캐시 토큰이나 모달리티별 내역은 보고되지 않습니다. |
| OpenAI Realtime | 응답당 하나 | 가능한 경우 캐시 읽기 토큰과 모달리티별 내역을 보고합니다. |
| Google Gemini Live | 응답당 하나 | 가능한 경우 캐시 읽기 토큰과 모달리티별 내역을 보고합니다. |

## 모범 사례

1.  **세션 길이보다 첫 오디오까지의 시간을 모니터링하세요.** 긴 세션은 정상일 수 있지만, 첫 오디오 청크가 느린 것은 사용자가 체감하는 지연입니다.
2.  **연결 지연과 응답 지연을 분리하세요.** `bidi_connect`를 사용해 핸드셰이크 비용을 모델 응답 시간과 분리합니다.
3.  **훅으로 재시작을 추적하세요.** 재시작 중에는 전송이 연결 게이트가 다시 열릴 때까지 대기합니다. 재시작 빈도를 모니터링하여 프로바이더 타임아웃 조건에 정기적으로 도달하는 세션을 찾으세요.
4.  **바지인 비율을 주시하세요.** 바지인 비율이 증가하면 음성 인터페이스에 비해 응답이 너무 길다는 신호인 경우가 많습니다.
5.  **프로덕션에서는 시스템 프롬프트를 마스킹하세요.** 비마스킹 허용 목록을 다르게 설정하지 않으면 세션 스팬이 시스템 프롬프트를 원문 그대로 담습니다.
6.  **모달리티별 내역을 비용과 연관 지으세요.** 일반적으로 음성 세션 비용은 오디오 토큰이 좌우하며, 텍스트와 따로 보고하는 것은 이벤트 스트림뿐입니다.

## 일반적인 문제와 해결 방법

| 문제 | 해결 방법 |
| --- | --- |
| 스팬이 전혀 없음 | `otel` extra를 설치하고 에이전트 시작 전에 익스포터를 구성하세요 |
| `bidi_response` 스팬이 없음 | 응답 라이프사이클을 내보내지 않는 Google Gemini Live에서는 정상입니다 |
| 세션 스팬에 토큰 속성이 없음 | 세션이 아직 열려 있거나, 사용량이 보고된 적이 없습니다 |
| 말하기 턴보다 응답 스팬이 더 많음 | Bedrock Nova Sonic에서는 콘텐츠 블록마다 응답이 하나씩 생기므로 정상입니다 |
| `gen_ai.system_instructions`가 `[REDACTED]`로 표시됨 | 비마스킹 허용 목록에 추가하세요 |
| 재시작 스팬에 오류 메시지가 있지만 상태는 `OK` | 재시작은 성공했으며, 메시지는 이를 유발한 타임아웃입니다 |

## 다음 단계

-   [트레이스](../observability-evaluation/traces.md) - 익스포터와 시각화
-   [로그](../observability-evaluation/logs.md) - 로그 수준과 핸들러 설정
-   [이벤트](events.md) - 양방향 스트리밍 이벤트 전체 가이드
-   [훅](hooks.md) - 훅으로 에이전트 기능 확장
-   [Barge-in](events.md#barge-in-1) - 중단된 출력 처리 및 버퍼링된 오디오 비우기
-   [Python API 레퍼런스](https://strandsagents.com/docs/api/python/strands.bidi.agent) - 전체 API 문서

## 관련 페이지

- [원격 트레이스 평가](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/trace_providers/) (공유 태그 1개)
- [메트릭](../observability-evaluation/metrics.md) (공유 태그 1개)
- [옵저버빌리티](../observability-evaluation/observability.md) (공유 태그 1개)
- [에이전트 관찰하기](https://strandsagents.com/docs/user-guide/sdk/bidi/observability-evaluation/) (공유 태그 1개)
- [Task 데코레이터](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/eval_task/) (공유 태그 1개)
- [트레이스](../observability-evaluation/traces.md) (공유 태그 1개)
- [BidiAgent](agent.md) (공유 태그 1개)
- [양방향 스트리밍](../bidi.md) (공유 태그 1개)
- [양방향 스트리밍 모델](models.md) (공유 태그 1개)
- [Google Gemini Live](models/google.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/bidi/_telemetry.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/_telemetry.py)
- [harness-sdk/strands-py/src/strands/bidi/agent/loop.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/loop.py)
