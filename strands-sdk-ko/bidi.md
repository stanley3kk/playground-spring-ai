> 원문: https://strandsagents.com/docs/user-guide/sdk/bidi/

# 양방향 스트리밍(Bidirectional Streaming)

양방향 스트리밍은 애플리케이션과 모델 사이에 연결을 계속 열어 두어 입력과 출력이 동시에 흐르도록 합니다. 메시지를 보내고 응답을 기다리는 대신, 모델이 입력을 처리하고 출력을 스트리밍하는 동안에도 계속 입력을 보낼 수 있습니다. 대화는 같은 연결 위에서 계속 이어집니다.

가장 흔한 용도는 음성입니다. 에이전트가 말하는 동안에도 계속 듣고 있기 때문에, 사용자는 에이전트의 말에 끼어들거나(barge in), 질문을 바꾸거나, 세부 내용을 덧붙일 수 있으며, 에이전트는 새 입력에 맞춰 응답합니다.

## 어떻게 동작하나요?

Strands에서는 `BidiAgent`로 이러한 애플리케이션을 만듭니다. `BidiAgent`는 대화 내내 실시간(realtime) 모델과의 영속적인 연결을 유지합니다. 이 연결을 통해 입력을 모델로 스트리밍하고, 모델의 출력을 애플리케이션으로 다시 스트리밍하며, 어느 방향도 멈추지 않고 백그라운드에서 도구(tool) 호출을 실행합니다. 음성 어시스턴트나 전화 상담 에이전트처럼, 사용자가 진행하는 즉시 에이전트가 반응하기를 기대하는 실시간 상호작용을 위해 만들어졌습니다.

구성 요소가 연결되는 방식은 다음과 같습니다.

> **다이어그램:** BidiAgent 대화의 흐름. 사용자가 말하거나, 입력하거나, 입력을 보내면 입력 스트림(마이크, 키보드 또는 앱)으로 들어가 BidiAgent에 전달됩니다. BidiAgent는 해당 입력을 실시간 모델로 보내고, 모델은 응답을 에이전트로 다시 스트리밍합니다. 에이전트는 응답을 출력 스트림(스피커, 화면 또는 앱)에 전달하고, 출력 스트림이 이를 사용자에게 전달합니다. 또한 에이전트는 도구 호출을 사용자의 도구로 보내며, 도구는 백그라운드에서 실행되어 대화가 양방향으로 계속되는 동안 결과를 에이전트에 반환하고, 에이전트는 대화 기록을 저장합니다.

-   **입력 스트림**은 사용자가 말하거나, 입력하거나, 보내는 내용을 캡처하여 에이전트에 전달합니다.
-   **에이전트**는 중앙에서 입력을 모델로, 응답을 출력 스트림으로 라우팅합니다. 또한 도구를 실행하고 대화 기록을 저장합니다.
-   **실시간 모델**은 입력을 받아 어떻게 응답할지 결정하고, 응답을 오디오, 텍스트 또는 둘 다의 형태로 생성되는 대로 스트리밍합니다.
-   **출력 스트림**은 오디오 재생, 텍스트 출력, 또는 앱으로 전달하는 방식으로 응답을 사용자에게 전달합니다.

## 여기서 시작하세요

퀵스타트에서는 첫 음성 대화를 진행한 뒤, 에이전트의 말에 끼어드는 방법, 에이전트가 자신의 목소리를 듣지 않게 하는 방법, 도구를 부여하는 방법을 안내합니다.

[음성 에이전트 만들기](bidi/quickstart.md)에이전트와 대화하고, 응답 도중에 끼어들고, 도구를 부여해 보세요.

## 에이전트 만들기

[BidiAgent 설정](bidi/agent.md)에이전트를 구성하고 시작·종료 시점을 제어합니다.

[모델 선택](bidi/models.md)Nova Sonic, Gemini Live, OpenAI Realtime을 비교합니다.

[입력과 출력 연결](bidi/io.md)내장 오디오 및 터미널 스트림을 사용하거나 직접 만든 스트림을 연결합니다.

[텍스트, 이미지, 오디오 보내기](bidi/content.md)에이전트에 보낼 수 있는 내용과 형식을 알아봅니다.

[도구 추가](bidi/tools.md)대화가 이어지는 동안 에이전트가 호출할 수 있는 도구를 제공합니다.

## 대화 다듬기

[스트림 이벤트 처리](bidi/events.md)트랜스크립트를 표시하고, 도구 결과를 추적하며, 끼어들기(barge-in)를 처리합니다.

[훅 등록](bidi/hooks.md)대화나 연결이 바뀔 때 직접 작성한 코드를 실행합니다.

[저장 및 재개](bidi/session-management.md)대화를 저장하고 나중에 이어서 진행합니다.

[에이전트 관찰](bidi/observability.md)연결을 추적하고, 지연 시간을 측정하며, 대화를 로깅합니다.

## 관련 페이지

- [BidiAgent](bidi/agent.md) (공유 태그 1개)
- [양방향 스트리밍 모델](bidi/models.md) (공유 태그 1개)
- [Google Gemini Live](bidi/models/google.md) (공유 태그 1개)
- [I/O 스트림](bidi/io.md) (공유 태그 1개)
- [입력 콘텐츠](bidi/content.md) (공유 태그 1개)
- [인터럽트](bidi/interrupts.md) (공유 태그 1개)
- [OpenAI Live](bidi/models/openai/live.md) (공유 태그 1개)
- [OpenAI Realtime](bidi/models/openai/realtime.md) (공유 태그 1개)
- [스트림 이벤트](bidi/events.md) (공유 태그 1개)
- [도구](bidi/tools.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/bidi/agent/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/agent.py)
- [harness-sdk/strands-py/src/strands/bidi/agent/loop.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/agent/loop.py)
- [harness-sdk/strands-py/src/strands/bidi/types/io.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/types/io.py)
- [harness-sdk/strands-py/src/strands/bidi/models/model.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/models/model.py)
