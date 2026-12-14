> 원문: https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_with_nx_plugin_for_aws/

# Nx Plugin for AWS로 배포하기

[Nx](https://nx.dev/)는 여러 프로젝트로 구성된 워크스페이스를 관리하기 위한 빌드 시스템이자 모노레포 도구입니다. [Nx Plugin for AWS](https://awslabs.github.io/nx-plugin-for-aws/)는 Strands 에이전트, API, React 웹사이트, MCP 서버 등을 스캐폴딩하는 제너레이터(generator)로 Nx를 확장하며, 코드형 인프라(IaC), 패키징, 배포 구성이 함께 포함됩니다. Python과 TypeScript를 모두 지원하고, 인프라 관리에는 [AWS CDK](https://docs.aws.amazon.com/cdk/) 또는 [Terraform](https://developer.hashicorp.com/terraform) 중에서 선택할 수 있습니다.

Nx Plugin for AWS를 사용하면 Dockerfile, 인프라 정의, 배포 파이프라인을 직접 구성할 필요가 없습니다. 제너레이터가 이를 처리해 주며, 생성된 코드는 필요에 맞게 수정할 수 있습니다.

## 사전 요구 사항

-   [Node.js](https://nodejs.org/) (v22 이상)
-   패키지 매니저: [pnpm](https://pnpm.io/), [yarn](https://yarnpkg.com/), [npm](https://www.npmjs.com/), [bun](https://bun.sh/) 중 하나
-   [UV](https://docs.astral.sh/uv/) (Python 에이전트용)
-   자격 증명이 설정된 [AWS CLI](https://docs.aws.amazon.com/cli/latest/userguide/getting-started-install.html)
-   [Terraform CLI](https://developer.hashicorp.com/terraform/install) (IaC 프로바이더로 Terraform을 사용하는 경우)

참고

아래 예제는 [pnpm](https://pnpm.io/)을 사용하지만 npm, yarn, bun도 지원합니다. 다른 패키지 매니저의 명령은 [빠른 시작 가이드](https://awslabs.github.io/nx-plugin-for-aws/en/get_started/quick-start/)를 참고하세요.

## 1단계: Nx 워크스페이스 만들기

`@aws/nx-plugin` 프리셋으로 새 Nx 워크스페이스를 만듭니다.

```bash
pnpm create @aws/nx-workspace my-agent-project
```

코드형 인프라(IaC) 프로바이더로 **CDK** 또는 **Terraform** 중 하나를 선택하라는 프롬프트가 표시됩니다. 이 선택은 워크스페이스 내에서 생성되는 모든 인프라의 기본값이 됩니다. 자세한 내용은 [빠른 시작 가이드](https://awslabs.github.io/nx-plugin-for-aws/en/get_started/quick-start/)를 참고하세요.

## 2단계: Strands 에이전트 추가
먼저 에이전트를 호스팅할 Python 프로젝트를 생성합니다.

```bash
pnpm nx g @aws/nx-plugin:py#project
```

그런 다음 프로젝트에 Strands 에이전트를 추가합니다.

```bash
pnpm nx g @aws/nx-plugin:py#agent
```

프롬프트에 따라 프로젝트, 에이전트 이름, 인증 방식, 컴퓨트 유형을 선택합니다. 제너레이터 옵션과 출력에 대한 자세한 내용은 [Python Strands 에이전트 가이드](https://awslabs.github.io/nx-plugin-for-aws/en/guides/py-agent/)를 참고하세요.

제너레이터는 에이전트 코드, 인프라 정의, Dockerfile, 그리고 [Amazon Bedrock AgentCore Runtime](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/)을 대상으로 하는 배포 구성을 스캐폴딩합니다.

## 3단계: 인프라 추가

선택한 IaC 프로바이더용 인프라 프로젝트를 생성합니다.
**▶ CDK**
```bash
pnpm nx g @aws/nx-plugin:ts#infra --name infra
```

그런 다음 `packages/infra/src/stacks/application-stack.ts`를 열어 에이전트용으로 생성된 construct를 인스턴스화합니다.

```typescript
import { Stack, StackProps } from 'aws-cdk-lib';
import { MyAgent } from ':my-agent-project/common-constructs';
import { Construct } from 'constructs';

export class ApplicationStack extends Stack {
  constructor(scope: Construct, id: string, props?: StackProps) {
    super(scope, id, props);

    new MyAgent(this, 'MyAgent');
  }
}
```

`MyAgent`는 2단계에서 선택한 이름을 기반으로 에이전트에 대해 생성된 construct 이름으로 바꾸세요.
**▶ Terraform**
```bash
pnpm nx g @aws/nx-plugin:terraform#project --name infra
```

그런 다음 `packages/infra/src/main.tf`를 열어 에이전트용으로 생성된 모듈을 추가합니다.

```hcl
module "my_agent" {
  source = "../../common/terraform/src/app/agents/my-agent"
}
```

`my-agent`는 2단계에서 선택한 이름을 기반으로 에이전트에 대해 생성된 모듈 이름으로 바꾸세요.
## 4단계: 빌드 및 배포

워크스페이스의 모든 프로젝트를 빌드합니다.

```bash
pnpm build
```

그런 다음 배포합니다.

```bash
pnpm nx deploy infra
```

Nx Plugin은 에이전트 컨테이너화, 필요한 AWS 리소스 프로비저닝, [Amazon Bedrock AgentCore Runtime](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/)으로의 배포를 처리합니다. 빌드 및 배포 워크플로의 전체 과정은 [빠른 시작 가이드](https://awslabs.github.io/nx-plugin-for-aws/en/get_started/quick-start/)를 따라 진행하세요.

에이전트 그 이상

Nx Plugin for AWS는 API(tRPC, FastAPI, Smithy), React 웹사이트, MCP 서버도 생성할 수 있습니다. [connection 제너레이터](https://awslabs.github.io/nx-plugin-for-aws/en/guides/connection/)를 사용하면 이러한 컴포넌트들을 서로 연결할 수 있습니다. 예를 들어 React 프런트엔드를 Strands 에이전트에 연결하거나 에이전트를 MCP 서버에 연결할 수 있습니다. 또한 이 플러그인은 `nx serve-local` 명령을 통한 핫 리로드 기반 로컬 개발을 지원하며, 연결된 모든 컴포넌트(웹사이트, API, 에이전트, MCP 서버)를 로컬에서 함께 실행합니다.

Nx Plugin for AWS에는 [MCP 서버](https://awslabs.github.io/nx-plugin-for-aws/en/get_started/building-with-ai/)도 포함되어 있어, 자주 쓰는 AI 어시스턴트와 함께 사용하면 스캐폴딩과 개발 속도를 높일 수 있습니다.

## 추가 자료

-   [Nx Plugin for AWS 문서](https://awslabs.github.io/nx-plugin-for-aws/)
-   [Python Strands 에이전트 가이드](https://awslabs.github.io/nx-plugin-for-aws/en/guides/py-agent/)
-   [TypeScript Strands 에이전트 가이드](https://awslabs.github.io/nx-plugin-for-aws/en/guides/ts-agent/)
-   [Nx Plugin for AWS 빠른 시작](https://awslabs.github.io/nx-plugin-for-aws/en/get_started/quick-start/)

## 관련 페이지

- [Kubernetes에 배포하기](deploy_to_kubernetes.md) (공유 태그 1개)
- [프로덕션에 배포하기](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy/) (공유 태그 1개)
- [Terraform에 배포하기](deploy_to_terraform.md) (공유 태그 1개)
- [Strands Agents를 Docker에 배포하기](deploy_to_docker.md) (공유 태그 1개)
- [Docker에 Python 배포](deploy_to_docker/python.md) (공유 태그 1개)
- [Docker에 TypeScript 배포](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_docker/typescript/) (공유 태그 1개)
- [Strands Agents SDK 에이전트를 Amazon EC2에 배포하기](deploy_to_amazon_ec2.md) (공유 태그 1개)
- [Strands Agents SDK 에이전트를 Amazon EKS에 배포하기](deploy_to_amazon_eks.md) (공유 태그 1개)
- [Strands Agents SDK 에이전트를 AWS App Runner에 배포하기](deploy_to_aws_apprunner.md) (공유 태그 1개)
- [Strands Agents SDK 에이전트를 AWS Fargate에 배포하기](deploy_to_aws_fargate.md) (공유 태그 1개)
