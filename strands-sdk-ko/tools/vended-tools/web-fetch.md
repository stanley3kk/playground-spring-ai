> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/vended-tools/web-fetch/

# Web Fetch

HTTP(S) URL을 가져와 그 내용을 반환합니다. 생성 시점에 `make_web_fetch` / `makeWebFetch`로 설정하는 두 가지 모드를 사용할 수 있습니다.

-   **`agentic`** (기본값): HTML을 마크다운으로 변환한 뒤 `prompt`에 답하는 분석가(analyst) 에이전트에 전달하므로, 페이지 전체가 메인 에이전트의 컨텍스트에 들어가지 않습니다. 용량이 클 수 있는 페이지에 대해 목적에 맞는 답변이 필요할 때 사용합니다.
-   **`markdown`**: 스크립트, 스타일, 노이즈를 제거하여 HTML을 깔끔한 마크다운으로 변환합니다. 에이전트가 추론을 위해 페이지 전체를 필요로 할 때 사용합니다.

`max_bytes` / `maxBytes` 파라미터는 HTTP 응답 크기의 상한을 정하며(기본값 5 MiB), `max_content_chars` / `maxContentChars`는 모델 또는 분석가에게 전달되는 추출 콘텐츠의 상한을 정합니다(기본값 50,000자). `mode='agentic'` / `mode: 'agentic'`인 경우 팩토리는 분석가용 `model`도 받을 수 있으며, 지정하지 않으면 `agent.aux_model`이 사용됩니다.

Python 도구는 모든 네트워킹을 `httpx.AsyncClient`에 위임합니다. 커스텀 타임아웃, 리디렉션, 프록시, 캐싱을 설정한 클라이언트를 제공하려면 `make_web_fetch` 팩토리를 사용하세요.

*지원 환경: Node.js (TypeScript), Python (모든 플랫폼).*

설치 필요
`web_fetch`에는 선택적 extra인 `web-fetch`가 필요합니다.

```bash
pip install 'strands-agents[web-fetch]'
```

보안 방침

Web fetch는 `http://` 및 `https://` URL만 허용하며 응답 본문을 기본적으로 5 MiB로 제한합니다. 이그레스(egress) 제어는 `shell`을 포함한 모든 도구에 일관되게 적용할 수 있도록, 에이전트를 감싸는 계층(샌드박스, microVM, 네트워크 정책)에서 담당해야 합니다.

**예제:**

```python
from strands import Agent
from strands.vended_tools import web_fetch

agent = Agent(tools=[web_fetch])
agent("What is the pricing for the enterprise plan at https://example.com/pricing")
```

페이지 전체를 마크다운으로 읽기:

```python
from strands import Agent
from strands.vended_tools import make_web_fetch

web_fetch = make_web_fetch(mode="markdown")
agent = Agent(tools=[web_fetch])
agent("Read https://example.com/docs and then explain the architecture")
```

전용 분석가 모델, 커스텀 전송(transport), 더 엄격한 응답 상한 사용:

```python
import httpx
from strands import Agent
from strands.models import BedrockModel
from strands.vended_tools import make_web_fetch

web_fetch = make_web_fetch(
    mode="agentic",
    client=httpx.AsyncClient(timeout=10.0),
    max_bytes=1 * 1024 * 1024,
    max_content_chars=25_000,
    model=BedrockModel(model_id="us.amazon.nova-micro-v1:0"),
)
agent = Agent(tools=[web_fetch])
```
📖 [전체 API 레퍼런스](https://github.com/strands-agents/harness-sdk/blob/main/strands-ts/src/vended-tools/web-fetch/README.md)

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

- [harness-sdk/strands-py/src/strands/vended_tools/web_fetch/web_fetch.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_tools/web_fetch/web_fetch.py)
