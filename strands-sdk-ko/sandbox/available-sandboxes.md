> 원문: https://strandsagents.com/docs/user-guide/sdk/sandbox/available-sandboxes/

# 사용 가능한 샌드박스

Strands는 두 가지 내장 샌드박스(Sandbox) 백엔드를 제공합니다. 로컬 호스트의 컨테이너용 `DockerSandbox`와 원격 머신용 `SshSandbox`입니다. 두 백엔드 모두 에이전트에 `sandbox_shell` 및 `sandbox_file_editor` 도구를 자동으로 등록합니다. 이 페이지에서는 각 백엔드의 구성과 함께, 직접 작성한 코드에서 샌드박스를 직접 다루는 방법을 설명합니다.

## DockerSandbox

`docker exec`를 통해 호스트의 Docker 컨테이너 내부에서 작업을 실행합니다. 컨테이너가 이미 실행 중이어야 하며, Strands가 컨테이너를 생성하지는 않습니다.
```python
from strands import Agent
from strands.sandbox.docker import DockerSandbox

sandbox = DockerSandbox(
    "agent-workspace",
    working_dir="/workspace",
    user="1000:1000",
)
agent = Agent(sandbox=sandbox)
agent("Run the test suite and summarize any failures")
```
### 옵션

| 옵션 | 타입 | 기본값 | 설명 |
| --- | --- | --- | --- |
| `container` | `str` | (필수) | 실행 중인 컨테이너의 ID 또는 이름 |
| `working_dir` | `str \| None` | `None` | 실행되는 명령의 작업 디렉터리. 생략하면 컨테이너에 설정된 작업 디렉터리에서 실행됩니다. |
| `user` | `str \| None` | `None` | 명령을 실행할 사용자(`"uid"`, `"uid:gid"` 또는 이름). 생략하면 컨테이너에 설정된 사용자로 실행됩니다. |

## SshSandbox

SSH를 통해 원격 호스트에서 작업을 실행합니다. 명령마다 새 `ssh` 프로세스를 생성하며, 영속적인 연결은 없습니다. 호스트는 키 기반 인증으로 접근 가능해야 합니다. `BatchMode`가 강제되므로 비밀번호 프롬프트는 대기하지 않고 실패합니다.
```python
from strands import Agent
from strands.sandbox.ssh import SshSandbox

sandbox = SshSandbox(
    "ubuntu@10.0.1.5",
    working_dir="/home/ubuntu/workspace",
    identity_file="~/.ssh/agent_key",
)
agent = Agent(sandbox=sandbox)
agent("Check disk usage and list running processes")
```
### 옵션

| 옵션 | 타입 | 기본값 | 설명 |
| --- | --- | --- | --- |
| `host` | `str` | (필수) | SSH 대상(예: `"user@host"`, `"192.168.1.10"`) |
| `working_dir` | `str` | (필수) | 원격 호스트의 작업 디렉터리 |
| `identity_file` | `str \| None` | `None` | SSH 개인 키 파일 경로 |
| `port` | `int` | `22` | SSH 포트 |
| `allow_unknown_hosts` | `bool` | `False` | false이면 `StrictHostKeyChecking=accept-new`를 사용합니다. true이면 호스트 키 검증을 비활성화합니다. |
| `ssh_options` | `list[str] \| None` | `None` | `-o` 플래그로 전달되는 추가 SSH 옵션 |
| `allow_unsafe_ssh_options` | `bool` | `False` | SSH 옵션 허용 목록(allowlist)을 우회합니다. false이면 알 수 없는 옵션은 생성 시점에 예외가 발생합니다. |

### SSH 옵션 허용 목록

기본적으로 `SshSandbox`는 안전한 것으로 알려진 SSH 옵션(연결 튜닝, 암호화, 인증)만 허용합니다. 알 수 없는 옵션은 생성 시점에 오류가 발생합니다. 이는 모델이 생성했거나 사용자가 제공한 옵션이 `ProxyCommand`나 `LocalCommand` 같은 지시문을 통해 호스트에서 명령을 실행하는 것을 방지합니다.

보안 경고

`allowUnsafeSshOptions: true`를 설정하면 이 허용 목록을 우회하여 로컬 호스트에서 명령을 실행하는 지시문을 포함한 모든 SSH 옵션이 통과합니다. 직접 통제하는 옵션에만 활성화하고, 모델이 생성한 입력이나 신뢰할 수 없는 입력에는 절대 사용하지 마세요.

두 백엔드 모두 생성 시점에 환경 변수를 설정하지 않습니다. 환경 변수는 `execute()` / `execute_code()`의 `env` 옵션을 통해 명령마다 전달하세요.

## 샌드박스 직접 사용하기

직접 작성한 코드에서 샌드박스를 직접 다룰 수 있습니다. 에이전트 실행 전후의 준비와 검증에 유용합니다. 입력 파일을 미리 넣어 두고, 에이전트를 호출한 다음, 결과를 다시 읽어 올 수 있습니다.

| 메서드 | 설명 |
| --- | --- |
| `execute` | 셸 명령을 실행하고 결과를 반환 |
| `execute_code` | 인터프리터를 통해 코드를 실행하고 결과를 반환 |
| `read_text` | 파일을 UTF-8 문자열로 읽기 |
| `write_text` | 문자열을 UTF-8로 쓰기 |
```python
async def main():
    agent = Agent(sandbox=DockerSandbox("my-container-id"))

    # Seed an input file, let the agent work, then read the result back
    await agent.sandbox.write_text("/workspace/input.csv", "id,value\n1,42\n")

    agent("Summarize /workspace/input.csv and write the summary to /workspace/out.txt")

    result = await agent.sandbox.execute("cat /workspace/out.txt")
    print(result.exit_code, result.stdout)

asyncio.run(main())
```
### 출력 스트리밍

`execute`는 명령이 끝날 때까지 기다립니다. 출력이 생성되는 대로 받아야 한다면 스트리밍 형태를 사용하세요. 생성되는 대로 청크(chunk)를 내보낸 다음, 종료 코드를 담은 최종 결과를 내보냅니다.
```python
from strands.sandbox import ExecutionResult, StreamChunk

async def stream_example():
    sandbox = DockerSandbox("my-container-id")

    async for chunk in sandbox.execute_streaming("npm run build"):
        if isinstance(chunk, StreamChunk):
            print(chunk.data, end="")
        elif isinstance(chunk, ExecutionResult):
            print(f"\nexit code: {chunk.exit_code}")

asyncio.run(stream_example())
```
## 다음 단계

샌드박스와 함께 동작하는 도구와 플러그인 구성에 대한 자세한 내용은 개요를 참고하세요. 내장 백엔드가 다루지 않는 환경을 대상으로 하려면 커스텀 샌드박스를 만드세요.

-   [샌드박스 개요](../sandbox.md): 샌드박스란 무엇인지, 제공하는 도구, 플러그인 호환성
-   [커스텀 샌드박스 만들기](custom-sandbox.md): 내장 백엔드가 다루지 않는 백엔드를 대상으로 하기

## 관련 페이지

- [커스텀 샌드박스 만들기](custom-sandbox.md) (공유 태그 2개)
- [샌드박스](../sandbox.md) (공유 태그 2개)
- [커스텀 모델 프로바이더 만들기](../model-providers/custom_model_provider.md) (공유 태그 1개)
- [도구](../bidi/tools.md) (공유 태그 1개)
- [미들웨어](../agents/middleware.md) (공유 태그 1개)
- [도구 실행기](../tools/executors.md) (공유 태그 1개)
- [휴먼 인 더 루프](../agents/interventions/human-in-the-loop.md) (공유 태그 1개)
- [도구로서의 에이전트](../multi-agent/agents-as-tools.md) (공유 태그 1개)
- [에이전트 루프](../agents/agent-loop.md) (공유 태그 1개)
- [훅 이벤트](../agents/hooks-events.md) (공유 태그 1개)
