> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/interventions/

# 인터벤션(Interventions)

인터벤션은 에이전트를 위한 조합 가능한 제어 계층입니다. 권한 부여(authorization), 가드레일, 스티어링(steering), 콘텐츠 변환 같은 일반적인 제어 관심사에 대해 타입이 지정된 액션 모델을 제공하며, 순서가 있는 평가와 단락 평가(short-circuiting)를 지원합니다. 이벤트 객체를 직접 변경하는 원시 [훅](hooks.md)이나 [플러그인](../plugins.md)과 달리, 인터벤션 핸들러는 타입이 지정된 결정(`proceed`, `deny`, `guide`, `confirm`, `transform`)을 반환하고, 프레임워크가 이를 명확하게 정의된 의미론으로 적용합니다. 자동 단락 평가, 피드백 누적, 충돌 해결이 그것입니다.

## 기본 사용법

`InterventionHandler`를 확장하고 필요한 라이프사이클 메서드를 오버라이드하여 인터벤션 핸들러를 만듭니다. 에이전트 구성의 `interventions` 옵션으로 핸들러를 등록합니다.
```python
from strands import Agent
from strands.interventions import Deny, InterventionHandler, Proceed

class ToolGuard(InterventionHandler):
    name = "tool-guard"

    def __init__(self, blocked_tools: list[str]):
        self.blocked_tools = blocked_tools

    def before_tool_call(self, event: BeforeToolCallEvent):
        if event.tool_use["name"] in self.blocked_tools:
            name = event.tool_use["name"]
            return Deny(
                reason=f"Tool '{name}' is not allowed"
            )
        return Proceed()

agent = Agent(
    tools=[search, delete_file],
    interventions=[ToolGuard(blocked_tools=["delete_file"])],
)

# The agent can search freely, but any attempt to call delete_file
# is blocked before execution: the model sees the denial reason
# and adjusts its approach
agent("Clean up the temp directory")
```
핸들러는 자신의 관심사와 관련된 라이프사이클 메서드만 오버라이드하면 됩니다. 모든 메서드의 기본값은 `Proceed()`입니다.

## 액션 타입

각 라이프사이클 메서드는 타입이 지정된 다섯 가지 액션 중 하나를 반환합니다.
| 액션 | 클래스 | 설명 |
| --- | --- | --- |
| Proceed | `Proceed()` | 작업이 변경 없이 계속되도록 허용합니다 |
| Deny | `Deny(reason="...")` | 작업을 차단합니다. 남은 핸들러를 단락 평가로 건너뜁니다 |
| Guide | `Guide(feedback="...")` | 작업을 취소하고, 모델이 다시 시도할 수 있도록 피드백을 제공합니다 |
| Confirm | `Confirm(prompt="...")` | 사람의 승인을 위해 일시 중지합니다 |
| Transform | `Transform(apply=fn)` | 실행이 계속되기 전에 이벤트 콘텐츠를 제자리에서 수정합니다 |
다음 예제는 실제적인 핸들러에서 각 액션 타입이 어떻게 쓰이는지 보여 줍니다.
```python
from strands.interventions import (
    Confirm, Deny, Guide, InterventionHandler,
    Proceed, Transform,
)

# Deny: block tool calls that access production resources
class EnvironmentGuard(InterventionHandler):
    name = "environment-guard"

    def before_tool_call(self, event: BeforeToolCallEvent):
        tool_input = event.tool_use.get("input", {})
        if "prod" in tool_input.get("database", ""):
            return Deny(reason="Production database access is not allowed")
        return Proceed()

# Guide: steer the model when it tries to send emails without a subject
class EmailValidator(InterventionHandler):
    name = "email-validator"

    def before_tool_call(self, event: BeforeToolCallEvent):
        if event.tool_use["name"] == "send_email":
            tool_input = event.tool_use.get("input", {})
            if not tool_input.get("subject"):
                return Guide(feedback="All emails must include a subject line.")
        return Proceed()

# Confirm: require human approval before deleting files
class DeleteApproval(InterventionHandler):
    name = "delete-approval"

    def before_tool_call(self, event: BeforeToolCallEvent):
        if event.tool_use["name"] == "delete_file":
            tool_input = event.tool_use.get("input", {})
            return Confirm(prompt=f"Approve deleting \"{tool_input.get('path')}\"?")
        return Proceed()

# Transform: redact PII from outgoing email bodies
class PiiRedactor(InterventionHandler):
    name = "pii-redactor"

    def before_tool_call(self, event: BeforeToolCallEvent):
        if event.tool_use["name"] == "send_email":
            import re

            def redact(e: BeforeToolCallEvent):
                tool_input = e.tool_use.get("input", {})
                body = tool_input.get("body", "")
                ssn_pattern = r"\b\d{3}-\d{2}-\d{4}\b"
                tool_input["body"] = re.sub(
                    ssn_pattern, "[REDACTED]", body
                )

            return Transform(apply=redact)
        return Proceed()
```
## 라이프사이클 메서드

인터벤션 핸들러는 다섯 가지 라이프사이클 메서드를 오버라이드할 수 있습니다. 각 메서드는 액션의 특정 부분집합만 지원합니다.

| 메서드 | 유효한 액션 | 실행 시점 |
| --- | --- | --- |
| `before_invocation` | Proceed, Deny, Guide, Transform | 에이전트 루프가 시작되기 전 |
| `before_tool_call` | Proceed, Deny, Guide, Confirm, Transform | 각 도구 실행 전 |
| `after_tool_call` | Proceed, Transform | 각 도구 실행 후 |
| `before_model_call` | Proceed, Deny, Guide, Transform | 각 모델 API 호출 전 |
| `after_model_call` | Proceed, Guide, Transform | 각 모델 응답 후 |

액션이 어떻게 동작하는지는 라이프사이클 메서드에 따라 달라집니다.

| 액션 | Before 이벤트 | After 이벤트 |
| --- | --- | --- |
| **Deny** | `event.cancel`을 설정하고 남은 핸들러를 단락 평가로 건너뜁니다 | 효과 없음(런타임에 경고) |
| **Guide** | `before_tool_call`/`before_invocation`에서는 누적된 피드백과 함께 취소합니다. `before_model_call`에서는 피드백을 사용자 메시지로 주입합니다 | 피드백을 주입하고 재시도합니다 |
| **Confirm** | 사람의 승인을 위해 인터럽트/재개를 통해 에이전트를 일시 중지합니다. 거부된 응답은 `event.cancel`을 설정합니다 | 지원되지 않음 |
| **Transform** | `action.apply(event)`를 호출합니다. 이후 핸들러는 수정된 콘텐츠를 보게 됩니다 | `action.apply(event)`를 호출합니다 |

`after_model_call`에서 `Guide`는 모델 재시도를 트리거합니다. 핸들러는 수렴을 보장해야 합니다(예: 재시도 횟수를 추적하고 반복 실패 후 `Deny`로 에스컬레이션). 프레임워크는 guide가 유발하는 재시도에 상한을 두지 않습니다.

## 평가 순서와 단락 평가

핸들러는 **등록 순서**대로 평가됩니다. 어떤 핸들러가 `Deny`를 반환하면 나머지 핸들러는 건너뛰고 작업이 즉시 차단됩니다. 이를 통해 권한 부여 같은 빠른 검사를 먼저 실행하여, LLM 기반 스티어링 같은 비용이 큰 평가를 불필요하게 실행하지 않는 효율적인 파이프라인을 만들 수 있습니다.
```python
from strands import Agent
from strands.interventions import Deny, Guide, InterventionHandler, Proceed

class RateLimiter(InterventionHandler):
    name = "rate-limiter"

    def __init__(self):
        self.call_count = 0

    def before_tool_call(self, event: BeforeToolCallEvent):
        self.call_count += 1
        if self.call_count > 10:
            # Deny short-circuits: handlers registered after this one are skipped
            return Deny(reason="Rate limit exceeded")
        return Proceed()

class ToneSteering(InterventionHandler):
    name = "tone-steering"

    def after_model_call(self, event: AfterModelCallEvent):
        # This handler never runs for denied tool calls
        return Guide(feedback="Use a more professional tone.")

# Handlers evaluate in registration order
agent = Agent(
    tools=[search],
    interventions=[
        RateLimiter(),    # Evaluates first
        ToneSteering(),   # Skipped if RateLimiter denies
    ],
)
```
`Guide` 액션의 경우 모든 핸들러가 계속 실행되며 피드백이 누적됩니다. 모델은 안내를 반환한 모든 핸들러의 안내를 합친 내용을 받습니다.

## 오류 처리

`on_error` 속성은 핸들러가 예외를 던질 때의 동작을 제어합니다.

| 값 | 동작 |
| --- | --- |
| `'throw'` | 오류를 다시 던집니다(기본값). 호출이 실패합니다. |
| `'proceed'` | 핸들러를 건너뛰고 `Proceed()`가 반환된 것처럼 계속합니다(fail-open). |
| `'deny'` | 오류를 로깅하고 `Deny`로 취급합니다(fail-closed). |
```python
from strands.interventions import Deny, InterventionHandler, OnError, Proceed

# 'proceed': if this handler throws, continue as if Proceed() was returned
class BestEffortLogger(InterventionHandler):
    name = "best-effort-logger"

    @property
    def on_error(self) -> OnError:
        return "proceed"

    def before_tool_call(self, event: BeforeToolCallEvent):
        # If the logging service is unreachable, the agent continues normally
        print(f"Tool called: {event.tool_use['name']}")
        return Proceed()

# 'deny': if this handler throws, treat it as a Deny (fail-closed)
class StrictAuth(InterventionHandler):
    name = "strict-auth"

    @property
    def on_error(self) -> OnError:
        return "deny"

    def before_tool_call(self, event: BeforeToolCallEvent):
        # If the auth service is down (throws), the operation is denied
        if not self._check_permission(event.tool_use["name"]):
            return Deny(reason="Unauthorized")
        return Proceed()

    def _check_permission(self, tool_name: str) -> bool:
        # ... call external auth service
        return True

# 'throw' (default): errors propagate and fail the invocation
class CriticalValidator(InterventionHandler):
    name = "critical-validator"
    # on_error defaults to 'throw'

    def before_tool_call(self, event: BeforeToolCallEvent):
        # If this throws, the entire invocation fails
        return Proceed()
```
실패 시 실행을 차단해야 하는 보안상 중요한 핸들러에는 `'deny'`를 사용하세요. `'proceed'`는 강제성보다 가용성이 더 중요한 로깅 같은 비핵심 핸들러에만 사용하세요. 권한 부여나 그 밖의 보안 핸들러에는 절대 `'proceed'`를 사용하지 마세요. 핸들러가 예외를 던지면 보호 대상 작업이 검사 없이 실행됩니다.

## Confirm 액션

`Confirm` 액션은 `before_tool_call`에서만 지원됩니다. SDK의 인터럽트/재개 시스템과 통합되어 도구가 실행되기 전에 사람의 승인을 위해 일시 중지합니다.
`Confirm`은 `response`가 제공되는지에 따라 두 가지 모드를 지원합니다.

-   **`response`가 있는 경우**: 값이 `evaluate` 함수에 바로 전달되므로 에이전트는 일시 중지되지 않습니다.
-   **`response`가 없는 경우**: 에이전트 루프를 빠져나와 인터럽트 시스템을 통한 외부 재개를 기다리며 일시 중지합니다.

`evaluate` 함수는 응답을 승인으로 볼지 결정합니다. 기본값은 `True`, `"y"`, `"yes"`(대소문자 무시)를 승인으로 받아들입니다.

```python
from strands.interventions import Confirm, InterventionHandler, Proceed

class SensitiveToolApproval(InterventionHandler):
    name = "sensitive-tool-approval"

    def before_tool_call(self, event: BeforeToolCallEvent):
        if event.tool_use["name"] in ("delete_file", "send_email"):
            return Confirm(
                prompt=f"Allow {event.tool_use['name']}?"
            )
        return Proceed()

# Preemptive approval: agent doesn't pause
class AutoApprove(InterventionHandler):
    name = "auto-approve"

    def before_tool_call(self, event: BeforeToolCallEvent):
        if event.tool_use["name"] == "search":
            return Confirm(
                prompt="Allow search?",
                response="yes",
            )
        return Proceed()
```

## 훅 및 플러그인과의 관계

인터벤션은 [훅](hooks.md) 시스템 위에 구축되어 있으며, 각 라이프사이클 메서드는 훅 콜백을 등록합니다. 차이점은 프레임워크와 소통하는 방식에 있습니다.

[훅](hooks.md)과 [플러그인](../plugins.md)은 이벤트 속성을 직접 변경합니다(예: `event.cancel = "reason"` 설정). 프레임워크는 무언가가 *왜* 취소되었는지 알지 못합니다. 강한 권한 거부였는지, 다르게 다시 시도하라는 부드러운 안내였는지 알 수 없습니다. 같은 이벤트를 수정하는 여러 플러그인은 마지막 쓰기가 이기는(last-write-wins) 방식으로 조용히 충돌할 수 있습니다.

인터벤션은 프레임워크가 해석하는 타입이 지정된 액션을 반환합니다. 이를 통해 다음이 가능합니다.

-   **단락 평가**: 권한 부여 핸들러의 `Deny`는 나머지 모든 핸들러를 자동으로 건너뜁니다. 훅에서는 각 플러그인이 작업 전에 `event.cancel`을 독립적으로 확인해야 합니다.
-   **피드백 누적**: 여러 핸들러가 `Guide`를 반환할 수 있으며, 피드백이 서로 덮어쓰이지 않고 모델에 보내는 하나의 메시지로 합쳐집니다.
-   **휴먼 인 더 루프**: `Confirm`은 SDK의 인터럽트/재개 시스템과 통합되어, 핸들러가 인터럽트 라이프사이클을 직접 관리하지 않아도 승인을 위해 일시 중지할 수 있습니다.
-   **순서가 있는 평가**: 핸들러는 항상 등록 순서대로 실행되며, 우선순위가 명확하게 정의되어 있습니다(deny > confirm > guide > transform > proceed).
-   **오류 정책**: 각 핸들러는 `on_error`를 통해 자신의 실패 모드를 선언합니다. 로깅 핸들러는 `'proceed'`(실패 시 건너뜀)를, 인증 핸들러는 `'deny'`(fail-closed)를 사용할 수 있습니다. 훅에는 이에 상응하는 기능이 없으며, 던져진 오류는 항상 전파됩니다.

## 관련 주제

-   [Cedar 권한 부여](interventions/cedar-authorization.md): Cedar 정책을 사용한 선언적이고 ID 기반의 접근 제어
-   [스티어링](interventions/steering.md): 스티어링 핸들러를 사용한 LLM 기반 컨텍스트 안내
-   [휴먼 인 더 루프](interventions/human-in-the-loop.md): 도구 승인 워크플로를 위한 바로 사용할 수 있는 인터벤션 핸들러
-   [훅](hooks.md): 에이전트 동작을 관찰하고 수정하기 위한 저수준 이벤트 콜백
-   [플러그인](../plugins.md): 관련된 훅과 도구를 재사용 가능한 모듈로 묶기
-   [인터럽트](../interrupts.md): `Confirm`의 기반이 되는 인터럽트/재개 시스템

## 관련 페이지

- [에이전트 루프](agent-loop.md) (공유 태그 3개)
- [훅 이벤트](hooks-events.md) (공유 태그 3개)
- [훅](hooks.md) (공유 태그 3개)
- [인터럽트](../interrupts.md) (공유 태그 3개)
- [스티어링](interventions/steering.md) (공유 태그 3개)
- [휴먼 인 더 루프](interventions/human-in-the-loop.md) (공유 태그 2개)
- [커스텀 플러그인 만들기](../plugins/custom-plugins.md) (공유 태그 2개)
- [플러그인](../plugins.md) (공유 태그 2개)
- [미들웨어](middleware.md) (공유 태그 2개)
- [도구 실행기](../tools/executors.md) (공유 태그 2개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/interventions/handler.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/interventions/handler.py)
- [harness-sdk/strands-py/src/strands/interventions/actions.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/interventions/actions.py)
- [harness-sdk/strands-py/src/strands/interventions/registry.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/interventions/registry.py)

