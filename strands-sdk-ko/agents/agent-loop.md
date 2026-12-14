> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/agent-loop/

# 에이전트 루프

언어 모델은 질문에 답할 수 있습니다. 에이전트는 *행동할 수* 있습니다. 이 차이를 가능하게 하는 것이 에이전트 루프(agent loop)입니다.

모델이 학습만으로는 완전히 해결할 수 없는 요청을 받으면 파일 읽기, 데이터베이스 질의, API 호출, 코드 실행처럼 외부 세계에 접근해야 합니다. 에이전트 루프는 이를 가능하게 하는 오케스트레이션 계층입니다. 여러 단계, 외부 정보, 실제 세계에 대한 부수 효과가 필요한 문제를 모델이 다룰 수 있도록 추론과 행동의 사이클을 관리합니다.

이것은 PyPI에서는 `strands-agents`, npm에서는 `@strands-agents/sdk`로 설치하는 Strands Agents SDK의 기초 개념이며, 다른 모든 것이 이를 토대로 구축됩니다. 이 루프에는 프로덕션 에이전트에 필요한 제어 기능이 함께 제공됩니다.

-   [호출 제한(Invocation limits)](#invocation-limits)은 한 번의 호출이 사용할 수 있는 턴 수와 토큰 수에 상한을 둡니다
-   [취소(Cancellation)](#cancellation)는 실행 중인 에이전트를 루프 도중에 중지합니다
-   [중단 사유(Stop reasons)](#stop-reasons)는 루프가 종료된 이유를 알려 줍니다
-   [동시 호출(Concurrent invocations)](#concurrent-invocations)은 하나의 에이전트를 여러 대화에 동시에 사용할 수 있게 합니다
-   [훅(Hooks)](hooks.md)은 모든 단계를 가로채고, [재시도 전략](retry-strategies.md)은 모델 및 도구 오류에서 복구합니다

## 루프의 동작 방식

에이전트 루프는 단순한 원리로 동작합니다. 모델을 호출하고, 모델이 도구(tool)를 사용하려는지 확인하고, 그렇다면 도구를 실행한 뒤 결과와 함께 모델을 다시 호출합니다. 모델이 최종 응답을 생성할 때까지 이를 반복합니다.

> **다이어그램:** 에이전트 루프입니다. 요청이 모델로 전달됩니다. 모델이 도구를 요청하는 동안 에이전트는 도구를 실행하고 결과를 모델에 다시 보내며, 매 반복마다 대화 히스토리가 늘어납니다. 모델이 도구 호출을 하지 않으면 그 메시지가 응답이 됩니다.

이 다이어그램은 루프의 핵심인 재귀적 구조를 보여 줍니다. 모델이 추론하고 도구를 선택하면 도구가 실행되고, 그 결과가 다시 모델로 들어가 또 한 번의 추론이 이루어집니다. 이 사이클은 모델이 응답하기에 충분한 정보를 얻었다고 판단할 때까지 계속됩니다.

루프가 실행되는 동안 컨텍스트가 누적됩니다. 각 반복은 대화 히스토리에 추가되므로, 모델은 원래 요청뿐 아니라 자신이 호출한 모든 도구와 받은 모든 결과를 봅니다. 이렇게 커지는 컨텍스트 덕분에 모델이 여러 단계에 걸쳐 추론할 수 있습니다.

## 구체적인 예

코드베이스에서 보안 취약점을 분석하라는 요청을 생각해 보십시오. 이는 모델이 기억만으로 할 수 있는 일이 아닙니다. 파일을 읽고, 코드를 검색하고, 발견한 내용을 종합할 수 있는 에이전트가 필요합니다. 에이전트 루프는 연속된 반복으로 이를 처리합니다.

1.  모델이 코드베이스를 분석하라는 요청을 받습니다. 먼저 구조를 파악해야 하므로, 저장소 루트를 입력으로 하는 파일 목록 도구를 요청합니다.
    
2.  이제 모델은 컨텍스트에서 디렉터리 구조를 봅니다. 주요 애플리케이션 진입점을 식별하고, 이를 살펴보기 위해 파일 읽기 도구를 요청합니다.
    
3.  모델이 애플리케이션 코드를 봅니다. 데이터베이스 쿼리를 발견하고 SQL 인젝션 가능성을 확인하기 위해 데이터베이스 모듈을 살펴보기로 합니다. 파일 읽기 도구를 다시 요청합니다.
    
4.  모델이 데이터베이스 모듈을 보고 취약점을 발견합니다. 사용자 입력이 SQL 쿼리에 그대로 이어 붙여지고 있습니다. 영향 범위를 평가하기 위해 취약한 함수의 모든 호출 지점을 찾는 코드 검색 도구를 요청합니다.
    
5.  모델이 검색 결과에서 12개의 호출 지점을 봅니다. 이제 필요한 것을 모두 갖췄습니다. 다른 도구를 요청하는 대신 취약점, 영향을 받는 위치, 해결 단계를 상세히 설명하는 보고서라는 최종 응답을 생성합니다.
    

각 반복은 같은 패턴을 따랐습니다. 모델이 컨텍스트를 받고, 행동할지 응답할지 결정하고, 루프를 계속하거나 종료했습니다. 핵심은 모델이 작업에 대한 자신의 이해가 발전함에 따라 이러한 결정을 자율적으로 내렸다는 점입니다.

## 메시지와 대화 히스토리

메시지는 사용자(user)와 어시스턴트(assistant)라는 두 역할로 에이전트 루프를 흐릅니다. 각 메시지에는 다양한 형태의 콘텐츠가 담길 수 있습니다.

**사용자 메시지**에는 최초 요청과 후속 지시가 담깁니다. 사용자 메시지 콘텐츠에는 다음이 포함될 수 있습니다.

-   사용자의 텍스트 입력
-   이전 도구 실행의 도구 결과
-   파일, 이미지, 오디오, 비디오 같은 미디어

**어시스턴트 메시지**는 모델의 출력입니다. 어시스턴트 메시지 콘텐츠에는 다음이 포함될 수 있습니다.

-   사용자를 위한 텍스트 응답
-   실행 시스템을 위한 도구 사용 요청
-   추론 흔적(reasoning traces, 모델이 지원하는 경우)

대화 히스토리는 루프 반복 전반에 걸쳐 이 세 가지 메시지 유형을 모두 누적합니다. 이 히스토리는 작업에 대한 모델의 작업 메모리입니다. 대화 매니저(conversation manager)는 가장 관련성 높은 정보를 보존하면서 이 히스토리가 모델의 컨텍스트 윈도우 안에 머물도록 전략을 적용합니다. 사용 가능한 전략에 대한 자세한 내용은 [대화 관리](conversation-management.md)를 참고하십시오.

## 도구 실행

모델이 도구를 요청하면 실행 시스템은 도구의 스키마에 대해 요청을 검증하고, 레지스트리에서 도구를 찾고, 오류 처리와 함께 실행한 뒤, 결과를 도구 결과 메시지로 포맷합니다.

실행 시스템은 성공 결과와 실패를 모두 캡처합니다. 도구가 실패하면 루프를 종료시키는 예외를 던지는 대신, 오류 정보가 오류 결과로 모델에 전달됩니다. 이렇게 하면 모델이 복구하거나 대안을 시도할 기회를 얻습니다.

## 루프 라이프사이클

에이전트 루프에는 명확하게 정의된 진입점과 종료점이 있습니다. 이를 이해하면 에이전트의 동작을 예측하고 엣지 케이스를 처리하는 데 도움이 됩니다.

아래의 중단 사유, 호출 제한, 취소를 한곳에 모아 실제 예제와 함께 설명한 내용은 [프로덕션 라이프사이클 제어](lifecycle-controls.md)를 참고하십시오.

### 루프 시작

에이전트가 요청을 받으면 도구를 등록하고, 대화 매니저를 설정하고, 메트릭 수집을 준비하면서 초기화합니다. 사용자의 입력은 대화 히스토리의 첫 번째 메시지가 되고, 루프의 첫 번째 반복이 시작됩니다.

### 중단 사유(Stop Reasons)

각 모델 호출은 다음에 무슨 일이 일어날지를 결정하는 중단 사유(stop reason)와 함께 끝납니다.

-   **턴 종료(End turn)** (`end_turn`): 모델이 응답을 마쳤고 더 이상 취할 행동이 없습니다. 정상적인 성공 종료입니다. 루프가 종료되고 모델의 최종 메시지를 반환합니다.
-   **도구 사용(Tool use)** (`tool_use`): 모델이 계속하기 전에 하나 이상의 도구를 실행하려고 합니다. 루프는 요청된 도구를 실행하고, 결과를 대화 히스토리에 추가한 뒤, 모델을 다시 호출합니다.
-   **취소됨(Cancelled)** (`cancelled`): `agent.cancel()`을 통해 에이전트가 외부에서 중지되었습니다. 아래의 [취소](#cancellation)를 참고하십시오.
-   **턴 제한(Limit turns)** (`limit_turns`): 호출당 턴 예산이 소진되었습니다. [호출 제한](#invocation-limits)을 참고하십시오.
-   **총 토큰 제한(Limit total tokens)** (`limit_total_tokens`): 누적 토큰 예산이 소진되었습니다. [호출 제한](#invocation-limits)을 참고하십시오.
-   **출력 토큰 제한(Limit output tokens)** (`limit_output_tokens`): 출력 토큰 예산이 소진되었습니다. [호출 제한](#invocation-limits)을 참고하십시오.
-   **구조화된 출력 시도 제한(Limit structured output attempts)** (`limit_structured_output_attempts`): 모델이 허용된 횟수만큼 구조화된 출력(structured output)을 생성하지 못했습니다. [시도 횟수 제한](structured-output-behavior.md#limit-attempts)을 참고하십시오.
-   **최대 토큰(Max tokens)** (`max_tokens`): 모델의 응답이 토큰 제한에 도달하여 잘렸습니다. 현재 루프 안에서는 복구할 수 없습니다. 모델은 부분 응답에서 이어서 계속할 수 없으며, 루프는 오류와 함께 종료됩니다.
-   **중단 시퀀스(Stop sequence)** (`stop_sequence`): 모델이 설정된 중단 시퀀스를 만났습니다. 턴 종료와 마찬가지로 루프가 정상적으로 종료됩니다.
-   **콘텐츠 필터링됨(Content filtered)** (`content_filtered`): 안전 메커니즘에 의해 응답이 차단되었습니다.
-   **가드레일 개입(Guardrail intervention)** (`guardrail_intervened`): 가드레일 정책이 생성을 중단시켰습니다.

제한 관련 중단 사유는 예산이 정상적으로 소진되었음을 나타냅니다. 에이전트의 메시지 히스토리는 유효한 상태로 유지되며, 더 높은 예산이나 다른 프롬프트로 다시 호출할 수 있습니다.

콘텐츠 필터링과 가드레일 개입은 모두 루프를 종료시키며, 애플리케이션 요구 사항에 맞게 처리해야 합니다.

### 루프 확장

에이전트는 주요 지점에서 라이프사이클 이벤트를 내보냅니다. 각 호출의 전후, 각 모델 호출의 전후, 각 도구 실행의 전후입니다. 이러한 이벤트를 통해 핵심 루프 로직을 변경하지 않고도 관찰, 메트릭 수집, 동작 수정을 할 수 있습니다. 이 이벤트를 구독하는 방법은 [훅](hooks.md)을 참고하십시오.

### 취소(Cancellation)

`agent.cancel()` 메서드는 클라이언트 연결 끊김, 타임아웃, UI의 "중지" 버튼 등 외부에서 루프를 중지하는 방법을 제공합니다. `cancel()`을 호출하면 에이전트가 주요 체크포인트에서 확인하는 내부 신호가 설정됩니다. 취소 신호는 호출이 완료되면 자동으로 해제되므로 에이전트를 즉시 재사용할 수 있습니다.
에이전트는 네 개의 체크포인트에서 취소 여부를 확인합니다.

| 체크포인트 | 동작 | 비고 |
| --- | --- | --- |
| 모델 응답 스트리밍 | 부분 출력이 폐기됩니다 | 모델이 최종 메타데이터 이벤트를 보내기 전에 스트림이 닫히므로 사용량 메트릭이 정확하지 않을 수 있습니다 |
| 도구 실행 전 | 유효한 대화 상태를 유지하기 위해 도구 호출을 건너뛰고 오류 결과를 추가합니다 |  |
| MCP 도구 실행 중 | 공유 MCP 세션을 닫지 않고 진행 중인 MCP 요청을 취소합니다 | 원격 취소는 최선의 노력(best-effort)으로 수행됩니다. 서버가 취소를 확인하지 않아도 에이전트는 로컬에서 중지됩니다 |
| 도구 실행 후 | 에이전트가 다음 모델 호출 전에 중지합니다 | MCP가 아닌 도구는 취소가 감지되기 전에 완료됩니다 |

에이전트는 `stop_reason="cancelled"`인 결과를 반환합니다. `cancel()`은 스레드 안전(thread-safe)하며 멱등(idempotent)입니다. 여러 번 또는 여러 스레드에서 호출해도 안전합니다.

```python
import threading
import time

from strands import Agent

def timeout_watchdog(agent: Agent, timeout: float) -> None:
    """Cancel the agent after a timeout period."""
    time.sleep(timeout)
    agent.cancel()

agent = Agent()

# Cancel from a background thread after 30 seconds
watchdog = threading.Thread(target=timeout_watchdog, args=(agent, 30.0))
watchdog.start()

result = agent("Analyze this large dataset")
watchdog.join()

if result.stop_reason == "cancelled":
    print("Agent was cancelled due to timeout")
```

#### 외부 취소 신호

`cancel_signal` 파라미터를 통해 자체 `threading.Event`를 `__call__()`, `invoke_async()`, `stream_async()`에 전달할 수도 있습니다. 에이전트는 내부 신호와 외부 이벤트를 모두 관찰하므로, `agent.cancel()`과 외부 신호가 각각 독립적으로 취소를 일으킬 수 있습니다. 에이전트는 호출자의 이벤트를 설정하거나 해제하지 않으며, 이미 설정된 이벤트는 첫 번째 체크포인트에서 호출을 취소합니다. 이는 선언적 타임아웃, 여러 에이전트 간 신호 공유, 클라이언트 연결 끊김 시 프레임워크 주도의 취소에 유용합니다. 알아 두어야 할 두 가지 비용이 있습니다. 첫째, 첫 번째 체크포인트가 모델 스트리밍 내부에 있으므로, 호출 전에 설정된 이벤트도 사용자 턴을 기록하고 모델 요청을 한 번 보낸 뒤 중단할 수 있습니다. 둘째, 에이전트는 폴링(최대 약 50ms 지연이며 `as_tool()` 중첩 수준마다 누적됨)으로 이벤트를 관찰하므로, 한 폴링 구간 안에서 설정되었다가 해제된 이벤트는 놓치게 됩니다. 이벤트는 호출 사이에만 해제하십시오.

```python
import threading

from strands import Agent

agent = Agent()

cancel_signal = threading.Event()
threading.Timer(30.0, cancel_signal.set).start()  # declarative timeout

result = agent("Analyze this large dataset", cancel_signal=cancel_signal)

if result.stop_reason == "cancelled":
    print("Agent was cancelled due to timeout")
```

이 신호는 모델 프로바이더에도 전달되어, 프로바이더가 응답이 계속 진행되도록 두지 않고 진행 중인 요청을 중단할 수 있습니다. 지원 여부는 프로바이더에 따라 다릅니다. Bedrock은 다음 청크 경계에서 스트리밍 응답을 닫지만, 아직 헤더를 반환하지 않은 요청이나 비스트리밍(`streaming=False`) 호출은 중단할 수 없습니다. 신호를 무시하는 프로바이더도 SDK의 청크 사이 체크포인트에서 취소됩니다.

#### 도구 실행 중 취소

SDK는 도구 호출 전과 호출 사이에 자동으로 취소 여부를 확인합니다(위의 체크포인트 참고). 도구가 일단 실행되면 취소는 **협력적(cooperative)**입니다. 실행 도중에는 도구 자신만 응답할 수 있습니다. 도구는 단계 사이에 `tool_context.cancel_signal.is_set()`을 폴링하거나, `tool_context.cancel_signal`을 이를 받는 API(예: `MCPClient.call_tool_async`)에 전달하는 방식으로 참여할 수 있습니다. 도구가 둘 다 하지 않으면 끝까지 실행되며, 에이전트는 도구가 반환된 후 취소 처리를 재개합니다. `as_tool()`을 통해 도구로 사용되는 에이전트는 부모의 신호를 자동으로 받으므로, 부모를 취소하면 위임된 에이전트도 취소됩니다.

```python
from strands import tool
from strands.types.tools import ToolContext

@tool(context=True)
def long_job(tool_context: ToolContext) -> str:
    """Do chunked work."""
    for chunk in chunks:
        if tool_context.cancel_signal.is_set():
            return "cancelled"
        process(chunk)
    return "done"
```

취소는 사람의 입력을 기다리며 일시 중지하는 것이 아니라 에이전트를 완전히 중지한다는 점에서 [인터럽트(interrupt)](../interrupts.md)와 다릅니다. 인터럽트는 에이전트가 중단된 지점에서 재개할 수 있지만, 취소는 그렇지 않습니다.

### 호출 제한(Invocation Limits)

한 번의 호출에서 에이전트가 수행하는 작업량에 상한을 두려면 `limits` 객체를 전달하십시오. 턴(루프 반복), 출력 토큰, 총 토큰, [실패한 구조화된 출력 시도](structured-output-behavior.md#limit-attempts)를 제한할 수 있습니다. 각 항목은 선택 사항입니다.

장시간 실행되거나 자율적인 에이전트에는 턴 제한, 총 토큰 제한 또는 둘 다를 설정하십시오. 제한을 전달하지 않으면 어떤 제한도 적용되지 않으므로, 에이전트는 모델이 도구 요청을 멈출 때까지 계속 진행하며, 매 턴마다 지금까지의 대화를 다시 전송합니다. 프롬프트 캐싱은 이 재전송을 더 저렴하게 만들지만, 캐시된 토큰도 총 토큰 제한에 포함됩니다.
```python
from strands import Agent

agent = Agent()

result = agent(
    "Summarize this document",
    limits={
        "turns": 5,
        "output_tokens": 2000,
        "total_tokens": 10000,
    },
)

if result.stop_reason == "limit_turns":
    print("Hit turn budget")
elif result.stop_reason == "limit_total_tokens":
    print("Hit token budget")
```

같은 파라미터가 `invoke_async` 및 `stream_async`에서도 동작합니다. 각 상한은 양의 `int`여야 합니다.

토큰 제한은 이 에이전트 자신의 모델 호출만 집계합니다. 도구로 호출되는 에이전트와 대화 매니저의 요약 호출은 이러한 제한 밖에서 실행되며 합산되지 않습니다. 도구로 사용되는 에이전트에 제한을 두려면, 직접 작성한 도구에서 그 에이전트를 호출하고 해당 호출에 `limits`를 전달하십시오.

제한은 호출 도중이 아니라 각 루프 반복의 시작 시점에 확인됩니다. 한 턴이 토큰 예산을 초과할 수 있지만, 확인은 다음 턴이 시작되기 전에 이루어집니다. 이전 턴에서 요청된 도구는 제한 확인이 이루어지기 전에 항상 끝까지 실행됩니다. 에이전트의 메시지 히스토리는 유효하고 다시 호출 가능한 상태로 유지됩니다.

제한은 현재 호출에만 적용됩니다. 재사용되는 에이전트는 각 호출을 새 카운터로 시작합니다.

총 토큰 제한은 각 모델 호출이 보고하는 총 토큰을 합산합니다. Amazon Bedrock, Anthropic, OpenAI, Google Gemini에서는 이 총계가 프롬프트 캐시 읽기와 쓰기를 전부 포함하므로, 캐시된 턴도 캐시되지 않은 턴만큼 제한을 소모합니다. 이 제한은 비용이 아니라 토큰을 제한합니다. 대신 매 턴에 더 적게 보내려면 [컨텍스트 관리](../context-management.md)를 참고하십시오.

여러 상한이 동시에 초과되면 보고되는 중단 사유는 우선순위 순서(턴, 총 토큰, 출력 토큰)를 따릅니다.

## 동시 호출(Concurrent Invocations)

때로는 재시도된 API 호출, 중복 제출된 폼, 우연히 같은 에이전트를 공유하는 두 웹 요청처럼 하나 이상의 요청이 동시에 같은 에이전트 인스턴스를 대상으로 하기도 합니다.
에이전트는 각 호출이 실행되는 동안 대화 히스토리를 변경하므로, 기본적으로 한 번에 하나의 호출만 처리하고 겹치는 호출은 거부합니다. `concurrent_invocation_mode` 생성자 파라미터가 이 동작을 제어합니다. 이 파라미터는 `ConcurrentInvocationMode` 열거형을 받으며, `THROW`(기본값) 또는 `UNSAFE_REENTRANT` 중 하나입니다.

기본 `THROW` 모드에서는 이미 실행 중인 에이전트를 호출하면 `ConcurrencyException`이 발생합니다.

```python
from strands import Agent
from strands.types.exceptions import ConcurrencyException

agent = Agent()

try:
    result = agent("Summarize this report")
except ConcurrencyException:
    # Another invocation is already running on this agent instance
    ...
```

대부분의 애플리케이션에서는 이 동작이 원하는 것입니다. 에이전트 인스턴스 하나는 대화 하나에 대응하며, 호출이 겹치도록 허용하면 메시지가 뒤섞여 히스토리가 손상됩니다.

#### 재시도된 요청 중복 제거

아직 실행 중인 요청에 대한 재시도가 도착했을 때는 오류를 내거나 작업을 두 번 시작하는 것보다 원래 요청의 결과를 반환하는 편이 낫습니다. 논리적 요청을 식별하기 위해 어떤 호출 메서드(`__call__`, `invoke_async`, `stream_async`)에든 `idempotency_token`을 전달하십시오. 예: `agent("Process order 1234", idempotency_token="order-1234")`.

같은 토큰을 가진 호출이 이미 진행 중이면, 새 호출은 원래 호출을 기다렸다가 동일한 `AgentResult`를 반환합니다. 토큰은 동등성으로 비교되므로 주문 ID, 요청 UUID, 프롬프트 문자열 자체 등 안정적인 식별자라면 무엇이든 사용할 수 있습니다.

호출이 진행 중인 동안 토큰이 다르면 새 호출은 `ConcurrencyException`을 발생시킵니다. 중복 제거는 토큰이 일치할 때만 적용됩니다.

중복 제거된 호출은 원래 호출의 스트리밍 이벤트가 아니라 최종 결과만 받습니다. 해당 호출의 `callback_handler`는 그 결과와 함께 한 번 실행되므로, 출력 소비자가 빈손으로 남지 않습니다.

원래 호출이 결과를 생성하지 않고 끝나는 경우(예: 진행 중 취소됨), 대기 중이던 호출은 재시도 여부를 결정할 수 있도록 `IdempotencyAbortedError`를 발생시킵니다.

```python
from strands import Agent
from strands.types.exceptions import IdempotencyAbortedError

agent = Agent()

try:
    result = agent("Process order 1234", idempotency_token="order-1234")
except IdempotencyAbortedError:
    # The original was aborted before producing a result
    ...
```

#### 동시 호출 허용하기

하나의 에이전트에서 여러 호출을 동시에 실행하려면 에이전트를 생성할 때 동시성 모드를 설정하십시오.

```python
from strands import Agent
from strands.types.agent import ConcurrentInvocationMode

agent = Agent(concurrent_invocation_mode=ConcurrentInvocationMode.UNSAFE_REENTRANT)
```

이렇게 하면 단일 호출 보호가 완전히 제거됩니다. 겹치는 호출은 예외를 발생시키지도 중복 제거되지도 않으며, 멱등성 토큰은 무시됩니다. 대화 히스토리가 동시 변경으로부터 보호되지 않으므로 호출이 뒤섞이면 히스토리가 손상될 수 있습니다. 각 호출이 격리된 상태에서 동작하거나 동기화를 직접 처리하는 경우에만 사용하십시오. 독립적인 작업을 병렬로 실행하려면 하나를 공유하는 것보다 작업마다 별도의 에이전트를 두는 것이 더 안전합니다.
## 흔한 문제

### 컨텍스트 윈도우 고갈

각 루프 반복은 대화 히스토리에 메시지를 추가합니다. 많은 도구 호출이 필요한 복잡한 작업에서는 이 히스토리가 모델의 컨텍스트 윈도우를 초과할 수 있습니다. 이렇게 되면 에이전트는 계속 진행할 수 없습니다.

증상으로는 모델 프로바이더가 입력 길이에 대한 오류를 반환하거나, 관련성이 낮은 이전 메시지로 컨텍스트가 채워지면서 모델 성능이 저하되는 것이 있습니다.

해결 방법:

-   도구 출력의 장황함을 줄이십시오. 전체 데이터 대신 요약이나 관련 발췌를 반환하십시오.
-   도구 스키마를 단순화하십시오. 깊게 중첩된 스키마는 도구 구성과 모델의 추론 모두에서 토큰을 소비합니다.
-   적절한 전략으로 대화 매니저를 구성하십시오. 기본 슬라이딩 윈도우 전략은 많은 애플리케이션에서 동작하지만, 장시간 실행되는 작업에는 요약이나 커스텀 방식이 필요할 수 있습니다. 사용 가능한 옵션은 [대화 관리](conversation-management.md)를 참고하십시오.
-   큰 작업을 하위 작업으로 분해하여 각각을 새로운 컨텍스트에서 처리하십시오.

### 부적절한 도구 선택

모델이 일관되게 잘못된 도구를 고른다면 문제는 대개 모호한 도구 설명입니다. 모델의 관점에서 설명을 검토하십시오. 두 도구의 설명이 겹치면 모델은 둘 중 하나를 선택할 근거가 없습니다. 효과적인 설명을 작성하는 방법은 [커스텀 도구 만들기](../tools/custom-tools.md#write-effective-tool-descriptions)를 참고하십시오.

### MaxTokensReachedException

모델의 응답이 설정된 토큰 제한을 초과하면 루프는 `MaxTokensReachedException`을 발생시킵니다. 이는 일반적으로 다음과 같은 경우에 발생합니다.

-   모델이 비정상적으로 긴 응답을 생성하려고 하는 경우
-   컨텍스트 윈도우가 거의 가득 차서 응답을 위한 공간이 부족한 경우
-   도구 결과로 인해 대화가 토큰 제한에 근접한 경우

컨텍스트 크기를 줄이거나, 토큰 제한을 늘리거나, 작업을 더 작은 단계로 나누어 이 예외를 처리하십시오.

## 다음 단계

에이전트 루프는 실행의 기본 단위(primitive)입니다. 더 높은 수준의 패턴이 이를 토대로 구축됩니다.

-   일관성 있는 장기 상호작용을 유지하는 [대화 관리](conversation-management.md) 전략
-   에이전트 동작을 관찰, 수정, 확장하기 위한 [훅](hooks.md)
-   에이전트가 공유 도구나 메시지 전달을 통해 조율하는 멀티 에이전트 아키텍처
-   복잡한 작업에서 에이전트 성능을 평가하는 평가 프레임워크

루프를 깊이 이해하면 이러한 고급 패턴에 더 쉽게 접근할 수 있습니다. 명확한 도구 계약, 누적되는 컨텍스트, 정해진 경계 안에서의 자율적 의사 결정이라는 동일한 원칙이 모든 수준에 적용됩니다.

## 관련 페이지

- [훅 이벤트](hooks-events.md) (공유 태그 3개)
- [훅](hooks.md) (공유 태그 3개)
- [인터럽트](../interrupts.md) (공유 태그 3개)
- [스티어링](interventions/steering.md) (공유 태그 3개)
- [인터벤션](interventions.md) (공유 태그 3개)
- [커스텀 플러그인 만들기](../plugins/custom-plugins.md) (공유 태그 2개)
- [플러그인](../plugins.md) (공유 태그 2개)
- [미들웨어](middleware.md) (공유 태그 2개)
- [도구 실행기](../tools/executors.md) (공유 태그 2개)
- [GoalLoop](../plugins/goal-loop.md) (공유 태그 2개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/agent/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/agent/agent.py)
- [harness-sdk/strands-py/src/strands/event_loop/event_loop.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/event_loop/event_loop.py)

