> 원문: https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_bedrock_agentcore/

# Amazon Bedrock AgentCore Runtime에 배포하기

Amazon Bedrock AgentCore Runtime은 Strands Agents, LangChain, LangGraph, CrewAI를 비롯한 어떤 프레임워크로 만든 에이전트든 배포하고 확장할 수 있는 서버리스 런타임입니다. 모든 프로토콜(MCP, A2A)과 모든 프로바이더의 모델(Amazon Bedrock, OpenAI, Gemini)을 지원하며, 멀티모달, 실시간, 장시간 실행 에이전트를 모두 실행합니다.

각 사용자 세션(session)은 전용 microVM을 할당받으므로, 사용자 간에 상태와 권한이 필요한 작업이 격리됩니다. 세션은 유지되고, 런타임은 몇 초 만에 수천 개의 동시 세션으로 확장되며, 프로비저닝한 인프라가 아니라 실제 사용량에 대해서만 비용을 지불합니다. AgentCore Identity를 통해 Amazon Cognito, Microsoft Entra ID, Okta 같은 ID 프로바이더와 Google, GitHub 같은 OAuth 프로바이더와 통합되므로, 별도의 보안 인프라를 직접 구축하지 않고도 OAuth 토큰, API 키, IAM 역할로 인증할 수 있습니다.

## 사전 요구 사항

시작하기 전에 다음이 필요합니다.

-   적절한 [권한](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/runtime-permissions.html)을 가진 AWS 계정
-   Python 3.10 이상 또는 Node.js 22 이상
-   선택 사항: 컨테이너 엔진(Docker, Finch, Podman) - 로컬 테스트와 고급 배포 시나리오에서만 필요합니다

---

## 언어 선택

계속하려면 에이전트를 작성한 언어를 선택하십시오.

[Python 배포](deploy_to_bedrock_agentcore/python.md)Python Strands 에이전트를 AgentCore Runtime에 배포합니다!

[TypeScript 배포](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_bedrock_agentcore/typescript/)TypeScript Strands 에이전트를 AgentCore Runtime에 배포합니다!

## 추가 자료

-   [Amazon Bedrock AgentCore Runtime 문서](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/what-is-bedrock-agentcore.html)
-   [Strands 문서](https://strandsagents.com/latest/)
-   [AWS IAM 문서](https://docs.aws.amazon.com/IAM/latest/UserGuide/introduction.html)
-   [Docker 문서](https://docs.docker.com/)
-   [Amazon Bedrock AgentCore Observability](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/observability.html)

## 관련 페이지

- [Python Deployment to Amazon Bedrock AgentCore Runtime](deploy_to_bedrock_agentcore/python.md) (공유 태그 4개)
- [TypeScript Deployment to Amazon Bedrock AgentCore Runtime](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_bedrock_agentcore/typescript/) (공유 태그 4개)
- [AgentCore evaluations](https://strandsagents.com/docs/user-guide/evals-sdk/how-to/agentcore_evaluation_dashboard/) (공유 태그 3개)
- [Deploying Strands Agents SDK Agents to Amazon EC2](deploy_to_amazon_ec2.md) (공유 태그 2개)
- [Deploying Strands Agents SDK Agents to Amazon EKS](deploy_to_amazon_eks.md) (공유 태그 2개)
- [Deploying Strands Agents SDK Agents to AWS App Runner](deploy_to_aws_apprunner.md) (공유 태그 2개)
- [Deploying Strands Agents SDK Agents to AWS Fargate](deploy_to_aws_fargate.md) (공유 태그 2개)
- [Deploying Strands Agents SDK Agents to AWS Lambda](deploy_to_aws_lambda.md) (공유 태그 2개)
- [Guardrails](../safety-security/guardrails.md) (공유 태그 2개)
- [Bedrock Nova Sonic](../bidi/models/bedrock.md) (공유 태그 2개)
