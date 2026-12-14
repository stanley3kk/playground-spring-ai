> 원문: https://strandsagents.com/docs/user-guide/sdk/sandbox/custom-sandbox/

# 커스텀 샌드박스

내장 구현 이상의 것이 필요하신가요? 실행 환경이 로컬 Docker 컨테이너나 SSH 호스트가 아닌 경우(마이크로VM, 클라우드 코드 실행 API, 관리형 런타임 등)에는 커스텀 샌드박스를 만드십시오. 에이전트 루프(agent loop), 모델, 제공 도구(vended tool)는 모두 그대로 유지되며, 백엔드에서 명령을 실행하고 파일에 접근하는 메서드만 구현하면 됩니다.

## PosixShellSandbox 확장하기

`PosixShellSandbox`는 구현 부담을 메서드 하나로 줄여 주는 기반 클래스입니다. `execute_streaming`(백엔드를 통해 셸 명령을 실행하고 출력을 스트리밍하는 메서드)만 구현하면 나머지는 모두 자동으로 제공됩니다.

-   인터프리터로 파이프되는 base64 인코딩 heredoc을 통한 코드 실행
-   셸 상의 base64 인코딩을 통한 파일 읽기/쓰기
-   `ls`를 통한 디렉터리 목록 조회

`DockerSandbox`와 `SshSandbox` 모두 `PosixShellSandbox`를 확장합니다.
```python
import asyncio
from collections.abc import AsyncGenerator
from typing import Any

from strands.sandbox import PosixShellSandbox
from strands.sandbox.types import ExecutionResult, StreamChunk

class FirecrackerSandbox(PosixShellSandbox):
    """Run commands in a Firecracker microVM addressed by id."""

    def __init__(self, vm_id: str) -> None:
        self.vm_id = vm_id

    async def execute_streaming(
        self,
        command: str,
        *,
        timeout: float | None = None,
        cwd: str | None = None,
        env: dict[str, str] | None = None,
        **kwargs: Any,
    ) -> AsyncGenerator[StreamChunk | ExecutionResult, None]:
        proc = await asyncio.create_subprocess_exec(
            "fc-exec", self.vm_id, "sh", "-c", command,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE,
        )
        stdout, stderr = await proc.communicate()
        if stdout:
            yield StreamChunk(data=stdout.decode(), stream_type="stdout")
        if stderr:
            yield StreamChunk(data=stderr.decode(), stream_type="stderr")
        yield ExecutionResult(
            exit_code=proc.returncode or 0,
            stdout=stdout.decode(),
            stderr=stderr.decode(),
        )
```
## 커스텀 샌드박스에서 도구 제공하기

내장 샌드박스가 제공하는 것과 동일한 `sandbox_shell` 및 `sandbox_file_editor` 도구를 커스텀 샌드박스에서도 제공하려면, `getTools()` / `get_tools()`를 오버라이드하여 해당 샌드박스에 바인딩된 도구를 반환하십시오.
```python
from strands.types.tools import AgentTool
from strands.vended_tools import make_file_editor, make_shell

# Inside your custom sandbox class:
def get_tools(self) -> list[AgentTool]:
    return [
        make_file_editor(sandbox=self, name="sandbox_file_editor"),
        make_shell(sandbox=self, name="sandbox_shell"),
    ]
```
## 기본 인터페이스 직접 확장하기

네이티브 API에 접근할 수 있는(셸이 없는) 환경에서는 `Sandbox`를 직접 확장하고 여섯 개의 추상 메서드를 모두 구현하십시오. 여섯 개는 `execute_streaming`, `execute_code_streaming`, `read_file`, `write_file`, `remove_file`, `list_files`입니다.

백엔드에서 `sh -c`를 실행할 수 있다면 셸 기반 클래스를 사용하는 것이 좋습니다. 모든 작업을 셸 명령으로 만드는 것이 백엔드의 네이티브 API를 호출하는 것보다 맞지 않는 경우에만 원시 인터페이스를 사용하십시오.

## 보안

커스텀 샌드박스는 그 뒤의 환경이 격리되어 있을 때에만 경계가 됩니다. 인터페이스는 작업을 라우팅할 뿐 작업을 가두지는 않습니다. 에이전트가 `execute_streaming` 구현(사용자 환경에서 명령을 실행하는 메서드)을 통해 접근할 수 있는 것이라면 무엇이든 에이전트가 접근할 수 있습니다.

호스트 파일 시스템이 마운트된 상태로 root 권한으로 실행되는 컨테이너는, 잠금 처리된 컨테이너와 동일한 `Sandbox` 인터페이스를 사용하더라도 경계가 아닙니다. 보안은 인터페이스 자체가 아니라 사용자가 프로비저닝한 환경에서 비롯됩니다. 환경의 범위를 작업에 필요한 최소 권한으로 제한하고, 그 구성을 실질적인 통제 수단으로 취급하십시오.

## 다음 단계

-   [샌드박스 개요](../sandbox.md): 샌드박스란 무엇인지, 샌드박스가 제공하는 도구, 플러그인 호환성
-   [사용 가능한 샌드박스](available-sandboxes.md): 내장 Docker 및 SSH 백엔드
-   [제공 도구(Vended Tools)](../tools/vended-tools.md): `sandbox_shell` 및 `sandbox_file_editor` 도구 팩토리

## 관련 페이지

- [사용 가능한 샌드박스](available-sandboxes.md) (공유 태그 2개)
- [샌드박스](../sandbox.md) (공유 태그 2개)
- [커스텀 모델 프로바이더 만들기](../model-providers/custom_model_provider.md) (공유 태그 1개)
- [도구](../bidi/tools.md) (공유 태그 1개)
- [미들웨어](../agents/middleware.md) (공유 태그 1개)
- [도구 실행기](../tools/executors.md) (공유 태그 1개)
- [휴먼 인 더 루프(Human in the loop)](../agents/interventions/human-in-the-loop.md) (공유 태그 1개)
- [도구로서의 에이전트](../multi-agent/agents-as-tools.md) (공유 태그 1개)
- [에이전트 루프](../agents/agent-loop.md) (공유 태그 1개)
- [훅 이벤트](../agents/hooks-events.md) (공유 태그 1개)
