> 원문: https://strandsagents.com/docs/user-guide/sdk/sandbox/

# 샌드박스 (Sandbox)

에이전트는 텍스트 추론에만 머무르지 않고 셸 명령 실행, 코드 실행, 파일 읽기와 쓰기 같은 실제 작업을 수행할 수 있을 때 가장 효과적입니다. 하지만 에이전트에 호스트 머신에 대한 무제한 접근 권한, 특히 모델이 생성한 코드를 실행할 수 있는 권한을 주는 것은 심각한 보안 위험입니다.

`Sandbox`는 이러한 작업을 위한 실행 환경을 에이전트에 제공하면서, 에이전트의 핵심 프로세스(모델 호출, 훅(hook), 상태)는 분리된 상태로 유지합니다. 이제 에이전트는 호스트나 자신의 런타임을 위험에 빠뜨리지 않고도 셸 명령을 실행하고, 코드를 작성하고 실행하며, 파일 시스템에 접근할 수 있습니다.

## 샌드박스가 동작하는 방식

샌드박스를 적용한 에이전트를 생각하는 방법은 두 가지입니다. 에이전트 전체를 샌드박스 *안에서* 실행하는 방식(SDK 기능이 아니라 배포 측면의 문제)과, 에이전트 자체는 신뢰할 수 있는 인프라에 두고 실행용으로 *사용할* 샌드박스를 에이전트에 제공하는 방식입니다.

Strands는 두 번째 패턴을 구현합니다. 에이전트 프로세스는 호스트에서 실행되며 모델 호출, 도구(tool), 훅, 상태를 처리합니다. 샌드박스는 교체 가능한(pluggable) 백엔드로, 표준 인터페이스를 통해 실행 작업만 전달받습니다.

> **다이어그램:** 에이전트 런타임과 샌드박스. 사용자의 인프라에서 에이전트는 모델 호출, 훅, 상태를 처리하며, Docker 및 SSH 샌드박스가 제공하는 셸 및 파일 편집기 도구 같은 샌드박스 도구를 호출합니다. 셸 명령, 코드, 파일 읽기/쓰기와 같은 실행 작업만 샌드박스(Docker, SSH, 사용자 지정 백엔드처럼 직접 프로비저닝하는 환경)로 넘어갑니다. 샌드박스는 출력(stdout, stderr, 종료 코드)을 도구로 돌려보냅니다.

모든 Sandbox 구현은 동일한 추상 인터페이스를 공유합니다.

| 메서드 | 설명 |
| --- | --- |
| `execute_streaming` | 셸 명령을 실행하고 출력을 스트리밍합니다 |
| `execute_code_streaming` | 인터프리터로 코드를 실행하고 출력을 스트리밍합니다 |
| `read_file` | 파일을 바이트로 읽습니다 |
| `write_file` | 파일에 바이트를 씁니다 |
| `remove_file` | 파일을 삭제합니다 |
| `list_files` | 디렉터리 내용을 나열합니다 |

실행 메서드는 선택적 파라미터를 받습니다. `timeout`(초 단위이며 초과하면 `SandboxTimeoutError` 발생), `cwd`(작업 디렉터리 재정의), `env`(환경 변수), 그리고 TypeScript에서는 `signal`(AbortSignal이며 `SandboxAbortError` 발생)입니다.

## 시작하기

`sandbox` 파라미터로 에이전트에 샌드박스를 전달하면, 에이전트의 명령과 파일 작업이 그 안에서 실행됩니다.
```python
agent = Agent(sandbox=DockerSandbox("my-container-id"))

# The agent's sandbox_shell and sandbox_file_editor tools execute inside the container
agent("List all files inside the current directory")
```
기본값은 샌드박스가 아닙니다

`sandbox` 파라미터를 생략하면 에이전트의 명령 및 파일 도구는 에이전트 프로세스의 전체 권한으로 호스트에서 직접 실행됩니다. 이는 신뢰할 수 있는 로컬 개발 환경에서만 편의를 위해 사용하십시오. 신뢰할 수 없는 입력이나 프로덕션 실행에서는 명시적으로 샌드박스를 전달하십시오.

Docker 및 SSH 설정 옵션, 프로그래밍 방식 접근, 스트리밍 출력은 [사용 가능한 샌드박스](sandbox/available-sandboxes.md)를 참고하십시오.

## 샌드박스와 함께 도구 사용하기

### 기본 도구

샌드박스를 설정하면 에이전트는 추가 설정 없이 모델이 샌드박스 환경에서 작업할 수 있도록 두 가지 도구를 자동으로 등록합니다.

-   **`sandbox_shell`** — 셸 명령을 실행하고 출력(stdout), 오류(stderr), exit\_code(0이 아니면 명령 실패)를 반환합니다. 각 호출은 새로운 셸에서 실행되므로 변수나 작업 디렉터리 같은 상태는 호출 간에 유지되지 않습니다.
-   **`sandbox_file_editor`** — 절대 경로를 사용하여 파일을 보고, 생성하고, 편집합니다. 보기(줄 범위 지정 가능), 생성, 문자열 치환, 삽입 작업을 지원합니다.

같은 이름의 도구가 이미 에이전트에 등록되어 있으면 샌드박스가 제공하는 버전은 건너뜁니다. 이를 이용하면 제공되는 도구를 더 엄격한 변형으로 재정의할 수 있습니다.
```python
from strands.vended_tools import make_shell

sandbox = DockerSandbox("agent-workspace")

locked_shell = make_shell(
    sandbox=sandbox,
    name="sandbox_shell",
    description="Run read-only shell commands. Do not modify files.",
)

# The agent keeps locked_shell; the sandbox's own sandbox_shell is skipped
agent = Agent(sandbox=sandbox, tools=[locked_shell])
```
사용자 지정 샌드박스 구현에서는 `get_tools()`를 오버라이드하여 자체 도구를 전적으로 제공할 수도 있습니다.

### 사용자 지정 도구

컨텍스트에서 샌드박스를 읽는 도구를 만들어 에이전트의 `tools` 배열에 전달하면, 자동으로 제공되는 도구와 함께 직접 만든 도구를 추가할 수 있습니다.
```python
@tool(context="tool_context")
async def lint(path: str, tool_context: ToolContext) -> list:
    """Lint a file and return structured errors.

    Args:
        path: File path to lint.
        tool_context: Injected by the framework.
    """
    result = await tool_context.agent.sandbox.execute(f"eslint --format json {path}")
    issues = json.loads(result.stdout)
    return [msg for file in issues for msg in file["messages"]]

agent = Agent(
    sandbox=DockerSandbox("my-dev-env"),
    tools=[lint],
)
# Agent now has: sandbox_shell, sandbox_file_editor (vended) + lint (yours)
```
사용자 지정 도구는 자동으로 제공되는 도구와 공존합니다. 어떤 도구가 실행을 시작했든 샌드박스는 모든 실행을 동일한 환경으로 라우팅합니다.

## 샌드박스와 함께 플러그인 사용하기

다음의 제공(vended) 플러그인은 샌드박스가 설정되어 있으면 파일 I/O를 에이전트의 샌드박스를 통해 처리합니다.

-   **[Agent Skills](plugins/skills.md)**: 파일 시스템 경로에서 로드하는 스킬 파일은 에이전트의 샌드박스를 통해 읽습니다. 컨테이너 안이나 원격 호스트에 저장된 스킬은 호스트로 복사하지 않고도 접근할 수 있습니다. URL 및 인라인 스킬 소스는 샌드박스와 무관합니다.
-   **[Context Offloader](plugins/context-offloader.md)**: 스토리지 백엔드로 `FileStorage`를 사용하면, 오프로드된 아티팩트를 호스트가 아니라 샌드박스의 파일 시스템에 쓰고 읽습니다. 이 플러그인은 초기화 중에 에이전트의 샌드박스에 바인딩되므로 별도의 연결 작업이 필요 없습니다.

## 다음 단계

-   [사용 가능한 샌드박스](sandbox/available-sandboxes.md): 내장 Docker 및 SSH 백엔드, 프로그래밍 방식 접근, 스트리밍
-   [사용자 지정 샌드박스 만들기](sandbox/custom-sandbox.md): 내장 백엔드가 다루지 않는 백엔드를 대상으로 하는 방법
-   [제공 도구(Vended Tools)](tools/vended-tools.md): `sandbox_shell` 및 `sandbox_file_editor` 도구

## 관련 페이지

- [사용 가능한 샌드박스](sandbox/available-sandboxes.md) (공통 태그 2개)
- [사용자 지정 샌드박스 만들기](sandbox/custom-sandbox.md) (공통 태그 2개)
- [사용자 지정 모델 프로바이더 만들기](model-providers/custom_model_provider.md) (공통 태그 1개)
- [도구](bidi/tools.md) (공통 태그 1개)
- [미들웨어](agents/middleware.md) (공통 태그 1개)
- [도구 실행기](tools/executors.md) (공통 태그 1개)
- [Human in the loop](agents/interventions/human-in-the-loop.md) (공통 태그 1개)
- [도구로서의 에이전트](multi-agent/agents-as-tools.md) (공통 태그 1개)
- [에이전트 루프](agents/agent-loop.md) (공통 태그 1개)
- [훅 이벤트](agents/hooks-events.md) (공통 태그 1개)
