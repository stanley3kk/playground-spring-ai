> 원문: https://strandsagents.com/docs/user-guide/sdk/experimental/agent-config/

# 에이전트 설정 (Agent Config)

JSON 파일이나 Python 딕셔너리로 에이전트를 정의하고 실험적 기능인 `config_to_agent` 함수로 생성하면, 모델, 프롬프트, 도구(tool)를 코드가 아닌 설정에 둘 수 있습니다. 파일 경로나 딕셔너리를 전달하면 바로 사용할 수 있는 `Agent`를 반환받습니다.

## 기본 사용법

### 딕셔너리 설정

```python
from strands.experimental import config_to_agent

# Create agent from dictionary
agent = config_to_agent({
    "model": "us.anthropic.claude-3-5-sonnet-20241022-v2:0",
    "prompt": "You are a helpful assistant"
})
```

### 파일 설정

```python
from strands.experimental import config_to_agent

# Load from JSON file (with or without file:// prefix)
agent = config_to_agent("/path/to/config.json")
# or
agent = config_to_agent("file:///path/to/config.json")
```

#### 간단한 에이전트 예시

```json
{
    "prompt": "You are a helpful assistant."
}
```

#### 코딩 어시스턴트 예시

```json
{
  "model": "us.anthropic.claude-3-5-sonnet-20241022-v2:0",
  "prompt": "You are a coding assistant. Help users write, debug, and improve their code. You have access to file operations and can execute shell commands when needed.",
  "tools": ["strands.vended_tools.file_editor", "strands.vended_tools.shell"]
}
```

## 설정 옵션

### 지원하는 키

-   `model`: 모델 ID 문자열. 여기서는 [Amazon Bedrock 모델 프로바이더(model provider) 문자열 형식](../model-providers/amazon-bedrock.md#basic-usage)만 지원합니다.
-   `prompt`: 에이전트의 시스템 프롬프트(문자열)
-   `tools`: 도구 사양 목록(문자열 리스트)
-   `name`: 에이전트 이름(문자열)

### 도구 로딩

`tools` 설정은 Python 전용 도구 로딩 형식을 지원합니다.

```json
{
  "tools": [
    "strands.vended_tools.notebook",     // Python module path
    "my_app.tools.cake_tool",            // Custom module path
    "/path/to/another_tool.py",          // File path
    "my_module.my_tool_function"         // @tool annotated function
  ]
}
```

Agent 클래스는 다음을 포함한 모든 도구 로딩을 내부적으로 처리합니다.

-   모듈 경로에서 로딩
-   파일 경로에서 로딩
-   누락된 도구에 대한 오류 처리
-   도구 검증

도구 로딩 제한 사항

설정 기반 에이전트 구성은 코드로 인스턴스를 생성할 필요가 없는 도구에서만 동작합니다. 생성자 인자나 복잡한 설정이 필요한 도구는 에이전트를 만든 뒤 프로그래밍 방식으로 추가하십시오.

```python
import http.client
from sample_module import ToolWithConfigArg

agent = config_to_agent("config.json")
# Add tools that need code-based instantiation
agent.tool_registry.process_tools([ToolWithConfigArg(http.client.HTTPSConnection("localhost"))])
```

### 모델 설정

`model` 속성은 [Bedrock 모델 ID 문자열](../model-providers/amazon-bedrock.md#basic-usage)을 받습니다. 사용 가능한 ID는 [AWS 모델 ID 레퍼런스](https://docs.aws.amazon.com/bedrock/latest/userguide/inference-profiles-support.html)를 참고하십시오. 다른 모델 프로바이더를 사용하려면 `config_to_agent`의 `**kwargs`로 모델 인스턴스를 전달합니다.

```python
from strands.experimental import config_to_agent
from strands.models.openai import OpenAIModel

# Create agent from dictionary
agent = config_to_agent(
  config={"name": "Data Analyst"},
  model=OpenAIModel(
    client_args={
        "api_key": "<KEY>",
    },
    model_id="gpt-4o",
  )
)
```

또는 에이전트의 `agent.model` 속성을 재정의하여 새로운 모델 프로바이더를 설정할 수도 있습니다.

```python
from strands.experimental import config_to_agent
from strands.models.openai import OpenAIModel

# Create agent from dictionary
agent = config_to_agent(
  config={"name": "Data Analyst"}
)

agent.model = OpenAIModel(
  client_args={
      "api_key": "<KEY>",
  },
  model_id="gpt-4o",
)
```

## 함수 파라미터

`config_to_agent` 함수는 다음을 받습니다.

-   `config`: 파일 경로(문자열) 또는 설정 딕셔너리
-   `**kwargs`: 설정 값을 덮어쓰는 추가 [Agent 생성자 파라미터](https://strandsagents.com/docs/api/python/strands.agent.agent#Agent.__init__)

```python
# Override config values with valid agent parameters
agent = config_to_agent(
    "/path/to/config.json",
    name="Data Analyst"
)
```

## 모범 사례

1.  **kwargs로 덮어쓰기**: Agent 생성자 인자를 전달하여 런타임에 설정 값을 덮어씁니다.
2.  **에이전트 기본값 활용**: 변경하려는 값만 지정합니다.
3.  **표준 도구 형식 사용**: 도구 사양은 Agent 클래스의 규칙을 따릅니다.
4.  **로드 오류 처리**: `FileNotFoundError`와 `JSONDecodeError`를 잡아서, 설정 파일이 없거나 형식이 잘못된 경우에도 깔끔하게 실패하도록 합니다.

## 관련 페이지

- [A2A Client](../tools/vended-tools/a2a-client.md) (공통 태그 1개)
- [도구 연결 및 호출](../tools/using-tools.md) (공통 태그 1개)
- [Bash / shell](../tools/vended-tools/shell.md) (공통 태그 1개)
- [커뮤니티 도구 패키지](../tools/community-tools-package.md) (공통 태그 1개)
- [사용자 지정 도구 만들기](../tools/custom-tools.md) (공통 태그 1개)
- [Edit](../tools/vended-tools/edit.md) (공통 태그 1개)
- [File editor](../tools/vended-tools/file-editor.md) (공통 태그 1개)
- [Graph](../tools/vended-tools/graph.md) (공통 태그 1개)
- [Handoff to User](../tools/vended-tools/handoff-to-user.md) (공통 태그 1개)
- [HTTP 요청](../tools/vended-tools/http-request.md) (공통 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/experimental/agent_config.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/experimental/agent_config.py)
