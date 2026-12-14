> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/structured-output/

# 구조화된 출력(Structured Output)

에이전트는 텍스트로 답변하며, 사람이 읽을 때는 이것으로 충분합니다. 하지만 코드가 답변을 바탕으로 동작해야 할 때 텍스트는 파싱하기 어렵습니다. 구조화된 출력(structured output)은 텍스트 대신 객체를 반환합니다. 필요한 필드를 스키마(schema)로 기술하면 에이전트가 해당 필드를 가진 객체를 반환하며, 이 객체는 스키마에 맞게 검증됩니다.

스키마에는 각 필드의 이름, 타입, 설명을 나열합니다. Python에서는 `strands-agents`와 함께 설치되는 [Pydantic 모델](https://docs.pydantic.dev/latest/concepts/models/)로 작성합니다. TypeScript에서는 [Zod 스키마](https://zod.dev/)로 작성하며, Zod는 `npm install zod`로 설치합니다.

## 구조화된 출력 요청하기

다음 에이전트는 고객 지원 메시지를 읽고, 티켓을 라우팅하는 데 코드가 필요로 하는 카테고리, 우선순위, 요약을 반환합니다.
```python
from typing import Literal

from pydantic import BaseModel, Field
from strands import Agent
from strands.types.exceptions import StructuredOutputException

class TicketTriage(BaseModel):
    """Routing decision for one customer support message."""

    category: Literal["billing", "bug", "account", "other"] = Field(
        description="The team that should handle the message"
    )
    priority: Literal["low", "medium", "high"] = Field(
        description="high when the customer is blocked or losing money"
    )
    summary: str = Field(description="One sentence describing the problem")

def triage(message: str) -> TicketTriage:
    # A fresh agent per message keeps tickets from sharing conversation history
    agent = Agent(callback_handler=None)
    try:
        result = agent(message, structured_output_model=TicketTriage)
    except StructuredOutputException:
        # Send anything the agent can't classify to a person
        return TicketTriage(category="other", priority="medium", summary=message)
    return result.structured_output

ticket = triage("I was charged twice this month and need one of the charges refunded.")
print(f"{ticket.priority} | {ticket.category} | {ticket.summary}")
```

`invoke_async`도 같은 인자를 받습니다.
일반적인 출력 예시:

```plaintext
high | billing | Customer was charged twice this month and is requesting a refund.
```

`TicketTriage`는 라우팅 코드에 필요한 필드를 나열합니다. `category`와 `priority`는 고정된 값만 받으므로, 에이전트는 사용자가 정의한 팀과 우선순위 중에서만 고를 수 있습니다. 모델은 각 필드의 설명을 읽으므로, 필드의 타입만 적지 말고 그 필드가 무엇을 의미하는지 설명하세요.

스키마를 `structured_output_model`로 전달하고, 객체는 `result.structured_output`에서 읽습니다. Python에서 이 객체는 사용자가 정의한 모델의 인스턴스입니다. TypeScript에서는 `z.infer` 타입으로 캐스팅합니다.

에이전트가 객체를 반환하지 못하면 호출은 `StructuredOutputException`를 발생시킵니다. `triage`는 이 예외를 잡아서 사람이 검토할 수 있도록 `other` 카테고리의 티켓을 반환합니다.

필드 값이 유효하지 않은 경우에는 예외가 발생하지 않습니다. Strands가 검증 오류를 에이전트에게 돌려보내면 에이전트가 이를 수정합니다.

## 도구 사용하기

에이전트는 객체를 반환하기 전에 도구(tool)를 호출할 수 있습니다. 다음 예제에서는 이메일로 고객의 이름과 요금제를 조회합니다.
```python
from typing import Literal

from pydantic import BaseModel
from strands import Agent, tool

@tool
def lookup_customer(email: str) -> dict:
    """Look up a customer's name and plan by email address."""
    customers = {"dana@example.com": {"name": "Dana Ruiz", "plan": "enterprise"}}
    return customers.get(email, {"name": "unknown", "plan": "free"})

class CustomerTicket(BaseModel):
    customer_name: str
    plan: Literal["free", "pro", "enterprise"]
    priority: Literal["low", "medium", "high"]

agent = Agent(tools=[lookup_customer], callback_handler=None)
result = agent(
    "From dana@example.com: our dashboard has been down for an hour.",
    structured_output_model=CustomerTicket,
)
print(result.structured_output)
```

일반적인 출력 예시:

```plaintext
customer_name='Dana Ruiz' plan='enterprise' priority='high'
```

## 대화에서 정보 추출하기

스키마는 이를 전달한 호출에만 적용되므로, 이전 턴은 평소처럼 텍스트를 반환합니다. 에이전트는 전체 대화를 바탕으로 필드를 채웁니다.
```python
from pydantic import BaseModel
from strands import Agent

class Escalation(BaseModel):
    problem: str
    steps_tried: list[str]

agent = Agent(callback_handler=None)
agent("Hi, I can't log in to my account.")
agent("I reset my password twice, and the reset email never arrives.")

result = agent(
    "Summarize this conversation for the escalation team.",
    structured_output_model=Escalation,
)
escalation = result.structured_output
print(escalation.problem)
for step in escalation.steps_tried:
    print(f"- {step}")
```
일반적인 출력 예시:

```plaintext
The user is unable to log in and is not receiving password reset emails.
- User reset their password twice but never received the reset email.
- Agent suggested checking the spam folder for the reset email.
```

## 응답 스트리밍하기

스트림에도 같은 방식으로 스키마를 전달합니다. 텍스트는 모델이 작성하는 대로 청크(chunk) 단위로 도착하고, 객체는 최종 결과에 한 번만 도착합니다.
```python
import asyncio

from pydantic import BaseModel
from strands import Agent

class ReplyDraft(BaseModel):
    subject: str
    body: str

async def main():
    agent = Agent(callback_handler=None)
    async for event in agent.stream_async(
        "Draft a reply apologizing for a delayed refund.",
        structured_output_model=ReplyDraft,
    ):
        if "data" in event:
            print(event["data"], end="", flush=True)
        elif "result" in event:
            draft = event["result"].structured_output
            print(f"\nSubject: {draft.subject}")

asyncio.run(main())
```
일반적인 출력 예시:

```plaintext
I'd be happy to help draft a reply apologizing for a delayed refund!
Subject: Apology for Your Delayed Refund
```

## 다음 단계

-   [구조화된 출력](structured-output-behavior.md): 에이전트 수준 스키마, 스키마가 도구로 변환되는 방식, 검증 재시도, 오류를 다룹니다.
-   [응답 스트리밍](../streaming.md): 스트림이 전달하는 모든 이벤트 유형을 다룹니다.
-   [사용자 정의 도구 만들기](../tools/custom-tools.md): `lookup_customer` 같은 도구를 작성하는 방법을 다룹니다.

## 관련 페이지

- [LiteLLM](../model-providers/litellm.md) (공유 태그 1개)
- [구조화된 출력 유사도 평가기](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/structured_output_evaluator/) (공유 태그 1개)
- [구조화된 출력](structured-output-behavior.md) (공유 태그 1개)
- [OpenAI](../model-providers/openai.md) (공유 태그 1개)
- [Writer](../model-providers/writer.md) (공유 태그 1개)
- [Anthropic](../model-providers/anthropic.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/agent/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/agent/agent.py)

