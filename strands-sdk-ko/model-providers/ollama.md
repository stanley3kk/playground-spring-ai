> 원문: https://strandsagents.com/docs/user-guide/sdk/model-providers/ollama/

# Ollama

Ollama는 오픈 소스 대규모 언어 모델을 로컬에서 실행하기 위한 프레임워크입니다. Strands는 Ollama를 네이티브로 지원하므로 로컬에 호스팅된 모델을 에이전트에서 사용할 수 있습니다.

[`OllamaModel`](https://strandsagents.com/docs/api/python/strands.models.ollama) 클래스는 Ollama의 API에 연결되며 다음을 지원합니다.

-   텍스트 생성
-   이미지 이해
-   도구 호출(tool calling)
-   스트리밍 응답
-   설정 관리

## 시작하기

### 사전 준비

먼저 Python 환경에 Python 클라이언트를 설치합니다.

```bash
pip install 'strands-agents[ollama]'
```

그다음 ollama 자체를 설치하고 설정해야 합니다.

#### 옵션 1: 네이티브 설치

1.  [ollama.ai](https://ollama.ai)의 안내에 따라 Ollama를 설치합니다.
2.  사용할 모델을 가져옵니다(pull).
    
    ```bash
    ollama pull llama3.1
    ```
    
3.  Ollama 서버를 시작합니다.
    
    ```bash
    ollama serve
    ```
    

#### 옵션 2: Docker 설치

1.  Ollama Docker 이미지를 가져옵니다.
    
    ```bash
    docker pull ollama/ollama
    ```
    
2.  Ollama 컨테이너를 실행합니다.
    
    ```bash
    docker run -d -v ollama:/root/.ollama -p 11434:11434 --name ollama ollama/ollama
    ```
    
    > 참고: GPU가 있고 Docker GPU 지원이 구성되어 있다면 `--gpus=all`을 추가하세요.
    
3.  Docker 컨테이너를 사용해 모델을 가져옵니다.
    
    ```bash
    docker exec -it ollama ollama pull llama3.1
    ```
    
4.  Ollama 서버가 실행 중인지 확인합니다.
    
    ```bash
    curl http://localhost:11434/api/tags
    ```
    

## 기본 사용법

다음은 Ollama 모델로 에이전트를 만드는 방법입니다.

```python
from strands import Agent
from strands.models.ollama import OllamaModel

# Create an Ollama model instance
ollama_model = OllamaModel(
    host="http://localhost:11434",  # Ollama server address
    model_id="llama3.1"               # Specify which model to use
)

# Create an agent using the Ollama model
agent = Agent(model=ollama_model)

# Use the agent
agent("Tell me about Strands agents.") # Prints model output to stdout by default
```

## 설정 옵션

[`OllamaModel`](https://strandsagents.com/docs/api/python/strands.models.ollama)은 다양한 [설정 매개변수](https://strandsagents.com/docs/api/python/strands.models.ollama#OllamaModel.OllamaConfig)를 지원합니다.

| 매개변수 | 설명 | 기본값 |
| --- | --- | --- |
| `host` | Ollama 서버의 주소 | 필수 |
| `model_id` | Ollama 모델 식별자 | 필수 |
| `keep_alive` | 모델이 메모리에 로드된 상태로 유지되는 시간 | “5m” |
| `max_tokens` | 생성할 최대 토큰 수 | None |
| `temperature` | 무작위성을 제어합니다(높을수록 더 무작위) | None |
| `top_p` | 뉴클리어스 샘플링(nucleus sampling)으로 다양성을 제어합니다 | None |
| `stop_sequences` | 생성을 중단시키는 시퀀스 목록 | None |
| `options` | 추가 모델 매개변수(예: top\_k) | None |
| `additional_args` | 요청에 전달할 추가 인자 | None |

### 설정 예제

```python
from strands import Agent
from strands.models.ollama import OllamaModel

# Create a configured Ollama model
ollama_model = OllamaModel(
    host="http://localhost:11434",
    model_id="llama3.1",
    temperature=0.7,
    keep_alive="10m",
    stop_sequences=["###", "END"],
    options={"top_k": 40}
)

# Create an agent with the configured model
agent = Agent(model=ollama_model)

# Use the agent
response = agent("Write a short story about an AI assistant.")
```

## 고급 기능

### 런타임에 설정 업데이트

실행 중에 모델 설정을 업데이트할 수 있습니다.

```python
# Create the model with initial configuration
ollama_model = OllamaModel(
    host="http://localhost:11434",
    model_id="llama3.1",
    temperature=0.7
)

# Update configuration later
ollama_model.update_config(
    temperature=0.9,
    top_p=0.8
)
```

도구가 모델 설정을 대신 업데이트하도록 하고 싶을 때 특히 유용합니다.

```python
@tool
def update_model_id(model_id: str, agent: Agent) -> str:
    """
    Update the model id of the agent

    Args:
      model_id: Ollama model id to use.
    """
    print(f"Updating model_id to {model_id}")
    agent.model.update_config(model_id=model_id)
    return f"Model updated to {model_id}"

@tool
def update_temperature(temperature: float, agent: Agent) -> str:
    """
    Update the temperature of the agent

    Args:
      temperature: Temperature value for the model to use.
    """
    print(f"Updating Temperature to {temperature}")
    agent.model.update_config(temperature=temperature)
    return f"Temperature updated to {temperature}"
```

### 다른 모델 사용

Ollama는 다양한 모델을 지원합니다. 모델을 미리 가져와 두었다면 서로 전환해서 사용할 수 있습니다. 사용 가능한 모델 목록은 여기에서 확인하세요: [https://ollama.com/search](https://ollama.com/search)

```python
# Create models for different use cases
creative_model = OllamaModel(
    host="http://localhost:11434",
    model_id="llama3.1",
    temperature=0.8
)

factual_model = OllamaModel(
    host="http://localhost:11434",
    model_id="mistral",
    temperature=0.2
)

# Create agents with different models
creative_agent = Agent(model=creative_model)
factual_agent = Agent(model=factual_model)
```

### 구조화된 출력(Structured Output)

Ollama는 도구 호출 기능이 있는 모델에 대해 구조화된 출력을 지원합니다. [에이전트 호출](https://strandsagents.com/docs/api/python/strands.agent.agent#Agent.__call__)에 `structured_output_model` 매개변수를 전달하면 Strands Harness SDK가 Pydantic 모델을 호환되는 Ollama 모델이 이해할 수 있는 도구 사양(tool specification)으로 변환합니다.

```python
from pydantic import BaseModel, Field
from strands import Agent
from strands.models.ollama import OllamaModel

class BookAnalysis(BaseModel):
    """Analyze a book's key information."""
    title: str = Field(description="The book's title")
    author: str = Field(description="The book's author")
    genre: str = Field(description="Primary genre or category")
    summary: str = Field(description="Brief summary of the book")
    rating: int = Field(description="Rating from 1-10", ge=1, le=10)

ollama_model = OllamaModel(
    host="http://localhost:11434",
    model_id="llama3.1",
)

agent = Agent(model=ollama_model)

result = agent(
    """Analyze this book: "The Hitchhiker's Guide to the Galaxy" by Douglas Adams.
    It's a science fiction comedy about Arthur Dent's adventures through space
    after Earth is destroyed. It's widely considered a classic of humorous sci-fi.""",
    structured_output_model=BookAnalysis,
)

book_analysis: BookAnalysis = result.structured_output
print(f"Title: {book_analysis.title}")
print(f"Author: {book_analysis.author}")
print(f"Genre: {book_analysis.genre}")
print(f"Rating: {book_analysis.rating}")
```

## 도구 지원

[도구 사용을 지원하는 Ollama 모델](https://ollama.com/search?c=tools)은 Strands의 도구 시스템을 통해 도구를 사용할 수 있습니다.

```python
from strands import Agent
from strands.models.ollama import OllamaModel
from strands.vended_tools import notebook

# Create an Ollama model
ollama_model = OllamaModel(
    host="http://localhost:11434",
    model_id="llama3.1"
)

# Create an agent with tools
agent = Agent(
    model=ollama_model,
    tools=[notebook]
)

# Use the agent with tools
response = agent('Create a notebook named "ideas" and add three project ideas.')
```

## 문제 해결

### 자주 발생하는 문제

1.  **연결 거부(Connection Refused)**:
    
    -   Ollama 서버가 실행 중인지 확인하세요(`ollama serve` 또는 Docker 컨테이너 상태 확인).
    -   호스트 URL이 올바른지 확인하세요.
    -   Docker의 경우: 11434 포트가 제대로 노출되어 있는지 확인하세요.
2.  **모델을 찾을 수 없음(Model Not Found)**:
    
    -   먼저 모델을 가져오세요: `ollama pull model_name` 또는 `docker exec -it ollama ollama pull model_name`
    -   model\_id에 오타가 없는지 확인하세요.
3.  **모듈을 찾을 수 없음(Module Not Found)**:
    
    -   `ModuleNotFoundError: No module named 'ollama'` 오류가 발생한다면 Python 환경에 `ollama` 의존성이 설치되지 않았다는 뜻입니다.
    -   해결하려면 `pip install 'strands-agents[ollama]'`를 실행하세요.

## 관련 리소스

-   [Ollama 문서](https://github.com/ollama/ollama/blob/main/README.md)
-   [Ollama Docker Hub](https://hub.docker.com/r/ollama/ollama)
-   [사용 가능한 Ollama 모델](https://ollama.ai/library)

## 관련 페이지

- [Llama API](llamaapi.md) (공유 태그 1개)
- [llama.cpp](llamacpp.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/models/ollama.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/models/ollama.py)
