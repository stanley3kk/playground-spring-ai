> 원문: https://strandsagents.com/docs/user-guide/sdk/safety-security/pii-redaction/

# PII 마스킹(PII Redaction)

트레이스와 로그가 시스템 밖으로 나가기 전에 개인 정보를 마스킹(redaction)하여, 에이전트의 텔레메트리(telemetry)에 개인 데이터가 포함되지 않도록 하십시오. Strands는 자체 텔레메트리 생성 과정에서 PII를 마스킹하지 않으므로, 서드파티 라이브러리를 사용하거나 OpenTelemetry Collector에서 마스킹을 추가해야 합니다. 이 페이지에서는 두 가지 방법을 모두 설명합니다.

## PII 마스킹이란

개인 식별 정보(Personally Identifiable Information, PII)는 다음과 같이 정의됩니다. 단독으로 또는 특정 개인과 연결되었거나 연결될 수 있는 다른 정보와 결합하여 개인의 신원을 구별하거나 추적하는 데 사용될 수 있는 정보입니다.

PII 마스킹은 잠재적인 개인정보 침해를 방지하고 규정 준수를 보장하기 위해, 저장하거나 전송하기 전에 텔레메트리 데이터에서 민감한 정보를 식별하여 제거하거나 가리는 과정입니다.

## PII 마스킹이 필요한 이유

PII 마스킹은 다음과 같은 이유로 중요합니다.

-   **개인정보 규정 준수**: 사용자의 민감한 정보를 보호하고 전 세계 데이터 개인정보 보호 규정을 준수합니다.
    
-   **보안**: 데이터 유출과 개인 정보의 무단 노출 위험을 줄입니다.
    
-   **운영 안전성**: 애플리케이션과 관측성(observability) 플랫폼 내에서 안전한 데이터 처리 관행을 유지합니다.
    

## PII 마스킹 구현 방법

Strands Harness SDK는 핵심 텔레메트리 생성 과정에서 PII 마스킹을 기본적으로 수행하지 않지만, PII 마스킹을 달성하는 두 가지 효과적인 방법을 권장합니다.

### 옵션 1: 서드파티 전문 라이브러리 사용 \[권장\]

Langfuse, LLM Guard, Presidio, AWS Comprehend 같은 전문 외부 라이브러리를 사용하면 높은 품질의 PII 탐지와 마스킹을 수행할 수 있습니다.

#### 단계별 통합 가이드

##### 1단계: 선택한 PII 마스킹 라이브러리를 설치합니다.

[LLM Guard](https://protectai.com/llm-guard)를 사용하는 예시입니다.

```bash
pip install llm-guard
```

##### 2단계: 필요한 모듈을 가져오고 Vault와 Anonymize 스캐너를 초기화합니다.

```python
from llm_guard.vault import Vault
from llm_guard.input_scanners import Anonymize
from llm_guard.input_scanners.anonymize_helpers import BERT_LARGE_NER_CONF

vault = Vault()

# Create anonymize scanner
def create_anonymize_scanner():
    scanner = Anonymize(
        vault,
        recognizer_conf=BERT_LARGE_NER_CONF,
        language="en"
    )
    return scanner
```

##### 3단계: Anonymize 스캐너를 사용하는 마스킹 함수를 정의합니다.

```python
def masking_function(data, **kwargs):
    if isinstance(data, str):
        scanner = create_anonymize_scanner()
        # Scan and redact the data
        sanitized_data, is_valid, risk_score = scanner.scan(data)
        return sanitized_data
    return data
```

##### 4단계: Langfuse 같은 관측성 플랫폼에 마스킹 함수를 설정합니다.

```python
from langfuse import Langfuse

langfuse = Langfuse(mask=masking_function)
```

##### 5단계: PII가 포함된 샘플 함수를 만듭니다.

```python
from langfuse import observe
@observe()
def generate_report():
    report = "John Doe met with Jane Smith to discuss the project."
    return report

result = generate_report()
print(result)
# Output: [REDACTED_PERSON] met with [REDACTED_PERSON] to discuss the project.

langfuse.flush()
```

#### Strands 에이전트를 사용한 전체 예제

```python
from strands import Agent
from llm_guard.vault import Vault
from llm_guard.input_scanners import Anonymize
from llm_guard.input_scanners.anonymize_helpers import BERT_LARGE_NER_CONF
from langfuse import Langfuse, observe

vault = Vault()

def create_anonymize_scanner():
    """Creates a reusable anonymize scanner."""
    return Anonymize(vault, recognizer_conf=BERT_LARGE_NER_CONF, language="en")

def masking_function(data, **kwargs):
    """Langfuse masking function to recursively redact PII."""
    if isinstance(data, str):
        scanner = create_anonymize_scanner()
        sanitized_data, _, _ = scanner.scan(data)
        return sanitized_data
    elif isinstance(data, dict):
        return {k: masking_function(v) for k, v in data.items()}
    elif isinstance(data, list):
        return [masking_function(item) for item in data]
    return data

langfuse = Langfuse(mask=masking_function)

class CustomerSupportAgent:
    def __init__(self):
        self.agent = Agent(
            system_prompt="You are a helpful customer service agent. Respond professionally to customer inquiries."
        )

    @observe
    def process_sanitized_message(self, sanitized_payload):
        """Processes a pre-sanitized payload and expects sanitized input."""
        sanitized_content = sanitized_payload.get("prompt", "empty input")

        conversation = f"Customer: {sanitized_content}"

        response = self.agent(conversation)
        return response

def process():
    support_agent = CustomerSupportAgent()
    scanner = create_anonymize_scanner()

    raw_payload = {
        "prompt": "Hi, I'm Jonny Test. My phone number is 123-456-7890 and my email is john@example.com. I need help with my order #123456789."
    }

    sanitized_prompt, _, _ = scanner.scan(raw_payload["prompt"])
    sanitized_payload = {"prompt": sanitized_prompt}

    response = support_agent.process_sanitized_message(sanitized_payload)

    print(f"Response: {response}")
    langfuse.flush()

    #Example input: prompt:
        # "Hi, I'm [REDACTED_PERSON_1]. My phone number is [REDACTED_PHONE_NUMBER_1] and my email is [REDACTED_EMAIL_ADDRESS_1]. I need help with my order #123456789."
    #Example output:
        # #Hello! I'd be happy to help you with your order #123456789.
        # To better assist you, could you please let me know what specific issue you're experiencing with this order? For example:
        # - Are you looking for a status update?
        # - Need to make changes to the order?
        # - Having delivery issues?
        # - Need to process a return or exchange?
        #
        # Once I understand what you need help with, I'll be able to provide you with the most relevant assistance."

if __name__ == "__main__":
    process()
```

### 옵션 2: OpenTelemetry Collector 구성 사용 \[Collector 수준 마스킹\]

Collector 수준에서 직접 PII 마스킹을 구현합니다. 중앙 집중식 제어에 이상적입니다.

#### 예제 코드:

1.  Collector 구성(예: otel-collector-config.yaml)을 편집합니다.

```yaml
processors:
  attributes/pii:
    actions:
      - key: user.email
        action: delete
      - key: http.url
        regex: '(\?|&)(token|password)=([^&]+)'
        action: update
        value: '[REDACTED]'

service:
  pipelines:
    traces:
      processors: [attributes/pii]
```

2.  업데이트된 구성으로 OTEL collector를 배포하거나 재시작합니다.

#### 예시:

##### 적용 전:

```json
{
  "user.email": "user@example.com",
  "http.url": "https://example.com?token=abc123"
}
```

##### 적용 후:

```json
{
  "http.url": "https://example.com?token=[REDACTED]"
}
```

## 추가 자료

-   [PII 정의](https://www.dol.gov/general/ppii)
-   [OpenTelemetry 공식 문서](https://opentelemetry.io/docs/collector/transforming-telemetry/)
-   [LLM Guard](https://protectai.com/llm-guard)

## 관련 페이지

- [Logging](../observability-evaluation/logs.md) (공유 태그 2개)
- [Guardrails](guardrails.md) (공유 태그 2개)
- [AgentCore evaluations](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/agentcore_evaluation_dashboard/) (공유 태그 2개)
- [Amazon Bedrock](../model-providers/amazon-bedrock.md) (공유 태그 2개)
- [Evaluating remote traces](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/trace_providers/) (공유 태그 1개)
- [Metrics](../observability-evaluation/metrics.md) (공유 태그 1개)
- [Observability](../observability-evaluation/observability.md) (공유 태그 1개)
- [Observe your agent](https://strandsagents.com/docs/user-guide/sdk/safety-security/observability-evaluation/) (공유 태그 1개)
- [Task decorator](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/eval_task/) (공유 태그 1개)
- [Traces](../observability-evaluation/traces.md) (공유 태그 1개)
