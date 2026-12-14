> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/custom-tools/

# 사용자 지정 도구 만들기

직접 작성한 함수를 에이전트가 호출할 수 있는 도구(tool)로 만들 수 있습니다. Strands는 도구를 정의하는 몇 가지 방법을 제공합니다.
Python은 도구를 정의하는 세 가지 방식을 지원합니다.

-   **[`@tool`](https://strandsagents.com/docs/api/python/strands.tools.decorator#tool) 데코레이터를 사용한 Python 함수**: 데코레이터를 추가하여 일반 함수를 도구로 만듭니다. 데코레이터는 함수의 독스트링과 타입 힌트를 사용해 도구 사양을 생성합니다.
    
-   **[`@tool`](https://strandsagents.com/docs/api/python/strands.tools.decorator#tool) 데코레이터를 사용한 클래스 기반 도구**: 클래스 안에 도구를 만들어 상태를 유지하고 객체 지향 패턴을 활용합니다.
    
-   **특정 형식을 따르는 Python 모듈**: 도구 사양과 이에 대응하는 함수를 담은 Python 모듈을 만들어 도구를 정의합니다. 이 방식은 도구 정의를 더 세밀하게 제어할 수 있고, 의존성이 없는 도구 구현에 유용합니다.

    
## 도구 생성 예제

### 기본 예제
다음은 함수를 도구로 데코레이트하는 간단한 예제입니다.

```python
from strands import tool

@tool
def weather_forecast(city: str, days: int = 3) -> str:
    """Get weather forecast for a city.

    Args:
        city: The name of the city
        days: Number of days for the forecast
    """
    return f"Weather forecast for {city} for the next {days} days..."
```

데코레이터는 함수의 독스트링에서 정보를 추출하여 도구 사양을 만듭니다. 첫 번째 문단이 도구의 설명이 되고, “Args” 섹션이 파라미터 설명을 제공합니다. 이것들이 함수의 타입 힌트와 결합되어 완전한 도구 사양이 만들어집니다.

### 도구 이름, 설명, 스키마 재정의
데코레이터에 값을 전달하여 도구 이름, 설명, 입력 스키마를 재정의할 수 있습니다.

```python
@tool(name="get_weather", description="Retrieves weather forecast for a specified location")
def weather_forecast(city: str, days: int = 3) -> str:
    """Implementation function for weather forecasting.

    Args:
        city: The name of the city
        days: Number of days for the forecast
    """
    return f"Weather forecast for {city} for the next {days} days..."
```

도구 이름은 `^[a-zA-Z0-9_-]+$`와 일치해야 하며 길이는 1~64자여야 합니다. 이 형식과 맞지 않는 이름은 모델로 전송되기 전에 어시스턴트 메시지에서 `INVALID_TOOL_NAME`으로 대체됩니다. 따라서 요청은 성공하지만 모델은 더 이상 원래 이름을 참조할 수 없습니다.

### 입력 스키마 재정의
자동으로 생성되는 스키마를 재정의하려면 사용자 지정 JSON 스키마를 제공합니다.

```python
AREA_SCHEMA = {
    "json": {
        "type": "object",
        "properties": {
            "shape": {
                "type": "string",
                "enum": ["circle", "rectangle"],
                "description": "The shape type"
            },
            "radius": {"type": "number", "description": "Radius for circle"},
            "width": {"type": "number", "description": "Width for rectangle"},
            "height": {"type": "number", "description": "Height for rectangle"}
        },
        "required": ["shape"]
    }
}

@tool(inputSchema=AREA_SCHEMA)
def calculate_area(shape: str, radius: float = None, width: float = None, height: float = None) -> float:
    """Calculate area of a shape."""
    if shape == "circle":
        return 3.14159 * radius ** 2
    elif shape == "rectangle":
        return width * height
    return 0.0
```
## 도구 사용 및 커스터마이징

### 함수 기반 도구 로딩

함수 기반 도구를 사용하려면 에이전트에 전달합니다.
```python
agent = Agent(
    tools=[weather_forecast]
)
```
### 사용자 지정 반환 타입
기본적으로 함수의 반환값은 텍스트 응답으로 포맷됩니다. 응답 형식을 제어하려면 도구 결과 구조를 가진 딕셔너리를 반환하십시오.

```python
@tool
def fetch_data(source_id: str) -> dict:
    """Fetch data from a specified source.

    Args:
        source_id: Identifier for the data source
    """
    try:
        data = some_other_function(source_id)
        return {
            "status": "success",
            "content": [ {
                "json": data,
            }]
        }
    except Exception as e:
        return {
            "status": "error",
             "content": [
                {"text": f"Error:{e}"}
            ]
        }
```

전체 구조는 [도구 결과 형식](tool-results.md)을 참고하십시오.

### 비동기 호출

함수 도구는 비동기로도 작성할 수 있습니다. Strands는 모든 비동기 도구를 동시에 호출합니다.
```python
import asyncio
from strands import Agent, tool

@tool
async def call_api() -> str:
    """Call API asynchronously."""

    await asyncio.sleep(5)  # simulated api call
    return "API result"

async def async_example():
    agent = Agent(tools=[call_api])
    await agent.invoke_async("Can you call my API?")

asyncio.run(async_example())
```

### ToolContext

도구는 [`ToolContext`](https://strandsagents.com/docs/api/python/strands.types.tools#ToolContext)를 통해 자신을 호출한 에이전트, 현재 도구 사용 데이터, 호출 상태(invocation state)와 상호작용할 수 있습니다.
데코레이터에 `context=True`를 설정하고 `tool_context` 파라미터를 포함합니다.

```python
from strands import tool, Agent, ToolContext

@tool(context=True)
def get_self_name(tool_context: ToolContext) -> str:
    return f"The agent name is {tool_context.agent.name}"

@tool(context=True)
def get_tool_use_id(tool_context: ToolContext) -> str:
    return f"Tool use is {tool_context.tool_use["toolUseId"]}"

@tool(context=True)
def get_invocation_state(tool_context: ToolContext) -> str:
    return f"Invocation state: {tool_context.invocation_state["custom_data"]}"

agent = Agent(tools=[get_self_name, get_tool_use_id, get_invocation_state], name="Best agent")

agent("What is your name?")
agent("What is the tool use id?")
agent("What is the invocation state?", invocation_state={"custom_data": "You're the best agent ;)"})
```

#### ToolContext 파라미터 이름 변경
`ToolContext`에 다른 파라미터 이름을 사용하려면 그 이름을 `context` 인자로 전달합니다.

```python
from strands import tool, Agent, ToolContext

@tool(context="run_info")
def get_self_name(run_info: ToolContext) -> str:
    return f"The agent name is {run_info.agent.name}"

agent = Agent(tools=[get_self_name], name="Best agent")

agent("What is your name?")
```
#### 도구에서 상태에 접근하기
`ToolContext`의 `invocation_state` 속성은 에이전트 호출을 통해 전달된 데이터에 접근하게 해 줍니다. 다음 용도로 사용하십시오.

1.  **요청 컨텍스트**: 모델 컨텍스트를 오염시키지 않고 세션 ID, 사용자 정보, 요청별 데이터에 접근합니다
2.  **멀티 에이전트 공유 상태**: [Graph](../multi-agent/graph.md) 및 [Swarm](../multi-agent/swarm.md) 패턴에서 모든 에이전트가 공유하는 상태에 접근합니다
3.  **훅 간 카운터**: 단일 호출 내에서 훅(hook)과 도구에 걸쳐 도구 호출 횟수, 모델 호출 횟수, 사용자 지정 지표를 추적합니다

```python
from strands import tool, Agent, ToolContext
import requests

@tool(context=True)
def api_call(query: str, tool_context: ToolContext) -> dict:
    """Make an API call with user context.

    Args:
        query: The search query to send to the API
        tool_context: Context containing user information
    """
    user_id = tool_context.invocation_state.get("user_id")

    response = requests.get(
        "https://api.example.com/search",
        headers={"X-User-ID": user_id},
        params={"q": query}
    )

    return response.json()

agent = Agent(tools=[api_call])
result = agent("Get my profile data", invocation_state={"user_id": "user123"})
```

**호출 상태와 다른 방식의 비교**

호출 상태는 도구 실행에 영향을 주는 다른 방식과 다음과 같이 다릅니다.

-   **도구 파라미터**: LLM이 사용자의 요청을 바탕으로 추론하여 제공해야 하는 데이터에 사용합니다. 예를 들어 검색 쿼리, 파일 경로, 계산 입력값, 또는 에이전트가 컨텍스트에서 판단해야 하는 모든 데이터가 있습니다.
    
-   **호출 상태**: 프롬프트에 나타나서는 안 되지만 도구 동작에 영향을 주는 컨텍스트와 설정에 사용합니다. 에이전트 호출마다 달라질 수 있는 파라미터에 가장 적합합니다. 예를 들어 개인화를 위한 사용자 ID, 세션 ID, 사용자 플래그가 있습니다.
    
-   **[클래스 기반 도구](#class-based-tools)**: 요청 간에 바뀌지 않으며 초기화가 필요한 설정에 사용합니다. 예를 들어 API 키, 데이터베이스 연결 문자열, 서비스 엔드포인트, 또는 설정이 필요한 공유 리소스가 있습니다.

    
    
    
    

### 도구 스트리밍
비동기 도구는 중간 결과를 yield하여 실시간 진행 상황을 제공할 수 있습니다. yield된 각 값은 [스트리밍 이벤트](../streaming.md)가 되며, 최종 값이 도구의 반환 결과가 됩니다.

```python
from datetime import datetime
import asyncio
from strands import tool

@tool
async def process_dataset(records: int) -> str:
    """Process records with progress updates."""
    start = datetime.now()

    for i in range(records):
        await asyncio.sleep(0.1)
        if i % 10 == 0:
            elapsed = datetime.now() - start
            yield f"Processed {i}/{records} records in {elapsed.total_seconds():.1f}s"

    yield f"Completed {records} records in {(datetime.now() - start).total_seconds():.1f}s"
```

스트림 이벤트에는 `tool_use`(호출 정보)와 `data`(yield된 값) 필드를 가진 `tool_stream_event` 딕셔너리가 들어 있습니다.

```python
async def tool_stream_example():
    agent = Agent(tools=[process_dataset])

    async for event in agent.stream_async("Process 50 records"):
        if tool_stream := event.get("tool_stream_event"):
            if update := tool_stream.get("data"):
                print(f"Progress: {update}")

asyncio.run(tool_stream_example())
```

## 클래스 기반 도구

클래스 기반 도구는 상태를 유지하고 객체 지향 패턴을 사용합니다. 도구들이 리소스를 공유해야 하거나, 호출 간에 컨텍스트를 유지해야 하거나, 객체 지향 설계를 따르거나, 에이전트에 전달하기 전에 도구를 커스터마이징하거나, 에이전트마다 다른 도구 설정을 만들어야 할 때 사용하십시오.

### 한 클래스에 여러 도구를 두는 예제

관련 기능을 묶기 위해 같은 클래스 안에 여러 도구를 정의합니다.
```python
from strands import Agent, tool

class DatabaseTools:
    def __init__(self, connection_string):
        self.connection = self._establish_connection(connection_string)

    def _establish_connection(self, connection_string):
        # Set up database connection
        return {"connected": True, "db": "example_db"}

    @tool
    def query_database(self, sql: str) -> dict:
        """Run a SQL query against the database.

        Args:
            sql: The SQL query to execute
        """
        # Uses the shared connection
        return {"results": f"Query results for: {sql}", "connection": self.connection}

    @tool
    def insert_record(self, table: str, data: dict) -> str:
        """Insert a new record into the database.

        Args:
            table: The table name
            data: The data to insert as a dictionary
        """
        # Also uses the shared connection
        return f"Inserted data into {table}: {data}"

# Usage
db_tools = DatabaseTools("example_connection_string")
agent = Agent(
    tools=[db_tools.query_database, db_tools.insert_record]
)
```

클래스 메서드에 [`@tool`](https://strandsagents.com/docs/api/python/strands.tools.decorator#tool) 데코레이터를 사용하면, 인스턴스화될 때 해당 메서드가 클래스 인스턴스에 바인딩됩니다. 따라서 도구 함수는 인스턴스의 속성에 접근할 수 있고 호출 간에 상태를 유지할 수 있습니다.

## 모듈 기반 도구

또 다른 방법은 도구를 특정 구조를 가진 Python 모듈로 정의하는 것입니다. 이렇게 하면 SDK에 직접 의존하지 않는 도구를 만들 수 있습니다.

Python 모듈 도구에는 두 가지 핵심 구성 요소가 필요합니다.

1.  도구의 이름, 설명, 입력 스키마를 정의하는 `TOOL_SPEC` 변수
2.  도구 사양에 지정된 것과 같은 이름을 가지며 도구의 기능을 구현하는 함수

동일한 날씨 예보 도구를 모듈로 구현하면 다음과 같습니다.

weather\_forecast.py

```python
from typing import Any

# 1. Tool Specification
TOOL_SPEC = {
    "name": "weather_forecast",
    "description": "Get weather forecast for a city.",
    "inputSchema": {
        "json": {
            "type": "object",
            "properties": {
                "city": {
                    "type": "string",
                    "description": "The name of the city"
                },
                "days": {
                    "type": "integer",
                    "description": "Number of days for the forecast",
                    "default": 3
                }
            },
            "required": ["city"]
        }
    }
}

# 2. Tool Function
def weather_forecast(tool, **kwargs: Any):
    # Extract tool parameters
    tool_use_id = tool["toolUseId"]
    tool_input = tool["input"]

    # Get parameter values
    city = tool_input.get("city", "")
    days = tool_input.get("days", 3)

    # Tool implementation
    result = f"Weather forecast for {city} for the next {days} days..."

    # Return structured response
    return {
        "toolUseId": tool_use_id,
        "status": "success",
        "content": [{"text": result}]
    }
```

### 모듈 도구 로딩

모듈 기반 도구를 사용하려면 모듈을 import하여 에이전트에 전달합니다.

```python
from strands import Agent
import weather_forecast

agent = Agent(
    tools=[weather_forecast]
)
```

경로를 전달하여 도구를 로드할 수도 있습니다.

```python
from strands import Agent

agent = Agent(
    tools=["./weather_forecast.py"]
)
```

### 비동기 호출

데코레이터로 만든 도구와 마찬가지로 모듈 도구도 비동기로 작성할 수 있습니다.

```python
TOOL_SPEC = {
    "name": "call_api",
    "description": "Call my API asynchronously.",
    "inputSchema": {
        "json": {
            "type": "object",
            "properties": {},
            "required": []
        }
    }
}

async def call_api(tool, **kwargs):
    await asyncio.sleep(5)  # simulated api call
    result = "API result"

    return {
        "toolUseId": tool["toolUseId"],
        "status": "success",
        "content": [{"text": result}],
    }
```
## 효과적인 도구 설명 작성하기

언어 모델은 도구를 언제 어떻게 사용할지 판단할 때 도구 설명에 크게 의존합니다. 잘 작성된 설명은 도구 사용의 정확도를 크게 높여 줍니다.

좋은 도구 설명은 다음을 갖추어야 합니다.

-   도구의 목적과 기능을 명확하게 설명한다
-   도구를 언제 사용해야 하는지 명시한다
-   받는 파라미터와 그 형식을 자세히 설명한다
-   기대하는 출력 형식을 설명한다
-   제한 사항이나 제약 조건을 기록한다

잘 설명된 도구의 예시입니다.
```python
@tool
def search_database(query: str, max_results: int = 10) -> list:
    """
    Search the product database for items matching the query string.

    Use this tool when you need to find detailed product information based on keywords,
    product names, or categories. The search is case-insensitive and supports fuzzy
    matching to handle typos and variations in search terms.

    This tool connects to the enterprise product catalog database and performs a semantic
    search across all product fields, providing comprehensive results with all available
    product metadata.

    Example response:
        [
            {
                "id": "P12345",
                "name": "Ultra Comfort Running Shoes",
                "description": "Lightweight running shoes with...",
                "price": 89.99,
                "category": ["Footwear", "Athletic", "Running"]
            },
            ...
        ]

    Notes:
        - This tool only searches the product catalog and does not provide
          inventory or availability information
        - Results are cached for 15 minutes to improve performance
        - The search index updates every 6 hours, so very recent products may not appear
        - For real-time inventory status, use a separate inventory check tool

    Args:
        query: The search string (product name, category, or keywords)
               Example: "red running shoes" or "smartphone charger"
        max_results: Maximum number of results to return (default: 10, range: 1-100)
                     Use lower values for faster response when exact matches are expected

    Returns:
        A list of matching product records, each containing:
        - id: Unique product identifier (string)
        - name: Product name (string)
        - description: Detailed product description (string)
        - price: Current price in USD (float)
        - category: Product category hierarchy (list)
    """

    # Implementation
    pass
```
## 관련 페이지

- [A2A Client](vended-tools/a2a-client.md) (공통 태그 1개)
- [도구 연결 및 호출](using-tools.md) (공통 태그 1개)
- [Bash / shell](vended-tools/shell.md) (공통 태그 1개)
- [커뮤니티 도구 패키지](community-tools-package.md) (공통 태그 1개)
- [Edit](vended-tools/edit.md) (공통 태그 1개)
- [File editor](vended-tools/file-editor.md) (공통 태그 1개)
- [Graph](vended-tools/graph.md) (공통 태그 1개)
- [Handoff to User](vended-tools/handoff-to-user.md) (공통 태그 1개)
- [HTTP 요청](vended-tools/http-request.md) (공통 태그 1개)
- [MCP Router](vended-tools/mcp-router.md) (공통 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/tools/decorator.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/tools/decorator.py)
- [harness-sdk/strands-py/src/strands/tools/tools.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/tools/tools.py)
- [harness-sdk/strands-py/src/strands/tools/loader.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/tools/loader.py)

