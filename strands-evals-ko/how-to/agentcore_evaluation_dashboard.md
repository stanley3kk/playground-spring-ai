# AgentCore 평가 (AgentCore Evaluations)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/how-to/agentcore_evaluation_dashboard/

**한눈에 보기**

- Amazon Bedrock AgentCore Evaluations는 AWS가 관리하는 에이전트 평가 서비스로, 트레이스를 LLM-as-a-judge 평가자로 채점하고 CloudWatch 대시보드에 보여 준다.
- Strands Harness SDK의 OpenTelemetry 트레이싱이 켜진 에이전트는 애플리케이션에 평가 코드 없이도 AgentCore Evaluations로 채점할 수 있다.
- 배포된 에이전트를 관리형으로 지속 평가하려면 AgentCore Evaluations, 코드 안에서 실험·CI·커스텀 평가를 하려면 Strands Evals SDK를 고른다.
- 환경 변수만 설정하면 Strands Evals SDK의 결과도 같은 대시보드로 보낼 수 있다.

---

Amazon Bedrock AgentCore Evaluations는 에이전트 평가용 AWS 관리형 서비스다. 기본 제공 평가자와 커스텀 LLM-as-a-judge 평가자로 에이전트 트레이스(trace)를 채점하고, 프로덕션 트래픽은 지속적으로, 과거 세션은 필요할 때(on demand) 평가한다. 결과는 CloudWatch GenAI Observability 대시보드에 표시된다. Strands는 지원 프레임워크다. Strands Harness SDK의 OpenTelemetry 트레이싱으로 계측(instrument)된 에이전트가 내보내는 트레이스는 AgentCore Evaluations가 바로 채점할 수 있으므로, 애플리케이션에 평가 코드를 넣을 필요가 없다.

어디서 평가를 실행할지에 따라 둘 중 하나를 고른다.

| 선택지 | 적합한 경우 |
| --- | --- |
| **AgentCore Evaluations** | 배포된 에이전트를 관리형으로 지속 평가하고, 결과를 호스팅된 대시보드에서 보고 싶을 때 |
| **Strands Evals SDK** | 코드 안에서 평가하고 싶을 때: 로컬 실험, CI 게이트, 커스텀 평가자, 시뮬레이터, 카오스 테스트 |

설정 방법은 AWS 문서에서 처음부터 끝까지 다룬다.

- [Amazon Bedrock AgentCore Evaluations](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/evaluations.html): 서비스가 제공하는 기능과 동작 방식
- [Supported agent frameworks](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/supported-frameworks.html): Strands 및 기타 프레임워크의 계측 요구 사항
- [Built-in evaluators](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/built-in-evaluators-overview.html): 관리형 평가자 카탈로그
- [Online evaluation](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/online-evaluations.html)과 [on-demand evaluation](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/on-demand-evaluations.html): 라이브 트래픽의 지속 채점과 과거 세션 평가

## SDK 결과를 대시보드로 보내기

Strands Evals SDK가 직접 만든 결과도 같은 대시보드에 올릴 수 있다. 다음 환경 변수를 설정하면 된다.

| 환경 변수 | 역할 |
| --- | --- |
| `AGENT_OBSERVABILITY_ENABLED` | `true`이면 `Experiment`가 각 평가 결과를 CloudWatch Logs에 기록한다 |
| `EVALUATION_RESULTS_LOG_GROUP` | 결과를 기록할 대상 로그 그룹 |

평가 스크립트는 Bedrock AgentCore용 ADOT 자동 계측(auto-instrumentation)을 구성한 상태로 실행한다. 구성 방법은 [Add observability to your Amazon Bedrock AgentCore resources](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/observability-configure.html)에 나와 있다. 이렇게 하면 점수가 에이전트 트레이스와 함께 GenAI Observability 대시보드에 나타난다.

> 💡 **이해 포인트:** ADOT는 AWS Distro for OpenTelemetry의 약자로, AWS가 배포하는 OpenTelemetry 배포판이다.

## 관련 문서

- [원격 트레이스 평가(Evaluating remote traces)](trace_providers.md): 기존 CloudWatch 트레이스를 SDK 평가자로 채점
- [퀵스타트(Quickstart)](../quickstart.md): 첫 SDK 평가 실행

## 핵심 정리

- AgentCore Evaluations는 트레이스를 LLM-as-a-judge로 채점하는 AWS 관리형 평가 서비스이며, 결과는 CloudWatch GenAI Observability 대시보드에 표시된다.
- Strands 에이전트는 OpenTelemetry 트레이싱만 켜면 애플리케이션 코드 수정 없이 평가 대상이 된다.
- 온라인(지속) 평가와 온디맨드(과거 세션) 평가를 모두 지원한다.
- 관리형 지속 평가는 AgentCore, 코드 기반 실험·CI·커스텀 평가는 Strands Evals SDK가 맞다.
- `AGENT_OBSERVABILITY_ENABLED=true`와 `EVALUATION_RESULTS_LOG_GROUP`, ADOT 계측을 설정하면 SDK 결과도 같은 대시보드에 표시된다.
