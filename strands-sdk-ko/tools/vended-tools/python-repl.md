> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/python-repl/

# Python REPL

모델이 생성한 Python 코드를 에이전트의 [샌드박스](../../sandbox.md)에서 실행합니다. 내부적으로 `sandbox.execute_code(code, "python3")`(TypeScript에서는 `sandbox.executeCode(code, 'python3')`)를 호출하며, `output`(stdout), `error`(트레이스백을 포함한 stderr), `exit_code`를 반환합니다. 각 호출은 새로운 인터프리터에서 실행되므로 변수, import, 정의는 호출 간에 유지되지 않습니다. 반면 샌드박스 파일 시스템에 기록한 파일은 유지되므로, 모델은 중간 결과를 디스크에 체크포인트로 저장하고 이후 호출에서 불러올 수 있습니다.

*지원 환경: Unix/Linux/macOS의 Node.js (TypeScript), Python.*

보안 경고

이 도구는 임의의 Python 코드를 실행합니다. [샌드박스](../../sandbox.md)가 없으면 코드가 프로세스의 전체 권한으로 실행됩니다. 신뢰할 수 있는 입력에만 사용하고, 프로덕션에서는 [샌드박스 환경](../../sandbox.md)에서 실행하는 것을 고려하세요.
```python
from strands import Agent
from strands.vended_tools import python_repl

agent = Agent(tools=[python_repl])
agent("Use python_repl to compute the first 10 Fibonacci numbers and print them.")
```
**샌드박스 바인딩 또는 커스텀 인터프리터:**
```python
from strands import Agent
from strands.sandbox.docker import DockerSandbox
from strands.vended_tools import make_python_repl

python_repl = make_python_repl(
    sandbox=DockerSandbox("my-container"),  # bind at creation instead of reading agent.sandbox
    language="python3.12",  # interpreter on the sandbox's PATH
)
agent = Agent(tools=[python_repl])
```
[전체 API 레퍼런스](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/python-repl/README.md)

## 관련 페이지

- [A2A Client](a2a-client.md) (공유 태그 1개)
- [도구 연결 및 호출](../using-tools.md) (공유 태그 1개)
- [Bash / shell](shell.md) (공유 태그 1개)
- [커뮤니티 도구 패키지](../community-tools-package.md) (공유 태그 1개)
- [커스텀 도구 만들기](../custom-tools.md) (공유 태그 1개)
- [Edit](edit.md) (공유 태그 1개)
- [File editor](file-editor.md) (공유 태그 1개)
- [Graph](graph.md) (공유 태그 1개)
- [Handoff to User](handoff-to-user.md) (공유 태그 1개)
- [HTTP request](http-request.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_tools/python_repl/python_repl.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/python_repl/python_repl.py)
