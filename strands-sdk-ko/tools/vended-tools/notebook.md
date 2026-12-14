> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/notebook/

# 노트북(Notebook)

에이전트가 여러 호출에 걸쳐 읽고 쓸 수 있는 스크래치패드(scratchpad)입니다. 가장 효과적인 사용법은 작업을 시작할 때 에이전트에게 노트북을 주고, 그 안에서 작업을 계획하도록 지시하는 것입니다. 에이전트는 작업을 단계로 나누고, 진행하면서 완료한 항목을 체크하며, 남은 일을 항상 명확하게 파악할 수 있습니다. 노트북 상태는 에이전트 상태의 일부이므로 [세션 관리](../../agents/session-management.md)와 함께 자동으로 유지됩니다.

*지원 환경: Node.js, 최신 브라우저(TypeScript), 모든 플랫폼(Python).*

**예제 - 작업 관리:**
```python
from strands import Agent
from strands.vended_tools import notebook

agent = Agent(tools=[notebook])
agent('Create a notebook called "tasks" with "# Daily Tasks" and add "- [ ] Review code" to it')
```
**예제 - 상태 유지:**
```python
from strands import Agent
from strands.vended_tools import notebook

agent = Agent(tools=[notebook])
agent('Create a notebook called "tasks" with "# Daily Tasks" and add "- [ ] Review code" to it')

# Read the notebook contents directly off agent state.
notebooks = agent.state.get("notebooks") or {}
print(notebooks.get("tasks"))
```
**예제 - 사용자 정의 설정:**
```python
from strands import Agent
from strands.vended_tools import make_notebook

notes = make_notebook(
    name="notes",
    max_notebook_size_bytes=64 * 1024,  # 64 KiB
)
agent = Agent(tools=[notes])
```
📖 [전체 API 레퍼런스](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/notebook/README.md)

## 관련 페이지

- [A2A 클라이언트](a2a-client.md) (공유 태그 1개)
- [도구 연결 및 호출](../using-tools.md) (공유 태그 1개)
- [Bash / 셸](shell.md) (공유 태그 1개)
- [커뮤니티 도구 패키지](../community-tools-package.md) (공유 태그 1개)
- [사용자 정의 도구 만들기](../custom-tools.md) (공유 태그 1개)
- [Edit](edit.md) (공유 태그 1개)
- [파일 편집기](file-editor.md) (공유 태그 1개)
- [Graph](graph.md) (공유 태그 1개)
- [사용자에게 넘기기(Handoff to User)](handoff-to-user.md) (공유 태그 1개)
- [HTTP 요청](http-request.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_tools/notebook/notebook.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/notebook/notebook.py)
