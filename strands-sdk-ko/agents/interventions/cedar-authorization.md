> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/interventions/cedar-authorization/

# Cedar 인가

Cedar 인가(Cedar Authorization)는 각 도구(tool) 호출 전에 [Cedar](https://cedarpolicy.com) 정책을 평가하여, 에이전트 동작에 대한 선언적이고 ID 기반(identity-aware)의 접근 제어를 제공합니다. Python 및 TypeScript SDK 모두에서 제공 인터벤션 핸들러(vended intervention handler)로 제공됩니다.

## 동작 방식

핸들러는 도구 호출 경계에 위치합니다. 에이전트가 도구를 호출하려고 하면 Cedar 인가는 해당 호출을 Cedar 인가 요청으로 매핑하고 정책을 평가합니다. 일치하는 `permit` 구문이 없으면 도구 호출은 거부되며, 에이전트는 거부 사유를 설명하는 피드백을 받습니다.

| Cedar 개념 | 매핑 대상 | 예시 |
| --- | --- | --- |
| **Principal** | 사용자 ID | `User::"alice@acme.com"` |
| **Action** | 도구 이름 | `Action::"search"` |
| **Resource** | 정적(제약 없음) | `Resource::"agent"` |
| **Context.input** | 도구 인자 | `{ query: "quarterly report" }` |
| **Context.session** | 호출 메타데이터 | `{ hour_utc: 14, call_count: 3, role: "admin" }` |

설계는 페일 클로즈드(fail-closed) 방식입니다. principal ID를 확인할 수 없으면 모든 도구 호출이 거부됩니다.

## 기본 사용법

특정 도구만 허용하고 나머지는 모두 거부합니다.
```python
from strands import Agent, tool
from strands.vended_interventions.cedar import (
    CedarAuthorization,
)

@tool
def search(query: str) -> str:
    """Search for information."""
    return f"Results for: {query}"

@tool
def delete_record(record_id: str) -> str:
    """Delete a record by ID."""
    return f"Deleted {record_id}"

cedar = CedarAuthorization(
    policies=(
        'permit(principal, action == Action::"search",'
        " resource);"
    ),
)

agent = Agent(
    tools=[search, delete_record],
    interventions=[cedar],
)

agent(
    "Search for quarterly reports then delete record 42"
)
# search is permitted; delete_record is denied
# (no matching permit)
```
Cedar는 기본 거부(default-deny) 의미론을 사용합니다. 일치하는 `permit` 구문이 없는 도구는 자동으로 차단됩니다.

## 역할 기반 접근 제어

각 요청이 사용자 ID를 포함하는 멀티 테넌트 에이전트에서는 `principal_resolver`로 `invocation_state`에서 principal을 추출하고, `context_enricher`로 역할 정보를 Cedar 컨텍스트에 전달하십시오.
```python
from strands import Agent, tool
from strands.vended_interventions.cedar import (
    CedarAuthorization,
)

@tool
def search(query: str) -> str:
    """Search for information."""
    return f"Results for: {query}"

@tool
def delete_record(record_id: str) -> str:
    """Delete a record by ID."""
    return f"Deleted {record_id}"

cedar = CedarAuthorization(
    policies="""
      permit(principal, action, resource)
      when { context.session.role == "admin" };

      permit(
        principal,
        action == Action::"search",
        resource
      )
      when { context.session.role == "analyst" };
    """,
    principal_resolver=lambda state: (
        {"type": "User", "id": state["user_id"]}
        if state.get("user_id")
        else None
    ),
    context_enricher=lambda ctx: {
        "role": ctx["invocation_state"].get(
            "role", "none"
        ),
    },
)

agent = Agent(
    tools=[search, delete_record],
    interventions=[cedar],
)

# admin can use any tool
agent(
    "Delete record 42",
    invocation_state={
        "user_id": "alice",
        "role": "admin",
    },
)

# analyst can only search
agent(
    "Delete record 42",
    invocation_state={
        "user_id": "bob",
        "role": "analyst",
    },
)
# denied: no permit for delete_record with "analyst"
```
`principal_resolver`가 `None`를 반환하면(ID를 찾지 못한 경우), 핸들러는 해당 요청의 모든 도구 호출을 거부합니다.

## 속도 제한

Cedar 정책은 세션 중 각 도구가 성공적으로 호출된 횟수를 추적하는 `context.session.call_count`를 참조할 수 있습니다.
```python
from strands import Agent, tool
from strands.vended_interventions.cedar import (
    CedarAuthorization,
)

@tool
def send_email(to: str, body: str) -> str:
    """Send an email."""
    return f"Sent to {to}"

@tool
def search(query: str) -> str:
    """Search for information."""
    return f"Results for: {query}"

cedar = CedarAuthorization(
    policies="""
      permit(
        principal,
        action == Action::"send_email",
        resource
      )
      when { context.session.call_count < 5 };

      permit(
        principal,
        action == Action::"search",
        resource
      );
    """,
)

agent = Agent(
    tools=[send_email, search],
    interventions=[cedar],
)

# send_email permitted for calls 1-4, denied on 5th
# search is unlimited
```
호출 횟수는 에이전트의 상태와 함께 유지되며 세션을 다시 불러와도 보존됩니다. 성공한 도구 호출만 카운터를 증가시킵니다.

## 스키마 검증

도구 정의를 전달하면 정책의 오타를 생성 시점에 잡아낼 수 있습니다. 핸들러는 도구 정의로부터 Cedar 스키마를 생성하고 이에 대해 정책을 검증합니다.
```python
from strands.vended_interventions.cedar import (
    CedarAuthorization,
    ToolDefinition,
)

search_def: ToolDefinition = {
    "name": "search",
    "inputSchema": {
        "type": "object",
        "properties": {
            "query": {"type": "string"}
        },
    },
}

delete_def: ToolDefinition = {
    "name": "delete_record",
    "inputSchema": {
        "type": "object",
        "properties": {
            "record_id": {"type": "string"}
        },
    },
}

# Valid policies pass schema validation
cedar = CedarAuthorization(
    policies="""
      permit(
        principal,
        action == Action::"search",
        resource
      );
      permit(
        principal,
        action == Action::"delete_record",
        resource
      )
      when { context.session.role == "admin" };
    """,
    tools=[search_def, delete_def],
    context_enricher=lambda ctx: {
        "role": ctx["invocation_state"].get(
            "role", "none"
        ),
    },
)

# A typo in the action name raises at construction:
# CedarAuthorization(
#     policies='permit(principal, action == Action::"deleet_record", resource);',
#     tools=[search_def, delete_def],
# )
# raises ValueError: Cedar policy validation failed:
#   unrecognized action "deleet_record"
```
스키마 검증은 `@cedar-policy/mcp-schema-generator-wasm`(TypeScript)과 `cedar-policy-mcp-schema-generator`(Python)를 통해 [`cedar-for-agents`](https://github.com/cedar-policy/cedar-for-agents) 생태계와 통합됩니다.

## 네임스페이스 정책

[`cedar-agent-policy-builder`](https://github.com/cedar-policy/cedar-for-agents)와 같이 네임스페이스가 있는 Cedar 정책(예: `Action::"search"` 대신 `Agent::Action::"search"`)을 생성하는 정책 생성기를 사용할 때는 `namespace` 옵션을 일치하도록 설정하십시오.
`namespace`를 설정하면 다음과 같이 달라집니다.

| Cedar 개념 | 네임스페이스 없음(기본값) | 네임스페이스 있음(`namespace: 'Agent'`) |
| --- | --- | --- |
| **Action** | `Action::"search"` | `Agent::Action::"search"` |
| **Resource** | `Resource::"agent"` | `Agent::Resource::"default"` |
| **기본 principal** | `User::"anonymous"` | `Agent::User::"anonymous"` |

스키마 생성에도 설정된 네임스페이스가 사용되므로 `tools`와 `namespace`가 함께 올바르게 동작합니다.

참고

`namespace` 옵션은 현재 TypeScript SDK에서만 사용할 수 있습니다. Python 지원은 계획 중입니다.

## 환경 게이팅

`context_enricher`를 통해 환경 메타데이터를 전달하여 배포 컨텍스트에 따라 도구를 차단합니다.
```python
from strands import Agent, tool
from strands.vended_interventions.cedar import (
    CedarAuthorization,
)

@tool
def deploy(version: str) -> str:
    """Deploy the service."""
    return f"Deployed {version}"

cedar = CedarAuthorization(
    policies="""
      permit(
        principal,
        action == Action::"deploy",
        resource
      )
      when {
        context.session has environment &&
        ["staging", "dev"].contains(
          context.session.environment
        )
      };
    """,
    context_enricher=lambda ctx: {
        "environment": ctx["invocation_state"].get(
            "environment", "unknown"
        ),
    },
)

agent = Agent(
    tools=[deploy],
    interventions=[cedar],
)

# works in staging
agent(
    "Deploy the service",
    invocation_state={"environment": "staging"},
)

# denied in production
agent(
    "Deploy the service",
    invocation_state={"environment": "production"},
)

# denied when environment is absent: the enricher falls
# back to "unknown", which is outside the permitted set
agent("Deploy the service")
```
`"production"`을 거부하는 방식보다 환경 허용 목록(allowlist)을 허용하십시오. 허용 목록은 페일 클로즈드를 유지합니다. `invocation_state`에 `environment`가 없으면 enricher의 폴백 값이 허용 집합 밖에 있게 되어 호출이 거부됩니다. 반면 `"production"`을 거부하는 규칙은 해당 호출을 허용하며, 규칙과 정확히 일치하지 않는 모든 표기(`"Production"`, `"prod"`, `"prod-us-east-1"`)도 허용하게 됩니다.

## 파일 기반 정책

프로덕션 배포에서는 정책을 인라인 문자열이 아니라 `.cedar` 파일로 관리하십시오.
```python
from strands.vended_interventions.cedar import (
    CedarAuthorization,
)

cedar = CedarAuthorization(
    policies="./policies/agent.cedar",
    entities="./policies/entities.json",
)
```
핸들러는 생성 시점에 파일을 읽고 파싱합니다. 구문이 잘못되면 즉시 예외가 발생합니다.

## 핫 리로드

에이전트 프로세스를 재시작하지 않고 정책을 업데이트할 수 있습니다.
```python
from strands import Agent, tool
from strands.vended_interventions.cedar import (
    CedarAuthorization,
)

@tool
def search(query: str) -> str:
    """Search for information."""
    return f"Results for: {query}"

cedar = CedarAuthorization(
    policies="./policies/agent.cedar",
)

agent = Agent(
    tools=[search],
    interventions=[cedar],
)

# After editing agent.cedar on disk:
cedar.reload()
# Validates new policies before applying.
# Raises ValueError if invalid.
```
`reload()`는 최신 정책, 엔티티, 스키마 파일을 읽어 검증한 뒤 활성 정책 집합을 원자적으로(atomically) 교체합니다. 검증에 실패하면 이전 정책이 그대로 유지되고 메서드가 예외를 발생시킵니다.

## 컨텍스트 구조

모든 인가 요청에는 구조화된 컨텍스트 객체가 포함됩니다.

```json
{
  "input": { "query": "quarterly report" },
  "session": {
    "hour_utc": 14,
    "call_count": 3,
    "role": "admin"
  }
}
```

-   `context.input`은 도구의 입력 인자를 담고 있으며, 정책에서 `context.input.fieldName`으로 접근할 수 있습니다
-   `context.session.hour_utc`는 현재 UTC 시각(0-23)으로 자동 채워집니다
-   `context.session.call_count`는 도구별 호출 횟수를 추적합니다
-   `context.session`의 추가 필드는 `context_enricher`에서 가져옵니다

## 오류 처리

Cedar 엔진 실패(잘못된 형식의 정책, 평가 오류)는 항상 페일 클로즈드로 처리됩니다. 설정과 관계없이 도구 호출이 거부됩니다.

`on_error` 옵션은 사용자가 제공한 콜백(`principal_resolver` 또는 `context_enricher`)이 예외를 발생시킬 때의 동작을 제어합니다.

-   `'throw'`(기본값): 예외를 호출자에게 다시 발생시킵니다
-   `'deny'`: 콜백 실패를 거부로 처리합니다(페일 클로즈드)
-   `'proceed'`: 콜백 오류에도 불구하고 도구 호출을 허용합니다(페일 오픈)

콜백 오류 시 페일 오픈

`'proceed'`를 사용하면 `principal_resolver` 또는 `context_enricher`에서 발생한 모든 예외가 Cedar 인가 검사 없이 도구 호출을 실행되게 합니다. 에이전트가 접근 제어를 Cedar에 의존한다면 사용하지 마십시오. 호출을 실패시키는 대신 도구 호출을 차단하려면 `'deny'`를 사용하십시오.

## 설치
```bash
pip install strands-agents[cedar]
```

`cedarpy`와 `cedar-policy-mcp-schema-generator`가 필요합니다(extra와 함께 자동으로 설치됩니다).

## Cedar 정책 구문

전체 정책 언어 문법, 연산자, 내장 함수는 [Cedar 정책 언어 레퍼런스](https://docs.cedarpolicy.com/syntax-policy.html)를 참고하십시오.

## 관련 페이지

- [휴먼 인 더 루프(Human in the loop)](human-in-the-loop.md) (공유 태그 2개)
- [인터벤션](../interventions.md) (공유 태그 2개)
- [커스텀 모델 프로바이더 만들기](../../model-providers/custom_model_provider.md) (공유 태그 1개)
- [공격 전략(Attack strategies)](https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/strategies/) (공유 태그 1개)
- [유해성 평가기(Harmfulness evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/harmfulness_evaluator/) (공유 태그 1개)
- [리포트 읽기](https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/reading_the_report/) (공유 태그 1개)
- [레드 티밍](https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/) (공유 태그 1개)
- [거부 평가기(Refusal evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/refusal_evaluator/) (공유 태그 1개)
- [책임 있는 AI](../../safety-security/responsible-ai.md) (공유 태그 1개)
- [공격 점수 매기기](https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/evaluators/) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_interventions/cedar/cedar_authorization.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_interventions/cedar/cedar_authorization.py)

