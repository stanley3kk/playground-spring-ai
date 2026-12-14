> 원문: https://strandsagents.com/docs/user-guide/sdk/streaming/events/

# 스트리밍 이벤트

Strands 스트림을 소비하는 모든 방식([비동기 이터레이터](async-iterators.md)와, Python에서는 [콜백 핸들러](callback-handlers.md))은 동일한 이벤트 집합을 생성합니다. 이들은 실행 모델이 다를 뿐, 내보내는 내용은 다르지 않습니다. 이 페이지는 스트림이 생성하는 모든 이벤트 유형(라이프사이클 신호, 모델 출력, 도구(tool) 활동, 멀티 에이전트 조율)과, 이벤트를 네트워크로 전달할 때 직렬화하는 방법에 대한 레퍼런스입니다.

## 이벤트 유형

### 라이프사이클 이벤트
-   **`init_event_loop`**: 에이전트 호출 초기화 시작 시 True
-   **`start_event_loop`**: 이벤트 루프가 시작될 때 True
-   **`event_loop_throttled_delay`**: 재시도 가능한 실패(기본적으로 스로틀링만 해당, [재시도 전략](../agents/retry-strategies.md) 참고) 후 모델 호출을 재시도하기 전에 에이전트 루프(agent loop)가 대기한 시간(초)
-   **`message`**: 새 메시지가 생성될 때 존재
-   **`event`**: 모델 스트림의 원시 이벤트
-   **`force_stop`**: 이벤트 루프가 강제로 중지된 경우 True
    -   **`force_stop_reason`**: 강제 중지 사유
-   **`result`**: 최종 [`AgentResult`](https://strandsagents.com/docs/api/python/strands.agent.agent_result#AgentResult)

### 모델 스트림 이벤트
-   **`data`**: 모델 출력의 텍스트 청크
-   **`delta`**: 모델의 원시 델타 콘텐츠
-   **`reasoning`**: 추론(reasoning) 이벤트인 경우 True
    -   **`reasoningText`**: 추론 과정의 텍스트
    -   **`reasoning_signature`**: 추론 과정의 서명
    -   **`redactedContent`**: 모델에 의해 편집(redact)된 추론 콘텐츠
### 도구 이벤트
-   **`current_tool_use`**: 현재 사용 중인 도구에 대한 정보이며 다음을 포함합니다.
    -   **`toolUseId`**: 이 도구 사용의 고유 ID
    -   **`name`**: 도구 이름
    -   **`input`**: 도구 입력 파라미터(스트리밍이 진행되면서 누적됨)
-   **`tool_stream_event`**: [도구에서 스트리밍된 이벤트](../tools/custom-tools.md#tool-streaming)에 대한 정보이며 다음을 포함합니다.
    -   **`tool_use`**: 이벤트를 스트리밍한 도구의 [`ToolUse`](https://strandsagents.com/docs/api/python/strands.types.tools#ToolUse)
    -   **`data`**: 도구에서 스트리밍된 데이터
### 멀티 에이전트 이벤트
멀티 에이전트 시스템([Graph](../multi-agent/graph.md) 및 [Swarm](../multi-agent/swarm.md))은 추가 조율 이벤트를 내보냅니다.

-   **`multiagent_node_start`**: 노드가 실행을 시작할 때
    -   **`type`**: `"multiagent_node_start"`
    -   **`node_id`**: 노드의 고유 식별자
    -   **`node_type`**: 노드 유형(`"agent"`, `"swarm"`, `"graph"`)
-   **`multiagent_node_stream`**: 노드 컨텍스트와 함께 에이전트/멀티 에이전트에서 전달된 이벤트
    -   **`type`**: `"multiagent_node_stream"`
    -   **`node_id`**: 이벤트를 생성한 노드의 식별자
    -   **`event`**: 원본 에이전트 이벤트(중첩)
-   **`multiagent_node_stop`**: 노드가 실행을 완료할 때
    -   **`type`**: `"multiagent_node_stop"`
    -   **`node_id`**: 노드의 고유 식별자
    -   **`node_result`**: 실행 세부 정보, 메트릭, 상태를 포함한 완전한 NodeResult
-   **`multiagent_handoff`**: 에이전트 간에 제어가 넘어가거나(Swarm) 배치가 전환될 때(Graph)
    -   **`type`**: `"multiagent_handoff"`
    -   **`from_node_ids`**: 실행을 완료하는 노드 ID 목록
    -   **`to_node_ids`**: 실행을 시작하는 노드 ID 목록
    -   **`message`**: 선택적 핸드오프 메시지(주로 Swarm에서 사용)
-   **`multiagent_result`**: 최종 멀티 에이전트 결과
    -   **`type`**: `"multiagent_result"`
    -   **`result`**: 최종 GraphResult 또는 SwarmResult

사용 예제는 [Graph 스트리밍](../multi-agent/graph.md#streaming-events)과 [Swarm 스트리밍](../multi-agent/swarm.md#streaming-events)을 참고하십시오.

### 이벤트 직렬화
Python 스트리밍 이벤트는 일반 딕셔너리입니다. SDK에는 내장 직렬화 필터가 없으므로, 프로세스와 서버에서 어떤 이벤트와 필드를 전달할지 직접 제어합니다.

스트리밍 응답을 제공할 때(예: SSE 또는 WebSocket), 생성된 이벤트를 필터링하여 페이로드를 간결하게 유지할 수 있습니다.

```python
import json

def filter_event(event: dict) -> dict | None:
    """Filter streaming events to only forward relevant data over the wire."""
    # Forward text deltas for real-time display
    if "data" in event:
        return {"type": "text", "data": event["data"]}

    # Forward tool usage for progress indicators
    if "current_tool_use" in event and event["current_tool_use"].get("name"):
        return {"type": "tool", "name": event["current_tool_use"]["name"]}

    # Forward the final result
    if "result" in event:
        return {"type": "result", "stop_reason": str(event["result"].stop_reason)}

    # Skip everything else (lifecycle signals, raw deltas, reasoning, etc.)
    return None

async for event in agent.stream_async("Hello"):
    filtered = filter_event(event)
    if filtered:
        await response.write(f"data: {json.dumps(filtered)}\n\n")
```

이 방식을 사용하면 채팅 UI에는 텍스트 델타만 전달하거나 진행 상황 대시보드에는 도구 이벤트를 포함하는 등, 사용 사례에 맞게 스트리밍 출력을 조정할 수 있습니다.

## 다음 단계

-   [비동기 이터레이터](async-iterators.md)로 비동기 프레임워크에서 이 이벤트를 소비합니다.
-   [콜백 핸들러](callback-handlers.md)를 통해 동기식 Python에서 함수로 이벤트를 가로챕니다.
-   전체 메서드 문서는 Agent API 레퍼런스를 참고하십시오: [Python](https://strandsagents.com/docs/api/python/strands.agent.agent) | [TypeScript](https://strandsagents.com/docs/api/typescript/Agent/)

## 관련 페이지

- [스트리밍을 위한 비동기 이터레이터](async-iterators.md) (공유 태그 1개)
- [콜백 핸들러](callback-handlers.md) (공유 태그 1개)
- [응답 스트리밍](../streaming.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/event_loop/streaming.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/event_loop/streaming.py)

