> 원문: https://strandsagents.com/docs/user-guide/sdk/deploy/operating-agents-in-production/

# 프로덕션에서 에이전트 운영하기

Strands 에이전트를 개발 단계에서 프로덕션으로 옮기면 새로운 고려 사항이 생깁니다. 에이전트가 접근할 수 있는 도구(tool)를 제한하고, 실행 시간과 비용에 상한을 두고, 관측 가능성(observability)을 확보해야 합니다. 이 가이드는 배포 전에 중요한 설정, 보안, 성능 관련 항목을 다루며, 배포 후에는 대상별 배포 가이드로 안내합니다.

## 프로덕션 설정

기본값에 의존하지 말고 에이전트를 명시적으로 설정하십시오. 아래 설정은 에이전트가 실제 트래픽을 처리하기 전에 고정해 두어야 할 모델, 도구, 안전 경계를 다룹니다.

### 에이전트 초기화

기본값에 의존하지 말고, 프로덕션 요구 사항에 맞춰 명시적으로 설정하여 에이전트를 초기화하십시오.

#### 모델 설정

원하는 설정 속성을 지정한 모델을 전달합니다.

```python
agent_model = BedrockModel(
    model_id="us.amazon.nova-premier-v1:0",
    temperature=0.3,
    max_tokens=2000,
    top_p=0.8,
)

agent = Agent(model=agent_model)
```

참고:

-   [Bedrock 모델 사용법](../model-providers/amazon-bedrock.md#basic-usage)
-   [Ollama 모델 사용법](../model-providers/ollama.md#basic-usage)

### 도구 관리

프로덕션에서 에이전트가 접근할 수 있는 도구를 제어합니다.

-   **도구를 명시적으로 지정**: 사용 가능한 모든 도구를 로드하지 말고 항상 명시적인 도구 목록을 제공하십시오
-   **자동 도구 로딩을 비활성화 상태로 유지**: 프로덕션의 안정성을 위해 도구의 자동 로딩 및 리로딩은 비활성화(기본 동작) 상태로 유지하십시오
-   **도구 사용 감사**: 어떤 도구가 사용되는지 정기적으로 검토하고, 사용 사례에 필요하지 않은 도구는 제거하십시오

```python
agent = Agent(
    ...,
    # Explicitly specify tools
    tools=[weather_research, weather_analysis, summarizer],
    # Automatic tool loading is disabled by default (recommended for production)
    # load_tools_from_directory=False,  # This is the default
)
```

자세한 내용은 [에이전트에 도구 추가하기](../tools/using-tools.md#adding-tools-to-agents)와 [도구 자동 리로딩](../tools/using-tools.md#auto-loading-and-reloading-tools)을 참고하십시오.

### 보안 고려 사항

프로덕션 환경에서는 다음을 지키십시오.

1.  **도구 권한**: 각 도구의 권한을 검토하고 최소 권한 원칙에 따라 제한하십시오
2.  **입력 검증**: 사용자 입력을 Strands Agents에 전달하기 전에 항상 검증하십시오
3.  **출력 정제(sanitization)**: 출력에서 민감한 정보를 제거하십시오. 자동화된 방법으로 [가드레일](../safety-security/guardrails.md)을 사용하십시오.

## 성능 최적화

### 실행 한도

모든 프로덕션 에이전트에는 명시적인 실행 경계가 있어야 합니다. 요청의 서비스 수준 목표(SLO)와 비용 예산에 맞는 한도를 선택한 다음, 각 한도에 얼마나 자주 도달하는지 모니터링하십시오. 다음 네 가지 독립적인 차원을 기본으로 삼으면 유용합니다.

1.  **에이전트 루프(agent loop) 반복 횟수**: 두 SDK에서 동일한 이름인 `limits`를 전달하여 호출당 턴 한도를 설정합니다. 턴 한도는 모델 호출과 도구 호출의 반복 사이클을 제한하여 에이전트가 무한정 실행되는 것을 방지합니다.
2.  **도구 호출 횟수**: 비용이 많이 들거나, 속도 제한이 있거나, 부수 효과가 있는 도구에는 할당량을 두십시오. [Limit Tool Counts 훅](../agents/hooks.md#limit-tool-counts)은 Python과 TypeScript 모두에 같은 패턴을 보여 주며 호출마다 횟수를 초기화합니다.
3.  **토큰 소비량**: 엔드 투 엔드 예산에는 호출 단위의 총 토큰 및 출력 토큰 한도를 사용하십시오. 또한 모델의 `max_tokens` 설정으로 단일 응답의 상한을 지정하십시오. 호출 단위 토큰 한도는 턴 사이에 검사되므로, 루프가 멈추기 전에 하나의 모델 호출이 설정된 총량을 넘을 수 있습니다.
4.  **실제 경과 시간(wall-clock time)**: 호출 바깥에서 데드라인을 적용하고 만료되면 에이전트를 취소하십시오. Python에서는 워치독에서 `agent.cancel()`을 호출할 수 있고, TypeScript에서는 `invoke()`/`stream()`에 `cancelSignal`(예: `AbortSignal.timeout(30_000)`)을 전달하거나 `agent.cancel()`을 호출할 수 있습니다. 이미 도구 내부에서 실행 중인 작업에 대한 취소는 협력적(cooperative)이므로, 같은 데드라인을 하위 네트워크 호출과 블로킹 작업에도 전파하십시오.

턴 및 토큰 예산은 [호출 한도(Invocation Limits)](../agents/agent-loop.md#invocation-limits), 타임아웃 패턴은 [취소(Cancellation)](../agents/agent-loop.md#cancellation), 소진된 한도를 일반 오류가 아닌 예상 가능한 결과로 처리하는 방법은 [중단 사유(Stop Reasons)](../agents/agent-loop.md#stop-reasons)를 참고하십시오.

#### 멀티 에이전트 안전 경계

오케스트레이터 수준과 노드 수준 모두에 한도를 적용하십시오.

-   **Swarm**: Python에서는 핸드오프/반복 횟수와 전체/노드별 실행 시간을 제한하고, TypeScript에서는 `maxSteps`, `timeout`, `nodeTimeout`을 사용합니다. [Swarm 안전 메커니즘](../multi-agent/swarm.md#safety-mechanisms)을 참고하십시오.
-   **Graph**: 전체 노드 실행 횟수와 전체/노드별 실행 시간을 제한합니다. 정확한 설정 이름은 SDK마다 다릅니다. [Graph 구성 요소](../multi-agent/graph-components.md)를 참고하십시오.

하나의 경계에만 의존하지 마십시오. 예를 들어 턴 한도는 느린 단일 도구를 제약하지 못하고, 타임아웃만으로는 예측 가능한 토큰 예산을 확보할 수 없습니다.

### 대화 관리

프로덕션에서 메모리 사용량과 컨텍스트 윈도우 관리를 최적화합니다.

```python
from strands import Agent
from strands.agent.conversation_manager import SlidingWindowConversationManager

# Configure conversation management for production
conversation_manager = SlidingWindowConversationManager(
    window_size=10,  # Limit history size
)

agent = Agent(
    ...,
    conversation_manager=conversation_manager
)
```

[`SlidingWindowConversationManager`](../agents/conversation-management.md#slidingwindowconversationmanager)는 대화 기록을 적정한 크기로 유지하여 컨텍스트 윈도우 오버플로 예외를 방지하는 데 도움이 됩니다.

### 응답성을 위한 스트리밍

`stream_async()`로 응답을 스트리밍하면 콘텐츠가 도착하는 대로 호출자에게 전달하므로, 프로덕션 애플리케이션에서 체감 지연 시간을 줄일 수 있습니다.

```python
# For web applications
async def stream_agent_response(prompt):
    agent = Agent(...)

    ...

    async for event in agent.stream_async(prompt):
        if "data" in event:
            yield event["data"]
```

자세한 내용은 [비동기 이터레이터](../streaming/async-iterators.md)를 참고하십시오.

### 오류 처리

프로덕션에서는 오류를 명시적으로 처리하십시오. 예외가 호출자에게 그대로 전파되게 두지 말고 실패를 로깅한 뒤 폴백(fallback)하십시오.

```python
try:
    result = agent("Execute this task")
except Exception as e:
    # Log the error
    logger.error(f"Agent error: {str(e)}")
    # Implement appropriate fallback
    handle_agent_error(e)
```

## 배포 패턴

Strands 에이전트는 서버리스부터 전용 서버 머신까지 다양한 옵션으로 배포할 수 있습니다.

여러 AWS 서비스에 대한 내장 가이드가 제공됩니다.

-   **Bedrock AgentCore** - 동적 AI 에이전트와 도구를 배포하고 확장하기 위한 안전한 서버리스 런타임입니다. [자세히 보기](deploy_to_bedrock_agentcore.md)
    
-   **AWS Lambda** - 짧게 끝나는 에이전트 상호작용과 배치 처리를 위한 서버리스 옵션으로, 인프라 관리를 최소화합니다. [자세히 보기](deploy_to_aws_lambda.md)
    
-   **AWS Fargate** - 스트리밍을 지원하는 컨테이너 기반 배포로, 실시간 응답이나 높은 동시성이 필요한 인터랙티브 애플리케이션에 적합합니다. [자세히 보기](deploy_to_aws_fargate.md)
    
-   **AWS App Runner** - 스트리밍을 지원하는 컨테이너 기반 배포로, 자동화된 배포, 스케일링, 로드 밸런싱을 제공하며 실시간 응답이나 높은 동시성이 필요한 인터랙티브 애플리케이션에 적합합니다. [자세히 보기](deploy_to_aws_apprunner.md)
    
-   **Amazon EKS** - 스트리밍을 지원하는 컨테이너 기반 배포로, 실시간 응답이나 높은 동시성이 필요한 인터랙티브 애플리케이션에 적합합니다. [자세히 보기](deploy_to_amazon_eks.md)
    
-   **Amazon EC2** - 대용량 애플리케이션이나 특수한 인프라 요구 사항을 위한 최대한의 제어권과 유연성을 제공합니다. [자세히 보기](deploy_to_amazon_ec2.md)
    

## 모니터링 및 관측 가능성

모든 프로덕션 배포에서 다음 신호를 모니터링하십시오.

1.  **도구 실행 지표**: 각 도구의 실행 시간과 오류율을 모니터링합니다.
2.  **토큰 사용량**: 비용 최적화를 위해 토큰 소비량을 추적합니다.
3.  **응답 시간**: 엔드 투 엔드 응답 시간을 모니터링합니다.
4.  **오류율**: 에이전트 오류를 추적하고 알림을 설정합니다.

지표 수집과 알림을 위해 AWS CloudWatch 연동을 고려하십시오.

자세한 내용은 [관측 가능성(Observability)](../observability-evaluation/observability.md)을 참고하십시오.

## 요약

프로덕션에서 에이전트를 운영하는 핵심은 설정을 고정하고, 도구를 제한하고, 실행에 경계를 두고, 트래픽을 처리하기 시작한 뒤에는 계속 지켜보는 것입니다. 워크로드에 맞는 배포 패턴을 선택하고, 오류 처리와 관측 가능성을 갖춘 다음, 각 한도에 얼마나 자주 도달하는지 모니터링하여 값을 조정하십시오.

## 관련 주제

-   [대화 관리](../agents/conversation-management.md)
-   [스트리밍 - 비동기 이터레이터](../streaming/async-iterators.md)
-   [도구 개발](../tools.md)
-   [가드레일](../safety-security/guardrails.md)
-   [책임 있는 AI](../safety-security/responsible-ai.md)

## 관련 페이지

- [근본 원인 분석](https://strandsagents.com/docs/user-guide/evals-sdk/detectors/root_cause_analysis/) (공통 태그 2개)
- [세션 진단](https://strandsagents.com/docs/user-guide/evals-sdk/detectors/diagnosis/) (공통 태그 2개)
- [원격 트레이스 평가](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/trace_providers/) (공통 태그 1개)
- [메트릭](../observability-evaluation/metrics.md) (공통 태그 1개)
- [관측 가능성](../observability-evaluation/observability.md) (공통 태그 1개)
- [에이전트 관찰하기](https://strandsagents.com/docs/user-guide/sdk/deploy/observability-evaluation/) (공통 태그 1개)
- [Task 데코레이터](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/eval_task/) (공통 태그 1개)
- [트레이스](../observability-evaluation/traces.md) (공통 태그 1개)
- [모델 라우팅](../model-providers/model-routing.md) (공통 태그 1개)
- [Kubernetes에 배포하기](deploy_to_kubernetes.md) (공통 태그 1개)
