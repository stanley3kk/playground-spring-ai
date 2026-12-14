> 원문: https://strandsagents.com/docs/user-guide/sdk/streaming/

# 스트리밍

최종 응답을 기다리는 대신 에이전트의 출력을 발생하는 즉시 스트리밍합니다. 텍스트 토큰, 도구 호출, 수명 주기 이벤트가 발생하는 대로 전달됩니다. 이는 반응성이 좋은 사용자 인터페이스와 실시간 모니터링의 기반이 됩니다.

Strands는 소비 방식과 관계없이 동일한 이벤트 집합을 내보내며, 애플리케이션에 맞는 소비 모델을 선택하면 됩니다. 비동기 이터레이터는 비동기 서버 프레임워크에, 콜백 핸들러는 동기 방식의 Python에 적합합니다.

## 에이전트 응답 스트리밍

[비동기 이터레이터](streaming/async-iterators.md)FastAPI, Express 같은 비동기 서버 프레임워크에서 비동기 이터레이터로 이벤트 스트림을 소비합니다.

[콜백 핸들러](streaming/callback-handlers.md)동기 방식의 Python에서 콜백 함수로 이벤트를 가로챕니다.

[스트림 이벤트 타입](streaming/events.md)스트림이 내보내는 모든 이벤트(수명 주기, 모델, 도구, 멀티 에이전트)에 대한 레퍼런스입니다.

## 실행 중인 스트림

스트리밍이 하는 가장 기본적인 일은 모델이 생성하는 대로 에이전트의 답변을 토큰 단위로 출력하는 것입니다. 스트림을 순회하면서 텍스트 청크를 전달합니다.
```python
import asyncio
from strands import Agent

agent = Agent(callback_handler=None)

async def main():
    async for event in agent.stream_async("Tell me about agents in one sentence."):
        if "data" in event:
            print(event["data"], end="", flush=True)

asyncio.run(main())
```
각 `data` 청크는 모델 출력의 한 조각입니다. 스트림이 전달하는 나머지 항목(도구 호출, 수명 주기 신호, 멀티 에이전트 조율)은 [이벤트 레퍼런스](streaming/events.md)에 정리되어 있습니다.

## 다음으로 볼 내용

스트리밍이 처음이라면 비동기 서버에서 스트림을 소비하는 [비동기 이터레이터](streaming/async-iterators.md)부터 시작하고, Python 애플리케이션이 동기 방식이라면 [콜백 핸들러](streaming/callback-handlers.md)를 보세요. 둘 다 같은 이벤트를 받으며, 반응할 수 있는 전체 목록은 [이벤트 레퍼런스](streaming/events.md)에 있습니다.

## 관련 페이지

- [스트리밍을 위한 비동기 이터레이터](streaming/async-iterators.md) (공유 태그 1개)
- [콜백 핸들러](streaming/callback-handlers.md) (공유 태그 1개)
- [스트림 이벤트 타입](streaming/events.md) (공유 태그 1개)
