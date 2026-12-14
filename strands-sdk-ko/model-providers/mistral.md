> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/mistral/

# Mistral AI

[Mistral AI](https://mistral.ai/)는 오픈 소스 대규모 언어 모델을 만드는 연구소입니다. 이 모델들은 다국어 텍스트, 코드 생성, 수학, 추론을 다루며 프리미어(premier) 등급과 무료 등급으로 제공됩니다.

## 설치

Mistral API는 Strands Agents에서 선택적 의존성으로 구성되어 있습니다. 설치하려면 다음을 실행합니다.

```bash
pip install 'strands-agents[mistral]'
```

## 사용법

`mistral`을 설치한 후에는 다음과 같이 Strands Agents의 Mistral API 프로바이더를 가져와 초기화할 수 있습니다.

```python
from strands import Agent
from strands.models.mistral import MistralModel
from strands.vended_tools import notebook

model = MistralModel(
    api_key="<YOUR_MISTRAL_API_KEY>",
    # **model_config
    model_id="mistral-large-latest",
)

agent = Agent(model=model, tools=[notebook])
response = agent('Create a notebook named "ideas" and add three project ideas.')
print(response)
```

## 설정

### 클라이언트 설정

`client_args`는 기반 Mistral 클라이언트를 설정합니다. 추가 인자를 전달하여 클라이언트 동작을 커스터마이징할 수 있습니다.

```python
model = MistralModel(
    api_key="<YOUR_MISTRAL_API_KEY>",
    client_args={
        "timeout": 30,
        # Additional client configuration options
    },
    model_id="mistral-large-latest"
)
```

사용 가능한 클라이언트 인자의 전체 목록은 Mistral AI [문서](https://docs.mistral.ai/)를 참고하십시오.

### 모델 설정

`model_config`는 추론에 사용할 기반 모델을 설정합니다. 지원되는 설정은 다음과 같습니다.

| 매개변수 | 설명 | 예시 | 옵션 |
| --- | --- | --- | --- |
| `model_id` | 사용할 Mistral 모델의 ID | `mistral-large-latest` | [참고](https://docs.mistral.ai/getting-started/models/) |
| `max_tokens` | 응답에서 생성할 최대 토큰 수 | `1000` | 양의 정수 |
| `temperature` | 생성의 무작위성을 제어합니다 (0.0 ~ 1.0) | `0.7` | 0.0과 1.0 사이의 실수 |
| `top_p` | 핵 샘플링(nucleus sampling)으로 다양성을 제어합니다 | `0.9` | 0.0과 1.0 사이의 실수 |
| `stream` | 스트리밍 응답 사용 여부 | `true` | `true` 또는 `false` |

## 환경 변수

Mistral API 키를 직접 전달하는 대신 환경 변수로 설정할 수 있습니다.

```bash
export MISTRAL_API_KEY="your_api_key_here"
```

그런 다음 API 키 매개변수 없이 모델을 초기화합니다.

```python
model = MistralModel(model_id="mistral-large-latest")
```

## 문제 해결

### 모듈을 찾을 수 없음(Module Not Found)

`ModuleNotFoundError: No module named 'mistralai'` 오류가 발생한다면 환경에 `mistral` 의존성이 설치되지 않았다는 뜻입니다. 해결하려면 `pip install 'strands-agents[mistral]'`를 실행하십시오.

## 참고 자료

-   [Python API 레퍼런스](https://strandsagents.com/docs/api/python/strands.models.model)
-   [Mistral AI 문서](https://docs.mistral.ai/)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/mistral.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/mistral.py)
