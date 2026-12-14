> 원문: https://strandsagents.com/docs/user-guide/sdk/multi-agent/a2a-server-configuration/

# A2A 서버 구성

A2A 서버가 실행 중이라면([Agent-to-Agent (A2A) 프로토콜](agent-to-agent.md#creating-an-a2a-server) 참고), 이 페이지는 서버를 튜닝하기 위한 레퍼런스입니다. 모든 생성자 옵션, 연결할 수 있는 커스텀 태스크 스토어(task store)와 요청 핸들러(request handler) 컴포넌트, 로드 밸런서 뒤에 배포할 때 사용하는 경로 기반 마운트(path-based mounting)를 다룹니다.

## 서버 구성 옵션
`A2AServer` 생성자는 다음과 같은 구성 옵션을 받습니다.

-   `agent_factory`: `context_id`를 받아 컨텍스트마다 새 에이전트를 반환하는 callable (권장)
-   `agent`: 컨텍스트 간에 재사용되는 단일 Strands 에이전트 (더 이상 사용되지 않음, `agent_factory` 사용 권장)
-   `max_contexts`: 동시에 유지할 컨텍스트별 에이전트의 최대 개수 (기본값: 1000, 최소 1)
-   `host`: 바인딩할 호스트 이름 또는 IP 주소 (기본값: "127.0.0.1")
-   `port`: 바인딩할 포트 (기본값: 9000)
-   `version`: 에이전트의 버전 (기본값: "0.0.1")
-   `skills`: 에이전트 스킬의 커스텀 목록 (기본값: 도구에서 자동 생성)
-   `http_url`: 이 에이전트에 접근할 수 있는 공개 HTTP URL (선택 사항, 경로 기반 마운트를 활성화)
-   `serve_at_root`: http\_url의 경로와 관계없이 서버가 루트 경로에서 서비스하도록 강제 (기본값: False)
-   `task_store`: 커스텀 태스크 저장소 구현 (기본값은 InMemoryTaskStore)
-   `queue_manager`: 커스텀 메시지 큐 관리 (선택 사항)
-   `push_config_store`: 커스텀 푸시 알림 구성 저장소 (선택 사항)
-   `push_sender`: 커스텀 푸시 알림 전송기 구현 (선택 사항)
-   `enable_a2a_compliant_streaming`: `True`이면 응답을 A2A 아티팩트 업데이트로 스트리밍합니다 (기본값: `False`). 기본값은 레거시 상태 업데이트 스트리밍을 사용하며 경고를 출력합니다. A2A 사양을 준수하려면 `True`로 설정하세요. 다음 메이저 버전에서 기본값이 됩니다.

`agent_factory`와 `agent` 중 정확히 하나만 지정해야 하며, `agent_factory`를 권장합니다.

## 고급 서버 커스터마이징
`A2AServer`는 내부의 FastAPI 또는 Starlette 애플리케이션 객체에 접근할 수 있게 해 주므로, 서버 동작을 더 세밀하게 커스터마이즈할 수 있습니다.

```python
from contextlib import asynccontextmanager
from strands import Agent
from strands.multiagent.a2a import A2AServer
import uvicorn

# Create your agent factory and A2A server
def create_agent(context_id: str) -> Agent:
    return Agent(name="My Agent", description="A customizable agent", callback_handler=None)

a2a_server = A2AServer(agent_factory=create_agent)

@asynccontextmanager
async def lifespan(app: FastAPI):
    """Manage application lifespan with proper error handling."""
    # Startup tasks
    yield  # Application runs here
    # Shutdown tasks

# Access the underlying FastAPI app
# Allows passing keyword arguments to FastAPI constructor for further customization
fastapi_app = a2a_server.to_fastapi_app(app_kwargs={"lifespan": lifespan})
# Add custom middleware, routes, or configuration
fastapi_app.add_middleware(...)

# Or access the Starlette app
# Allows passing keyword arguments to FastAPI constructor for further customization
starlette_app = a2a_server.to_starlette_app(app_kwargs={"lifespan": lifespan})
# Customize as needed

# You can then serve the customized app directly
uvicorn.run(fastapi_app, host="127.0.0.1", port=9000)
```

### 구성 가능한 요청 핸들러 컴포넌트
`A2AServer`는 고급 커스터마이징을 위해 구성 가능한 요청 핸들러 컴포넌트를 지원합니다.

```python
from strands import Agent
from strands.multiagent.a2a import A2AServer
from a2a.server.tasks import TaskStore, PushNotificationConfigStore, PushNotificationSender
from a2a.server.events import QueueManager

# Custom task storage implementation
class CustomTaskStore(TaskStore):
    # Implementation details...
    pass

# Custom queue manager
class CustomQueueManager(QueueManager):
    # Implementation details...
    pass

# Create an agent factory with custom components
def create_agent(context_id: str) -> Agent:
    return Agent(name="My Agent", description="A customizable agent", callback_handler=None)

a2a_server = A2AServer(
    agent_factory=create_agent,
    task_store=CustomTaskStore(),
    queue_manager=CustomQueueManager(),
    push_config_store=MyPushConfigStore(),
    push_sender=MyPushSender()
)
```

**인터페이스 요구 사항:**

커스텀 구현은 다음 인터페이스를 따라야 합니다.

-   `task_store`: `a2a.server.tasks`의 `TaskStore` 인터페이스를 구현해야 합니다
-   `queue_manager`: `a2a.server.events`의 `QueueManager` 인터페이스를 구현해야 합니다
-   `push_config_store`: `a2a.server.tasks`의 `PushNotificationConfigStore` 인터페이스를 구현해야 합니다
-   `push_sender`: `a2a.server.tasks`의 `PushNotificationSender` 인터페이스를 구현해야 합니다

### 컨테이너 배포를 위한 경로 기반 마운트
`A2AServer`는 로드 밸런서나 리버스 프록시를 사용하는 배포 시나리오를 위해 자동 경로 기반 마운트를 지원합니다. 이를 통해 서로 다른 경로 접두사를 가진 로드 밸런서 뒤에 에이전트를 배포할 수 있습니다.

```python
from strands import Agent
from strands.multiagent.a2a import A2AServer

# Create an agent factory
def create_agent(context_id: str) -> Agent:
    return Agent(
        name="Calculator Agent",
        description="A calculator agent",
        callback_handler=None
    )

# Deploy with path-based mounting
# The agent will be accessible at http://my-alb.amazonaws.com/calculator/
a2a_server = A2AServer(
    agent_factory=create_agent,
    http_url="http://my-alb.amazonaws.com/calculator"
)

# For load balancers that strip path prefixes, use serve_at_root=True
a2a_server_with_root = A2AServer(
    agent_factory=create_agent,
    http_url="http://my-alb.amazonaws.com/calculator",
    serve_at_root=True  # Serves at root even though URL has /calculator path
)
```

## 관련 페이지

- [에이전트 워크플로: Strands Agents SDK로 멀티 에이전트 시스템 구축하기](workflow.md) (공유 태그 1개)
- [Agent-to-Agent (A2A) 프로토콜](agent-to-agent.md) (공유 태그 1개)
- [여러 에이전트 조율하기](multi-agent-patterns.md) (공유 태그 1개)
- [그래프 컴포넌트](graph-components.md) (공유 태그 1개)
- [그래프 멀티 에이전트 패턴](graph.md) (공유 태그 1개)
- [스웜 멀티 에이전트 패턴](swarm.md) (공유 태그 1개)
- [도구로서의 에이전트](agents-as-tools.md) (공유 태그 1개)
- [멀티 에이전트 시스템의 인터럽트](../interrupts-multi-agent.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/multiagent/a2a/server.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/multiagent/a2a/server.py)
- [harness-sdk/strands-py/src/strands/multiagent/a2a/executor.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/multiagent/a2a/executor.py)

