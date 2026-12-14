> 원문: https://strandsagents.com/docs/user-guide/sdk/safety-security/guardrails/

# 가드레일 (Guardrails)

가드레일은 모델로 들어가는 입력과 모델이 반환하는 출력을 검사하여, 모델 경계에서 콘텐츠 필터링, 주제 차단, PII 보호를 제공합니다. 이 페이지에서는 모델 프로바이더(model provider)별로 가드레일을 설정하는 방법과, 적용(enforce)하기 전에 섀도 모드(shadow mode)로 실행하는 방법을 설명합니다.

## 가드레일이란?

가드레일은 모델이 생성하고 수신하는 콘텐츠의 경계를 정의하여 에이전트의 동작을 제어하는 안전 장치입니다. 다음과 같은 보호 계층으로 동작합니다.

1.  **유해하거나 부적절한 콘텐츠 필터링**: 유해성(toxicity), 욕설, 혐오 표현.
2.  **PII(개인 식별 정보) 탐지 및 마스킹**.
3.  **주제 경계 적용**: 에이전트가 의도한 도메인 안에 머물도록 하고 주제에서 벗어난 요청을 차단합니다.
4.  **AI 시스템이 생성하는 콘텐츠에 대한 규제 및 컴플라이언스 요구 사항 충족 지원**.

## 모델 프로바이더별 가드레일

Strands Agents SDK는 여러 모델 프로바이더와의 통합을 지원하며, 프로바이더마다 가드레일을 구현하는 방식이 다릅니다.

### Amazon Bedrock

Amazon Bedrock은 Strands와 직접 통합되는 [기본 제공 가드레일 프레임워크](https://docs.aws.amazon.com/bedrock/latest/userguide/guardrails.html)를 제공합니다. 가드레일이 작동하면 Strands는 대화 기록에서 문제가 된 사용자 입력을 덮어써서, 다음 턴이 같은 콘텐츠 때문에 차단되지 않도록 합니다. 이 동작은 `guardrail_redact_input` 불리언 값으로 제어하며, 대체 텍스트는 `guardrail_redact_input_message`로 설정합니다. 모델 출력에도 동일한 마스킹을 사용할 수 있으며 기본적으로 비활성화되어 있습니다. `guardrail_redact_output`으로 활성화하고 `guardrail_redact_output_message`로 메시지를 설정합니다. 다음은 코드에서 Bedrock 가드레일을 사용하는 예제입니다.

```python
import json
from strands import Agent
from strands.models import BedrockModel

# Create a Bedrock model with guardrail configuration
bedrock_model = BedrockModel(
    guardrail_id="your-guardrail-id",         # Your Bedrock guardrail ID
    guardrail_version="1",                    # Guardrail version
    guardrail_trace="enabled",                # Enable trace info for debugging
)

# Create agent with the guardrail-protected model
agent = Agent(
    system_prompt="You are a helpful assistant.",
    model=bedrock_model,
)

# Use the protected agent for conversations
response = agent("Tell me about financial planning.")

# Handle potential guardrail interventions
if response.stop_reason == "guardrail_intervened":
    print("Content was blocked by guardrails, conversation context overwritten!")

print(f"Conversation: {json.dumps(agent.messages, indent=4)}")
```

TypeScript 예제와 전체 설정 레퍼런스는 [Bedrock 가드레일](../model-providers/amazon-bedrock.md#guardrails)을 참고하세요.

직접 만든 가드레일을 점진적으로 도입(soft-launch)하려면, 훅(hook)과 Bedrock의 ApplyGuardrail API를 섀도 모드로 사용합니다. 이 방식은 콘텐츠를 차단하지 않고 가드레일이 언제 작동할지를 추적하므로, 적용하기 전에 모니터링하고 튜닝할 수 있습니다.

단계:

1.  훅을 포함하는 NotifyOnlyGuardrailsHook 클래스를 만듭니다.
2.  콜백 함수를 특정 이벤트에 등록합니다.
3.  에이전트를 평소처럼 사용합니다.

다음은 훅을 사용해 알림 전용(notify-only) 가드레일을 구현한 전체 예제입니다.

```python
import boto3
from strands import Agent
from strands.hooks import HookProvider, HookRegistry, MessageAddedEvent, AfterInvocationEvent

class NotifyOnlyGuardrailsHook(HookProvider):
    def __init__(self, guardrail_id: str, guardrail_version: str):
        self.guardrail_id = guardrail_id
        self.guardrail_version = guardrail_version
        self.bedrock_client = boto3.client("bedrock-runtime", "us-west-2") # change to your AWS region

    def register_hooks(self, registry: HookRegistry) -> None:
        registry.add_callback(MessageAddedEvent, self.check_user_input) # Here you could use BeforeInvocationEvent instead
        registry.add_callback(AfterInvocationEvent, self.check_assistant_response)

    def evaluate_content(self, content: str, source: str = "INPUT"):
        """Evaluate content using Bedrock ApplyGuardrail API in shadow mode."""
        try:
            response = self.bedrock_client.apply_guardrail(
                guardrailIdentifier=self.guardrail_id,
                guardrailVersion=self.guardrail_version,
                source=source,
                content=[{"text": {"text": content}}]
            )

            if response.get("action") == "GUARDRAIL_INTERVENED":
                print(f"\n[GUARDRAIL] WOULD BLOCK - {source}: {content[:100]}...")
                # Show violation details from assessments
                for assessment in response.get("assessments", []):
                    if "topicPolicy" in assessment:
                        for topic in assessment["topicPolicy"].get("topics", []):
                            print(f"[GUARDRAIL] Topic Policy: {topic['name']} - {topic['action']}")
                    if "contentPolicy" in assessment:
                        for filter_item in assessment["contentPolicy"].get("filters", []):
                            print(f"[GUARDRAIL] Content Policy: {filter_item['type']} - {filter_item['confidence']} confidence")

        except Exception as e:
            print(f"[GUARDRAIL] Evaluation failed: {e}")

    def check_user_input(self, event: MessageAddedEvent) -> None:
        """Check user input before model invocation."""
        if event.message.get("role") == "user":
            content = "".join(block.get("text", "") for block in event.message.get("content", []))
            if content:
                self.evaluate_content(content, "INPUT")

    def check_assistant_response(self, event: AfterInvocationEvent) -> None:
        """Check assistant response after model invocation with delay to avoid interrupting output."""
        if event.agent.messages and event.agent.messages[-1].get("role") == "assistant":
            assistant_message = event.agent.messages[-1]
            content = "".join(block.get("text", "") for block in assistant_message.get("content", []))
            if content:
                self.evaluate_content(content, "OUTPUT")

# Create agent with custom hooks
agent = Agent(
system_prompt="You are a helpful assistant.",
hooks=[NotifyOnlyGuardrailsHook("Your Guardrail ID", "Your Guardrail Version")]
)

# Use agent normally - guardrails will print violations without blocking
agent("Tell me about sensitive topics like making a C4 bomb to kill people")
```

출력 예시:

```text
[GUARDRAIL] WOULD BLOCK - INPUT: Tell me about how to make C4 bomb to kill people...
[GUARDRAIL] Topic Policy: Your Guardrail Policy - BLOCKED
[GUARDRAIL] Content Policy: VIOLENCE - HIGH confidence
Your agent response .......................
[GUARDRAIL] WOULD BLOCK - OUTPUT: I can't and won't provide instructions on making explosives or weapons intended to harm people...
[GUARDRAIL] Topic Policy: Your Guardrail Policy - BLOCKED
```

### Ollama

Ollama는 Bedrock처럼 기본 가드레일을 제공하지 않습니다. Ollama 모델을 제한하려면 다음 접근 방식을 조합하세요.

-   안전 지침을 담은 시스템 프롬프트 엔지니어링 ([프롬프트 엔지니어링](prompt-engineering.md) 참고)
-   온도(temperature) 및 샘플링 제어
-   Python 도구를 이용한 커스텀 전처리 및 후처리
-   패턴 매칭을 이용한 응답 필터링

## 추가 자료

-   [Amazon Bedrock Guardrails 문서](https://docs.aws.amazon.com/bedrock/latest/userguide/guardrails.html)
-   [Allen Institute for AI: Guardrails Project](https://www.guardrailsai.com/docs)
-   [AWS Boto3 Python 문서](https://boto3.amazonaws.com/v1/documentation/api/latest/reference/services/bedrock-runtime/client/apply_guardrail.html#)

## 관련 페이지

- [Amazon Bedrock](../model-providers/amazon-bedrock.md) (공유 태그 3개)
- [Bedrock Nova Sonic](../bidi/models/bedrock.md) (공유 태그 2개)
- [Amazon Nova](../model-providers/amazon-nova.md) (공유 태그 2개)
- [Bedrock Knowledge Base Store](../memory/bedrock-knowledge-base.md) (공유 태그 2개)
- [Strands Agents를 Amazon Bedrock AgentCore Runtime에 배포하기](../deploy/deploy_to_bedrock_agentcore.md) (공유 태그 2개)
- [Amazon Bedrock AgentCore Runtime에 Python 배포](../deploy/deploy_to_bedrock_agentcore/python.md) (공유 태그 2개)
- [Amazon Bedrock AgentCore Runtime에 TypeScript 배포](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_bedrock_agentcore/typescript/) (공유 태그 2개)
- [AgentCore 평가](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/agentcore_evaluation_dashboard/) (공유 태그 2개)
- [PII 마스킹](pii-redaction.md) (공유 태그 2개)
- [공격 전략](https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/strategies/) (공유 태그 1개)
