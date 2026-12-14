> 원문: https://strandsagents.com/docs/user-guide/sdk/memory/overview/

# 메모리 개요

기본적으로 Strands 에이전트는 모든 대화를 처음부터 시작합니다. 사용자의 선호도, 과거 결정, 이전 세션(session)에서 학습한 내용을 기억하지 못합니다. `MemoryManager`는 세션 간에 유지되는 장기 메모리를 에이전트에 제공합니다.

메모리는 에이전트가 기억하는 내용을 보관하는 백엔드인 **메모리 스토어(memory store)**를 통해 동작합니다. 스토어는 별도 설정이 필요 없는 내장 [테스트 스토어](test-memory-store.md)일 수도 있고, [Amazon Bedrock Knowledge Bases](bedrock-knowledge-base.md) 같은 관리형 서비스일 수도 있으며, [직접 구현한 스토어](managing-memory.md#custom-stores)일 수도 있습니다. 연결한 스토어 전반에 걸쳐 매니저는 세 가지 작업을 수행합니다.

1.  **회상(Recall)** - 에이전트가 도구(tool)를 통해 필요할 때 저장된 지식을 검색합니다.
2.  **주입(Injection)** - 모델이 실행되기 전에 매니저가 관련 지식을 프롬프트에 자동으로 반영합니다.
3.  **추출(Extraction)** - 대화 메시지를 메모리로 변환하여 스토어에 기록합니다.

스토어를 연결하면 회상과 주입은 기본적으로 활성화되며, 메모리 기록은 선택적으로 활성화합니다.

## 에이전트에 메모리 부여하기

[에이전트가 기억하는 내용 제어하기](managing-memory.md)회상, 주입, 추출을 설정하고 프로그래밍 방식으로 메모리를 읽고 씁니다.

[테스트 메모리 스토어](test-memory-store.md)프로토타이핑과 테스트를 위한, 로컬 JSON 파일 기반의 설정이 필요 없는 스토어입니다.

[파일 메모리 스토어](file-memory-store.md)모든 Storage 백엔드 위에 마크다운 파일로 지식을 저장하며, 주제 인식 추출을 지원합니다.

[Bedrock Knowledge Base 스토어](bedrock-knowledge-base.md)프로덕션용으로, 벡터 스토어 기반 시맨틱 검색을 제공하는 관리형 스토어입니다.

[커스텀 스토어 만들기](managing-memory.md#custom-stores)MemoryStore 인터페이스를 구현하여 모든 데이터베이스나 서비스를 메모리 백엔드로 사용할 수 있습니다.

## 메모리가 있는 에이전트 실행하기

`memory_manager` 파라미터를 통해 에이전트에 메모리 매니저를 연결합니다. [테스트 스토어](test-memory-store.md)는 클라우드 계정이 필요 없고 기본적으로 디스크에 저장되므로, 아래 에이전트는 별도 설정 없이 재시작 후에도 기억을 유지합니다.
```python
from strands import Agent
from strands.memory import MemoryManager
from strands.vended_memory_stores.test_memory_store import TestMemoryStore

# Persists to ~/.strands/memory/notes.json by default.
store = TestMemoryStore(name="notes")

agent = Agent(memory_manager=MemoryManager(stores=[store]))
```
추가 설정이 없으면 회상과 주입이 켜져 있습니다. 여기서부터 백엔드를 선택하고 에이전트가 읽고 쓰는 내용을 제어합니다.

## 다음 단계

메모리가 처음이라면 [테스트 스토어](test-memory-store.md)로 한 줄만에 에이전트에 메모리를 부여해 보고, [에이전트가 기억하는 내용 제어하기](managing-memory.md)에서 기록을 켜고 회상, 주입, 추출을 조정하십시오. 시맨틱 검색이 가능한 프로덕션 백엔드가 필요하다면 [Bedrock Knowledge Base 스토어](bedrock-knowledge-base.md)를 사용하십시오.

메모리는 에이전트가 상태를 유지하는 세 가지 방법 중 하나입니다. [세션 관리](../agents/session-management.md)는 에이전트가 중단된 지점에서 재개할 수 있도록 전체 대화를 저장하고, [대화 관리](../agents/conversation-management.md)는 세션이 모델의 컨텍스트 윈도우 안에 유지되도록 하며, 메모리는 과거 대화를 다시 재생하지 않고도 *세션 간에* 지속되는 지식을 전달합니다.

## 관련 페이지

- [에이전트가 기억하는 내용 제어하기](managing-memory.md) (공유 태그 1개)
- [파일 메모리 스토어](file-memory-store.md) (공유 태그 1개)
- [테스트 메모리 스토어](test-memory-store.md) (공유 태그 1개)
- [Bedrock Knowledge Base 스토어](bedrock-knowledge-base.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/memory/memory_manager.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/memory/memory_manager.py)
- [harness-sdk/strands-py/src/strands/memory/types.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/memory/types.py)

