> 원문: https://strandsagents.com/docs/user-guide/sdk/context-management/built-in-modes/

# 내장 컨텍스트 관리 모드

실험적(Experimental)

Context Manager 전략 API는 실험적이며 향후 버전에서 변경될 수 있습니다.

SDK는 별도 설정 없이 바로 동작하는 두 가지 내장 컨텍스트 관리 모드를 제공합니다. 두 모드 모두 내부적으로 튜닝된 `Offload` 전략을 갖춘 `ContextManager`를 생성하므로, 전략, 임계값, 스토리지를 직접 조립할 필요가 없습니다.

전략 파이프라인을 완전히 제어하려면 [커스텀 전략](custom-strategies.md)을 참고하세요. 이름이 붙은 단축 구성은 [전략 프리셋](presets.md)을 참고하세요.

## 자동 컨텍스트 관리

`context_manager="auto"`를 전달하면 SDK가 모델의 개입 없이 백그라운드에서 컨텍스트를 관리합니다.
```python
from strands import Agent

agent = Agent(context_manager="auto")
```
### 설정되는 항목

[ContextBench](https://arxiv.org/abs/2602.05892) 평가에서 기본값이 가장 높은 점수를 받은 두 가지 전략입니다.

-   **도구 결과 잘라내기(Truncate tool results)** (임계값: 1,500 토큰, 미리보기: 750 토큰): 큰 도구 결과를 실행 시점에 가로채 스태시(stash)에 저장하고, 잘라낸 미리보기만 컨텍스트에 남깁니다. 에이전트가 필요할 때 전체 내용을 가져올 수 있도록 조회(retrieval) 도구를 등록합니다.
-   **압박 시 요약(Summarize on pressure)** (사용률: 85%): 컨텍스트 윈도우가 용량의 85%에 도달하면 가장 오래된 메시지를 요약해 공간을 확보하며, 가장 최근 메시지 4개는 원문 그대로 유지합니다.

## 에이전틱 컨텍스트 관리

실험적(Experimental)

에이전틱 컨텍스트 관리는 실험적이며 향후 버전에서 변경될 수 있습니다.

auto 모드는 SDK가 제어하는 고정 임계값을 기준으로 압축합니다. agentic 모드는 그 제어권을 모델에게 넘깁니다. `context_manager="agentic"`를 전달하면 모델이 자신의 작업 메모리를 직접 관리합니다. 모델은 컨텍스트 윈도우가 얼마나 찼는지 확인하고, 언제 무엇을 압축할지, 무엇을 보호할지 스스로 선택합니다.
```python
from strands import Agent

agent = Agent(context_manager="agentic")
```
어떤 메시지가 여전히 중요한지는 임계값보다 모델이 더 잘 판단할 수 있습니다. 코딩 에이전트는 이미 수정한 오래된 파일은 버리면서, 통과시키려는 실패 테스트는 고정(pin)해 둘 수 있습니다. 임계값은 이 차이를 구분하지 못하고 오래된 순서로 압축할 뿐입니다. agentic 모드는 이러한 판단을 얻는 대신 토큰을 더 사용합니다.

### 설정되는 항목

모델이 컨텍스트를 관리할 수 있도록 정보와 수단을 제공하는 두 가지가 설정됩니다.

**토큰 사용량 텔레메트리.** SDK는 각 모델 호출 전에 가장 최근 메시지에 윈도우 사용량을 알려 주는 상태 블록을 덧붙입니다.

```plaintext
<context-status>
<used>50,000 / 200,000 tokens (25.0%)</used>
<remaining>~150,000 tokens</remaining>
</context-status>
```

모델은 이 신호를 바탕으로 행동합니다. 고정된 기준선을 기다리는 대신, 윈도우가 압축할 만큼 찼는지 스스로 결정합니다.

**모델이 호출할 수 있는 세 가지 도구**는 각각 서로 다른 수단이며 고유한 선택지를 가집니다.

-   `summarize_context`는 오래된 메시지를 모델이 작성한 요약으로 접습니다. 모델은 최근 메시지를 원문 그대로 몇 개 유지할지, 얼마나 강하게 요약할지, 도구 결과·대화·둘 다 중 무엇을 대상으로 할지 선택합니다.
-   `truncate_context`는 더 이상 보존할 필요가 없는 오래된 메시지를 아예 삭제합니다. 이 경우에도 모델은 최근 히스토리를 얼마나 유지할지, 어떤 종류의 메시지를 대상으로 할지 선택합니다.
-   `pin_context`는 압축 후에도 반드시 남겨야 하는 메시지(사용자 제약 조건, 핵심 사실, 현재 작업 등)를 표시합니다. 고정된 메시지는 두 도구 어느 쪽에서도 제거되지 않습니다. 모델은 현재 주고받은 대화, 최근 몇 개의 메시지, 또는 특정 메시지를 고정할 수 있습니다.

최근 메시지는 설정과 관계없이 원문 그대로 유지되며, 대화가 유효하도록 첫 번째 사용자 메시지도 항상 보존됩니다. 향후 릴리스에서 agentic 모드에 새로운 도구가 추가될 수 있습니다.

도구 뒤에서 agentic 모드는 잘라내기와 요약 전략을 갖춘 `ContextManager`도 함께 구성합니다. 모델이 이미 컨텍스트를 관리하고 있어 더 많은 도구 출력을 인라인으로 보는 편이 유리하므로, 잘라내기 임계값은 auto 모드보다 높습니다(1,500 토큰 대비 8,000 토큰). 요약은 오버플로(사용률 100%)가 발생할 때만 동작하며, 모델이 윈도우를 가득 채웠을 때의 안전장치 역할을 합니다.

### auto와 agentic 중 선택하기

대부분의 에이전트에는 `"auto"`를 사용하세요. 모델의 개입이나 추가 도구 호출 없이 백그라운드에서 컨텍스트를 관리합니다. 무엇을 컨텍스트에 남길지 모델이 직접 결정하길 원할 때 `"agentic"`을 사용하세요. 고정 임계값으로 압축하는 대신 메시지별로 관련성을 판단합니다. 그 대가로 모델이 텔레메트리를 읽고 도구를 호출하는 데 토큰이 소비됩니다.

## 컨텍스트 관리 비활성화

모든 컨텍스트 관리(압축과 오프로딩 모두)를 끄려면 `false`를 전달합니다.
```python
from strands import Agent

agent = Agent(context_manager=False)
```
에이전트는 컨텍스트 축소 없이 실행됩니다. 오버플로 오류는 그대로 전파됩니다. 짧은 대화이거나 컨텍스트를 외부에서 처리하는 경우에 유용합니다.

## 관련 페이지

- [컨텍스트 추정](context-estimation.md) (공유 태그 2개)
- [컨텍스트 관리](../context-management.md) (공유 태그 2개)
- [커스텀 전략](custom-strategies.md) (공유 태그 2개)
- [전략 프리셋](presets.md) (공유 태그 2개)
- [Context Offloader](../plugins/context-offloader.md) (공유 태그 2개)
- [대화 관리](../agents/conversation-management.md) (공유 태그 2개)
- [Context Injector](../plugins/context-injector.md) (공유 태그 1개)
- [Coherence 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/coherence_evaluator/) (공유 태그 1개)
- [Conciseness 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/conciseness_evaluator/) (공유 태그 1개)
- [Goal success rate 평가자](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/goal_success_rate_evaluator/) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/_context_manager/modes/agentic/agentic_context.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/_context_manager/modes/agentic/agentic_context.py)
