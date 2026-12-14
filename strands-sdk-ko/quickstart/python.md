> 원문: https://strandsagents.com/docs/user-guide/sdk/quickstart/python/

# Python 빠른 시작

이 빠른 시작 가이드는 첫 번째 에이전트를 실행하는 과정을 안내합니다. SDK를 설치하고, 모델 프로바이더(model provider)를 선택하고, 에이전트를 실행한 다음, 도구(tool)를 추가합니다. 그 이후의 내용(스트리밍, 메모리, 관측 가능성, 배포)은 각각 별도 가이드가 있으며 [다음 단계](#next-steps)에서 링크로 연결됩니다.

**코딩 에이전트를 사용하고 있나요?** 이 프롬프트를 Codex, Claude Code, Kiro 또는 다른 코딩 어시스턴트에 복사하면, 이 페이지를 차례로 안내하고, 어떤 모델 프로바이더를 사용할지 물어보며, Strands MCP 서버 설정도 제안해 줍니다.

프롬프트 복사

## Strands Harness SDK 설치

Python 3.10 이상이 설치되어 있고 가상 환경이 활성화되어 있는지 확인하십시오. 가상 환경을 설정해야 한다면 [가상 환경에 대한 Python 문서](https://docs.python.org/3/library/venv.html)를 참고하십시오. 그런 다음 SDK를 설치합니다.

```bash
pip install strands-agents
```

## 첫 번째 에이전트 실행

Strands는 주요 모델 프로바이더를 모두 지원합니다. 모델은 에이전트에 전달하는 하나의 객체이며, 어떤 프로바이더를 쓰든 나머지 코드는 동일합니다. 아래 탭에서 가장 일반적인 프로바이더를 다룹니다. 이미 접근 권한이 있는 프로바이더를 선택한 다음, 해당 탭의 코드 조각으로 `agent.py`를 만드십시오.
**▶ Amazon Bedrock**
Amazon Bedrock은 `us-west-2` 리전의 Claude Sonnet 4.6을 사용하는 기본 프로바이더이므로, 추가 설치나 모델 객체가 필요 없습니다.

```python
from strands import Agent

# Bedrock is the default, so no model object is needed.
agent = Agent()
agent("What is an agent harness, in one sentence?")
```

다음 중 하나의 방법으로 모델을 호출할 권한이 있는 AWS 자격 증명을 SDK에 제공하십시오.

-   **Bedrock API 키**: `AWS_BEARER_TOKEN_BEDROCK` 환경 변수를 [Bedrock API 키](https://docs.aws.amazon.com/bedrock/latest/userguide/api-key-management.html)로 설정합니다. 로컬 개발에서 가장 빠른 방법입니다.
-   **AWS 자격 증명**: `aws configure`, 또는 `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` 환경 변수(선택적으로 `AWS_SESSION_TOKEN`)
-   **IAM 역할**: EC2, ECS, Lambda 같은 AWS 서비스에서 사용합니다

[AWS 문서](https://docs.aws.amazon.com/bedrock/latest/userguide/model-access-modify.html)에 따라 Amazon Bedrock 콘솔에서 사용하려는 모델에 대한 접근을 활성화하십시오.
**▶ Anthropic**
```bash
pip install 'strands-agents[anthropic]'
export ANTHROPIC_API_KEY=<your key>
```

```python
from strands import Agent
from strands.models.anthropic import AnthropicModel

# Reads ANTHROPIC_API_KEY from the environment.
model = AnthropicModel(model_id="claude-sonnet-5", max_tokens=4096)
agent = Agent(model=model)
agent("What is an agent harness, in one sentence?")
```
**▶ OpenAI**
```bash
pip install 'strands-agents[openai]'
export OPENAI_API_KEY=<your key>
```

```python
from strands import Agent
from strands.models.openai import OpenAIModel

# Reads OPENAI_API_KEY from the environment.
model = OpenAIModel(model_id="gpt-5.4")
agent = Agent(model=model)
agent("What is an agent harness, in one sentence?")
```
**▶ Google**
```bash
pip install 'strands-agents[gemini]'
export GEMINI_API_KEY=<your key>
```

```python
from strands import Agent
from strands.models.gemini import GeminiModel

# Reads GEMINI_API_KEY from the environment.
model = GeminiModel(model_id="gemini-2.5-flash")
agent = Agent(model=model)
agent("What is an agent harness, in one sentence?")
```
**▶ Ollama**
내 머신에서 로컬로 모델을 실행합니다. API 키나 클라우드 계정이 필요 없습니다.

```bash
pip install 'strands-agents[ollama]'
ollama serve
ollama pull llama3.1
```

```python
from strands import Agent
from strands.models.ollama import OllamaModel

model = OllamaModel(host="http://localhost:11434", model_id="llama3.1")
agent = Agent(model=model)
agent("What is an agent harness, in one sentence?")
```
실행합니다.

```bash
python -u agent.py
```

**원하는 프로바이더가 없나요?** Strands는 LiteLLM, Mistral, SageMaker, Llama API, llama.cpp, Writer, OpenAI 호환 엔드포인트, 그리고 직접 작성한 사용자 지정 프로바이더 뒤의 모든 모델도 지원합니다. [지원하는 모든 모델 프로바이더 보기](../model-providers.md).

## 에이전트에 도구 추가하기

이제 동작하는 에이전트 루프(agent loop)가 있지만, 에이전트는 행동할 수단이 없습니다. 모델이 이미 알고 있는 내용으로만 답할 수 있습니다. 도구는 에이전트가 파일 읽기, API 호출, 명령 실행, 정보 조회 같은 작업을 할 수 있게 해 줍니다.

도구는 모델이 호출할지 결정할 수 있는 함수입니다. 도구는 두 가지 경로로 제공됩니다. Strands는 파일 편집, 셸 명령 실행, HTTP 요청 같은 일반적인 작업을 위한 [제공 도구(vended tools)](../tools/vended-tools.md)를 포함하고 있으며, 직접 만든 Python 함수는 `@tool` 데코레이터로 도구로 바꿀 수 있습니다. 여기서는 각각 하나씩 사용합니다.

`agent.py` 상단에 다음을 추가하십시오. `file_editor` 제공 도구를 import하고 사용자 지정 `letter_counter` 도구를 정의합니다. 모델은 독스트링과 타입 힌트를 읽고 언제 도구를 호출할지, 무엇을 전달할지 결정합니다.

```python
from strands import Agent, tool
from strands.vended_tools import file_editor

@tool
def letter_counter(word: str, letter: str) -> int:
    """
    Count occurrences of a specific letter in a word.

    Args:
        word (str): The input word to search in
        letter (str): The specific letter to count

    Returns:
        int: The number of occurrences of the letter in the word
    """
    if len(letter) != 1:
        raise ValueError("The 'letter' parameter must be a single character")

    return word.lower().count(letter.lower())
```

그런 다음 에이전트 생성 부분을 다음으로 교체하십시오. 두 도구를 모두 `tools` 리스트에 넣고, 프롬프트는 각 도구가 필요한 작업을 요청합니다(`model` 줄을 설정했다면 그대로 유지하십시오).
**▶ Amazon Bedrock**
```python
agent = Agent(tools=[letter_counter, file_editor])
agent('How many letter R\'s are in the word "strawberry"? Write the answer to answer.txt.')
```
**▶ Anthropic**
```python
model = AnthropicModel(model_id="claude-sonnet-5", max_tokens=4096)
agent = Agent(model=model, tools=[letter_counter, file_editor])
agent('How many letter R\'s are in the word "strawberry"? Write the answer to answer.txt.')
```
**▶ OpenAI**
```python
model = OpenAIModel(model_id="gpt-5.4")
agent = Agent(model=model, tools=[letter_counter, file_editor])
agent('How many letter R\'s are in the word "strawberry"? Write the answer to answer.txt.')
```
**▶ Google**
```python
model = GeminiModel(model_id="gemini-2.5-flash")
agent = Agent(model=model, tools=[letter_counter, file_editor])
agent('How many letter R\'s are in the word "strawberry"? Write the answer to answer.txt.')
```
**▶ Ollama**
```python
model = OllamaModel(host="http://localhost:11434", model_id="llama3.1")
agent = Agent(model=model, tools=[letter_counter, file_editor])
agent('How many letter R\'s are in the word "strawberry"? Write the answer to answer.txt.')
```
다시 실행해 보십시오. 모델은 글자 수를 세는 일은 `letter_counter`의 용도이고 파일을 쓰는 일은 `file_editor`의 용도라고 판단해 두 도구를 모두 호출하며, 작업 디렉터리에 `answer.txt`가 생성됩니다. 두 도구 중 하나는 직접 작성했고, 다른 하나는 SDK에 포함되어 있었습니다.

## 방금 무슨 일이 일어났나

에이전트는 요청에 따라 도구를 호출할 시점을 결정하고, 답을 얻을 때까지 반복하며, 응답을 콘솔로 스트리밍합니다.

> **다이어그램:** 빠른 시작 뒤에서 동작하는 에이전트 루프. 프롬프트와 대화 기록이 모델로 전달됩니다. 모델이 직접 만든 letter counter나 SDK에 포함된 파일 편집기 같은 도구를 요청하는 동안, 에이전트는 이를 실행하고 결과를 모델에 다시 보냅니다. 이 과정을 거칠 때마다 대화 기록이 늘어납니다. 모델이 더 이상 도구를 호출하지 않으면, 그 메시지가 콘솔로 스트리밍되는 응답이 됩니다.

모든 호출은 실행의 메시지, 메트릭, 트레이스를 담은 [`AgentResult`](https://strandsagents.com/docs/api/python/strands.agent.agent_result#AgentResult)를 반환하므로, 에이전트가 어떤 도구를 왜 호출했는지 확인할 수 있습니다. 위의 사이클은 [에이전트 루프](../agents/agent-loop.md)에서 설명하며, 트레이스와 메트릭을 읽는 방법은 [관측 가능성](../observability-evaluation/observability.md)에서 다룹니다. 스트리밍되는 콘솔 출력을 끄려면 `Agent`에 `callback_handler=None`을 전달하십시오.

## AI 코딩 어시스턴트 연결하기

Strands는 IDE의 AI 코딩 어시스턴트가 Strands 문서(검색, 섹션 탐색, 온디맨드 가져오기)에 실시간으로 접근할 수 있게 하는 [MCP 서버](https://github.com/strands-agents/harness-sdk/tree/main/strands-mcp)를 제공하므로, 어시스턴트가 생성하는 코드가 최신 API를 따르게 됩니다. 개발에는 도움이 되지만 에이전트를 실행하는 데 필수는 아닙니다.

이 서버에는 [uv](https://github.com/astral-sh/uv#installation)가 필요합니다. uv를 설치한 후, 사용하는 AI 코딩 도구에 서버를 추가하십시오.
**▶ Kiro**
`~/.kiro/settings/mcp.json`에 다음을 추가합니다.

```json
{
  "mcpServers": {
    "strands-agents": {
      "command": "uvx",
      "args": ["strands-agents-mcp-server"],
      "disabled": false,
      "autoApprove": ["search_docs", "fetch_doc"]
    }
  }
}
```

자세한 내용은 [Kiro MCP 문서](https://kiro.dev/docs/mcp/configuration/)를 참고하십시오.
**▶ Claude Code**
다음 명령을 실행합니다.

```bash
claude mcp add strands uvx strands-agents-mcp-server
```

자세한 내용은 [Claude Code MCP 문서](https://docs.anthropic.com/en/docs/claude-code/tutorials#configure-mcp-servers)를 참고하십시오.
**▶ Cursor**
`~/.cursor/mcp.json`에 다음을 추가합니다.

```json
{
  "mcpServers": {
    "strands-agents": {
      "command": "uvx",
      "args": ["strands-agents-mcp-server"]
    }
  }
}
```

자세한 내용은 [Cursor MCP 문서](https://docs.cursor.com/context/model-context-protocol#configuring-mcp-servers)를 참고하십시오.
**▶ Codex**
`~/.codex/config.toml`에 다음을 추가합니다.

```toml
[mcp_servers.strands-agents]
command = "uvx"
args = ["strands-agents-mcp-server"]
```

자세한 내용은 [Codex MCP 문서](https://github.com/openai/codex)를 참고하십시오.
**▶ VS Code**
`mcp.json` 파일에 다음을 추가합니다.

```json
{
  "servers": {
    "strands-agents": {
      "command": "uvx",
      "args": ["strands-agents-mcp-server"]
    }
  }
}
```

자세한 내용은 [VS Code MCP 문서](https://code.visualstudio.com/docs/copilot/customization/mcp-servers)를 참고하십시오.
**▶ Other**
Strands MCP 서버는 [MCP를 지원하는 40개 이상의 애플리케이션](https://modelcontextprotocol.io/clients)에서 동작합니다. 일반적인 설정은 다음과 같습니다.

-   **Command:** `uvx`
-   **Args:** `["strands-agents-mcp-server"]`
[MCP Inspector](https://modelcontextprotocol.io/docs/tools/inspector)로 연결을 확인합니다.

```bash
npx @modelcontextprotocol/inspector uvx strands-agents-mcp-server
```

## 다음 단계

도구를 갖춘 에이전트가 실행되고 있습니다. 이제 다음을 살펴보십시오.

-   [제공 도구(Vended Tools)](../tools/vended-tools.md) - 파일 편집, 셸, HTTP 등 `tools`에 바로 넣어 쓸 수 있는 도구
-   [MCP 도구](../tools/mcp-tools.md) - 외부 도구 서버에 연결
-   [예제](https://strandsagents.com/examples/) - 멀티 에이전트 시스템부터 자율 에이전트까지 다양한 사용 사례의 에이전트
-   [모델 프로바이더](../model-providers.md) - 지원하는 모든 프로바이더와 옵션
-   [에이전트 루프](../agents/agent-loop.md) - Strands 에이전트의 내부 동작 방식
-   [컨텍스트 관리](../context-management.md) - 긴 대화를 모델의 컨텍스트 윈도우 안에 유지
-   [메모리](../memory/overview.md) - 메모리 스토어로 세션을 넘나드는 장기 메모리를 에이전트에 제공
-   [상태 및 세션](../agents/state.md) - 에이전트가 대화나 워크플로 전반에서 컨텍스트를 유지하는 방법
-   [스트리밍](../streaming.md) - 비동기 이터레이터나 콜백 핸들러로 UI에 이벤트를 스트리밍
-   [멀티 에이전트](../multi-agent/agents-as-tools.md) - 여러 에이전트를 하나의 시스템으로 오케스트레이션
-   [관측 가능성 및 평가](../observability-evaluation/observability.md) - 에이전트의 결정을 이해하고 데이터로 개선
-   [프로덕션에서 에이전트 운영하기](../deploy/operating-agents-in-production.md) - 개발 단계의 에이전트를 대규모 프로덕션으로 전환

## 관련 페이지

- [에이전트 기반 선택하기](https://strandsagents.com/docs/user-guide/migrate/choosing-an-agent-foundation/) (공통 태그 1개)
- [시작하기](overview.md) (공통 태그 1개)
- [Strands Box 빠른 시작](https://strandsagents.com/docs/user-guide/box/quickstart/) (공통 태그 1개)
- [Strands 평가 빠른 시작](https://strandsagents.com/docs/user-guide/evals-sdk/quickstart/) (공통 태그 1개)
- [Strands Shell 빠른 시작](https://strandsagents.com/docs/user-guide/shell/quickstart/) (공통 태그 1개)
- [TypeScript 빠른 시작](https://strandsagents.com/docs/user-guide/sdk/quickstart/typescript/) (공통 태그 1개)
- [AI 코딩 에이전트와 함께 Strands 사용하기](https://strandsagents.com/docs/user-guide/build-with-ai/) (공통 태그 1개)
- [레드 티밍 빠른 시작](https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/quickstart/) (공통 태그 1개)
- [음성 에이전트 만들기](../bidi/quickstart.md) (공통 태그 1개)
