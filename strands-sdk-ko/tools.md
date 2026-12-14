> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/

# 도구(Tools)

에이전트가 텍스트 생성을 넘어 API 호출, 파일 읽기, 코드 실행, 데이터베이스 조회 같은 작업을 할 수 있게 합니다. 에이전트에 도구(tool)를 전달하면, 에이전트가 요청에 따라 언제 호출할지 스스로 결정합니다. Strands는 직접 작성한 도구, SDK와 커뮤니티가 제공하는 기성 도구, 그리고 모든 MCP 서버와 함께 동작합니다.

도구 보안(Tool Security)

직접 만든 도구든, 커뮤니티가 제공한 도구든, Strands tools 패키지에 포함된 도구든 모든 도구는 호스트 프로세스의 권한으로 에이전트를 대신해 코드를 실행합니다. 공동 책임 모델(shared responsibility model)에 따라, 각 도구의 동작(파일 접근 패턴, 네트워크 호출, 셸 실행)을 점검하고 배포 환경과 위협 모델에 적합한지 확인해야 합니다. 자세한 내용은 [Responsible AI](safety-security/responsible-ai.md)를 참고하십시오.

## 에이전트에 도구 제공하기

[도구 연결 및 호출](tools/using-tools.md)에이전트에 도구를 전달하고, 로드된 도구를 확인하고, 프롬프트나 직접 호출로 실행합니다.

[커스텀 도구 만들기](tools/custom-tools.md)직접 작성한 함수를 에이전트가 호출할 수 있는 도구로 바꿉니다.

[MCP 도구 사용](tools/mcp-tools.md)에이전트를 모든 Model Context Protocol 서버에 연결합니다.

[도구로서의 에이전트](multi-agent/agents-as-tools.md)한 에이전트에게 다른 에이전트를 특화된 도구로 제공합니다.

## 기성 도구와 실행 방식

[Vended tools](tools/vended-tools.md)파일, HTTP, 노트북, 셸을 위해 SDK에 포함된 즉시 사용 가능한 도구입니다.

[커뮤니티 도구 패키지](tools/community-tools-package.md)이전 커뮤니티 도구 패키지로부터의 마이그레이션 안내입니다.

[도구 실행기(Tool executors)](tools/executors.md)여러 도구 호출을 동시에 실행할지, 순차적으로 실행할지 제어합니다.

## 도구를 가진 실행 중인 에이전트

가장 간단한 설정은 에이전트가 호출 여부를 스스로 결정할 수 있는 도구 하나를 가진 에이전트입니다. 도구를 정의하고, 에이전트에 전달한 뒤 호출합니다.
```python
from strands import Agent, tool

@tool
def get_weather(city: str) -> str:
    """Get the current weather for a city."""
    return f"It's sunny in {city}."

agent = Agent(tools=[get_weather])
agent("What's the weather in Seattle?")
```
에이전트는 도구의 설명(description)을 읽고 언제 호출할지 결정합니다. 여기서부터는 애플리케이션에 필요한 도구를 추가하고 그 실행 방식을 제어하면 됩니다.

## 다음으로 살펴볼 내용

도구가 처음이라면 [도구 연결 및 호출](tools/using-tools.md)에서 도구가 에이전트에 로드되는 방식과 두 가지 호출 방법을 먼저 확인한 다음, [커스텀 도구 만들기](tools/custom-tools.md)에서 직접 도구를 만들어 보십시오.

이미 존재하는 도구를 가져오려면 [vended tools](tools/vended-tools.md)나 [커뮤니티 도구 패키지](tools/community-tools-package.md)를 사용하거나 [MCP 서버](tools/mcp-tools.md)에 연결하십시오. 모델이 여러 도구 호출을 한꺼번에 반환할 때는 [도구 실행기](tools/executors.md)가 이들을 동시에 실행할지 순서대로 실행할지 결정합니다.

## 관련 페이지

- [에이전트를 MCP 도구에 연결하기](tools/mcp-tools.md) (공유 태그 2개)
- [MCP Transports](tools/mcp-transports.md) (공유 태그 2개)
- [A2A Client](tools/vended-tools/a2a-client.md) (공유 태그 1개)
- [도구 연결 및 호출](tools/using-tools.md) (공유 태그 1개)
- [Bash / shell](tools/vended-tools/shell.md) (공유 태그 1개)
- [커뮤니티 도구 패키지](tools/community-tools-package.md) (공유 태그 1개)
- [커스텀 도구 만들기](tools/custom-tools.md) (공유 태그 1개)
- [Edit](tools/vended-tools/edit.md) (공유 태그 1개)
- [File editor](tools/vended-tools/file-editor.md) (공유 태그 1개)
- [Graph](tools/vended-tools/graph.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/tools/decorator.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/tools/decorator.py)
- [harness-sdk/strands-py/src/strands/tools/registry.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/tools/registry.py)

