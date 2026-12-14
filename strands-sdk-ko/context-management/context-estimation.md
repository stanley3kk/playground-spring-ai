> 원문: https://strandsagents.com/docs/user-guide/sdk/context-management/context-estimation/

# 컨텍스트 추정

실험적 기능

Context Manager 전략(strategy) API는 실험적 기능이며 이후 버전에서 변경될 수 있습니다.

SDK는 모델의 컨텍스트 윈도우 중 얼마나 사용 중인지 추정하여, 오버플로가 발생하기 전에 압축을 트리거할 수 있게 합니다. 컨텍스트 윈도우 한도, 토큰 카운팅, 사용률 추정의 세 가지 요소가 함께 동작합니다.

## 컨텍스트 윈도우 한도

임계값 검사에는 모델의 컨텍스트 윈도우 크기가 필요합니다. SDK는 알려진 모델에 대해 공유 모델 정보(shared model info)에서 `context_window_limit`을 자동으로 채웁니다.
[공유 모델 정보](https://github.com/strands-agents/harness-sdk/blob/main/shared/model-info.json)에 없는 모델은 직접 재정의하십시오.

```python
model = BedrockModel(
    model_id="my-custom-model",
    context_window_limit=128_000,
)
```

기본 폴백으로 인한 부정확한 압축

`context_window_limit`을 설정하지 않았고 모델 ID도 공유 모델 정보에 없으면, SDK는 기본값인 200,000 토큰으로 폴백합니다. 실제 컨텍스트 윈도우가 이 값과 크게 다르면 압축 임계값이 올바르게 동작하지 않습니다.

## 토큰 추정

에이전트는 다음 전략으로 입력 토큰을 추정합니다.

1.  **알려진 기준값(baseline)**: 마지막 어시스턴트 메시지의 사용량 메타데이터에서 `input_tokens + output_tokens`를 읽습니다
2.  **증분 추정(delta estimation)**: 해당 기준값 이후에 추가된 새 메시지의 토큰 수를 모델의 `count_tokens()` 메서드로 추정합니다
3.  **콜드 스타트 폴백**: 이전 사용량 메타데이터가 없는 경우(첫 호출 또는 세션(session) 복원 직후) `count_tokens()`로 모든 메시지를 추정합니다

`count_tokens()` 메서드는 기본적으로 문자 수 기반 휴리스틱을 사용합니다(텍스트는 문자 수 / 4, JSON은 문자 수 / 2). 일부 모델 프로바이더(model provider)는 정확한 값을 얻을 수 있도록 네이티브 토큰 카운팅 API를 지원합니다. 두 SDK 모두의 예시는 [Amazon Bedrock 토큰 카운팅](../model-providers/amazon-bedrock.md#token-counting)을 참고하십시오.

## 사용률 추정

Model 기본 클래스는 주어진 입력 토큰 수가 컨텍스트 윈도우에서 차지하는 비율을 계산하는 `estimate_utilization(input_tokens)` 메서드를 제공합니다.
```python
ratio = model.estimate_utilization(
    input_tokens=projected_tokens,
)
# ratio is 0-1+ (above 1.0 means overflow)
```
이 메서드는 `input_tokens`를 모델의 `context_window_limit`으로 나눕니다. 값이 설정되지 않은 경우 경고와 함께 기본값 200,000을 사용합니다. 반환값이 1.0을 넘으면 오버플로를 의미합니다.

내장 [컨텍스트 관리 모드](built-in-modes.md)와 [대화 관리자(conversation manager)](../agents/conversation-management.md)는 모두 압축 여부를 판단할 때 이 메서드를 내부적으로 사용합니다. 사용자 지정 로직을 만들 때도 직접 호출할 수 있습니다.

## 관련 페이지

- [내장 모드](built-in-modes.md) (공통 태그 2개)
- [컨텍스트 관리](../context-management.md) (공통 태그 2개)
- [사용자 지정 전략](custom-strategies.md) (공통 태그 2개)
- [전략 프리셋](presets.md) (공통 태그 2개)
- [Context Offloader](../plugins/context-offloader.md) (공통 태그 2개)
- [대화 관리](../agents/conversation-management.md) (공통 태그 2개)
- [Context Injector](../plugins/context-injector.md) (공통 태그 1개)
- [Coherence evaluator](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/coherence_evaluator/) (공통 태그 1개)
- [Conciseness evaluator](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/conciseness_evaluator/) (공통 태그 1개)
- [Goal success rate evaluator](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/goal_success_rate_evaluator/) (공통 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/model.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/model.py)

