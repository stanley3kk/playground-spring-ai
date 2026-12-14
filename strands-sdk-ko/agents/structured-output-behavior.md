> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/structured-output-behavior/

# 구조화된 출력 동작 방식

구조화된 출력(structured output)을 사용하면 에이전트가 텍스트 대신 검증된 객체를 반환합니다. 스키마를 정의하여 에이전트 또는 개별 호출에 연결하면 결과에서 객체를 읽을 수 있습니다. 실제 예제는 [구조화된 출력 반환하기](structured-output.md)를 참고하세요.

## 동작 방식

Strands는 모델에게 응답에 JSON을 직접 작성하도록 요청하지 않습니다. 대신 스키마를 도구(tool)로 변환하고, 모델은 필드 값을 입력으로 하여 이 도구를 호출함으로써 객체를 반환합니다. 이 도구는 모델이 채울 수 있는 타입이 지정된 입력 스키마를 제공하며, Strands가 [에이전트 루프(agent loop)](agent-loop.md)를 통해 검증 오류를 모델에 되돌려 보낼 수 있게 해 줍니다.

> **다이어그램:** 구조화된 출력의 동작 방식. 스키마는 에이전트 루프 안에서 모델에 도구로 제공됩니다. 모델이 구조화된 출력 도구를 호출하면 도구가 호출 인자를 스키마에 대해 검증합니다. 검증에 실패하면 오류가 모델에 전달되어 다시 시도할 수 있습니다. 인자가 유효하면 검증된 객체가 에이전트 결과에 담깁니다.

스키마를 지정한 각 호출에서는 다음과 같이 동작합니다.

1.  Strands가 스키마로 만든 구조화된 출력 도구를 에이전트의 도구에 추가합니다.
2.  모델은 평소처럼 동작하며, 그 과정에서 다른 도구를 호출할 수 있습니다.
3.  모델이 필드 값을 담아 구조화된 출력 도구를 호출합니다.
4.  Strands가 해당 입력을 검증합니다. 검증을 통과하면 호출이 종료되고 객체는 `result.structured_output`에 담깁니다. 호출을 스트리밍하는 경우에는 마지막 결과 이벤트에 담깁니다.
5.  호출이 끝나면 Strands가 구조화된 출력 도구를 제거합니다.

## 스키마

스키마는 객체가 가져야 할 필드를 나열합니다. Strands가 이 스키마로 도구를 만들기 때문에 모델은 모든 필드 설명을 읽습니다.
스키마는 [Pydantic 모델](https://docs.pydantic.dev/latest/concepts/models/)입니다. 도구 이름은 클래스 이름을 따르므로, `TicketTriage` 스키마는 `TicketTriage` 도구를 만듭니다. 클래스 docstring은 도구 설명이 되고, 각 `Field(description=...)`는 모델에게 해당 필드를 설명합니다.
Strands는 필요한 다른 도구를 모두 사용한 뒤 마지막에 이 도구를 호출하라는 지시를 도구 설명에 추가합니다.

## 에이전트 스키마와 호출 스키마

에이전트를 생성할 때 설정한 스키마는 모든 호출에 적용됩니다. 호출에 전달한 스키마는 해당 호출에만 적용되며 에이전트의 스키마보다 우선합니다.
```python
from pydantic import BaseModel
from strands import Agent

class CustomerInfo(BaseModel):
    name: str
    email: str

class RefundRequest(BaseModel):
    order_id: str
    amount: float

agent = Agent(structured_output_model=CustomerInfo, callback_handler=None)

customer = agent("This is Dana Ruiz, dana@example.com.").structured_output
refund = agent(
    "Please refund order 4512. It was $49.99.",
    structured_output_model=RefundRequest,
).structured_output

print(customer)
print(refund)
```

출력 예시:

```plaintext
name='Dana Ruiz' email='dana@example.com'
order_id='4512' amount=49.99
```

`Agent.structured_output()`과 `Agent.structured_output_async()`는 더 이상 사용되지 않으며(deprecated) `DeprecationWarning`을 발생시킵니다. 위 예제처럼 스키마를 호출에 전달하세요.

에이전트 스키마는 컨텍스트만 쌓는 턴을 포함한 모든 호출에 적용됩니다. 일부 호출에서 일반 텍스트로 답변해야 한다면 스키마를 호출마다 전달하세요.

## 검증 오류

스키마에는 날짜가 미래인지 확인하는 검사처럼 모델이 처음부터 항상 만족시키지는 못하는 규칙을 둘 수 있습니다. 입력이 검증에 실패해도 Strands는 예외를 발생시키지 않습니다. 대신 검증 오류를 도구 결과로 모델에 돌려주며, 모델은 수정된 값으로 도구를 다시 호출할 수 있습니다.
```python
from datetime import date

from pydantic import BaseModel, field_validator
from strands import Agent

class FollowUp(BaseModel):
    """A follow-up task for a support ticket."""

    action: str
    due_date: date

    @field_validator("due_date")
    @classmethod
    def must_be_in_future(cls, value: date) -> date:
        if value <= date.today():
            raise ValueError(f"due_date must be after {date.today().isoformat()}")
        return value

agent = Agent(callback_handler=None)
result = agent(
    "Schedule a follow-up call with the customer next Tuesday.",
    structured_output_model=FollowUp,
)
print(result.structured_output)
```

출력 예시:

```plaintext
action='Schedule a follow-up call with the customer' due_date=datetime.date(2026, 10, 20)
```

모델은 오늘 날짜를 알지 못하므로 첫 번째 추측이 검사에 실패할 수 있습니다.

```plaintext
Example:
1. Model calls the structured output tool with a due date of 2025-07-22
2. Validation fails, and the model receives "due_date must be after 2026-10-12"
3. Model calls the tool again with 2026-10-13
4. Validation passes, and the invocation returns the object
```

이와 같은 규칙은 프롬프트가 아니라 스키마에 두세요. 모델은 정확한 오류 메시지를 보게 되므로, 모델이 그에 따라 행동할 수 있는 지시문 형태로 작성하는 것이 좋습니다. 모델은 필요한 만큼 재시도할 수 있으며, 재시도 횟수를 제한하려면 [시도 횟수 제한](#limit-attempts)을 참고하세요.

## 강제 도구 호출

모델이 구조화된 출력 도구를 호출하지 않고 텍스트 응답으로 턴을 끝내는 경우가 있습니다. 이때 Strands는 구조화된 출력 도구 호출을 필수로 지정하여 한 번 재시도하며, 모델이 선택할 수 있는 동작은 이 도구를 호출하는 것뿐입니다.
재시도 전에 Strands는 대화에 사용자 메시지 `You must format the previous response as structured output.`를 추가합니다. 이 메시지를 바꾸려면 에이전트 또는 개별 호출에 `structured_output_prompt`를 전달하세요. 호출에 전달한 값은 에이전트의 값보다 우선합니다.

```python
from pydantic import BaseModel
from strands import Agent

class Contact(BaseModel):
    name: str
    email: str

agent = Agent(
    structured_output_prompt="Return the contact details you found as a Contact.",
    callback_handler=None,
)
result = agent("Reach Dana Ruiz at dana@example.com.", structured_output_model=Contact)
print(result.structured_output)
```

출력 예시:

```plaintext
name='Dana Ruiz' email='dana@example.com'
```
재시도 후에도 유효한 구조화된 출력이 반환되지 않으면 호출은 `StructuredOutputException`를 발생시킵니다. 애플리케이션에서 대체 동작을 수행할 수 있는 위치에서 이를 처리하세요. [구조화된 출력 반환하기](structured-output.md#request-structured-output)에 예제가 있습니다. 예외를 발생시키는 대신 다시 시도하게 하려면 시도 횟수 제한을 설정하세요.

## 시도 횟수 제한

모델이 구조화된 출력 생성에 실패할 수 있는 횟수를 제한하려면 호출에

`limits['structured_output_attempts']`

를 설정합니다. 실패한 모델 응답 하나가 한 번의 시도로 계산됩니다. 즉, 검증에 실패한 구조화된 출력 도구 호출 또는 유효한 구조화된 출력을 반환하지 못한 강제 재시도가 해당됩니다. 제한을 설정하면 Strands는 강제 재시도가 실패해도 예외를 발생시키지 않고 다시 시도합니다. 강제 재시도 전에 다른 도구를 호출한 횟수는 계산되지 않습니다.

TypeScript에서는 콘텐츠 필터나 가드레일이 중단시킨 강제 재시도도 실패한 시도로 계산되며 제한 범위 안에서 다시 시도됩니다. Python에서는 해당 재시도가 `content_filtered`와 같은 별도의 중단 사유(stop reason)로 호출을 종료합니다.

제한에 도달하면 다음 모델 호출 전에 호출이 중단됩니다. 결과의 중단 사유는

`limit_structured_output_attempts`

이며 구조화된 출력은 없습니다.
```python
from pydantic import BaseModel
from strands import Agent

class Contact(BaseModel):
    name: str
    email: str

agent = Agent(callback_handler=None)
result = agent(
    "Find the contact details in this note: call Dana back tomorrow.",
    structured_output_model=Contact,
    limits={"structured_output_attempts": 3},
)
if result.stop_reason == "limit_structured_output_attempts":
    print("No valid contact after 3 attempts")
else:
    print(result.structured_output)
```
이 제한은 다른 [호출 제한](lifecycle-controls.md#cap-the-work-one-call-can-do)과 마찬가지로 요청 전체에 적용됩니다. 같은 요청에서 도구로 실행되는 에이전트도 이 제한에 포함되며, `result.invocation_context`를 이후 호출에 전달하면 제한이 이어집니다.

## 관련 페이지

- [LiteLLM](../model-providers/litellm.md) (공유 태그 1개)
- [구조화된 출력 반환하기](structured-output.md) (공유 태그 1개)
- [구조화된 출력 유사도 평가기](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/structured_output_evaluator/) (공유 태그 1개)
- [모델 라우팅](../model-providers/model-routing.md) (공유 태그 1개)
- [OpenAI](../model-providers/openai.md) (공유 태그 1개)
- [Writer](../model-providers/writer.md) (공유 태그 1개)
- [Anthropic](../model-providers/anthropic.md) (공유 태그 1개)
- [프로덕션 수명 주기 제어](lifecycle-controls.md) (공유 태그 1개)
- [재시도 전략](retry-strategies.md) (공유 태그 1개)
- [카오스 테스트](https://strandsagents.com/docs/user-guide/evals-sdk/chaos_testing/) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/tools/structured_output/structured_output_tool.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/tools/structured_output/structured_output_tool.py)
- [harness-sdk/strands-py/src/strands/event_loop/event_loop.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/event_loop/event_loop.py)

