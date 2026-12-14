> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/

# 모델 프로바이더

## 모델 프로바이더란?

모델 프로바이더(model provider)는 API를 통해 대규모 언어 모델을 호스팅하고 제공하는 서비스 또는 플랫폼입니다. Strands Agents SDK는 프로바이더에 종속되지 않습니다. 동일한 에이전트 코드가 지원되는 모든 프로바이더에서 실행되므로, 에이전트를 다시 작성하지 않고도 프로바이더를 전환하거나 하나의 애플리케이션에서 여러 프로바이더를 함께 사용할 수 있습니다. 퍼스트파티 프로바이더에는 Amazon Bedrock, Anthropic, OpenAI, Google이 있으며, 커뮤니티 패키지가 더 많은 프로바이더를 추가하고, 그 밖의 모든 경우는 [커스텀 프로바이더 인터페이스](model-providers/custom_model_provider.md)로 다룰 수 있습니다.

## 프로바이더 기능

모든 퍼스트파티 프로바이더는 동일한 `Model` 인터페이스를 통해 에이전트에 연결되므로 같은 핵심 동작을 제공합니다. 어떤 프로바이더를 설정하든 스트리밍 응답, 도구 호출(tool calling), 구조화된 출력(structured output)이 동일하게 동작합니다. 프롬프트 캐싱은 기반 모델 API에 따라 달라지므로 프로바이더별 차이가 가장 큰 기능입니다.

| 프로바이더 | 스트리밍 | 도구 호출 | 구조화된 출력 | 프롬프트 캐싱 |
| --- | --- | --- | --- | --- |
| Amazon Bedrock | ✓ | ✓ | ✓ | ✓ |
| Anthropic | ✓ | ✓ | ✓ | ✓ |
| OpenAI | ✓ | ✓ | ✓ |  |
| OpenAI Responses | ✓ | ✓ | ✓ |  |
| Google | ✓ | ✓ | ✓ |  |
| Ollama | ✓ | ✓ | ✓ |  |
| LiteLLM | ✓ | ✓ | ✓ | ✓ |
| Mistral | ✓ | ✓ | ✓ |  |
| Llama API | ✓ | ✓ | ✓ |  |
| llama.cpp | ✓ | ✓ | ✓ | ✓ |
| SageMaker | ✓ | ✓ | ✓ |  |
| Vercel | ✓ | ✓ | ✓ | ✓ |
| Writer | ✓ | ✓ | ✓ |  |
| 커스텀 프로바이더 | ✓ |  |  |  |

스트리밍은 두 SDK 모두에서 비동기 인터페이스를 사용하므로, 스트리밍이 지원되는 곳에서는 비동기 이벤트 스트림을 사용할 수 있습니다. Python SDK는 각 프로바이더에서 구조화된 출력을 구현하며, TypeScript SDK는 모든 프로바이더에 대해 에이전트 계층에서 이를 제공합니다. 커스텀 프로바이더는 `Model` 인터페이스를 구현하며, 이때 스트리밍 메서드는 필수이고 다른 기능은 구현에 따라 달라집니다.

프롬프트 캐싱은 프로바이더가 요청에 캐시 포인트나 캐시 제어를 기록하는 경우에만 표시했습니다. 해당 프로바이더는 Amazon Bedrock, Anthropic, LiteLLM, llama.cpp(서버 측 프롬프트 재사용), Vercel(기반 프로바이더를 통해)입니다. 이 행들은 이 섹션의 각 프로바이더 페이지와 `strands-py/src/strands/models/` 및 `strands-ts/src/models/` 아래의 SDK 모델 소스를 기준으로 확인했습니다.

## 다른 프레임워크와의 비교

프로바이더에 구애받지 않는 접근 방식은 스택의 서로 다른 계층에 존재할 수 있습니다. LiteLLM은 클라이언트 계층에서 이를 제공합니다. 즉, 여러 모델 프로바이더 앞단에 하나의 API를 두는 방식입니다. Strands는 `LiteLLMModel` 프로바이더를 통해 LiteLLM 배포를 직접 사용할 수 있으므로, 이는 동일한 에이전트 뒤의 또 하나의 프로바이더가 됩니다. Pydantic AI는 Strands와 마찬가지로 동일한 에이전트 코드를 여러 프로바이더에서 실행하는 별도의 에이전트 프레임워크입니다. 실질적인 차이는 범위입니다. LiteLLM은 모델 호출을 라우팅하고 에이전트 루프(agent loop)는 사용자에게 맡기는 반면, Pydantic AI와 Strands는 각각 모델 주변의 루프, 도구 호출, 구조화된 출력을 제공합니다. Strands와 Pydantic AI 및 다른 프레임워크의 비교는 [에이전트 기반 선택하기(Choosing an Agent Foundation)](https://strandsagents.com/docs/user-guide/migrate/choosing-an-agent-foundation/)를 참고하십시오.

## 지원되는 프로바이더

다음 표는 Strands Agents SDK가 지원하는 모든 모델 프로바이더와 Python 및 TypeScript에서의 지원 여부를 보여 줍니다.

| 프로바이더 | Python 지원 | TypeScript 지원 |
| --- | --- | --- |
| [Amazon Bedrock](model-providers/amazon-bedrock.md) | ✅ | ✅ |
| [Amazon Nova](model-providers/amazon-nova.md) | ✅ | ❌ |
| [Anthropic](model-providers/anthropic.md) | ✅ | ✅ |
| [Cohere](https://strandsagents.com/docs/integrations/model-providers/cohere/) | ✅ | ❌ |
| [Crusoe](https://strandsagents.com/docs/integrations/model-providers/crusoe/) | ✅ | ✅ |
| [커스텀 프로바이더](model-providers/custom_model_provider.md) | ✅ | ✅ |
| [Fireworks AI](https://strandsagents.com/docs/integrations/model-providers/fireworksai/) | ✅ | ✅ |
| [Google](model-providers/google.md) | ✅ | ✅ |
| [LiteLLM](model-providers/litellm.md) | ✅ | ❌ |
| [llama.cpp](model-providers/llamacpp.md) | ✅ | ❌ |
| [LlamaAPI](model-providers/llamaapi.md) | ✅ | ❌ |
| [MistralAI](model-providers/mistral.md) | ✅ | ❌ |
| [Nebius Token Factory](https://strandsagents.com/docs/integrations/model-providers/nebius-token-factory/) | ✅ | ✅ |
| [Ollama](model-providers/ollama.md) | ✅ | ❌ |
| [OpenAI](model-providers/openai.md) | ✅ | ✅ |
| [OpenAI Responses API](model-providers/openai-responses.md) | ✅ | ✅ |
| [OpenRouter](https://strandsagents.com/docs/integrations/model-providers/openrouter/) | ✅ | ✅ |
| [OrcaRouter](https://strandsagents.com/docs/integrations/model-providers/orcarouter/) | ✅ | ✅ |
| [OVHcloud AI Endpoints](https://strandsagents.com/docs/integrations/model-providers/ovhcloud-ai-endpoints/) | ✅ | ✅ |
| [SageMaker](model-providers/sagemaker.md) | ✅ | ❌ |
| [Vercel](https://strandsagents.com/docs/user-guide/sdk/model-providers/vercel/) | ❌ | ✅ |
| [Writer](model-providers/writer.md) | ✅ | ❌ |

### 커뮤니티 프로바이더

다음 프로바이더는 Strands 커뮤니티가 구축하고 유지 관리합니다. 추가 커뮤니티 패키지는 [통합 페이지](https://strandsagents.com/integrations/)에서 확인하십시오.

| 프로바이더 | Python 지원 | TypeScript 지원 |
| --- | --- | --- |
| [CLOVA Studio](https://strandsagents.com/docs/integrations/model-providers/clova-studio/) | ✅ | ❌ |
| [MLX](https://strandsagents.com/docs/integrations/model-providers/mlx/) | ✅ | ❌ |
| [NVIDIA NIM](https://strandsagents.com/docs/integrations/model-providers/nvidia-nim/) | ✅ | ❌ |
| [SGLang](https://strandsagents.com/docs/integrations/model-providers/sglang/) | ✅ | ❌ |
| [vLLM](https://strandsagents.com/docs/integrations/model-providers/vllm/) | ✅ | ❌ |
| [xAI](https://strandsagents.com/docs/integrations/model-providers/xai/) | ✅ | ❌ |

## 시작하기

### 설치

대부분의 프로바이더는 선택적 의존성으로 제공됩니다. 필요한 프로바이더를 설치하십시오.
```bash
# Install with specific provider
pip install 'strands-agents[bedrock]'
pip install 'strands-agents[openai]'
pip install 'strands-agents[anthropic]'

# Or install with all providers
pip install 'strands-agents[all]'
```

### 기본 사용법

모든 프로바이더는 동일한 초기화 패턴을 따르므로, 모델 인스턴스를 바꾸는 것만으로 프로바이더를 전환할 수 있습니다.
```python
from strands import Agent
from strands.models.bedrock import BedrockModel
from strands.models.openai import OpenAIModel

# Use Bedrock
bedrock_model = BedrockModel()
agent = Agent(model=bedrock_model)
response = agent("What can you help me with?")

# Alternatively, use OpenAI by just switching model provider
openai_model = OpenAIModel(
    client_args={"api_key": "<KEY>"},
    model_id="gpt-4o"
)
agent = Agent(model=openai_model)
response = agent("What can you help me with?")
```
### 보조 모델(Auxiliary model)

SDK는 메인 루프 외에도 사용자를 대신해 보조 호출을 수행합니다. 컨텍스트 요약, 메모리 추출, 휴먼 인 더 루프 위험 분류기, LLM 스티어링, 목표 루프 심사자(goal-loop judge), `web_fetch` 분석기가 그 예입니다. 기본적으로 이들은 모두 에이전트의 메인 모델에서 실행됩니다. `aux_model`을 설정하면 이 모든 호출을 더 작고 저렴한 모델로 한 번에 라우팅할 수 있습니다.
```python
from strands import Agent
from strands.models.bedrock import BedrockModel

agent = Agent(
    model=BedrockModel(model_id="global.anthropic.claude-opus-5-20260301-v1:0"),
    aux_model=BedrockModel(model_id="global.anthropic.claude-haiku-4-5-20251001-v1:0"),
    context_manager="auto",
)

# A string is a Bedrock model id, like `model`; assign later to change it.
agent.aux_model = "global.anthropic.claude-haiku-4-5-20251001-v1:0"
```
각 보조 호출은 다음 순서로 사용할 모델을 결정합니다. 해당 구성 요소 자체의 `model` 옵션(예: 요약기 또는 분류기의 옵션) > `agent.aux_model` > `agent.model`. `aux_model`을 설정하지 않으면 아무것도 바뀌지 않습니다. 여기에는 `ModelRouter`를 사용할 수 없습니다. 보조 호출은 라우터가 연결되는 에이전트 루프 밖에서 실행되기 때문입니다.

## 다음 단계

### 모델 프로바이더 살펴보기

-   **[Amazon Bedrock](model-providers/amazon-bedrock.md)** - 폭넓은 모델 선택, 엔터프라이즈 기능, Python 및 TypeScript 완전 지원
-   **[OpenAI](model-providers/openai.md)** - 스트리밍을 지원하는 GPT 모델
-   **[Google](model-providers/google.md)** - 도구 호출을 지원하는 Google의 Gemini 모델
-   **[커스텀 프로바이더](model-providers/custom_model_provider.md)** - 직접 모델 통합 구축
-   **[Anthropic](model-providers/anthropic.md)** - Claude API 직접 접근
