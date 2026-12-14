> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/retry-strategies/

# 재시도 전략(Retry Strategies)

모델 프로바이더(model provider)는 속도 제한(rate limit), 서비스 사용 불가, 네트워크 타임아웃 같은 오류를 가끔 일으킵니다. 기본적으로 에이전트는 스로틀링(throttling)된 응답을 지수 백오프(exponential backoff)로 자동 재시도합니다. `Agent.retry_strategy` 매개변수를 사용하면 이 동작을 사용자 정의할 수 있습니다.

## 기본 동작

별도 설정이 없으면 에이전트는 스로틀링 오류를 최대 5번 재시도하며(총 6번 시도), 4초부터 시작하는 지수 백오프를 사용합니다.

```plaintext
Attempt 1: fails → wait 4s
Attempt 2: fails → wait 8s
Attempt 3: fails → wait 16s
Attempt 4: fails → wait 32s
Attempt 5: fails → wait 64s
Attempt 6: fails → exception raised
```

## 재시도 동작 사용자 정의

재시도 매개변수를 조정하려면 설정한 전략을 에이전트 생성자에 전달합니다.
```python
from strands import Agent, ModelRetryStrategy

agent = Agent(
    retry_strategy=ModelRetryStrategy(
        max_attempts=3,      # Total attempts (including first try)
        initial_delay=2,     # Seconds before first retry
        max_delay=60         # Cap on backoff delay
    )
)
```

### 매개변수
| 매개변수 | 타입 | 기본값 | 설명 |
| --- | --- | --- | --- |
| `max_attempts` | `int` | `6` | 최초 호출을 포함한 총 시도 횟수입니다. 재시도를 비활성화하려면 `1`로 설정합니다. |
| `initial_delay` | `float` | `4` | 첫 번째 재시도 전에 대기하는 시간(초)입니다. 이후 재시도마다 이 값이 두 배가 됩니다. |
| `max_delay` | `float` | `128` | 재시도 사이에 대기하는 최대 시간(초)입니다. 지수적 증가의 상한을 정합니다. |

### 백오프 전략(Backoff Strategies)

TypeScript에서는 재시도 사이의 지연 시간 계산을 `backoff` 매개변수로 전달하는 `BackoffStrategy`에 위임합니다. Python SDK는 별도의 백오프 인터페이스를 제공하지 않으며, 위에서 설명한 `initial_delay`와 `max_delay` 매개변수로 지수 백오프를 설정합니다.
백오프는 [재시도 동작 사용자 정의](#customizing-retry-behavior)의 `ModelRetryStrategy` 매개변수로 설정합니다.

## 재시도 비활성화

자동 재시도를 완전히 비활성화하려면 다음과 같이 합니다.
```python
from strands import Agent

agent = Agent(
    retry_strategy=None
)
```
## 재시도가 발생하는 경우

기본 재시도 전략은 모델 프로바이더가 속도 제한 때문에 발생시키는 스로틀링 오류(`ModelThrottledException`)를 처리합니다. 그 외의 예외는 재시도 없이 즉시 전파됩니다.

재시도 대상 집합을 확장하거나 좁히려면 [사용자 정의 재시도 로직](#custom-retry-logic)을 참고하세요.

## 사용자 정의 재시도 로직

모델 응답을 검증하거나 추가 오류 유형을 처리하는 등 재시도 결정을 더 세밀하게 제어하려면 두 가지 방법이 있습니다.

1.  재시도 전략 클래스를 상속하여 결정 방식 전체를 직접 정의하고 훅(hook) 연결 코드를 재사용합니다.
2.  `AfterModelCallEvent`에 훅을 사용해 `event.retry = true`를 직접 설정합니다.

### 재시도 전략 상속
재시도 가능한 오류를 확장하거나 좁히려면 `ModelRetryStrategy`를 상속하고 `is_retryable`을 오버라이드합니다. 기본 구현은 `ModelThrottledException`만 재시도합니다. `super().is_retryable(exception)`을 호출하면 이 기본 동작이 유지되므로, 나머지 재시도 정책을 다시 구현하지 않고도 추가 오류 유형을 재시도 대상에 넣거나(또는 특정 유형을 제외할) 수 있습니다.

```python
from strands import Agent, ModelRetryStrategy
from strands.types.exceptions import ModelThrottledException

class MyRetryStrategy(ModelRetryStrategy):
    def is_retryable(self, exception: Exception) -> bool:
        return super().is_retryable(exception) or isinstance(exception, TimeoutError)

agent = Agent(
    retry_strategy=MyRetryStrategy(max_attempts=4, initial_delay=2, max_delay=60)
)
```

재시도 전략 인스턴스는 턴(turn)별 상태를 가지므로 여러 에이전트가 공유해서는 안 됩니다. 에이전트마다 새 인스턴스를 만드세요.

### 훅 사용

모델 오류를 확인하고 재시도를 요청하기만 하면 되는 경우에는 훅이 더 간단합니다. `AfterModelCallEvent` 콜백에서 `event.retry = true`를 설정합니다. 훅은 지연 시간을 자동으로 추가하지 않으므로, 아래 예제에서는 2초 대기를 직접 추가합니다.
```python
import asyncio
from strands import Agent
from strands.hooks import HookProvider, HookRegistry, AfterModelCallEvent

class CustomRetry(HookProvider):
    def __init__(self, max_retries: int = 3, delay: float = 2.0):
        self.max_retries = max_retries
        self.delay = delay
        self.attempts = 0

    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(AfterModelCallEvent, self.maybe_retry)

    async def maybe_retry(self, event: AfterModelCallEvent) -> None:
        if event.exception and self.attempts < self.max_retries:
            self.attempts += 1
            await asyncio.sleep(self.delay)
            event.retry = True

agent = Agent(hooks=[CustomRetry()])
```

더 많은 예제는 [훅](hooks.md#model-call-retry)을 참고하세요.

## 관련 페이지

- [프로덕션 라이프사이클 제어](lifecycle-controls.md) (공유 태그 2개)
- [인터럽트](../interrupts.md) (공유 태그 2개)
- [모델 라우팅](../model-providers/model-routing.md) (공유 태그 1개)
- [멀티 에이전트 시스템의 인터럽트](../interrupts-multi-agent.md) (공유 태그 2개)
- [미들웨어](middleware.md) (공유 태그 1개)
- [도구 실행기](../tools/executors.md) (공유 태그 1개)
- [사용자 정의 플러그인 만들기](../plugins/custom-plugins.md) (공유 태그 1개)
- [플러그인](../plugins.md) (공유 태그 1개)
- [카오스 테스트](https://strandsagents.com/docs/user-guide/evals-sdk/chaos_testing/) (공유 태그 1개)
- [구조화된 출력](structured-output-behavior.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/event_loop/_retry.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/event_loop/_retry.py)

