> 원문: https://strandsagents.com/docs/user-guide/sdk/bidi/models/bedrock/

# Amazon Nova Sonic

[Amazon Nova Sonic](https://docs.aws.amazon.com/nova/latest/nova2-userguide/using-conversational-speech.html)은 표현력이 풍부한 다국어 음성 대화를 에이전트에 제공합니다. 사용자는 자연스럽게 말하고, 응답 도중에 끼어들 수 있으며, 도구(tool)를 통해 에이전트에게 작업을 요청할 수 있습니다.

[빠른 시작](../quickstart.md)을 따라 듣고, 말하고, 도구를 호출하는 음성 에이전트를 만들어 보세요.

## 설치

Python 버전

Nova Sonic은 Python 3.12 이상이 필요합니다.

Nova Sonic extra를 설치합니다.

```bash
pip install "strands-agents[bidi]"
```

로컬 오디오 의존성과 장치 설정은 [오디오 I/O](../io.md#audio-io)를 참고하세요.

## 자격 증명(Credentials)

[지원되는 리전](https://docs.aws.amazon.com/bedrock/latest/userguide/model-cards.html)에서 Nova Sonic을 호출할 권한이 있는 AWS 자격 증명을 설정합니다. `BedrockNovaSonicModel`은 환경 변수, 이름이 지정된 프로파일, IAM 역할을 포함한 Boto3의 [자격 증명 체인](https://boto3.amazonaws.com/v1/documentation/api/latest/guide/credentials.html)을 사용합니다. 공통 설정 방법은 [AWS 자격 증명 설정하기](../../model-providers/amazon-bedrock.md#setting-up-aws-credentials)를 참고하세요.

이름이 지정된 프로파일을 사용하려면 해당 리전을 지정한 Boto3 세션을 전달합니다.

```python
import boto3

from strands.bidi.models import BedrockNovaSonicModel

model = BedrockNovaSonicModel(
    model_id="amazon.nova-2-5-sonic",
    boto_session=boto3.Session(profile_name="voice-agent", region_name="us-east-1"),
)
```

사용자 정의 세션을 쓰지 않는 경우 `region`을 직접 전달할 수 있습니다. 생략하면 모델은 Boto3에 설정된 리전을 사용하며, 설정된 리전이 없으면 `us-east-1`을 사용합니다.

## 설정

애플리케이션에 맞는 음성 및 오디오 설정으로 모델을 만든 다음 `BidiAgent`에 전달합니다. 다음 예제는 `tiffany` 음성과 24 kHz 출력 오디오를 선택합니다.

```python
from strands.bidi.agent import BidiAgent
from strands.bidi.models import BedrockNovaSonicModel

model = BedrockNovaSonicModel(
    model_id="amazon.nova-2-5-sonic",
    region="us-east-1",
    voice="tiffany",
    audio={"output": {"sample_rate": 24000}},
)
agent = BidiAgent(model=model)
```

Nova Sonic의 [음성 및 언어](https://docs.aws.amazon.com/nova/latest/nova2-userguide/sonic-language-support.html)에서 음성을 선택하세요. 오디오는 모노 PCM을 사용하며, 입력과 출력 모두 기본값은 16 kHz입니다. 각 스트림의 샘플링 레이트는 [`audio`](https://strandsagents.com/docs/api/python/strands.bidi.models#strands.bidi.models.BedrockNovaSonicAudioConfig)로 설정합니다.

모든 생성자 옵션은 [`BedrockNovaSonicModel` API 레퍼런스](https://strandsagents.com/docs/api/python/strands.bidi.models#strands.bidi.models.BedrockNovaSonicModel.__init__)를 참고하세요.

### 세션 설정

추론과 턴(turn) 감지를 조정하려면 Nova Sonic의 [세션 설정](https://docs.aws.amazon.com/nova/latest/nova2-userguide/sonic-input-events.html)을 `params`로 전달합니다. 예를 들어 엔드포인팅(endpointing) 민감도를 `LOW`로 설정하면 모델이 사용자가 말을 끝냈다고 판단하기 전에 더 긴 멈춤을 허용합니다.

```python
from strands.bidi.models import BedrockNovaSonicModel

model = BedrockNovaSonicModel(
    model_id="amazon.nova-2-5-sonic",
    params={"turnDetectionConfiguration": {"endpointingSensitivity": "LOW"}},
)
```

위 예제처럼 `params` 안에서는 프로바이더(provider)의 필드 이름을 사용합니다.

## 연결 재시작

Nova Sonic은 연결당 8분으로 제한합니다. 기본적으로 `BidiAgent`는 7분 후에 재시작을 예약하고, 새 연결에 대화 기록을 다시 전달합니다. 타이밍을 사용자 정의하고 전환 과정을 추적하는 방법은 [연결 재시작](../agent.md#connection-restarts)을 참고하세요.

시작 및 재시작 시 어댑터는 [완료된 트랜스크립트](../events.md#messages)를 포함해 [대화 기록](https://docs.aws.amazon.com/nova/latest/nova2-userguide/sonic-chat-history.html)의 텍스트를 다시 전달합니다. 개별 메시지는 50 KiB로 잘라내며, 최근 기록은 최대 200 KiB까지 유지합니다. 이 제한은 연결을 열 때 전송하는 대화 기록에 적용됩니다.

## 관련 페이지

- [가드레일](../../safety-security/guardrails.md) (공유 태그 2개)
- [Amazon Nova](../../model-providers/amazon-nova.md) (공유 태그 2개)
- [Bedrock Knowledge Base 스토어](../../memory/bedrock-knowledge-base.md) (공유 태그 2개)
- [Strands 에이전트를 Amazon Bedrock AgentCore Runtime에 배포하기](../../deploy/deploy_to_bedrock_agentcore.md) (공유 태그 2개)
- [Python을 Amazon Bedrock AgentCore Runtime에 배포하기](../../deploy/deploy_to_bedrock_agentcore/python.md) (공유 태그 2개)
- [TypeScript를 Amazon Bedrock AgentCore Runtime에 배포하기](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_bedrock_agentcore/typescript/) (공유 태그 2개)
- [AgentCore 평가](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/agentcore_evaluation_dashboard/) (공유 태그 2개)
- [Amazon Bedrock](../../model-providers/amazon-bedrock.md) (공유 태그 2개)
- [BidiAgent](../agent.md) (공유 태그 1개)
- [양방향 스트리밍](../../bidi.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/bidi/models/bedrock.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/models/bedrock.py)
- [harness-sdk/strands-py/src/strands/bidi/models/configs.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/bidi/models/configs.py)
