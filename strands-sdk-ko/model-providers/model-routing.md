> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/model-routing/

# 모델 라우팅

모델 라우팅(model routing)을 사용하면 고정된 후보 집합에서 에이전트 호출마다 사용할 모델을 선택할 수 있습니다. 실패 후 백업 모델이 필요하거나, 요청 내용에 따라 어떤 모델이 작업을 처리할지 결정해야 하는 에이전트에 적합합니다.

`ModelRouter`를 에이전트의 모델로 설정합니다. 첫 번째 후보가 기본값이며, 라우팅 전략(routing strategy)이 처음 선택과 처리되지 않은 모델 실패 이후의 모든 결정을 담당합니다.

예제에서는 [Amazon Bedrock](amazon-bedrock.md)을 사용합니다. 실행하기 전에 AWS 자격 증명과 모델 액세스를 구성하십시오. 모델 라우팅은 지원되는 모든 프로바이더의 모델을 받아들이지만, 각 후보는 상태가 없어야(stateless) 합니다. 대화 히스토리는 프로바이더가 아니라 에이전트가 보관합니다.

## 모델 라우팅 동작 방식

라우팅 결정을 이해하려면 라우터가 조율하는 구성 요소를 구분해야 합니다.

-   **후보(Candidate)**: 선택할 수 있는 상태 없는 모델 또는 중첩된 `ModelRouter`.
-   **기본 후보(Default candidate)**: 가장 먼저 선언된 후보이며, 전략이 처음 선택을 거부할 때 사용됩니다.
-   **라우팅 전략(Routing strategy)**: 처음 사용할 후보를 선택하고, 처리되지 않은 모델 실패 이후 전환할지 결정합니다.
-   **라우팅 컨텍스트(Routing context)**: 요청 메시지, 에이전트 지침, 도구 명세, 후보, 호출 상태의 읽기 전용 뷰, 이전 시도를 전략에 제공합니다.
-   **실패 라운드(Failure round)**: 처음 선택된 후보 또는 방금 성공한 후보에서 시작합니다. 라우팅은 다음 성공이 있을 때까지 각 후보를 최대 한 번만 선택하며, 같은 모델의 재시도는 해당 후보를 다시 선택하지 않습니다.

## 라우팅 전략 선택하기

애플리케이션이 선택하고 복구하는 방식에 맞는 전략을 고르십시오.

| 목표 | 전략 |
| --- | --- |
| 후보를 순서대로 시도하고 이후 더 건강한 후보를 우선 | 기본 `FallbackStrategy` |
| 요청과 근거를 바탕으로 처음 사용할 후보 선택 | `ClassifierStrategy` |
| 사용자 정의 후보 선택 정책 정의 | 커스텀 `RoutingStrategy` |

`ClassifierStrategy`는 서빙 모델이 실패한 뒤에 다른 후보를 선택하지 않습니다. 분류기 기반의 처음 선택과 폴백 복구를 함께 사용해야 한다면 커스텀 전략을 구현하십시오.

## 모델 라우팅 구성하기

에이전트를 호출하는 방식을 바꾸지 않고 라우팅을 구성하려면 다음과 같이 합니다.

1.  요청을 처리할 수 있는 상태 없는 모델 인스턴스를 생성합니다.
2.  전략이 선택 근거로 이름, 설명, 메타데이터를 필요로 하면 모델을 `RoutingCandidate`로 감쌉니다.
3.  기본 폴백, `ClassifierStrategy`, 커스텀 `RoutingStrategy` 중에서 선택합니다.
4.  후보와 선택적 전략으로 `ModelRouter`를 생성합니다.
5.  라우터를 에이전트의 모델로 전달합니다. 플러그인 목록을 통해 연결하지 마십시오.

에이전트 호출 API는 그대로 유지됩니다. 다음 섹션에서 각 전략을 전체 구성과 함께 보여 줍니다.

## 실패를 백업 모델로 라우팅하기

별도의 라우팅 호출 없이 순서대로 폴백하려면 기본 전략을 사용하십시오. 각 호출의 첫 번째 실패 라운드에서 `FallbackStrategy`는 선언된 순서대로 후보를 탐색합니다. 첫 번째 후보가 호출을 시작하고, 처리되지 않은 실패가 발생할 때마다 다음 후보로 이동합니다. 모델이 성공한 이후의 실패 라운드에서는 상태 이력(health history)을 사용합니다. 전략은 아직 시도하지 않은 후보 중 기록된 실패가 가장 적은 후보를 선택하고, 동률이면 선언 순서로 결정합니다.
```python
from strands import Agent
from strands.models import BedrockModel, ModelRouter

primary_model = BedrockModel(
    model_id="us.amazon.nova-pro-v1:0",
)
backup_model = BedrockModel(
    model_id="us.anthropic.claude-haiku-4-5-20251001-v1:0",
)

router = ModelRouter(
    models=[primary_model, backup_model],
    max_switches=1,
)
agent = Agent(model=router)

agent("Summarize the tradeoffs of active-active deployment.")
```
`max_switches`를 설정하면 한 번의 호출 중 성공적인 후보 변경 횟수에 상한을 둘 수 있습니다. 이 상한은 같은 모델의 재시도를 포함하지 않습니다. 전략이 라우팅 종료 시점을 결정하게 하려면 생략하십시오.

## 콘텐츠에 따라 요청별로 라우팅하기

요청의 복잡도, 도메인, 비용, 지연 시간에 따라 처음 사용할 후보를 정하려면 `ClassifierStrategy`를 사용하십시오. 기본적으로 완전하고 정확한 결과를 제공할 수 있는 가장 역량이 낮은 후보를 선택하며, 더 역량이 높은 후보는 그것이 필요한 작업에 남겨 둡니다.

각 후보에 어디에 적합한지 설명하는 짧은 이름, 설명, 선택적 메타데이터를 지정하십시오. 메타데이터 키는 문자열이어야 하고, 메타데이터 값은 JSON으로 직렬화할 수 있어야 합니다. 이 예제는 메타데이터를 제공하고, 기본 정책을 재정의하여 모든 요청 요구 사항을 충족하는 후보 중 지연 시간이 가장 짧은 후보를 선호하도록 합니다.
```python
from strands import Agent
from strands.models import (
    BedrockModel,
    ClassifierStrategy,
    ModelRouter,
    RoutingCandidate,
)

routing_policy = (
    "Choose the lowest-latency candidate that satisfies every request requirement. "
    "Use candidate metadata as evidence."
)
classifier_model = BedrockModel(
    model_id="us.anthropic.claude-haiku-4-5-20251001-v1:0",
    max_tokens=64,
    streaming=False,
    temperature=0,
)
routine_model = BedrockModel(model_id="us.amazon.nova-lite-v1:0")
advanced_model = BedrockModel(model_id="us.amazon.nova-pro-v1:0")

router = ModelRouter(
    models=[
        RoutingCandidate(
            routine_model,
            name="routine",
            description="Concise factual questions and routine requests.",
            metadata={"cost": "low", "latency": "low", "complexity": "routine"},
        ),
        RoutingCandidate(
            advanced_model,
            name="advanced",
            description="Systems design with several interacting constraints.",
            metadata={"cost": "high", "latency": "medium", "complexity": "advanced"},
        ),
    ],
    strategy=ClassifierStrategy(
        classifier_model,
        system_prompt=routing_policy,
    ),
)
agent = Agent(model=router)

agent(
    "Design a rollback-safe migration from regional to global idempotency keys."
)
```
후보가 두 개 이상이면 분류기는 첫 번째 서빙 호출 전에 모델 호출을 한 번 더 수행합니다. 구조화된 출력(structured output)(Python) / 도구 호출(tool calling)(TypeScript)과 강제 도구 선택을 지원하는 분류기 모델을 선택하십시오.

라우팅 정책을 제공하려면 `system_prompt`를 설정하십시오. 정책은 후보 근거에 나타나는 비용, 지연 시간, 리전, 기능 또는 기타 기준을 우선시할 수 있습니다. SDK는 모든 커스텀 정책 뒤에 필수 격리 규칙, 유효한 인덱스 규칙, 구조화된 출력(structured output) 규칙을 덧붙입니다.

분류기는 요청을 담은 가장 최근 사용자 메시지, 텍스트 형태의 에이전트 지침, 후보의 이름·설명·메타데이터를 일정 크기로 제한한 표현으로 받습니다. 이 근거는 모델 프로바이더 경계를 넘을 수 있으므로 비밀 정보를 포함하지 마십시오.

분류기 프롬프트는 모델에 선언 순서로 선호를 추론하지 말라고 지시합니다. 분류기 호출이 타임아웃되거나 실패하거나 유효하지 않은 선택을 반환하면 라우터는 첫 번째 후보를 사용합니다. 후보 근거가 `max_candidate_chars`를 초과하면 대신 `ValueError`가 발생합니다.

`ClassifierStrategy`는 처음 사용할 모델만 선택합니다. 선택된 모델이 실패하고 같은 모델 재시도가 그 실패를 처리하지 않으면, 전략은 추가 선택을 거부합니다. 라우터는 후보를 전환하지 않고 선택된 모델의 원래 오류를 그대로 노출합니다.

## 커스텀 라우팅 전략 만들기

내장 정책이 라우팅 목표와 맞지 않으면 `RoutingStrategy` 프로토콜(Python) / 인터페이스(TypeScript)를 구현하십시오. 이 계약은 하나의 비동기 `select` 메서드를 정의합니다. 이 메서드는 `RoutingContext`를 받아 해당 컨텍스트의 후보 인스턴스 중 하나를 반환하며, 거부하려면 `None`를 반환합니다.

`ModelRouter`는 `select`를 호출할 시점을 결정하고, 선택된 후보를 적용하며, 전환과 실패 라운드를 추적합니다. 전략은 후보를 선택하거나 거부할 뿐, 전환 자체를 수행하지는 않습니다.

이 예제는 분류기 기반의 처음 선택과, 서빙 시도가 실패한 후의 폴백을 결합하여 계약을 구현합니다.
```python
from typing import Any

from strands import Agent
from strands.models import (
    BedrockModel,
    ClassifierStrategy,
    FallbackStrategy,
    ModelRouter,
    RoutingCandidate,
    RoutingContext,
    RoutingStrategy,
)

class ClassifyThenFallback:
    def __init__(self, classifier: ClassifierStrategy) -> None:
        self._classifier = classifier
        self._fallback = FallbackStrategy()

    async def select(
        self,
        context: RoutingContext,
        **kwargs: Any,
    ) -> RoutingCandidate | None:
        if not context.attempts:
            return await self._classifier.select(context, **kwargs)
        return await self._fallback.select(context, **kwargs)

classifier_model = BedrockModel(
    model_id="us.anthropic.claude-haiku-4-5-20251001-v1:0",
    max_tokens=64,
    streaming=False,
    temperature=0,
)
strategy: RoutingStrategy = ClassifyThenFallback(
    ClassifierStrategy(classifier_model)
)
router = ModelRouter(
    models=[
        RoutingCandidate(
            BedrockModel(model_id="us.amazon.nova-lite-v1:0"),
            name="routine",
            description="Concise factual questions and routine requests.",
        ),
        RoutingCandidate(
            BedrockModel(model_id="us.amazon.nova-pro-v1:0"),
            name="advanced",
            description="Systems design with several interacting constraints.",
        ),
    ],
    strategy=strategy,
)
agent = Agent(model=router)
agent("Design a rollback-safe migration from regional to global idempotency keys.")
```
커스텀 `select` 메서드는 요청, 도구 명세, 후보 메타데이터, 읽기 전용 호출 상태, 이전 시도를 검사할 수 있습니다. 라우팅 전략은 호출 상태를 변경해서는 안 됩니다. 이 메서드는 라우팅 컨텍스트에 있는 후보 인스턴스 중 하나를 반환해야 합니다. 동등한 새 후보를 반환하는 것은 오류입니다.

## 재시도와 전환 이해하기

각 호출을 어떤 모델이 처리할지 예측하려면 같은 모델의 재시도와 후보 전환을 구분해야 합니다.

1.  라우팅 전략이 첫 번째 모델 호출 전에 후보를 선택합니다.
2.  호출이 실패하지 않는 한, 같은 에이전트 루프(agent loop)의 이후 호출은 그 모델이 처리합니다.
3.  `ModelRetryStrategy`가 같은 모델을 재시도할 첫 번째 기회를 가집니다.
4.  어떤 재시도도 실패를 처리하지 않으면, 라우터는 전략에 다른 후보를 요청합니다.
5.  대체 모델은 새로운 재시도 예산을 받습니다. 호출이 성공하면 새 실패 라운드가 시작되고 다른 후보들이 다시 선택 가능해집니다.

다음 에이전트 호출은 새로운 라우팅 결정으로 시작합니다. 라우팅은 실패 라운드마다 각 후보를 최대 한 번만 선택하지만, 재시도 전략은 선택된 모델을 두 번 이상 호출할 수 있습니다. 이렇게 하면 라우팅 순환을 방지합니다.

## 현재 제한 사항

컨텍스트 추정이 선택된 모델과 일치하도록 컨텍스트 윈도우와 토크나이저가 비슷한 후보를 선택하십시오.

-   모델 라우팅은 상태가 있는(stateful) 후보 모델을 거부합니다.
-   `agent.model`은 첫 번째 후보로 유지됩니다. 선제적 컨텍스트 추정도 라우팅이 다른 후보를 선택하더라도 그 기본 모델을 사용합니다.
-   후보가 스트림 이벤트를 내보낸 뒤 실패하고 대체 후보가 완료되면, 스트리밍 소비자는 실패한 후보가 내보낸 이벤트에 이어 대체 후보의 전체 스트림을 받게 됩니다.

## 관련 페이지

- [프로덕션 라이프사이클 제어](../agents/lifecycle-controls.md) (공유 태그 1개)
- [재시도 전략](../agents/retry-strategies.md) (공유 태그 1개)
- [카오스 테스트](https://strandsagents.com/docs/user-guide/evals-sdk/chaos_testing/) (공유 태그 1개)
- [구조화된 출력](../agents/structured-output-behavior.md) (공유 태그 1개)
- [탐지기(Detectors)](https://strandsagents.com/docs/user-guide/evals-sdk/detectors/) (공유 태그 1개)
- [실패 탐지](https://strandsagents.com/docs/user-guide/evals-sdk/detectors/failure_detection/) (공유 태그 1개)
- [프로덕션에서 에이전트 운영하기](../deploy/operating-agents-in-production.md) (공유 태그 1개)
- [실패 커뮤니케이션 평가기](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/failure_communication_evaluator/) (공유 태그 1개)
- [부분 완료 평가기](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/partial_completion_evaluator/) (공유 태그 1개)
- [복구 전략 평가기](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/recovery_strategy_evaluator/) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/routing/router.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/routing/router.py)
- [harness-sdk/strands-py/src/strands/models/routing/classifier_strategy.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/routing/classifier_strategy.py)

