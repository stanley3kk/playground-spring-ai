> 원문: https://strandsagents.com/docs/user-guide/sdk/tools/tool-results/

# 도구 결과

도구는 결과를 반환하고, 에이전트는 이 결과를 대화에 추가하여 모델에 다시 전달합니다. [사용자 정의 도구](custom-tools.md)가 일반 값을 반환하면 SDK가 이를 자동으로 이 구조로 감쌉니다. 도구가 타입이 지정된 콘텐츠, 여러 종류가 섞인 콘텐츠 블록, 또는 명시적인 오류 상태를 반환해야 할 때는 이 구조를 직접 구성하세요. 이 페이지에서는 해당 구조, 구조가 담을 수 있는 콘텐츠 타입, 그리고 SDK가 반환 값에 적용하는 변환 규칙을 설명합니다.

## 도구 결과 구조
[`ToolResult`](https://strandsagents.com/docs/api/python/strands.types.tools#ToolResult) 딕셔너리에는 세 개의 필드가 있습니다.

```python
{
    "toolUseId": str,       # ID of the tool use request. Matches the incoming request.
    "status": str,          # Either "success" or "error"
    "content": list[dict],  # Content items, each in one of the supported formats
}
```

데코레이터가 적용된 함수가 반환하는 값에서는 `toolUseId`가 선택 사항입니다. [`@tool`](https://strandsagents.com/docs/api/python/strands.tools.decorator#tool) 데코레이터가 원래 요청에서 값을 채워 줍니다.

## 콘텐츠 타입

`content` 필드는 콘텐츠 블록의 목록입니다. 각 블록은 한 가지 타입의 출력을 담습니다.

-   `text`: 텍스트 출력 문자열
-   `json`: JSON으로 직렬화할 수 있는 모든 데이터 구조

두 SDK 모두 `image`와 `document` 블록도 허용하며, TypeScript는 추가로 `video`도 허용합니다. 하나의 결과에 여러 블록 타입을 섞을 수 있습니다. 예를 들어 텍스트 요약과 JSON 페이로드를 함께 담을 수 있습니다.

## 응답 예시
성공 응답은 `"success"` 상태와 하나 이상의 콘텐츠 블록을 담습니다.

```python
{
    "toolUseId": "tool-123",
    "status": "success",
    "content": [
        {"text": "Operation completed successfully"},
        {"json": {"results": [1, 2, 3], "total": 3}}
    ]
}
```

오류 응답은 `"error"` 상태를 담고 무엇이 실패했는지 설명합니다.

```python
{
    "toolUseId": "tool-123",
    "status": "error",
    "content": [
        {"text": "Error: Unable to process request due to invalid parameters"}
    ]
}
```

## 반환 값이 도구 결과가 되는 방식
[`@tool`](https://strandsagents.com/docs/api/python/strands.tools.decorator#tool) 데코레이터는 함수의 반환 값을 [`ToolResult`](https://strandsagents.com/docs/api/python/strands.types.tools#ToolResult)로 변환합니다.

1.  문자열이나 그 밖의 단순한 값은 `{"text": str(result)}`로 감싸집니다.
2.  이미 [`ToolResult`](https://strandsagents.com/docs/api/python/strands.types.tools#ToolResult) 구조를 가진 딕셔너리는 그대로 사용됩니다.
3.  발생한 예외는 오류 응답으로 변환됩니다.

## 관련 페이지

- [A2A 클라이언트](vended-tools/a2a-client.md) (공유 태그 1개)
- [도구 연결 및 호출](using-tools.md) (공유 태그 1개)
- [Bash / 셸](vended-tools/shell.md) (공유 태그 1개)
- [커뮤니티 도구 패키지](community-tools-package.md) (공유 태그 1개)
- [사용자 정의 도구 만들기](custom-tools.md) (공유 태그 1개)
- [편집](vended-tools/edit.md) (공유 태그 1개)
- [파일 편집기](vended-tools/file-editor.md) (공유 태그 1개)
- [그래프](vended-tools/graph.md) (공유 태그 1개)
- [사용자에게 넘기기(Handoff to User)](vended-tools/handoff-to-user.md) (공유 태그 1개)
- [HTTP 요청](vended-tools/http-request.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/types/tools.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/types/tools.py)
- [harness-sdk/strands-py/src/strands/tools/decorator.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/tools/decorator.py)

