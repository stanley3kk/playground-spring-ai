> 원문: https://strandsagents.com/docs/user-guide/sdk/

# Strands Harness SDK 개요

Strands가 처음이신가요?

완전히 조립된 최신 에이전트 하네스(harness)를 원한다면 **[Strands harness](https://strandsagents.com/docs/user-guide/harness/)**부터 시작하세요. Strands harness는 Strands Harness SDK 위에 구축되어 있으며, 시스템 프롬프트, 도구(tool), 메모리, 세션(session), 컨텍스트 관리에 대해 벤치마크로 검증된 기본값을 제공합니다. 모든 기본값은 재정의할 수 있습니다.

에이전트 하네스를 처음부터 하나씩 직접 구축하고 싶다면 **Strands Harness SDK**를 사용하세요.

에이전트 하네스는 모델을 에이전트로 만들어 주는, 모델을 둘러싼 소프트웨어입니다. Strands Harness SDK는 이러한 하네스를 처음부터 끝까지 직접 구축하기 위한 것입니다.

SDK는 에이전트 루프(agent loop)를 실행하고, 그 루프에 연결할 구성 요소인 도구, 메모리, 세션, 플러그인, 개입(intervention) 기능을 제공합니다. 같은 코드로 프로토타입에서 프로덕션까지 갈 수 있습니다.

## 실행 중인 에이전트

가장 작은 에이전트는 모델과 그 주위의 루프로 구성됩니다. 에이전트를 생성하고 호출해 보세요.
```python
from strands import Agent

agent = Agent()
agent("Explain the agent loop in one sentence.")
```
여기서부터 애플리케이션에 필요한 도구, 메모리, 모델 프로바이더(model provider)를 추가한 뒤 프로덕션으로 가져가면 됩니다.

## Strands harness와 Strands Harness SDK 중 무엇을 쓸까요?

Strands는 두 가지 시작점을 제공하며, 코드를 다시 작성하지 않고도 둘 사이를 오갈 수 있습니다.

| 원하는 것 | 시작점 | 이유 |
| --- | --- | --- |
| 검증된 기본값을 갖춘 완성된 에이전트 하네스를 얻고 싶다 | [Strands harness](https://strandsagents.com/docs/user-guide/harness/) | 시스템 프롬프트, 도구, 메모리, 세션, 컨텍스트 관리, 프로덕션용 루프까지 결정이 이미 내려져 있고, 미리 연결되어 벤치마크를 거쳤습니다. 동작하는 에이전트에서 시작합니다. |
| 에이전트 하네스를 하나씩 직접 구축하고 싶다 | [Strands Harness SDK 퀵스타트](quickstart/python.md) | 미리 정해진 것이 없습니다. 기본 구성 요소(primitive)와 루프가 제공되며, 모든 컴포넌트와 이들을 조합하는 방식을 직접 선택합니다. |
| Strands harness로 시작하고, 나중에 더 세밀한 제어가 필요할 때 내려가고 싶다 | [Strands Harness SDK로 구성하기](https://strandsagents.com/docs/user-guide/harness/composing-with-sdk/) | Strands harness는 Strands Harness SDK 위에 구축되어 있으므로, 코드를 다시 작성하지 않고도 어떤 부분이든 교체할 수 있습니다. |

Strands를 다른 프레임워크나 직접 작성한 루프와 비교하고 계신가요? [에이전트 기반 선택하기](https://strandsagents.com/docs/user-guide/migrate/choosing-an-agent-foundation/)를 참고하세요.

[퀵스타트](quickstart/python.md)Strands Harness SDK를 설치하고, 모델 프로바이더를 선택하고, Python 또는 TypeScript로 첫 에이전트를 실행하는 과정을 안내합니다.

## 구축

[도구 추가하기](tools.md)커뮤니티, 커스텀, MCP 도구로 에이전트에 기능을 부여합니다.

[장기 메모리 부여하기](memory/overview.md)세션 간에 지식을 보존하고 불러옵니다.

[구조화된 출력 반환하기](agents/structured-output.md)에이전트로부터 타입이 지정되고 스키마 검증을 거친 결과를 받습니다.

[여러 에이전트 조율하기](multi-agent/multi-agent-patterns.md)에이전트를 도구, 그래프, 스웜(swarm)으로 구성합니다.

## 실행

[프로덕션에 배포하기](deploy/operating-agents-in-production.md)Lambda, Fargate, EKS, Bedrock AgentCore 등에 배포합니다.

[에이전트 관찰하기](observability-evaluation/observability.md)실행을 추적하고, 메트릭을 읽고, 동작을 디버깅합니다.

[프로덕션 보안 적용하기](safety-security/guardrails.md)가드레일을 추가하고, PII를 마스킹하고, 메시지 히스토리의 신뢰성을 유지합니다.

## 다음 단계

기능을 만들고 계신가요? 위의 각 구축 가이드는 하나의 작업을 처음부터 끝까지 다룹니다. 특정 구성 요소가 어떻게 동작하는지 찾아봐야 할 때는 **Components** 섹션을 참고하세요. 이 섹션은 가이드의 기반이 되는 레퍼런스로, 에이전트 루프, 모델, 상태, 세션, 훅(hook), 플러그인, 개입(intervention), 음성을 다룹니다.
