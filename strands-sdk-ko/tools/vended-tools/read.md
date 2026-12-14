> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/read/

# Read

에이전트의 샌드박스(sandbox)를 통해 파일을 읽습니다. 텍스트 파일은 모델이 `path:line` 형태로 인용할 수 있도록 `cat -n` 스타일의 줄 번호가 붙은 줄로 반환되며, `offset`과 `limit`로 큰 파일을 페이지 단위로 읽을 수 있습니다. 이미지(png/jpg/jpeg/gif/webp)와 바이너리 문서(pdf/doc/docx/xls/xlsx)는 모델이 미디어를 지원하는 경우 미디어 콘텐츠 블록으로 반환됩니다. 지원하지 않는 경우 `make_read(media=False)` / `makeRead({ media: false })`가 파일을 설명하는 짧은 텍스트 플레이스홀더를 반환합니다.

*지원 환경: Python, TypeScript (Node.js).*

보안 경고

이 도구는 프로세스의 전체 권한으로 임의의 절대 경로에 있는 파일을 읽습니다. 신뢰할 수 있는 입력에만 사용하고, 프로덕션에서는 [샌드박스 환경](../../sandbox.md)에서 실행하는 것을 고려하세요.

**예제:**
```python
from strands import Agent
from strands.vended_tools import read

agent = Agent(tools=[read])
agent("Read /etc/hosts and summarize what it maps.")
```
[전체 API 레퍼런스](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/read/README.md)

## 관련 페이지

- [A2A 클라이언트](a2a-client.md) (공유 태그 1개)
- [도구 연결 및 호출](../using-tools.md) (공유 태그 1개)
- [Bash / 셸](shell.md) (공유 태그 1개)
- [커뮤니티 도구 패키지](../community-tools-package.md) (공유 태그 1개)
- [커스텀 도구 만들기](../custom-tools.md) (공유 태그 1개)
- [Edit](edit.md) (공유 태그 1개)
- [파일 편집기](file-editor.md) (공유 태그 1개)
- [Graph](graph.md) (공유 태그 1개)
- [사용자에게 넘기기(Handoff to User)](handoff-to-user.md) (공유 태그 1개)
- [HTTP 요청](http-request.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_tools/read/read.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/read/read.py)
