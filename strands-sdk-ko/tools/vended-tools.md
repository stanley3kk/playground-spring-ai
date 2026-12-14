> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/

# 벤디드 도구(Vended Tools)

벤디드 도구(vended tools)는 파일 작업, 셸 명령, HTTP 요청, 영속적 노트와 같은 일반적인 에이전트 작업을 위해 Strands Harness SDK에 직접 포함된 사전 구축 도구입니다.

SDK 패키지의 일부로 제공되며 SDK와 함께 업데이트됩니다. 변경 사항이 어떻게 공지되고 어느 수준의 하위 호환성이 유지되는지는 [버전 관리 및 유지 관리](#versioning--maintenance)를 참고하십시오.

## 퀵스타트

Python에서는 `strands.vended_tools` 모듈에서 필요한 도구를 가져옵니다(예: `from strands.vended_tools import shell`). 추가 패키지는 필요하지 않습니다.

## 사용 가능한 도구

| 도구 | 설명 | 지원 환경 |
| --- | --- | --- |
| [Edit](vended-tools/edit.md) | 텍스트 파일을 제자리에서(in-place) 수정 | Python, TypeScript (Node.js) |
| [File Editor](vended-tools/file-editor.md) *(지원 중단)* | 파일 보기, 생성, 편집 | Python, TypeScript (Node.js) |
| [Read](vended-tools/read.md) | 파일을 번호가 매겨진 텍스트 또는 미디어 블록으로 읽기 | Python, TypeScript (Node.js) |
| [Write](vended-tools/write.md) | 제공된 전체 내용으로 텍스트 파일을 생성하거나 덮어쓰기 | Python, TypeScript (Node.js) |
| [HTTP Request](vended-tools/http-request.md) | 외부 API에 HTTP 요청 보내기 | Python, TypeScript (Node.js 22+, 브라우저) |
| [Notebook](vended-tools/notebook.md) | 영속적인 텍스트 노트북 관리 | Python, TypeScript (Node.js, 브라우저) |
| [Bash](vended-tools/shell.md) | 영속적인 세션(session)에서 셸 명령 실행 | Python, TypeScript (Node.js, Unix/Linux/macOS) |
| [MCP Router](vended-tools/mcp-router.md) | 개발자가 설정한 허용 목록(allowlist)에 있는 Model Context Protocol 서버에 연결 | Python, TypeScript (Node.js) |
| [Sleep](vended-tools/sleep.md) | 제한되고 취소 가능한 시간 동안 실행 일시 중지 | Python, TypeScript (Node.js, 브라우저) |
| [Handoff to User](vended-tools/handoff-to-user.md) | 에이전트 루프(agent loop)를 일시 중지하고 사용자에게 메시지 전달 | Python, TypeScript (Node.js, 브라우저) |
| [Stop](vended-tools/stop.md) | 작업이 완료되면 에이전트 루프를 정상적으로 종료 | Python, TypeScript (Node.js, 브라우저) |
| [Web Fetch](vended-tools/web-fetch.md) | URL을 가져와 모델이 읽을 수 있도록 정제된 마크다운으로 반환 | Python, TypeScript (Node.js) |
| [A2A Client](vended-tools/a2a-client.md) | 원격 A2A 프로토콜 에이전트를 찾고 메시지 전송 | Python, TypeScript (Node.js, 브라우저) |
| [Python REPL](vended-tools/python-repl.md) | 에이전트의 샌드박스를 통해 Python 코드 실행 | Python, TypeScript (Node.js, Unix/Linux/macOS) |
| [Subagent](vended-tools/subagent.md) | 독립적인 작업을 하위 에이전트에 위임 | Python, TypeScript (Node.js, 브라우저) |
| [Swarm](vended-tools/swarm.md) | 스웜(swarm) 패턴으로 협업하는 에이전트 팀 구성 | Python, TypeScript (Node.js, 브라우저) |
| [Graph](vended-tools/graph.md) | 모델이 설계한 방향성 비순환 그래프(DAG) 형태로 하위 에이전트 팀 실행 | Python, TypeScript (Node.js, 브라우저) |

## 멀티 에이전트 도구

[subagent](vended-tools/subagent.md), [swarm](vended-tools/swarm.md), [graph](vended-tools/graph.md) 도구를 사용하면 모델이 런타임에 하위 에이전트를 구성할 수 있습니다. 이 도구들은 축 정책(axis policy)을 사용하여 모델이 각 매개변수를 얼마나 자유롭게 정할 수 있는지 제어합니다. `strands.multiagent`에서 가져옵니다.

-   `Inherit()`: 하위 에이전트가 부모의 값을 상속합니다. 모델에게는 숨겨집니다.
-   `Fixed(value)`: 값을 개발자가 고정합니다. 모델에게는 숨겨집니다.
-   `Open()`: 모델이 자유 형식의 문자열 값을 작성합니다.
-   `Choice([...], multiple=True)`: 개발자가 정의한 집합에서 모델이 선택합니다(값 하나, 또는 `multiple`이 설정된 경우 여러 개).

모델에게 보이는 이름을 런타임 값에 매핑하려면 `Choice` 안에서 `Option`을 사용합니다. 축의 기본값들을 `Preset`으로 묶으면 모델이 `agent_type`으로 이를 선택할 수 있습니다. 모델이 `agent_type`과 `instructions`를 모두 생략하면 하위 에이전트는 `default_preset`을 사용하며, 설정되지 않았으면 첫 번째 프리셋을 사용합니다.
```python
from strands import Agent
from strands.multiagent import Choice, Fixed, Inherit, Open, Preset
from strands.vended_tools.http_request import http_request
from strands.vended_tools.shell import shell
from strands.vended_tools.subagent import make_subagent

delegate = make_subagent(
    presets={
        "researcher": Preset(
            instructions="You research topics on the web and cite your sources.",
            description="web research",
        ),
        "summarizer": Preset(
            instructions="You condense documents into short bullet summaries.",
            description="summarize a document",
        ),
    },
    default_preset="researcher",
    instructions=Open(),  # model writes the child's system prompt
    tools=Fixed(["http_request"]),  # child can only make HTTP requests
    model=Inherit(),  # child runs on the parent's model
    context=Choice(["none", "no_tools"]),  # model picks how much history to share
)
agent = Agent(tools=[shell, http_request, delegate])
agent("Have a subagent summarize the latest Python release notes, then run the tests.")
```
축 정책을 받는 도구는 기본 빌더(builder)를 사용하여 확정된 스펙을 하위 에이전트로 변환합니다. 기본적으로 부모의 도구, 모델, 인터벤션(intervention)을 상속하는 하위 에이전트를 생성하므로, 하위 에이전트의 도구 호출도 부모와 동일한 승인 및 권한 검사를 거칩니다. 각 하위 에이전트는 부모의 컨텍스트 관리 도구 대신 `context_manager="auto"`를 받으며(모델이 stateful인 경우는 제외), 상속된 메모리 도구를 통해 부모의 장기 메모리에 접근합니다.

기본 빌더를 교체하려면 `AgentSpec`을 받아 `Agent`를 반환하는 callable을 전달합니다. 커스텀 빌더는 인터벤션을 포함하여 하위 에이전트가 상속하는 모든 것을 결정합니다.
```python
from strands import Agent
from strands.multiagent import AgentSpec
from strands.vended_tools.http_request import http_request
from strands.vended_tools.subagent import make_subagent

def build_child(spec: AgentSpec) -> Agent:
    return Agent(name=spec.name, system_prompt=spec.instructions, tools=[http_request])

delegate = make_subagent(builder=build_child)
agent = Agent(tools=[delegate])
```
---

## 버전 관리 및 유지 관리

벤디드 도구는 SDK의 일부로 제공되며 SDK와 함께 업데이트됩니다. 버그와 기능 요청은 [GitHub 저장소](https://github.com/strands-agents/harness-sdk/issues)에 보고하십시오.

도구 이름은 안정적이며 변경되지 않습니다. 마이너 버전에서는 효과를 개선하기 위해 도구의 설명, 스펙, 매개변수가 업데이트될 수 있습니다. 이러한 변경 사항은 SDK 릴리스 노트에 기재됩니다. 워크플로가 특정 도구 동작에 의존한다면 SDK 버전을 고정하고 업그레이드 후 테스트하십시오.

## 함께 보기

-   [커스텀 도구(Custom Tools)](custom-tools.md): 직접 도구 만들기
-   [커뮤니티 도구 패키지(Community Tools Package)](community-tools-package.md): 30개 이상의 도구를 담은 Python 도구 패키지
-   [세션 관리(Session Management)](../agents/session-management.md): 노트북을 포함한 에이전트 상태 영속화
-   [인터럽트(Interrupts)](../interrupts.md): 민감한 작업을 위한 승인 워크플로 구현
-   [훅(Hooks)](../agents/hooks.md): 도구 실행을 가로채고 커스터마이징

## 관련 페이지

- [A2A Client](vended-tools/a2a-client.md) (공유 태그 1개)
- [Attach and invoke tools](using-tools.md) (공유 태그 1개)
- [Bash / shell](vended-tools/shell.md) (공유 태그 1개)
- [Community tools package](community-tools-package.md) (공유 태그 1개)
- [Create custom tools](custom-tools.md) (공유 태그 1개)
- [Edit](vended-tools/edit.md) (공유 태그 1개)
- [File editor](vended-tools/file-editor.md) (공유 태그 1개)
- [Graph](vended-tools/graph.md) (공유 태그 1개)
- [Handoff to User](vended-tools/handoff-to-user.md) (공유 태그 1개)
- [HTTP request](vended-tools/http-request.md) (공유 태그 1개)
