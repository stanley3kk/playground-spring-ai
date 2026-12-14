> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/using-tools/

# 도구 연결 및 호출

[직접 작성](custom-tools.md)했든, [MCP 서버](mcp-tools.md)에서 가져왔든, 사전 구축된 패키지에서 골랐든 도구(tool)가 준비되면 에이전트에 연결하고, 언제 호출할지는 에이전트가 결정합니다. 이 페이지에서는 도구가 에이전트에 로드되는 방식과 도구를 호출하는 두 가지 방법을 다룹니다.

## 에이전트에 도구 추가하기

초기화할 때 에이전트에 도구를 전달하거나 런타임에 추가합니다. 로드된 도구는 에이전트가 사용자 요청에 응답하면서 호출할 수 있습니다.
```python
from strands import Agent
from strands.vended_tools import http_request, notebook

# Add tools to our agent
agent = Agent(tools=[http_request, notebook])

# Agent will automatically determine when to use the notebook tool
agent('Create a notebook named "ideas" and add three project ideas.')

print("\n\n")  # Print new lines

# Agent will use the HTTP request tool when appropriate
agent("Get https://example.com and summarize the response status.")
```
에이전트에 어떤 도구가 로드되어 있는지 확인할 수 있습니다.
도구 이름 목록은 `agent.tool_names`로, 설명과 입력 파라미터를 포함한 JSON 표현은 `agent.tool_registry.get_all_tools_config()`로 확인합니다.

```python
print(agent.tool_names)

print(agent.tool_registry.get_all_tools_config())
```

## 파일에서 도구 로드하기
초기화할 때 파일 경로를 전달하여 파일에서 도구를 로드합니다.

```python
agent = Agent(tools=["/path/to/my_tool.py"])
```
### 도구 자동 로드 및 리로드
현재 작업 디렉터리의 `./tools/`에 둔 도구는 에이전트 초기화 시 자동으로 로드되고, 수정되면 자동으로 리로드될 수 있습니다. 도구를 개발하고 디버깅할 때 유용합니다. 도구 코드를 수정하면 해당 도구를 사용하는 모든 에이전트가 최신 버전을 다시 로드합니다.

`./tools/` 디렉터리의 도구 자동 로드 및 리로드는 기본적으로 비활성화되어 있습니다. 이 동작을 활성화하려면 `Agent`를 초기화할 때 `load_tools_from_directory=True`를 설정합니다.

```python
from strands import Agent

agent = Agent(load_tools_from_directory=True)
```
도구 로드 시 유의사항

도구 자동 로드를 활성화하면 `./tools/` 디렉터리에 둔 모든 Python 파일이 에이전트에 의해 실행됩니다. 공동 책임 모델(shared responsibility model)에 따라, 도구 로드 디렉터리에는 안전하고 신뢰할 수 있는 코드만 작성되도록 보장할 책임은 사용자에게 있습니다. 에이전트가 해당 디렉터리에서 발견한 모든 도구를 자동으로 가져와 실행하기 때문입니다.

## 도구 사용하기

도구는 두 가지 방법으로 호출할 수 있습니다.

에이전트는 도구 호출과 그 결과를 대화 기록(conversation history)의 일부로 컨텍스트에 보유합니다. 자세한 내용은 [도구에서 상태 사용하기](../agents/state.md#using-state-in-tools)를 참고하세요.

### 자연어 호출

에이전트가 도구를 사용하는 가장 일반적인 방법은 자연어 요청입니다. 에이전트는 사용자의 입력을 바탕으로 도구를 언제, 어떻게 호출할지 결정합니다.
```python
# Agent decides when to use tools based on the request
agent('Read the "ideas" notebook.')
```
### 직접 메서드 호출

자연어 호출 외에도 프로그래밍 방식으로 도구를 호출할 수 있습니다.
에이전트에 추가된 모든 도구는 에이전트 객체에서 직접 접근할 수 있는 메서드가 됩니다.

```python
# Directly invoke a tool as a method
result = agent.tool.notebook(mode="read", name="ideas")
```

도구를 메서드로 직접 호출할 때는 항상 키워드 인자를 사용하세요. 위치 인자는 지원되지 않습니다.

```python
# Positional arguments are not supported, this raises an error
result = agent.tool.notebook("read", "ideas")
```

도구 이름에 하이픈이 포함된 경우 대신 밑줄을 사용해 도구를 호출할 수 있습니다.

```python
# Directly invoke a tool named "read-all"
result = agent.tool.read_all(path="/path/to/file.txt")
```

모델이 여러 도구 요청을 한 번에 반환할 때는 [도구 실행기(tool executor)](executors.md)가 이를 동시에(기본값) 실행할지 순차적으로 실행할지 제어합니다.

## 관련 페이지

- [A2A 클라이언트](vended-tools/a2a-client.md) (공유 태그 1개)
- [Bash / 셸](vended-tools/shell.md) (공유 태그 1개)
- [커뮤니티 도구 패키지](community-tools-package.md) (공유 태그 1개)
- [커스텀 도구 만들기](custom-tools.md) (공유 태그 1개)
- [Edit](vended-tools/edit.md) (공유 태그 1개)
- [파일 편집기](vended-tools/file-editor.md) (공유 태그 1개)
- [Graph](vended-tools/graph.md) (공유 태그 1개)
- [사용자에게 넘기기(Handoff to User)](vended-tools/handoff-to-user.md) (공유 태그 1개)
- [HTTP 요청](vended-tools/http-request.md) (공유 태그 1개)
- [MCP 라우터](vended-tools/mcp-router.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/tools/registry.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/tools/registry.py)

