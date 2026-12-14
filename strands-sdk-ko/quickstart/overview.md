> 원문: https://strandsagents.com/docs/user-guide/sdk/quickstart/overview/

# 퀵스타트 개요

Strands Agents SDK는 개발자가 AI 기반 에이전트를 빠르게 구축, 관리, 평가, 배포할 수 있도록 지원합니다. 이 퀵스타트 가이드를 따라 하면 20분 이내에 환경을 설정하고 간단한 에이전트를 실행할 수 있습니다.

[Python 퀵스타트](python.md)모든 기능을 사용할 수 있는 첫 Python Strands 에이전트를 만들어 보세요!

[TypeScript 퀵스타트](https://strandsagents.com/docs/user-guide/sdk/quickstart/typescript/)첫 TypeScript Strands 에이전트를 만들어 보세요!

---

## 플랫폼이 아닌 라이브러리

Strands는 사용자의 프로세스 안에서 실행됩니다. 에이전트를 만든다는 것은 Python이나 Node.js에서 객체를 생성하는 것입니다. 먼저 구축해야 하는 호스팅형 컨트롤 플레인, 스케줄러, 데이터베이스가 없습니다. 어떤 [모델 프로바이더](../model-providers.md)든 사용할 수 있습니다. Amazon Bedrock이 기본값이며, Anthropic, OpenAI, Gemini, Ollama로 바꾸는 것은 한 줄이면 되므로 기본값을 유지하는 경우에만 AWS 계정이 필요합니다. 기존 FastAPI, Express, Next.js 앱에 에이전트를 추가하는 것은 새로운 인프라가 아니라 의존성 하나와 몇 줄의 코드입니다.

전체 구조는 다음과 같습니다. Strands 에이전트로 HTTP 요청에 응답하는 파일 하나입니다. 라우트 핸들러가 에이전트를 생성하고 호출하며, 접근하는 서비스는 모델 프로바이더뿐입니다.
```python
from fastapi import FastAPI
from pydantic import BaseModel
from strands import Agent

app = FastAPI()

class ChatRequest(BaseModel):
    prompt: str

@app.post("/chat")
def chat(request: ChatRequest) -> dict[str, str]:
    # The agent lives in this process: no scheduler or database to reach.
    agent = Agent()
    result = agent(request.prompt)
    return {"reply": str(result)}
```

`uvicorn main:app`으로 실행합니다.

## 모든 모델 프로바이더 사용하기

모델은 에이전트에 넘겨주는 하나의 객체입니다. Amazon Bedrock이 기본값이며, 다른 모든 프로바이더는 한 줄만 바꾸면 되고 나머지 에이전트 코드는 바뀌지 않습니다.
**▶ Amazon Bedrock**
```python
from strands import Agent

# Amazon Bedrock is the default, so no model object is required.
agent = Agent()
print(agent("What can you help me build?"))
```
**▶ Anthropic**
```python
from strands import Agent
from strands.models.anthropic import AnthropicModel

agent = Agent(model=AnthropicModel(client_args={"api_key": "<KEY>"}, model_id="claude-sonnet-5"))
print(agent("What can you help me build?"))
```
**▶ OpenAI**
```python
from strands import Agent
from strands.models.openai import OpenAIModel

agent = Agent(model=OpenAIModel(client_args={"api_key": "<KEY>"}, model_id="gpt-5.4"))
print(agent("What can you help me build?"))
```
**▶ Google**
```python
from strands import Agent
from strands.models.gemini import GeminiModel

agent = Agent(model=GeminiModel(client_args={"api_key": "<KEY>"}, model_id="gemini-2.5-flash"))
print(agent("What can you help me build?"))
```
**▶ Ollama**
```python
from strands import Agent
from strands.models.ollama import OllamaModel

agent = Agent(model=OllamaModel(host="http://localhost:11434", model_id="llama3.1"))
print(agent("What can you help me build?"))
```
전체 목록과 프로바이더별 구성은 [모델 프로바이더](../model-providers.md)를 참고하세요.

## Strands harness와 Strands Harness SDK 중 무엇을 쓸까요?

Strands는 두 가지 시작점을 제공하며, 코드를 다시 작성하지 않고도 둘 사이를 오갈 수 있습니다.

| 원하는 것 | 시작점 | 이유 |
| --- | --- | --- |
| import 한 번으로 검증된 기본값을 갖춘 완성된 에이전트 하네스를 얻고 싶다 | [Strands harness](https://strandsagents.com/docs/user-guide/harness/) | 모델, 도구, 메모리, 컨텍스트 관리, 프로덕션용 루프가 이미 함께 연결되어 있습니다. |
| 에이전트를 직접 구축하고 루프의 모든 부분을 커스터마이즈하고 싶다 | [SDK](../index.md) | 도구, 모델, 메모리, 제어 흐름을 직접 정의하고, Strands Harness SDK가 루프를 실행합니다. |
| Strands harness로 시작하고, 나중에 더 세밀한 제어가 필요할 때 내려가고 싶다 | [Strands Harness SDK로 구성하기](https://strandsagents.com/docs/user-guide/harness/composing-with-sdk/) | Strands harness는 Strands Harness SDK 위에 구축되어 있으므로, 코드를 다시 작성하지 않고도 어떤 부분이든 변경할 수 있습니다. |

Strands를 다른 프레임워크나 직접 작성한 루프와 비교하고 계신가요? [에이전트 기반 선택하기](https://strandsagents.com/docs/user-guide/migrate/choosing-an-agent-foundation/)를 참고하세요.

## 언어 지원

Strands Agents SDK는 Python과 TypeScript 모두에서 사용할 수 있습니다.

### 기능 지원 현황

다음 표는 Python SDK와 TypeScript SDK 간의 기능 지원 현황을 비교합니다.

| 카테고리 | 기능 | Python | TypeScript |
| --- | --- | --- | --- |
| **핵심** | [에이전트 생성 및 호출](../agents/agent-loop.md) | ✅ | ✅ |
|  | [스트리밍 응답](../streaming.md) | ✅ | ✅ |
|  | [구조화된 출력](../agents/structured-output.md) | ✅ | ✅ |
| **모델 프로바이더** | [Amazon Bedrock](../model-providers/amazon-bedrock.md) | ✅ | ✅ |
|  | [OpenAI](../model-providers/openai.md) | ✅ | ✅ |
|  | [OpenAI Responses API](../model-providers/openai-responses.md) | ✅ | ✅ |
|  | [Anthropic](../model-providers/anthropic.md) | ✅ | ✅ |
|  | [Google](../model-providers/google.md) | ✅ | ✅ |
|  | [Ollama](../model-providers/ollama.md) | ✅ | ❌ |
|  | [LiteLLM](../model-providers/litellm.md) | ✅ | ❌ |
|  | [커스텀 프로바이더](../model-providers/custom_model_provider.md) | ✅ | ✅ |
|  | [추가 프로바이더](../model-providers.md) | 5개 이상 | 1개 이상 |
| **도구** | [커스텀 함수 도구](../tools/custom-tools.md) | ✅ | ✅ |
|  | [MCP (Model Context Protocol)](../tools/mcp-tools.md) | ✅ | ✅ |
|  | [내장 도구](../tools/community-tools-package.md) | 커뮤니티 패키지를 통해 30개 이상 | 내장 4개 |
| **대화** | [Null 매니저](../agents/conversation-management.md) | ✅ | ✅ |
|  | [슬라이딩 윈도우 매니저](../agents/conversation-management.md) | ✅ | ✅ |
|  | [요약 매니저](../agents/conversation-management.md) | ✅ | ✅ |
| **훅** | [라이프사이클 훅](../agents/hooks.md) | ✅ | ✅ |
|  | [커스텀 훅 프로바이더](../agents/hooks.md) | ✅ | ✅ |
| **멀티 에이전트** | [스웜(Swarm)](../multi-agent/swarm.md) | ✅ | ✅ |
|  | [그래프(Graph)](../multi-agent/graph.md) | ✅ | ✅ |
|  | [워크플로(Workflow)](../multi-agent/workflow.md) | ✅ | ✅ |
|  | [도구로서의 에이전트](../multi-agent/agents-as-tools.md) | ✅ | ✅ |
|  | [Agent-to-Agent (A2A)](../multi-agent/agent-to-agent.md) | ✅ | ✅ |
| **세션 관리** | [파일, S3, 리포지토리 매니저](../agents/session-management.md) | ✅ | ✅ |
| **관측성** | [OpenTelemetry 통합](../observability-evaluation/observability.md) | ✅ | ✅ |
| **스티어링** | [에이전트 스티어링](../agents/interventions/steering.md) | ✅ | ✅ |
| **음성** | [양방향 스트리밍](../bidi/quickstart.md) | ✅ | ❌ |

## 관련 페이지

- [에이전트 기반 선택하기](https://strandsagents.com/docs/user-guide/migrate/choosing-an-agent-foundation/) (공유 태그 1개)
- [Python 퀵스타트](python.md) (공유 태그 1개)
- [Strands Box 퀵스타트](https://strandsagents.com/docs/user-guide/box/quickstart/) (공유 태그 1개)
- [Strands 평가 퀵스타트](https://strandsagents.com/docs/user-guide/evals-sdk/quickstart/) (공유 태그 1개)
- [Strands Shell 퀵스타트](https://strandsagents.com/docs/user-guide/shell/quickstart/) (공유 태그 1개)
- [TypeScript 퀵스타트](https://strandsagents.com/docs/user-guide/sdk/quickstart/typescript/) (공유 태그 1개)
- [AI 코딩 에이전트와 함께 Strands 사용하기](https://strandsagents.com/docs/user-guide/build-with-ai/) (공유 태그 1개)
- [레드 티밍 퀵스타트](https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/quickstart/) (공유 태그 1개)
- [음성 에이전트 만들기](../bidi/quickstart.md) (공유 태그 1개)
