> 원문: https://strandsagents.com/docs/user-guide/sdk/observability-evaluation/traces/

# 트레이스 (Traces)

에이전트가 요청에서 정확히 무엇을 했는지 확인하려면 모델 상호작용, 리트리버 호출, 도구 호출, 이벤트 루프 사이클까지 실행 전체를 끝에서 끝까지 추적(trace)하세요. Strands는 OpenTelemetry 표준을 기반으로 이 트레이스를 만들므로, 요청이 에이전트를 통과하는 전체 경로를 포착합니다.

## Strands의 트레이스 이해하기

Strands의 트레이스는 에이전트 실행을 계층적으로 보여 주며 다음을 할 수 있게 해 줍니다.

1.  **전체 에이전트 수명 주기 추적**: 최초 프롬프트부터 최종 응답까지
2.  **개별 LLM 호출 모니터링**: 프롬프트, 완성(completion), 토큰 사용량 확인
3.  **도구 실행 분석**: 어떤 도구가 어떤 매개변수로 호출되었는지, 그 결과가 무엇인지 파악
4.  **성능 측정**: 병목 지점과 최적화 기회 식별
5.  **복잡한 워크플로 디버깅**: 여러 사이클에 걸친 정확한 실행 경로 추적

각 트레이스는 에이전트 실행 흐름의 서로 다른 작업을 나타내는 여러 스팬(span)으로 구성됩니다.

```plaintext
+-------------------------------------------------------------------------------------+
| Strands Agent                                                                       |
| - gen_ai.system: <system name>                                                      |
| - gen_ai.agent.name: <agent name>                                                   |
| - gen_ai.operation.name: <operation>                                                |
| - gen_ai.request.model: <model identifier>                                          |
| - gen_ai.event.start_time: <timestamp>                                              |
| - gen_ai.event.end_time: <timestamp>                                                |
| - gen_ai.user.message: <user query>                                                 |
| - gen_ai.choice: <agent response>                                                   |
| - gen_ai.usage.prompt_tokens: <number>                                              |
| - gen_ai.usage.input_tokens: <number>                                               |
| - gen_ai.usage.completion_tokens: <number>                                          |
| - gen_ai.usage.output_tokens: <number>                                              |
| - gen_ai.usage.total_tokens: <number>                                               |
| - gen_ai.usage.cache_read.input_tokens: <number>                                    |
| - gen_ai.usage.cache_creation.input_tokens: <number>                                |
|                                                                                     |
|  +-------------------------------------------------------------------------------+  |
|  | Cycle <cycle-id>                                                              |  |
|  | - gen_ai.user.message: <formatted prompt>                                     |  |
|  | - gen_ai.assistant.message: <formatted prompt>                                |  |
|  | - event_loop.cycle_id: <cycle identifier>                                     |  |
|  | - gen_ai.event.end_time: <timestamp>                                          |  |
|  | - gen_ai.choice                                                               |  |
|  |   - tool.result: <tool result data>                                           |  |
|  |   - message: <formatted completion>                                           |  |
|  |                                                                               |  |
|  |  +-----------------------------------------------------------------------+    |  |
|  |  | Model invoke                                                          |    |  |
|  |  | - gen_ai.system: <system name>                                        |    |  |
|  |  | - gen_ai.operation.name: <operation>                                  |    |  |
|  |  | - gen_ai.user.message: <formatted prompt>                             |    |  |
|  |  | - gen_ai.assistant.message: <formatted prompt>                        |    |  |
|  |  | - gen_ai.request.model: <model identifier>                            |    |  |
|  |  | - gen_ai.event.start_time: <timestamp>                                |    |  |
|  |  | - gen_ai.event.end_time: <timestamp>                                  |    |  |
|  |  | - gen_ai.choice: <model response with tool use>                       |    |  |
|  |  | - gen_ai.usage.prompt_tokens: <number>                                |    |  |
|  |  | - gen_ai.usage.input_tokens: <number>                                 |    |  |
|  |  | - gen_ai.usage.completion_tokens: <number>                            |    |  |
|  |  | - gen_ai.usage.output_tokens: <number>                                |    |  |
|  |  | - gen_ai.usage.total_tokens: <number>                                 |    |  |
|  |  | - gen_ai.usage.cache_read.input_tokens: <number>                      |    |  |
|  |  | - gen_ai.usage.cache_creation.input_tokens: <number>                  |    |  |
|  |  +-----------------------------------------------------------------------+    |  |
|  |                                                                               |  |
|  |  +-----------------------------------------------------------------------+    |  |
|  |  | Tool: <tool name>                                                     |    |  |
|  |  | - gen_ai.event.start_time: <timestamp>                                |    |  |
|  |  | - gen_ai.operation.name: <operation>                                  |    |  |
|  |  | - gen_ai.tool.name: <tool name>                                       |    |  |
|  |  | - gen_ai.tool.call.id: <tool use identifier>                          |    |  |
|  |  | - gen_ai.event.end_time: <timestamp>                                  |    |  |
|  |  | - gen_ai.choice: <tool execution result>                              |    |  |
|  |  | - tool.status: <execution status>                                     |    |  |
|  |  +-----------------------------------------------------------------------+    |  |
|  +-------------------------------------------------------------------------------+  |
+-------------------------------------------------------------------------------------+
```

## OpenTelemetry 통합

Strands는 분산 추적의 업계 표준인 OpenTelemetry와 네이티브로 통합됩니다. 이 통합은 다음을 제공합니다.

1.  **기존 관측성 도구와의 호환성**: Jaeger, Grafana Tempo, AWS X-Ray, Datadog 등의 플랫폼으로 트레이스를 전송할 수 있습니다
2.  **표준화된 속성 이름**: OpenTelemetry 시맨틱 규칙(semantic conventions)을 사용합니다
3.  **유연한 내보내기 옵션**: 개발에는 콘솔 출력, 프로덕션에는 OTLP 엔드포인트를 사용합니다
4.  **자동 계측(auto-instrumentation)**: 트레이싱을 활성화하면 트레이스 생성이 자동으로 처리됩니다

## 트레이싱 활성화
OpenTelemetry 의존성 설치

OTEL 내보내기를 활성화하려면 `otel` 선택적 의존성과 함께 Strands Agents를 설치하세요.

```shell
pip install 'strands-agents[otel]'
```

### 환경 변수

```bash
# Specify custom OTLP endpoint
export OTEL_EXPORTER_OTLP_ENDPOINT="http://collector.example.com:4318"

# Set Default OTLP Headers
export OTEL_EXPORTER_OTLP_HEADERS="key1=value1,key2=value2"

# Opt into the latest OTEL semantic conventions, and send tool definitions as spans.
# Setting gen_ai_latest_experimental also drops the deprecated cache-token aliases
# (see Captured Attributes below).
export OTEL_SEMCONV_STABILITY_OPT_IN="gen_ai_latest_experimental,gen_ai_tool_definitions"
```

### 코드 설정
```python
from strands import Agent

# Option 1: Skip StrandsTelemetry if global tracer provider and/or meter provider are already configured
# (your existing OpenTelemetry setup will be used automatically)
agent = Agent(
    model="global.anthropic.claude-sonnet-5",
    system_prompt="You are a helpful AI assistant"
)

# Option 2: Use StrandsTelemetry to handle complete OpenTelemetry setup
# (Creates new tracer provider and sets it as global)
from strands.telemetry import StrandsTelemetry

strands_telemetry = StrandsTelemetry()
strands_telemetry.setup_otlp_exporter()     # Send traces to OTLP endpoint
strands_telemetry.setup_console_exporter()  # Print traces to console
strands_telemetry.setup_meter(
    enable_console_exporter=True,
    enable_otlp_exporter=True)       # Setup new meter provider and sets it as global

# Option 3: Use StrandsTelemetry with your own tracer provider
# (Keeps your tracer provider, adds Strands exporters without setting global)
from strands.telemetry import StrandsTelemetry

strands_telemetry = StrandsTelemetry(tracer_provider=user_tracer_provider)
strands_telemetry.setup_meter(enable_otlp_exporter=True)
strands_telemetry.setup_otlp_exporter().setup_console_exporter()  # Chaining supported

# Create agent (tracing will be enabled automatically)
agent = Agent(
    model="global.anthropic.claude-sonnet-5",
    system_prompt="You are a helpful AI assistant"
)

# Use agent normally
response = agent("What can you help me with?")
```
## 트레이스 구조

Strands는 에이전트의 실행을 그대로 반영하는 계층적 트레이스 구조를 만듭니다.

-   **에이전트 스팬(Agent Span)**: 에이전트 호출 전체를 나타내는 최상위 스팬
    
    -   전체 토큰 사용량과 사이클 수 같은 종합 메트릭을 담습니다
    -   사용자 프롬프트와 최종 응답을 포착합니다
-   **사이클 스팬(Cycle Spans)**: 각 이벤트 루프 사이클에 대한 자식 스팬
    
    -   사고와 추론의 진행 과정을 추적합니다
    -   프롬프트가 응답으로 변환되는 과정을 보여 줍니다
-   **LLM 스팬(LLM Spans)**: 모델 호출 스팬
    
    -   프롬프트, 완성, 토큰 사용량을 담습니다
    -   모델별 매개변수를 포함합니다
-   **도구 스팬(Tool Spans)**: 도구 실행 스팬
    
    -   도구 이름, 매개변수, 결과를 포착합니다
    -   도구 실행 시간을 측정합니다

## 포착되는 속성

Strands 트레이스에는 각 작업의 컨텍스트를 제공하는 풍부한 속성이 포함됩니다.

캐시 토큰 속성 이름

Strands는 캐시 토큰 수를 OpenTelemetry 시맨틱 규칙 이름인 `gen_ai.usage.cache_read.input_tokens`와 `gen_ai.usage.cache_creation.input_tokens`로 내보냅니다. 하위 호환성을 위해 이전 별칭인 `gen_ai.usage.cache_read_input_tokens`와 `gen_ai.usage.cache_write_input_tokens`도 함께 내보냅니다. `OTEL_SEMCONV_STABILITY_OPT_IN="gen_ai_latest_experimental"`로 최신 규칙을 선택하면 별칭은 제외되고 시맨틱 규칙 이름만 내보냅니다.

### 에이전트 수준 속성

| 속성 | 설명 |
| --- | --- |
| `gen_ai.system` | 에이전트 시스템 식별자(“strands-agents”) |
| `gen_ai.agent.name` | 에이전트 이름 |
| `gen_ai.user.message` | 사용자의 최초 프롬프트 |
| `gen_ai.choice` | 에이전트의 최종 응답 |
| `system_prompt` | 에이전트의 시스템 지시문 |
| `gen_ai.request.model` | 에이전트가 사용한 모델 ID |
| `gen_ai.event.start_time` | 에이전트 처리가 시작된 시각 |
| `gen_ai.event.end_time` | 에이전트 처리가 완료된 시각 |
| `gen_ai.usage.prompt_tokens` | 모델이 처리한 프롬프트 토큰의 총합. 캐시 토큰을 별도로 보고하는 프로바이더(Amazon Bedrock, Anthropic 등)의 경우 이 값에는 캐시된 토큰이 포함됩니다 |
| `gen_ai.usage.input_tokens` | `gen_ai.usage.prompt_tokens`와 같은 값이며, 시맨틱 규칙 이름으로 제공됩니다 |
| `gen_ai.usage.completion_tokens` | 완성에 사용된 총 토큰 수 |
| `gen_ai.usage.output_tokens` | `gen_ai.usage.completion_tokens`와 같은 값이며, 시맨틱 규칙 이름으로 제공됩니다 |
| `gen_ai.usage.total_tokens` | 총 토큰 사용량 |
| `gen_ai.usage.cache_read.input_tokens` | 캐시에서 읽은 입력 토큰 수 (참고: 모든 모델 프로바이더가 캐시 토큰을 지원하는 것은 아닙니다. 지원하지 않으면 기본값은 0입니다) |
| `gen_ai.usage.cache_creation.input_tokens` | 캐시에 기록한 입력 토큰 수 (참고: 모든 모델 프로바이더가 캐시 토큰을 지원하는 것은 아닙니다. 지원하지 않으면 기본값은 0입니다) |
| `gen_ai.usage.cache_read_input_tokens` | `gen_ai.usage.cache_read.input_tokens`의 더 이상 사용되지 않는(deprecated) 별칭이며, `gen_ai_latest_experimental`을 설정하면 생략됩니다 |
| `gen_ai.usage.cache_write_input_tokens` | `gen_ai.usage.cache_creation.input_tokens`의 더 이상 사용되지 않는(deprecated) 별칭이며, `gen_ai_latest_experimental`을 설정하면 생략됩니다 |

### 사이클 수준 속성

| 속성 | 설명 |
| --- | --- |
| `event_loop.cycle_id` | 이벤트 루프 사이클의 고유 식별자 |
| `gen_ai.user.message` | 사용자의 최초 프롬프트 |
| `gen_ai.assistant.message` | 이 이벤트 루프 사이클의 형식화된 프롬프트 |
| `gen_ai.event.end_time` | 사이클이 완료된 시각 |
| `gen_ai.choice.message` | 이 사이클에 대한 모델의 응답 |
| `gen_ai.choice.tool.result` | 도구 호출 결과(있는 경우) |

### 모델 호출 속성

| 속성 | 설명 |
| --- | --- |
| `gen_ai.system` | 에이전트 시스템 식별자 |
| `gen_ai.operation.name` | Gen-AI 작업 이름 |
| `gen_ai.agent.name` | 에이전트 이름 |
| `gen_ai.user.message` | 모델에 전송된 형식화된 프롬프트 |
| `gen_ai.assistant.message` | 모델에 전송된 형식화된 어시스턴트 프롬프트 |
| `gen_ai.request.model` | 모델 ID (예: “global.anthropic.claude-sonnet-5”) |
| `gen_ai.event.start_time` | 모델 호출이 시작된 시각 |
| `gen_ai.event.end_time` | 모델 호출이 완료된 시각 |
| `gen_ai.choice` | 모델의 응답(도구 호출이 포함될 수 있음) |
| `gen_ai.usage.prompt_tokens` | 모델이 처리한 프롬프트 토큰의 총합. 캐시 토큰을 별도로 보고하는 프로바이더(Amazon Bedrock, Anthropic 등)의 경우 이 값에는 캐시된 토큰이 포함됩니다 |
| `gen_ai.usage.input_tokens` | `gen_ai.usage.prompt_tokens`와 같은 값이며, 시맨틱 규칙 이름으로 제공됩니다 |
| `gen_ai.usage.completion_tokens` | 완성에 사용된 총 토큰 수 |
| `gen_ai.usage.output_tokens` | `gen_ai.usage.completion_tokens`와 같은 값이며, 시맨틱 규칙 이름으로 제공됩니다 |
| `gen_ai.usage.total_tokens` | 총 토큰 사용량 |
| `gen_ai.usage.cache_read.input_tokens` | 캐시에서 읽은 입력 토큰 수 (참고: 모든 모델 프로바이더가 캐시 토큰을 지원하는 것은 아닙니다. 지원하지 않으면 기본값은 0입니다) |
| `gen_ai.usage.cache_creation.input_tokens` | 캐시에 기록한 입력 토큰 수 (참고: 모든 모델 프로바이더가 캐시 토큰을 지원하는 것은 아닙니다. 지원하지 않으면 기본값은 0입니다) |
| `gen_ai.usage.cache_read_input_tokens` | `gen_ai.usage.cache_read.input_tokens`의 더 이상 사용되지 않는(deprecated) 별칭이며, `gen_ai_latest_experimental`을 설정하면 생략됩니다 |
| `gen_ai.usage.cache_write_input_tokens` | `gen_ai.usage.cache_creation.input_tokens`의 더 이상 사용되지 않는(deprecated) 별칭이며, `gen_ai_latest_experimental`을 설정하면 생략됩니다 |

### 도구 수준 속성

| 속성 | 설명 |
| --- | --- |
| `tool.status` | 실행 상태(success/error) |
| `gen_ai.tool.name` | 호출된 도구의 이름 |
| `gen_ai.tool.call.id` | 도구 호출의 고유 식별자 |
| `gen_ai.operation.name` | Gen-AI 작업 이름 |
| `gen_ai.event.start_time` | 도구 실행이 시작된 시각 |
| `gen_ai.event.end_time` | 도구 실행이 완료된 시각 |
| `gen_ai.choice` | 형식화된 도구 결과 |

## 시각화와 분석

트레이스는 OpenTelemetry와 호환되는 어떤 도구로든 시각화하고 분석할 수 있습니다.

![트레이스 시각화](https://strandsagents.com/_astro/trace_visualization.BIlWqod9_DcbQ.webp)

일반적인 시각화 옵션은 다음과 같습니다.

1.  **Jaeger**: 오픈 소스 엔드 투 엔드 분산 추적
2.  **Langfuse**: 트레이스, 평가, 프롬프트 관리, 메트릭용
3.  **AWS X-Ray**: AWS 기반 애플리케이션용
4.  **Zipkin**: 경량 분산 추적
5.  **Opik**: 멀티 에이전트 시스템의 평가와 최적화용
6.  **Confident AI**: 트레이싱, 온라인 평가, 주석(annotation) 큐용

## 로컬 개발 환경 설정

개발 환경에서는 로컬 컬렉터와 시각화 도구를 빠르게 구성할 수 있습니다.

```bash
# Pull and run Jaeger all-in-one container
docker run -d --name jaeger \
  -e COLLECTOR_ZIPKIN_HOST_PORT=:9411 \
  -e COLLECTOR_OTLP_ENABLED=true \
  -p 6831:6831/udp \
  -p 6832:6832/udp \
  -p 5778:5778 \
  -p 16686:16686 \
  -p 4317:4317 \
  -p 4318:4318 \
  -p 14250:14250 \
  -p 14268:14268 \
  -p 14269:14269 \
  -p 9411:9411 \
  jaegertracing/all-in-one:latest
```

그런 다음 [http://localhost:16686](http://localhost:16686)에서 Jaeger UI에 접속해 트레이스를 확인하세요.

스팬을 점검하기 위해 콘솔 내보내기를 설정할 수도 있습니다.
```python
from strands.telemetry import StrandsTelemetry

StrandsTelemetry().setup_console_exporter()
```
## 고급 설정

### 샘플링 제어

트래픽이 많은 애플리케이션에서는 트레이스를 샘플링하여 내보내는 데이터의 양을 줄이세요. 기본 [OpenTelemetry 환경](https://opentelemetry.io/docs/specs/otel/configuration/sdk-environment-variables/) 변수로 샘플링을 제어합니다.

```bash
# Example: Sample 50% of traces
export OTEL_TRACES_SAMPLER="traceidratio"
export OTEL_TRACES_SAMPLER_ARG="0.5"
```

### 사용자 정의 속성 추적

어떤 스팬에든 사용자 정의 속성을 추가할 수 있습니다.
```python
agent = Agent(
    system_prompt="You are a helpful assistant that provides concise responses.",
    tools=[http_request, calculator],
    trace_attributes={
        "session.id": "abc-1234",
        "user.id": "user-email-example@domain.com",
        "tags": [
            "Agent-SDK",
            "Okatank-Project",
            "Observability-Tags",
        ]
    },
)
```
### 배기지(Baggage) 전파

배기지 속성은 W3C `baggage` 헤더를 통해 프로세스 경계를 넘어 키-값 쌍을 전파합니다. 트레이스 속성과 달리 배기지는 기본적으로 스팬에 기록되지 않습니다. OTel 컨텍스트를 통해 전달되며 다운스트림 서비스에서 사용할 수 있습니다.
`Agent`에 `baggage_attributes`를 전달합니다.

```python
agent = Agent(
    system_prompt="You are a helpful assistant.",
    baggage_attributes={
        "tenant.id": "acme",
        "env": "production",
    },
)
```

배기지를 스팬에도 기록하고 싶다면 배기지 스팬 프로세서를 활성화하세요. 배기지 키를 받아 일치하는 항목만 기록하도록 true를 반환하는 조건 함수(predicate) 또는 그 목록을 전달합니다.
`StrandsTelemetry`에서 `setup_baggage_processor()`를 호출합니다.

```python
from strands.telemetry import StrandsTelemetry

strands_telemetry = StrandsTelemetry()
strands_telemetry.setup_otlp_exporter()
strands_telemetry.setup_baggage_processor(lambda key: key in {"tenant.id", "env"})
```

`strands-agents[otel]` extra가 필요합니다.

주의

조건 함수가 없으면 인바운드 `baggage` 요청 헤더에서 추출된 값을 포함해 *모든* 배기지 항목이 모든 스팬에 기록됩니다.

### 사용자 정의 스팬

구성된 트레이서에 접근해 자동 계측된 스팬과 함께 직접 사용자 정의 스팬을 만들 수 있습니다.
```python
from opentelemetry import trace

# Get your configured tracer to optionally create your own custom spans
tracer = trace.get_tracer(__name__)
with tracer.start_as_current_span("my-custom-operation") as span:
    span.set_attribute("custom.key", "value")
    # ... do work ...
```
팁

`trace.get_tracer()`는 전역 트레이서 프로바이더를 사용합니다. 사용자 정의 프로바이더 없이 `StrandsTelemetry()`를 사용하면 자동으로 전역으로 등록되므로, 사용자 정의 스팬이 에이전트의 자동 계측 스팬과 같은 프로바이더를 사용합니다.

### 소스 코드에서 익스포터 설정하기
`StrandsTelemetry().setup_console_exporter()`와 `StrandsTelemetry().setup_otlp_exporter()` 메서드는 각각 OpenTelemetry의 [`ConsoleSpanExporter`](https://opentelemetry-python.readthedocs.io/en/latest/sdk/trace.export.html#opentelemetry.sdk.trace.export.ConsoleSpanExporter)와 [`OTLPSpanExporter`](https://opentelemetry-python.readthedocs.io/en/latest/exporter/otlp/otlp.html#opentelemetry.exporter.otlp.proto.http.trace_exporter.OTLPSpanExporter) 초기화 함수에 전달되는 키워드 인자를 받습니다. 이를 통해 Python 코드에서 로그 줄을 파일에 저장하거나 OTLP 엔드포인트를 설정할 수 있습니다.

```python
from os import linesep
from strands.telemetry import StrandsTelemetry

strands_telemetry = StrandsTelemetry()

# Save telemetry to a local file and configure the serialization format
logfile = open("my_log.jsonl", "wt")
strands_telemetry.setup_console_exporter(
    out=logfile,
    formatter=lambda span: span.to_json() + linesep,
)
# ... your agent-running code goes here ...
logfile.close()

# Configure OTLP endpoints programmatically
strands_telemetry.setup_otlp_exporter(
    endpoint="http://collector.example.com:4318",
    headers={"key1": "value1", "key2": "value2"},
)
```

허용되는 인자에 대한 자세한 내용은 [OpenTelemetry API 문서](https://opentelemetry-python.readthedocs.io)의 `ConsoleSpanExporter`와 `OTLPSpanExporter`를 참고하세요.

## 모범 사례

1.  **적절한 상세 수준 사용**: 충분한 정보를 포착하는 것과 과도한 데이터를 피하는 것 사이에서 균형을 맞춥니다
2.  **비즈니스 컨텍스트 추가**: 고객 ID나 거래 금액 같은 비즈니스 관련 속성을 포함합니다
3.  **샘플링 구현**: 트래픽이 많은 애플리케이션에서는 샘플링으로 데이터 양을 줄입니다
4.  **민감한 데이터 보호**: 트레이스에 개인 식별 정보(PII)나 민감한 정보를 포착하지 않도록 합니다
5.  **로그 및 메트릭과 연관 짓기**: 트레이스 ID를 사용해 트레이스를 해당하는 로그와 연결합니다
6.  **스토리지 비용 모니터링**: 트레이스가 생성하는 데이터 양에 유의합니다

## 자주 발생하는 문제와 해결 방법

| 문제 | 해결 방법 |
| --- | --- |
| 트레이스가 보이지 않음 | 컬렉터 엔드포인트가 올바르고 접근 가능한지 확인합니다 |
| 과도한 데이터 양 | 샘플링을 구현하거나 특정 스팬 타입을 필터링합니다 |
| 불완전한 트레이스 | 워크플로의 모든 서비스가 올바르게 계측되어 있는지 확인합니다 |
| 높은 지연 시간 | 배치 처리와 비동기 내보내기 사용을 고려합니다 |
| 컨텍스트 누락 | 컨텍스트 전파를 사용해 서비스 간에 트레이스 컨텍스트를 유지합니다 |

## 예제: 엔드 투 엔드 트레이싱

이 예제는 에이전트 상호작용의 전체 트레이스를 포착하는 방법을 보여 줍니다.
```python
from strands import Agent
from strands.telemetry import StrandsTelemetry
import os

os.environ["OTEL_EXPORTER_OTLP_ENDPOINT"] = "http://localhost:4318"
strands_telemetry = StrandsTelemetry()
strands_telemetry.setup_otlp_exporter()      # Send traces to OTLP endpoint
strands_telemetry.setup_console_exporter()   # Print traces to console

# Create agent
agent = Agent(
    model="global.anthropic.claude-sonnet-5",
    system_prompt="You are a helpful AI assistant"
)

# Execute a series of interactions that will be traced
response = agent("Find me information about Mars. What is its atmosphere like?")
print(response)

# Ask a follow-up that uses tools
response = agent("Calculate how long it would take to travel from Earth to Mars at 100,000 km/h")
print(response)

# Each interaction creates a complete trace that can be visualized in your tracing tool
```
## CloudWatch X-Ray로 트레이스 전송하기

트레이스, 메트릭, 로그를 CloudWatch로 전송하는 방법은 여러 가지가 있습니다. 자세한 내용과 설정은 다음 페이지를 참고하세요.

1.  [AWS Distro for OpenTelemetry Collector](https://aws-otel.github.io/docs/getting-started/x-ray#configuring-the-aws-x-ray-exporter)
2.  [AWS CloudWatch OpenTelemetry 사용자 가이드](https://docs.aws.amazon.com/AmazonCloudWatch/latest/monitoring/CloudWatch-OpenTelemetry-Sections.html)

-   CloudWatch에서 Transaction Search가 활성화되어 있는지 확인하세요.

## 서드파티 관측성 백엔드

Strands는 표준 OpenTelemetry 스팬을 내보내므로 이미 사용 중인 관측성 백엔드로 보낼 수 있습니다. OTLP 엔드포인트와 헤더([환경 변수](#environment-variables) 참고)를 사용하는 프로바이더에 맞게 설정하거나, 프로바이더가 제공하는 Strands 전용 가이드를 따르세요.

Langfuse, Arize Phoenix, Braintrust, LangSmith, Confident AI처럼 Strands 통합이 있는 백엔드와 지원 언어, 각 프로바이더 가이드 링크는 [통합 페이지의 관측성 섹션](https://strandsagents.com/integrations/?type=observability/)을 참고하세요.

OpenTelemetry와 호환되는 백엔드라면 모두 같은 방식으로 동작합니다. Strands는 특정 프로바이더를 요구하지 않으므로 도입하더라도 기존 트레이싱 구성을 그대로 유지할 수 있습니다.

## 관련 페이지

- [원격 트레이스 평가하기](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/trace_providers/) (공유 태그 1개)
- [메트릭](metrics.md) (공유 태그 1개)
- [관측성](observability.md) (공유 태그 1개)
- [에이전트 관찰하기](https://strandsagents.com/docs/user-guide/sdk/observability-evaluation/observability-evaluation/) (공유 태그 1개)
- [Task 데코레이터](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/eval_task/) (공유 태그 1개)
- [양방향 스트리밍 관측성](../bidi/observability.md) (공유 태그 1개)
- [로깅](logs.md) (공유 태그 1개)
- [프로덕션에서 에이전트 운영하기](../deploy/operating-agents-in-production.md) (공유 태그 1개)
- [근본 원인 분석](https://strandsagents.com/docs/user-guide/evals-sdk/detectors/root_cause_analysis/) (공유 태그 1개)
- [세션 진단](https://strandsagents.com/docs/user-guide/evals-sdk/detectors/diagnosis/) (공유 태그 1개)
