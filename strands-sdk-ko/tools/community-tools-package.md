> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/community-tools-package/

# 커뮤니티 도구 패키지

이전의 커뮤니티 도구 패키지는 이 문서의 예제에 필요하지 않습니다. 파일, 셸, HTTP, 노트북, sleep, stop, 웹 가져오기(web-fetch) 같은 일반적인 기능은 SDK와 함께 관리되는 [제공 도구(vended tools)](vended-tools.md)를 사용하세요.

제공 도구에 대응하는 기능이 없는 경우에는 지원되는 다음 확장 지점 중 하나를 사용하세요.

-   [사용자 정의 도구](custom-tools.md)를 작성합니다.
-   [MCP 서버](mcp-tools.md)를 연결합니다.
-   SDK 네이티브 [Graph](../multi-agent/graph.md), [Swarm](../multi-agent/swarm.md), [agents-as-tools](../multi-agent/agents-as-tools.md) API를 사용합니다.
-   원격 에이전트에는 [`A2AAgent`](../multi-agent/agent-to-agent.md)를 사용합니다.

이렇게 하면 예제가 Python과 TypeScript 간에 이식 가능하게 유지되고, 예제의 수명 주기가 설치한 SDK 버전에 묶입니다.

## 관련 페이지

- [A2A 클라이언트](vended-tools/a2a-client.md) (공유 태그 1개)
- [도구 연결 및 호출](using-tools.md) (공유 태그 1개)
- [Bash / 셸](vended-tools/shell.md) (공유 태그 1개)
- [사용자 정의 도구 만들기](custom-tools.md) (공유 태그 1개)
- [편집](vended-tools/edit.md) (공유 태그 1개)
- [파일 편집기](vended-tools/file-editor.md) (공유 태그 1개)
- [그래프](vended-tools/graph.md) (공유 태그 1개)
- [사용자에게 넘기기(Handoff to User)](vended-tools/handoff-to-user.md) (공유 태그 1개)
- [HTTP 요청](vended-tools/http-request.md) (공유 태그 1개)
- [MCP 라우터](vended-tools/mcp-router.md) (공유 태그 1개)
