> 원문: https://strandsagents.com/docs/user-guide/sdk/observability-evaluation/logs/

# 로그 (Logs)

SDK가 내부적으로 무엇을 하는지 확인하려면 로깅을 켜십시오. Strands는 애플리케이션의 기존 로깅 설정에 연결되는 로깅 인프라를 제공합니다.
Strands Harness SDK는 Python 표준 [`logging`](https://docs.python.org/3/library/logging.html) 모듈을 사용합니다. SDK는 단순한 로깅 방식을 구현합니다.

1.  **모듈 수준 로거**: 각 모듈은 계층적 로깅에 대한 Python 모범 사례에 따라 `logging.getLogger(__name__)`으로 자체 로거를 생성합니다.
    
2.  **루트 로거**: 모든 로거는 “strands” 루트 로거의 자식이므로, SDK 전체의 로깅을 쉽게 설정할 수 있습니다.
    
3.  **기본 동작**: 기본적으로 SDK는 핸들러나 로그 레벨을 설정하지 않으므로, 애플리케이션의 로깅 설정과 통합할 수 있습니다.

    
    
## 로깅 설정
Strands Agents SDK의 로깅을 활성화하려면 “strands” 로거를 설정하면 됩니다.

```python
import logging

# Configure the root strands logger
logging.getLogger("strands").setLevel(logging.DEBUG)

# Add a handler to see the logs
logging.basicConfig(
    format="%(levelname)s | %(name)s | %(message)s",
    handlers=[logging.StreamHandler()]
)
```

### 로그 레벨

Strands Agents SDK는 표준 로그 레벨을 사용합니다.

-   **DEBUG**: 문제 해결을 위한 상세한 동작 정보입니다. 도구(tool) 등록, 검색, 설정, 실행 흐름에서 폭넓게 사용됩니다.
    
-   **INFO**: 일반적인 정보 메시지입니다. 현재는 사용되지 않습니다.
    
-   **WARNING**: 동작을 막지는 않지만 잠재적인 문제를 나타냅니다. 예를 들어 검증 실패, 사양 오류, 호환성 경고가 있습니다.
    
-   **ERROR**: 특정 작업이 성공적으로 완료되지 못하게 하는 중대한 문제입니다. 예를 들어 실행 실패와 핸들러 오류가 있습니다.
    
-   **CRITICAL**: 치명적인 장애를 위해 예약되어 있습니다.
    

Python SDK에서는 *SDK를 어떻게 사용하고 있는지*에 대한 알림(`context_window_limit` 미설정, 알 수 없는 캐시 전략, 실행 한도 없이 생성한 그래프 등)을 로거 대신 Python의 [`warnings`](https://docs.python.org/3/library/warnings.html) 모듈로 내보냅니다. 표준 라이브러리가 반복을 중복 제거하므로 각 경고는 매 호출마다가 아니라 한 번만 표시됩니다. TypeScript SDK는 이러한 내용을 로거로 보고합니다.

다른 경고와 마찬가지로 `-W` 또는 `PYTHONWARNINGS`로 제어할 수 있습니다.

```bash
# Promote all UserWarnings, including SDK usage warnings, to errors (useful in CI)
python -W error::UserWarning my_agent.py
```

## 주요 로깅 영역
Strands Agents SDK는 여러 주요 영역에서 정보를 기록합니다. 다음 예제는 notebook 도구를 가진 에이전트에서 볼 수 있는 로그를 보여 줍니다.

```python
from strands import Agent
from strands.vended_tools import notebook

# Create an agent with the notebook tool
agent = Agent(tools=[notebook])
result = agent('Create a notebook named "ideas" and add three project ideas.')
```

로깅을 활성화하면, 에이전트가 요청을 처리하고, notebook 도구를 호출하고, 응답을 생성하는 동안 여러 SDK 구성 요소의 로그를 볼 수 있습니다.

**도구 레지스트리와 실행**

도구 검색, 등록, 실행과 관련된 로그입니다.

```plaintext
# Tool registration
DEBUG | strands.tools.registry | tool_name=<notebook> | registering tool
DEBUG | strands.tools.registry | tool_name=<notebook>, tool_type=<function>, is_dynamic=<False> | registering tool
DEBUG | strands.tools.registry | tool_name=<notebook> | loaded tool config
DEBUG | strands.tools.registry | tool_count=<1> | tools configured

# Tool discovery
DEBUG | strands.tools.registry | tools_dir=</path/to/tools> | found tools directory
DEBUG | strands.tools.registry | tools_dir=</path/to/tools> | scanning
DEBUG | strands.tools.registry | tool_modules=<['notebook', 'weather']> | discovered

# Tool validation
WARNING | strands.tools.registry | tool_name=<invalid_tool> | spec validation failed | Missing required fields in tool spec: description
DEBUG | strands.tools.registry | tool_name=<notebook> | loaded dynamic tool config

# Tool execution
DEBUG | strands.event_loop.event_loop | tool_use=<calculator_tool_use_id> | streaming

# Tool hot reloading
DEBUG | strands.tools.registry | tool_name=<notebook> | searching directories for tool
DEBUG | strands.tools.registry | tool_name=<notebook> | reloading tool
DEBUG | strands.tools.registry | tool_name=<notebook> | successfully reloaded tool
```

**이벤트 루프**

이벤트 루프 처리와 관련된 로그입니다.

```plaintext
ERROR | strands.event_loop.error_handler | an exception occurred in event_loop_cycle | ContextWindowOverflowException
DEBUG | strands.event_loop.error_handler | message_index=<5> | found message with tool results at index
```

**모델 상호작용**

파운데이션 모델과의 상호작용과 관련된 로그입니다.

```plaintext
DEBUG | strands.models.bedrock | config=<{'model_id': 'global.anthropic.claude-sonnet-5'}> | initializing
WARNING | strands.models.bedrock | bedrock threw context window overflow error
DEBUG | strands.models.bedrock | Found blocked output guardrail. Redacting output.
```

## 고급 설정
**특정 모듈 필터링**

SDK 내 특정 모듈의 로깅을 개별적으로 설정할 수 있습니다.

```python
import logging

# Enable DEBUG logs for the tool registry only
logging.getLogger("strands.tools.registry").setLevel(logging.DEBUG)

# Set WARNING level for model interactions
logging.getLogger("strands.models").setLevel(logging.WARNING)
```

**사용자 지정 핸들러**

사용자 지정 핸들러를 추가하여 로그를 다양한 방식으로 처리할 수 있습니다.

```python
import logging
import json

class JsonFormatter(logging.Formatter):
    def format(self, record):
        log_data = {
            "timestamp": self.formatTime(record),
            "level": record.levelname,
            "name": record.name,
            "message": record.getMessage()
        }
        return json.dumps(log_data)

# Create a file handler with JSON formatting
file_handler = logging.FileHandler("strands_agents_sdk.log")
file_handler.setFormatter(JsonFormatter())

# Add the handler to the strands logger
logging.getLogger("strands").addHandler(file_handler)
```

## 모범 사례
1.  **일찍 설정**: 에이전트를 초기화하기 전에 로깅 설정을 완료하십시오
2.  **적절한 레벨**: 정상 동작에는 INFO를, 문제 해결에는 DEBUG를 사용하십시오
3.  **구조화된 로그 형식**: 파싱이 쉽도록 예제에 나온 구조화된 로그 형식을 사용하십시오
4.  **성능**: 프로덕션 환경에서는 로깅 오버헤드에 유의하십시오
5.  **통합**: Strands Agents SDK의 로깅을 애플리케이션의 로깅 시스템과 통합하십시오
## 관련 페이지

- [PII 마스킹](../safety-security/pii-redaction.md) (공통 태그 2개)
- [원격 트레이스 평가](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/trace_providers/) (공통 태그 1개)
- [메트릭](metrics.md) (공통 태그 1개)
- [관측 가능성](observability.md) (공통 태그 1개)
- [에이전트 관찰하기](https://strandsagents.com/docs/user-guide/sdk/observability-evaluation/observability-evaluation/) (공통 태그 1개)
- [Task 데코레이터](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/eval_task/) (공통 태그 1개)
- [트레이스](traces.md) (공통 태그 1개)
- [양방향 스트리밍 관측 가능성](../bidi/observability.md) (공통 태그 1개)
- [프로덕션에서 에이전트 운영하기](../deploy/operating-agents-in-production.md) (공통 태그 1개)
- [근본 원인 분석](https://strandsagents.com/docs/user-guide/evals-sdk/detectors/root_cause_analysis/) (공통 태그 1개)
