> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/llamacpp/

# llama.cpp

[llama.cpp](https://github.com/ggml-org/llama.cpp)는 대규모 언어 모델을 로컬에서 실행하기 위한 C++ 추론 엔진입니다. Strands Agents SDK는 llama.cpp 프로바이더를 구현하고 있어, 양자화(quantized)된 모델을 사용하는 모든 llama.cpp 서버에 대해 에이전트를 실행할 수 있습니다.

## 설치

llama.cpp 지원은 기본 Strands Agents 패키지에 포함되어 있습니다. 설치하려면 다음을 실행합니다.

```bash
pip install strands-agents
```

## 사용법

llama.cpp 서버를 설정한 후에는 다음과 같이 Strands Agents의 llama.cpp 프로바이더를 가져와 초기화할 수 있습니다.

```python
from strands import Agent
from strands.models.llamacpp import LlamaCppModel
from strands.vended_tools import notebook

model = LlamaCppModel(
    base_url="http://localhost:8080",
    # **model_config
    model_id="default",
    params={
        "max_tokens": 1000,
        "temperature": 0.7,
        "repeat_penalty": 1.1,
    }
)

agent = Agent(model=model, tools=[notebook])
response = agent('Create a notebook named "ideas" and add three project ideas.')
print(response)
```

원격 llama.cpp 서버에 연결하려면 다른 base URL을 지정합니다.

```python
model = LlamaCppModel(
    base_url="http://your-server:8080",
    model_id="default",
    params={
        "temperature": 0.7,
        "cache_prompt": True
    }
)
```

## 설정

### 서버 설정

LlamaCppModel을 사용하기 전에 GGUF 모델을 로드한 llama.cpp 서버가 실행 중이어야 합니다.

```bash
# Download a model (e.g., using Hugging Face CLI)
hf download ggml-org/Qwen3-4B-GGUF Qwen3-4B-Q4_K_M.gguf --local-dir ./models

# Start the server
llama-server -m models/Qwen3-4B-Q4_K_M.gguf --host 0.0.0.0 --port 8080 -c 8192 --jinja
```

### 모델 설정

`model_config`는 추론에 사용할 기반 모델을 설정합니다. 지원되는 설정은 다음과 같습니다.

| 매개변수 | 설명 | 예시 | 기본값 |
| --- | --- | --- | --- |
| `base_url` | llama.cpp 서버 URL | `http://localhost:8080` | `http://localhost:8080` |
| `model_id` | 모델 식별자 | `default` | `default` |
| `params` | 모델 매개변수 | `{"temperature": 0.7, "max_tokens": 1000}` | `None` |

### 지원되는 매개변수

표준 매개변수:

-   `temperature`, `max_tokens`, `top_p`, `frequency_penalty`, `presence_penalty`, `stop`, `seed`

llama.cpp 고유 매개변수:

-   `repeat_penalty`, `top_k`, `min_p`, `typical_p`, `tfs_z`, `mirostat`, `grammar`, `json_schema`, `cache_prompt`

## 문제 해결

### 연결 거부(Connection Refused)

연결 오류가 발생하면 다음을 확인하십시오.

1.  llama.cpp 서버가 실행 중인지 확인합니다 (`llama-server` 명령)
2.  서버 URL과 포트가 올바른지 확인합니다
3.  방화벽이 연결을 차단하고 있지 않은지 확인합니다

### 컨텍스트 윈도우 초과

컨텍스트 초과 오류가 발생하면 다음을 시도하십시오.

-   서버를 시작할 때 `-c` 플래그로 컨텍스트 크기를 늘립니다
-   입력 크기를 줄입니다
-   `cache_prompt: True`로 프롬프트 캐싱을 활성화합니다

## 고급 기능

### 구조화된 출력(Structured Output)

llama.cpp 모델은 네이티브 JSON 스키마 검증을 통해 구조화된 출력을 지원합니다. [`Agent.structured_output()`](https://strandsagents.com/docs/api/python/strands.agent.agent#Agent.structured_output)을 사용하면 SDK가 llama.cpp의 json\_schema 매개변수를 사용하여 출력을 제한합니다.

```python
from pydantic import BaseModel, Field
from strands import Agent
from strands.models.llamacpp import LlamaCppModel

class PersonInfo(BaseModel):
    """Extract person information from text."""
    name: str = Field(description="Full name of the person")
    age: int = Field(description="Age in years")
    occupation: str = Field(description="Job or profession")

model = LlamaCppModel(
    base_url="http://localhost:8080",
    model_id="default",
)

agent = Agent(model=model)

result = agent.structured_output(
    PersonInfo,
    "John Smith is a 30-year-old software engineer working at a tech startup."
)

print(f"Name: {result.name}")      # "John Smith"
print(f"Age: {result.age}")        # 30
print(f"Job: {result.occupation}") # "software engineer"
```

### 문법 제약(Grammar Constraints)

llama.cpp는 출력이 특정 패턴을 따르도록 보장하는 GBNF 문법 제약을 지원합니다.

```python
model = LlamaCppModel(
    base_url="http://localhost:8080",
    params={
        "grammar": '''
            root ::= answer
            answer ::= "yes" | "no" | "maybe"
        '''
    }
)

agent = Agent(model=model)
response = agent("Is the Earth flat?")  # Will only output "yes", "no", or "maybe"
```

### 고급 샘플링

llama.cpp는 출력을 세밀하게 조정할 수 있는 정교한 샘플링 매개변수를 제공합니다.

```python
# High-quality output (slower)
model = LlamaCppModel(
    base_url="http://localhost:8080",
    params={
        "temperature": 0.3,
        "top_k": 10,
        "repeat_penalty": 1.2,
    }
)

# Creative writing
model = LlamaCppModel(
    base_url="http://localhost:8080",
    params={
        "temperature": 0.9,
        "top_p": 0.95,
        "mirostat": 2,
        "mirostat_ent": 5.0,
    }
)
```

### 멀티모달 지원

Qwen2.5-Omni 같은 멀티모달 모델의 경우 llama.cpp가 이미지와 오디오를 처리할 수 있습니다.

```python
# Requires multimodal model and --mmproj flag when starting server
from PIL import Image
import base64
import io

# Image analysis
img = Image.open("example.png")
img_bytes = io.BytesIO()
img.save(img_bytes, format='PNG')
img_base64 = base64.b64encode(img_bytes.getvalue()).decode()

image_message = {
    "role": "user",
    "content": [
        {"type": "image", "image": {"data": img_base64, "format": "png"}},
        {"type": "text", "text": "Describe this image"}
    ]
}

response = agent([image_message])
```

### 토큰 카운팅

토큰 카운팅은 컨텍스트 관리 전략이 각 모델 호출 전에 입력 토큰 수를 추정하는 데 사용됩니다.

llama.cpp 프로바이더는 서버의 네이티브 `/tokenize` 엔드포인트를 사용하여 정확하게 추정할 수 있습니다.

다음과 같이 네이티브 토큰 카운팅을 활성화할 수 있습니다.

```python
model = LlamaCppModel(
    host="http://localhost:8080",
    use_native_token_count=True,
)
```

비활성화되어 있거나 호출이 실패하면 문자 수 기반 휴리스틱(텍스트는 문자 수 ÷ 4, JSON은 문자 수 ÷ 2)으로 추정하는 방식으로 대체됩니다.

## 참고 자료

-   [Python API](https://strandsagents.com/docs/api/python/strands.models.model)
-   [llama.cpp](https://github.com/ggml-org/llama.cpp)
-   [llama.cpp 서버 문서](https://github.com/ggml-org/llama.cpp/tree/master/tools/server)
-   [Hugging Face의 GGUF 모델](https://huggingface.co/models?search=gguf)

## 관련 페이지

- [Llama API](llamaapi.md) (공유 태그 1개)
- [Ollama](ollama.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/llamacpp.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/llamacpp.py)
