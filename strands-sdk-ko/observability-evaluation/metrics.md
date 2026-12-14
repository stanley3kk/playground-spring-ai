> 원문: https://strandsagents.com/docs/user-guide/sdk/observability-evaluation/metrics/

# 메트릭

에이전트의 성능을 파악하고, 동작을 조정하고, 리소스 사용량을 관찰하려면 SDK가 매 호출마다 기록하는 메트릭을 읽어 보세요. Strands는 이러한 메트릭을 자동으로 추적하고 각 결과와 함께 반환합니다.

## 개요
Strands Agents SDK는 에이전트 실행 중 다음과 같은 주요 메트릭을 자동으로 추적합니다.

-   **토큰 사용량**: 입력 토큰, 출력 토큰, 소비된 전체 토큰, 캐시 메트릭
-   **성능 메트릭**: 지연 시간(latency)과 실행 시간 측정값
-   **도구 사용**: 각 도구의 호출 횟수, 성공률, 실행 시간
-   **이벤트 루프 사이클**: 이벤트 루프 사이클 수와 각 지속 시간

이 모든 메트릭은 에이전트를 호출할 때마다 반환되는 [`AgentResult`](https://strandsagents.com/docs/api/python/strands.agent.agent_result#AgentResult) 객체를 통해 접근할 수 있으며 로컬 분석에 사용할 수 있습니다. 관측성(observability) 백엔드로 내보내려면 [트레이스](traces.md) 문서에 설명된 대로 Strands 텔레메트리를 구성하세요.

```python
from strands import Agent
from strands.vended_tools import notebook

# Create an agent with tools
agent = Agent(tools=[notebook])

# Invoke the agent with a prompt and get an AgentResult
result = agent('Create a notebook named "ideas" and add three project ideas.')

# Access metrics through the AgentResult
print(f"Total tokens: {result.metrics.accumulated_usage['totalTokens']}")
print(f"Execution time: {sum(result.metrics.cycle_durations):.2f} seconds")
print(f"Tools used: {list(result.metrics.tool_metrics.keys())}")

# Cache metrics (when available)
if 'cacheReadInputTokens' in result.metrics.accumulated_usage:
    print(f"Cache read tokens: {result.metrics.accumulated_usage['cacheReadInputTokens']}")
if 'cacheWriteInputTokens' in result.metrics.accumulated_usage:
    print(f"Cache write tokens: {result.metrics.accumulated_usage['cacheWriteInputTokens']}")
```

`AgentResult`의 `metrics` 속성([`EventLoopMetrics`](https://strandsagents.com/docs/api/python/strands.telemetry.metrics)의 인스턴스)에는 에이전트 실행의 성능 데이터가 담겨 있으며, `stop_reason`, `message`, `state` 같은 다른 속성은 에이전트 응답에 대한 맥락을 제공합니다. 이 문서는 에이전트 응답에서 사용할 수 있는 메트릭과 이를 해석하는 방법을 설명합니다.

## 에이전트 루프 메트릭
[`EventLoopMetrics`](https://strandsagents.com/docs/api/python/strands.telemetry.metrics#EventLoopMetrics) 클래스는 전체 이벤트 루프 실행 사이클에 걸친 메트릭을 집계하여 에이전트 성능의 전체 그림을 제공합니다. 모든 모델 호출에 걸친 사이클 수, 도구 사용, 실행 지속 시간, 토큰 소비를 추적합니다.

주요 메트릭은 다음과 같습니다.

-   **사이클 추적**: 이벤트 루프 사이클 수와 각 사이클의 지속 시간
-   **도구 메트릭**: 실행 중 사용된 각 도구에 대한 상세 성능 데이터
-   **에이전트 호출(Agent invocations)**: 에이전트 호출의 목록으로, 각 항목에 해당 호출의 사이클과 사용량 데이터가 담겨 있습니다
-   **누적 사용량**: 모든 에이전트 호출에 걸쳐 집계된 토큰 수(입력, 출력, 전체, 캐시 메트릭)
-   **누적 메트릭**: 모든 모델 요청의 지연 시간(밀리초)
-   **실행 트레이스**: 성능 분석을 위한 상세 트레이스 정보

**에이전트 호출**

`agent_invocations` 속성은 각 에이전트 호출(요청)의 메트릭을 추적하는 [`AgentInvocation`](https://strandsagents.com/docs/api/python/strands.telemetry.metrics#AgentInvocation) 객체의 리스트입니다. 각 `AgentInvocation`에는 다음이 담겨 있습니다.

-   **cycles**: `EventLoopCycleMetric` 객체의 리스트로, 각각 ID와 토큰 사용량을 가진 하나의 이벤트 루프 사이클을 나타냅니다
-   **usage**: 이 특정 호출의 모든 사이클에 걸쳐 누적된 토큰 사용량

이를 통해 개별 호출 수준과 전체 호출에 걸친 수준 모두에서 메트릭을 추적할 수 있습니다.

```python
from strands import Agent
from strands.vended_tools import notebook

agent = Agent(tools=[notebook])

# First invocation
result1 = agent('Create a notebook named "ideas" and add three project ideas.')

# Second invocation
result2 = agent('Add two more ideas to the "ideas" notebook.')

# Access metrics for the latest invocation
latest_invocation = result2.metrics.latest_agent_invocation
cycles = latest_invocation.cycles
usage = latest_invocation.usage

# Or access all invocations
for invocation in result2.metrics.agent_invocations:
    print(f"Invocation usage: {invocation.usage}")
    for cycle in invocation.cycles:
        print(f"  Cycle {cycle.event_loop_cycle_id}: {cycle.usage}")

# Or print the summary (includes all invocations)
print(result2.metrics.get_summary())
```

속성과 타입의 전체 목록은 [`EventLoopMetrics` API 레퍼런스](https://strandsagents.com/docs/api/python/strands.telemetry.metrics#EventLoopMetrics)를 참고하세요.

## 도구 메트릭
에이전트가 사용한 각 도구에 대해 상세 메트릭이 `tool_metrics` 딕셔너리에 수집됩니다. 각 항목은 에이전트 실행 전반에 걸친 도구의 성능을 추적하는 [`ToolMetrics`](https://strandsagents.com/docs/api/python/strands.telemetry.metrics#ToolMetrics)의 인스턴스입니다.

도구 메트릭으로 다음을 파악할 수 있습니다.

-   **호출 통계**: 전체 호출 수, 성공한 실행 수, 오류 수
-   **실행 시간**: 도구 실행에 소요된 전체 시간과 평균 시간
-   **성공률**: 성공한 도구 호출의 비율
-   **도구 참조**: 추적 중인 특정 도구에 대한 정보

이러한 메트릭은 성능 병목, 오류율이 높은 도구, 최적화 기회를 식별하는 데 도움이 됩니다. 사용 가능한 모든 속성에 대한 자세한 내용은 [`ToolMetrics` API 레퍼런스](https://strandsagents.com/docs/api/python/strands.telemetry.metrics#ToolMetrics)를 참고하세요.

## 메트릭 요약 출력 예시
`EventLoopMetrics` 클래스의 `get_summary()` 메서드는 한 번의 호출로 에이전트 성능의 전체 개요를 제공합니다. 모든 메트릭 데이터를 분석이나 내보내기에 편리한 구조화된 딕셔너리로 집계합니다.

이 문서 처음의 notebook 예제에서 얻은 메트릭에 `get_summary()`를 호출해 보세요.

```python
result = agent('Add two more ideas to the "ideas" notebook.')
print(result.metrics.get_summary())
```

정확한 값은 모델과 런타임에 따라 다릅니다. 반환되는 딕셔너리에는 사이클 정보, 토큰 사용량, 도구 성능, 상세 실행 트레이스가 포함됩니다.

## 로컬 실행 트레이스
집계 메트릭 외에도 Strands Agents SDK는 **로컬 실행 트레이스**를 자동으로 수집합니다. 이는 에이전트 루프 내 작업의 계층 구조와 지속 시간을 담는 가벼운 인메모리 타이밍 트리입니다. 이 트레이스는 OpenTelemetry 구성과 관계없이 항상 수집되며 `AgentResult`에 직접 반환됩니다.

각 트레이스는 에이전트 루프의 한 사이클을 나타내며, 모델 호출과 도구 호출에 대한 하위 트레이스를 가집니다.

```python
from strands import Agent
from strands.vended_tools import notebook

agent = Agent(tools=[notebook])
result = agent('Create a notebook named "ideas" and add three project ideas.')

# Traces are included in the summary output
print(result.metrics.get_summary())
```

각 트레이스에는 다음이 담겨 있습니다.

-   **name**: 사람이 읽을 수 있는 레이블(예: “Cycle 1”, “stream\_messages”, “Tool: notebook”)
-   **duration**: 실행 시간(초)
-   **children**: 사이클 내 작업에 대한 중첩된 트레이스
-   **metadata**: `cycleId`, `toolUseId`, `toolName` 같은 연관 데이터
-   **message**: 모델 출력 메시지(모델 호출 트레이스의 경우)

트레이스는 `get_summary()` 출력에 포함되어, 집계 메트릭과 함께 에이전트 실행의 완전한 계층적 뷰를 제공합니다.

## 모범 사례

1.  **토큰 사용량 모니터링**: 한도 내에 머무르고 비용을 최적화할 수 있도록 토큰 사용량을 추적하세요. 예기치 않은 비용을 피하기 위해 토큰 사용량이 미리 정한 임계값에 가까워지면 알림을 설정하세요.
    
2.  **성능 분석**: 에이전트, 도구, 실행 단계별 성능 메트릭을 검토하여 높은 오류율과 지연 시간 병목을 식별하세요. 서비스 수준 목표(SLO)에 맞춘 롤링 윈도우에서 단계별 및 엔드 투 엔드의 p50, p90, p99 지연 시간을 계산하세요. 엔드 투 엔드 지연 시간에 기여하는 비중이 크고 최적화 잠재력도 의미 있는 단계를 우선적으로 최적화하세요. 자세한 내용은 [AWS Well-Architected Framework Agentic AI Lens AGENTPERF01-BP03](https://docs.aws.amazon.com/wellarchitected/latest/agentic-ai-lens/agentperf01-bp03.html)을 참고하세요.
    
3.  **사이클 효율 추적**: 에이전트가 필요로 한 반복 횟수와 각각의 소요 시간을 모니터링하세요. 많은 사이클이 필요한 에이전트는 프롬프트나 도구 설계를 개선하면 도움이 될 수 있습니다.
    
4.  **지연 시간 메트릭 벤치마킹**: 지연 시간 값을 모니터링하여 성능 기준선을 수립하세요. 다양한 에이전트 구성 간에 이 메트릭을 비교하여 최적의 설정을 찾으세요.
    
5.  **기술 메트릭과 비즈니스 KPI 결합**: 기술 메트릭 외에도 해결률, 에스컬레이션 비율, 고객 만족도, 작업 완료율 같은 비즈니스 성과를 측정하는 KPI를 수집하고 분석하세요. 두 유형의 메트릭을 동등한 비중으로 추적하면 에이전트의 전반적인 성능을 더 완전하게 파악할 수 있습니다. 자세한 내용은 [AWS Well-Architected Framework Agentic AI Lens Design Principles for Operational Excellence](https://docs.aws.amazon.com/wellarchitected/latest/agentic-ai-lens/operational-excellence-design-principles.html)를 참고하세요.
    
6.  **정기적인 메트릭 검토**: 에이전트 메트릭을 주기적으로 검토하는 일정을 잡아 추세와 최적화 기회를 파악하세요. 도구 동작이나 모델 응답의 드리프트(drift)를 나타낼 수 있는 점진적인 성능 변화를 살펴보세요.

## 관련 페이지

- [원격 트레이스 평가](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/trace_providers/) (공유 태그 1개)
- [관측성(Observability)](observability.md) (공유 태그 1개)
- [에이전트 관찰하기](https://strandsagents.com/docs/user-guide/sdk/observability-evaluation/observability-evaluation/) (공유 태그 1개)
- [Task 데코레이터](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/eval_task/) (공유 태그 1개)
- [트레이스](traces.md) (공유 태그 1개)
- [양방향 스트리밍 관측성](../bidi/observability.md) (공유 태그 1개)
- [로깅](logs.md) (공유 태그 1개)
- [프로덕션에서 에이전트 운영하기](../deploy/operating-agents-in-production.md) (공유 태그 1개)
- [근본 원인 분석](https://strandsagents.com/docs/user-guide/evals-sdk/detectors/root_cause_analysis/) (공유 태그 1개)
- [세션 진단](https://strandsagents.com/docs/user-guide/evals-sdk/detectors/diagnosis/) (공유 태그 1개)
