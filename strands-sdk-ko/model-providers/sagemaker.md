> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/sagemaker/

# Amazon SageMaker

[Amazon SageMaker](https://aws.amazon.com/sagemaker/)는 ML 모델을 대규모로 구축, 학습, 배포하기 위한 인프라와 도구를 제공하는 완전 관리형 머신러닝 서비스입니다. Strands Agents SDK는 SageMaker 프로바이더를 구현하고 있어, SageMaker JumpStart의 사전 학습 모델과 직접 파인튜닝한 커스텀 모델을 포함해 SageMaker 추론 엔드포인트에 배포된 모델을 대상으로 에이전트를 실행할 수 있습니다. 이 프로바이더는 OpenAI 호환 채팅 완성(chat completion) API를 지원하는 모델과 함께 동작하도록 설계되었습니다.

예를 들어 [Mistral-Small-24B-Instruct-2501](https://aws.amazon.com/blogs/machine-learning/mistral-small-24b-instruct-2501-is-now-available-on-sagemaker-jumpstart-and-amazon-bedrock-marketplace/) 같은 모델을 SageMaker에 노출할 수 있으며, 이 모델은 대화형 AI와 도구(tool) 호출 시나리오에서 안정적인 성능을 보였습니다.

## 설치

SageMaker는 Strands Agents의 선택적 의존성(optional dependency)으로 구성되어 있습니다. 설치하려면 다음을 실행합니다.

```bash
pip install 'strands-agents[sagemaker]'
```

## 사용법

SageMaker 의존성을 설치한 후, 다음과 같이 Strands Agents의 SageMaker 프로바이더를 가져와 초기화할 수 있습니다.

```python
from strands import Agent
from strands.models.sagemaker import SageMakerAIModel
from strands.vended_tools import notebook

model = SageMakerAIModel(
    endpoint_config={
        "endpoint_name": "my-llm-endpoint",
        "region_name": "us-west-2",
    },
    payload_config={
        "max_tokens": 1000,
        "temperature": 0.7,
        "stream": True,
    }
)

agent = Agent(model=model, tools=[notebook])
response = agent('Create a notebook named "ideas" and add three project ideas.')
```

**참고**: 도구 호출 지원 여부는 모델마다 다릅니다. [Mistral-Small-24B-Instruct-2501](https://aws.amazon.com/blogs/machine-learning/mistral-small-24b-instruct-2501-is-now-available-on-sagemaker-jumpstart-and-amazon-bedrock-marketplace/) 같은 모델은 안정적인 도구 호출 기능을 보였지만, SageMaker에 배포된 모든 모델이 이 기능을 지원하는 것은 아닙니다. 도구 기반 워크플로를 구현하기 전에 사용하는 모델의 기능을 확인하십시오.

## 구성

### 엔드포인트 구성(Endpoint Configuration)

`endpoint_config`는 SageMaker 엔드포인트 연결을 구성합니다.

| 파라미터 | 설명 | 필수 | 예시 |
| --- | --- | --- | --- |
| `endpoint_name` | SageMaker 엔드포인트의 이름 | 예 | `"my-llm-endpoint"` |
| `region_name` | 엔드포인트가 배포된 AWS 리전 | 예 | `"us-west-2"` |
| `inference_component_name` | 추론 컴포넌트(inference component)의 이름 | 아니요 | `"my-component"` |
| `target_model` | 호출할 특정 모델(멀티 모델 엔드포인트) | 아니요 | `"model-a.tar.gz"` |
| `target_variant` | 호출할 프로덕션 변형(production variant) | 아니요 | `"variant-1"` |

### 페이로드 구성(Payload Configuration)

`payload_config`는 모델 추론 파라미터를 구성합니다.

| 파라미터 | 설명 | 기본값 | 예시 |
| --- | --- | --- | --- |
| `max_tokens` | 생성할 최대 토큰 수 | 필수 | `1000` |
| `stream` | 스트리밍 응답 활성화 | `True` | `True` |
| `temperature` | 샘플링 온도(0.0 ~ 2.0) | 선택 | `0.7` |
| `top_p` | 뉴클리어스 샘플링(nucleus sampling) 파라미터(0.0 ~ 1.0) | 선택 | `0.9` |
| `top_k` | Top-k 샘플링 파라미터 | 선택 | `50` |
| `stop` | 정지 시퀀스(stop sequence) 목록 | 선택 | `["Human:", "AI:"]` |

## 모델 호환성

SageMaker 프로바이더는 OpenAI 호환 채팅 완성 API를 지원하는 모델과 함께 동작하도록 설계되었습니다. 개발 및 테스트 과정에서 이 프로바이더는 [Mistral-Small-24B-Instruct-2501](https://aws.amazon.com/blogs/machine-learning/mistral-small-24b-instruct-2501-is-now-available-on-sagemaker-jumpstart-and-amazon-bedrock-marketplace/)로 검증되었으며, 이 모델은 다양한 대화형 AI 작업에서 안정적인 성능을 보였습니다.

### 중요한 고려 사항

-   **모델 성능**: SageMaker 엔드포인트에 배포한 특정 모델에 따라 결과와 기능이 크게 달라집니다
-   **도구 호출 지원**: SageMaker에 배포된 모든 모델이 도구 호출을 지원하는 것은 아닙니다. 도구 기반 워크플로를 구현하기 전에 모델의 기능을 확인하십시오
-   **API 호환성**: 배포된 모델이 OpenAI 채팅 완성 형식으로 데이터를 받고 반환하는지 확인하십시오

프로덕션에 배포하기 전에 사용 사례에 맞게 모델 배포를 테스트하십시오.

## 문제 해결

### Module Not Found

`ModuleNotFoundError: No module named 'boto3'` 또는 이와 유사한 오류가 발생하면 SageMaker 의존성을 설치하십시오.

```bash
pip install 'strands-agents[sagemaker]'
```

### 인증

SageMaker 프로바이더는 표준 AWS 인증 방식(자격 증명 파일, 환경 변수, IAM 역할, AWS SSO)을 사용합니다. AWS 자격 증명에 필요한 SageMaker 호출(invoke) 권한이 있는지 확인하십시오.

### 모델 호환성

배포된 모델이 OpenAI 호환 채팅 완성 API를 지원하는지 확인하고, 필요한 경우 도구 호출 기능도 확인하십시오. 자세한 요구 사항과 테스트 권장 사항은 위의 [모델 호환성](#model-compatibility) 섹션을 참고하십시오.

## 참고 자료

-   [Python API Reference](https://strandsagents.com/docs/api/python/strands.models.model)
-   [Amazon SageMaker 문서](https://docs.aws.amazon.com/sagemaker/)
-   [SageMaker Runtime API](https://docs.aws.amazon.com/sagemaker/latest/APIReference/API_runtime_InvokeEndpoint.html)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/sagemaker.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/sagemaker.py)
