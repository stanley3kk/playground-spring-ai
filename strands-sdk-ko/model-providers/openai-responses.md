> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/openai-responses/

# OpenAI Responses API

[Responses API](https://platform.openai.com/docs/api-reference/responses)는 모델 응답을 생성하고 에이전트를 구축하기 위한 OpenAI의 인터페이스입니다. [Chat Completions](openai.md) API의 상위 집합(superset)으로, [내장 도구](#built-in-tools), 서버 측 대화 상태 관리, 멀티모달 입력을 추가로 지원합니다.

## 설치
```bash
pip install 'strands-agents[openai]'
```

`openai>=2.0.0`이 필요합니다. `pip install -U openai`로 설치하거나 업그레이드하십시오.
## 사용법

의존성을 설치한 후에는 다음과 같이 Responses 프로바이더를 가져와 초기화할 수 있습니다.
```python
from strands import Agent
from strands.models.openai_responses import OpenAIResponsesModel

model = OpenAIResponsesModel(
    model_id="gpt-4o",
    client_args={"api_key": "<KEY>"},
)

agent = Agent(model=model)
response = agent("Hello!")
print(response)
```

Amazon Bedrock의 OpenAI 호환 Mantle 엔드포인트에 연결하려면 Amazon Bedrock 페이지의 [OpenAI 호환 엔드포인트(Mantle)](amazon-bedrock.md#openai-compatible-endpoints-mantle)를 참고하십시오.

## 설정

### 클라이언트 설정
`client_args`는 기반 OpenAI 클라이언트를 설정합니다. 사용 가능한 인자의 전체 목록은 [OpenAI Python SDK](https://github.com/openai/openai-python)를 참고하십시오.
### 모델 설정

모델 설정은 추론에 사용할 매개변수를 지정합니다.
| 매개변수 | 설명 | 예시 | 옵션 |
| --- | --- | --- | --- |
| `model_id` | 사용할 모델의 ID | `gpt-4o` | [참고](https://platform.openai.com/docs/models) |
| `params` | 모델 및 도구 매개변수 | `{"tools": [{"type": "web_search"}]}` | [참고](https://platform.openai.com/docs/api-reference/responses/create) |
| `stateful` | 서버 측 대화 상태 활성화 | `True` | `True` / `False` |
## 내장 도구(Built-in Tools)

내장 도구는 서버 측에서 실행되며 `params` 설정을 통해 전달합니다. 에이전트에 등록된 모든 함수 도구와 함께 동작합니다.

### 웹 검색(Web Search)
```python
model = OpenAIResponsesModel(
    model_id="gpt-4o",
    params={"tools": [{"type": "web_search"}]},
    client_args={"api_key": "<KEY>"},
)

agent = Agent(model=model)
response = agent("What are the latest developments in AI?")
```
웹 검색 응답에는 URL 인용(citation)이 포함되며, 이는 SDK의 인용 시스템을 통해 스트리밍됩니다.

### 파일 검색(File Search)
```python
model = OpenAIResponsesModel(
    model_id="gpt-4o",
    params={
        "tools": [{"type": "file_search", "vector_store_ids": ["vs_abc123"]}],
    },
    client_args={"api_key": "<KEY>"},
)

agent = Agent(model=model)
response = agent("What does the document say about pricing?")
```
파일 검색에는 파일을 업로드한 [벡터 스토어](https://platform.openai.com/docs/guides/tools-file-search)가 필요합니다. 텍스트 응답은 올바르게 스트리밍되지만, 파일 인용 주석(annotation)은 아직 SDK 인용 스키마에 매핑되지 않습니다.

### 코드 인터프리터(Code Interpreter)
```python
model = OpenAIResponsesModel(
    model_id="gpt-4o",
    params={
        "tools": [{"type": "code_interpreter", "container": {"type": "auto"}}],
    },
    client_args={"api_key": "<KEY>"},
)

agent = Agent(model=model)
response = agent("Calculate the SHA-256 hash of 'hello world'")
```
모델은 서버 측에서 코드를 실행하고 그 결과를 텍스트 응답에 포함합니다. 실행된 코드와 stdout/stderr는 현재 호출자에게 노출되지 않습니다.

### 원격 MCP(Remote MCP)

`mcp` 내장 도구는 모델을 원격 [MCP](https://modelcontextprotocol.io/) 서버에 연결하여, 로컬 MCP 클라이언트를 설정하지 않고도 외부에서 호스팅되는 도구를 호출할 수 있게 해 줍니다.
```python
model = OpenAIResponsesModel(
    model_id="gpt-4o",
    params={
        "tools": [
            {
                "type": "mcp",
                "server_label": "deepwiki",
                "server_url": "https://mcp.deepwiki.com/mcp",
                "require_approval": "never",
            }
        ]
    },
    client_args={"api_key": "<KEY>"},
)

agent = Agent(model=model)
response = agent("Using deepwiki, what language is the strands-agents/harness-sdk repo written in?")
```
모델은 원격 MCP 서버가 노출하는 도구를 검색하고 호출합니다. 승인 흐름은 현재 노출되지 않으므로 `require_approval`은 반드시 `"never"`로 설정해야 합니다.

### 셸(Shell)

`shell` 내장 도구는 OpenAI가 관리하는 호스팅 컨테이너 안에서 셸 명령을 실행합니다.
```python
model = OpenAIResponsesModel(
    model_id="gpt-4o",
    params={
        "tools": [{"type": "shell", "environment": {"type": "container_auto"}}],
    },
    client_args={"api_key": "<KEY>"},
)

agent = Agent(model=model)
response = agent("Use the shell to compute the md5sum of the string 'hello world'.")
```
모델은 서버 측에서 명령을 실행하고 그 출력을 텍스트 응답에 포함합니다.

## 서버 측 대화 상태

`stateful`을 활성화하면 모델이 OpenAI의 `previous_response_id` 메커니즘을 사용하여 서버 측에서 대화 기록을 관리합니다. 에이전트의 로컬 메시지 기록은 매 턴이 끝날 때마다 비워지므로, 멀티턴 대화에서 페이로드 크기가 줄어듭니다.
```python
model = OpenAIResponsesModel(
    model_id="gpt-4o",
    stateful=True,
    client_args={"api_key": "<KEY>"},
)

agent = Agent(model=model)
agent("My name is Alice.")
# agent.messages is empty; conversation state is on the server

response = agent("What is my name?")
# The model remembers "Alice" via server-side state
```
stateful 모델을 사용하면 에이전트는 자동으로 null 대화 매니저를 사용하며, 대화 매니저가 함께 제공되면 오류를 발생시킵니다.

## 고급 기능

### 토큰 카운팅

토큰 카운팅은 컨텍스트 관리 전략이 각 모델 호출 전에 입력 토큰 수를 추정하는 데 사용됩니다.
OpenAI Responses 프로바이더는 네이티브 `responses.input_tokens.count()` API를 사용할 수 있으며, 이 API는 메시지, 지시문, 도구 명세를 포함한 정확한 토큰 수를 제공합니다.

다음과 같이 네이티브 토큰 카운팅을 활성화할 수 있습니다.

```python
model = OpenAIResponsesModel(
    model_id="gpt-4.1",
    use_native_token_count=True,
)
```

비활성화되어 있거나 API 호출이 실패하면 문자 수 기반 휴리스틱(텍스트는 문자 수 ÷ 4, JSON은 문자 수 ÷ 2)으로 추정하는 방식으로 대체됩니다.
## 참고 자료

-   [OpenAI에서 Strands로 마이그레이션](https://strandsagents.com/docs/user-guide/migrate/openai/) — 직접 작성한 OpenAI 루프나 OpenAI Agents SDK 앱을 Strands로 옮기는 방법
-   [Python API](https://strandsagents.com/docs/api/python/strands.models.openai_responses)
-   [OpenAI Responses API](https://platform.openai.com/docs/api-reference/responses)
-   [Amazon Bedrock Mantle](https://docs.aws.amazon.com/bedrock/latest/userguide/bedrock-mantle.html)
-   [OpenAI Chat Completions](openai.md) (Chat Completions API를 사용하는 대체 프로바이더)

## 관련 페이지

- [Add tools to your agent](../tools.md) (공유 태그 1개)
- [Connect your agent to MCP tools](../tools/mcp-tools.md) (공유 태그 1개)
- [MCP Transports](../tools/mcp-transports.md) (공유 태그 1개)
- [State Management](../agents/state.md) (공유 태그 1개)
- [Persist state across sessions](../agents/session-management.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/openai_responses.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/openai_responses.py)

