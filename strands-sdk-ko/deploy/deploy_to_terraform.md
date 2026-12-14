> 원문: https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_terraform/

# Terraform으로 배포하기

Terraform은 에이전트가 실행되는 인프라를 코드로 프로비저닝하므로, 클라우드 프로바이더가 달라도 각 배포가 일관되고 반복 가능합니다. 이 가이드는 하나의 Terraform 워크플로로 컨테이너화된 Strands 에이전트를 배포하며, 네 가지 대상마다 탭이 있습니다.

-   **AWS App Runner**: 자동으로 확장되는 컨테이너화된 웹 서비스
-   **AWS Lambda**: 이벤트 기반 워크로드를 위한 서버리스 호출
-   **Google Cloud Run**: 관리형 서버리스 컨테이너
-   **Azure Container Instances**: 퍼블릭 엔드포인트가 있는 단일 컨테이너

아래 탭에서 대상을 선택하고 처음부터 끝까지 같은 단계를 따라 하세요. 각 대상 뒤에 있는 에이전트는 이미 만들어 둔 그 에이전트이며, 바뀌는 것은 에이전트를 감싸는 패키징뿐입니다.

## 사전 요구 사항

-   **Docker 배포 가이드를 완료해야 합니다** - 진행하기 전에 동작하는 컨테이너화된 에이전트가 필요합니다.
    -   [Python Docker 가이드](deploy_to_docker/python.md)
    -   [TypeScript Docker 가이드](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_docker/typescript/)
-   [Terraform](https://www.terraform.io/downloads.html) 설치
-   클라우드 프로바이더 CLI 설정:
    -   AWS: [AWS CLI 자격 증명](https://docs.aws.amazon.com/cli/latest/userguide/cli-chap-getting-started.html)
    -   GCP: [gcloud CLI](https://cloud.google.com/sdk/docs/install)
    -   Azure: [Azure CLI](https://docs.microsoft.com/en-us/cli/azure/install-azure-cli)

## 1단계: 컨테이너 레지스트리 배포

클라우드 배포를 하려면 컨테이너화된 에이전트를 컨테이너 레지스트리에서 사용할 수 있어야 합니다. 아래 내용은 [Docker 배포 가이드](deploy_to_docker.md)를 완료했고 이미지를 해당 레지스트리에 푸시했다고 가정합니다.

**Docker 튜토리얼 프로젝트 구조:**

프로젝트 구조(Python):

```plaintext
my-python-app/
├── agent.py                # FastAPI application (from Docker tutorial)
├── Dockerfile              # Container configuration (from Docker tutorial)
├── pyproject.toml          # Created by uv init
├── uv.lock                 # Created automatically by uv
```

프로젝트 구조(TypeScript):

```plaintext
my-typescript-app/
├── index.ts                # Express application (from Docker tutorial)
├── Dockerfile              # Container configuration (from Docker tutorial)
├── package.json            # Created by npm init
├── tsconfig.json           # TypeScript configuration
├── package-lock.json       # Created automatically by npm
```

**배포 대상별 Docker 설정**
**▶ AWS App Runner**
**이미지 요구 사항:**

-   표준 Docker 이미지를 지원합니다.

**컨테이너 레지스트리 요구 사항:**

-   Amazon Elastic Container Registry ([Docker 이미지를 ECR에 푸시하는 방법은 문서 참조](https://docs.aws.amazon.com/AmazonECR/latest/userguide/docker-push-ecr-image.html))

**Docker 배포 가이드에서 수정할 사항:**

-   특별한 베이스 이미지가 필요하지 않습니다(표준 Docker 이미지가 동작합니다).
-   앱이 8080 포트에서 수신하도록 하세요(또는 terraform에서 포트를 설정하세요).
-   빌드 명령: `docker build --platform linux/amd64 -t my-agent .`
**▶ AWS Lambda**
**이미지 요구 사항:**

-   Lambda와 호환되는 베이스 이미지를 사용해야 합니다.
    -   Python: `public.ecr.aws/lambda/python:3.11`
    -   TypeScript/Node.js: `public.ecr.aws/lambda/nodejs:20`

**컨테이너 레지스트리 요구 사항:**

-   Amazon Elastic Container Registry ([Docker 이미지를 ECR에 푸시하는 방법은 문서 참조](https://docs.aws.amazon.com/AmazonECR/latest/userguide/docker-push-ecr-image.html))

**Docker 배포 가이드에서 수정할 사항:**

-   Dockerfile의 베이스 이미지를 Lambda와 호환되는 버전으로 변경합니다.
-   CMD를 Lambda 핸들러 형식으로 변경합니다: `CMD ["index.handler"]` 또는 `CMD ["app.lambda_handler"]`
-   Lambda용 플래그로 빌드합니다: `docker build --platform linux/amd64 --provenance=false --sbom=false -t my-agent .`
-   코드에 Lambda 핸들러를 추가합니다.
    -   **Python FastAPI(권장):** [Mangum](https://mangum.io/)을 사용합니다: `lambda_handler = Mangum(app)`
    -   **수동 핸들러:** `(event, context)` 매개변수를 받고 Lambda와 호환되는 응답을 반환합니다.

**Lambda 핸들러 예제:**

Mangum을 사용하는 Python:

```python
from mangum import Mangum
from your_app import app  # Your existing FastAPI app

lambda_handler = Mangum(app)
```

Python:

```python
def lambda_handler(event, context):
    # Your existing agent logic here
    return {
        'statusCode': 200,
        'body': json.dumps({'message': 'Agent response'})
    }
```
**▶ Google Cloud Run**
**이미지 요구 사항:**

-   표준 Docker 이미지를 지원합니다.

**컨테이너 레지스트리 요구 사항:**

-   Google Artifact Registry ([Docker 이미지를 GAR에 푸시하는 방법은 문서 참조](https://cloud.google.com/container-registry/docs/pushing-and-pulling))

**Docker 배포 가이드에서 수정할 사항:**

-   특별한 베이스 이미지가 필요하지 않습니다(표준 Docker 이미지가 동작합니다).
-   앱이 `PORT` 환경 변수로 지정된 포트에서 수신하도록 하세요.
-   빌드 명령: `docker build --platform linux/amd64 -t my-agent .`
**▶ Azure Container Instances**
**이미지 요구 사항:**

-   표준 Docker 이미지를 지원합니다.

**컨테이너 레지스트리 요구 사항:**

-   Azure Container Registry ([Docker 이미지를 ACR에 푸시하는 방법은 문서 참조](https://docs.microsoft.com/en-us/azure/container-registry/container-registry-get-started-docker-cli))

**Docker 배포 가이드에서 수정할 사항:**

-   특별한 베이스 이미지가 필요하지 않습니다(표준 Docker 이미지가 동작합니다).
-   앱이 올바른 포트(보통 8080)를 노출하도록 하세요.
-   빌드 명령: `docker build --platform linux/amd64 -t my-agent .`
## 2단계: 클라우드 배포 설정

`terraform` 디렉터리를 만들고 그 안에 파일 세 개를 추가합니다. `main.tf`는 인프라를 정의하고, `variables.tf`는 입력값을 선언하며, `outputs.tf`는 배포된 URL을 노출합니다.

```bash
mkdir terraform
cd terraform
```
**▶ AWS App Runner**
`main.tf` 만들기

```hcl
terraform {
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
  }
}

provider "aws" {
  region = var.aws_region
}

resource "aws_iam_role" "apprunner_ecr_access_role" {
  name = "apprunner-ecr-access-role"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Action = "sts:AssumeRole"
        Effect = "Allow"
        Principal = {
          Service = "build.apprunner.amazonaws.com"
        }
      }
    ]
  })
}

resource "aws_iam_role_policy_attachment" "apprunner_ecr_access_policy" {
  role       = aws_iam_role.apprunner_ecr_access_role.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AWSAppRunnerServicePolicyForECRAccess"
}

resource "aws_apprunner_service" "agent" {
  service_name = "strands-agent"

  source_configuration {
    image_repository {
      image_identifier      = var.agent_image
      image_configuration {
        port = "8080"
        runtime_environment_variables = {
          OPENAI_API_KEY = var.openai_api_key
        }
      }
      image_repository_type = "ECR"
    }
    auto_deployments_enabled = false
    authentication_configuration {
      access_role_arn = aws_iam_role.apprunner_ecr_access_role.arn
    }
  }

  instance_configuration {
    cpu    = "0.25 vCPU"
    memory = "0.5 GB"
  }
}
```

`variables.tf` 만들기

```hcl
variable "aws_region" {
  description = "AWS region"
  type        = string
  default     = "us-east-1"
}

variable "agent_image" {
  description = "Container image for Strands agent"
  type        = string
}

variable "openai_api_key" {
  description = "OpenAI API key"
  type        = string
  sensitive   = true
}
```

`outputs.tf` 만들기

```hcl
output "agent_url" {
  description = "AWS App Runner service URL"
  value       = aws_apprunner_service.agent.service_url
}
```
**▶ AWS Lambda**
`main.tf` 만들기

```hcl
terraform {
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
  }
}

provider "aws" {
  region = var.aws_region
}

resource "aws_lambda_function" "agent" {
  function_name = "strands-agent"
  role          = aws_iam_role.lambda.arn
  image_uri     = var.agent_image
  package_type  = "Image"
  architectures = ["x86_64"]
  timeout       = 30
  memory_size   = 512

  environment {
    variables = {
      OPENAI_API_KEY = var.openai_api_key
    }
  }
}

resource "aws_lambda_function_url" "agent" {
  function_name      = aws_lambda_function.agent.function_name
  authorization_type = "NONE"
}

resource "aws_iam_role" "lambda" {
  name = "strands-agent-lambda-role"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Action = "sts:AssumeRole"
      Effect = "Allow"
      Principal = {
        Service = "lambda.amazonaws.com"
      }
    }]
  })
}

resource "aws_iam_role_policy_attachment" "lambda" {
  role       = aws_iam_role.lambda.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AWSLambdaBasicExecutionRole"
}
```

`variables.tf` 만들기

```hcl
variable "aws_region" {
  description = "AWS region"
  type        = string
  default     = "us-east-1"
}

variable "agent_image" {
  description = "Container image for Strands agent"
  type        = string
}

variable "openai_api_key" {
  description = "OpenAI API key"
  type        = string
  sensitive   = true
}
```

`outputs.tf` 만들기

```hcl
output "agent_url" {
  description = "AWS Lambda function URL"
  value       = aws_lambda_function_url.agent.function_url
}
```
**▶ Google Cloud Run**
`main.tf` 만들기

```hcl
terraform {
  required_providers {
    google = {
      source  = "hashicorp/google"
      version = "~> 4.0"
    }
  }
}

provider "google" {
  project = var.gcp_project
  region  = var.gcp_region
}

resource "google_cloud_run_service" "agent" {
  name     = "strands-agent"
  location = var.gcp_region

  template {
    spec {
      containers {
        image = var.agent_image
        env {
          name  = "OPENAI_API_KEY"
          value = var.openai_api_key
        }
      }
    }
  }
}

resource "google_cloud_run_service_iam_member" "public" {
  service  = google_cloud_run_service.agent.name
  location = google_cloud_run_service.agent.location
  role     = "roles/run.invoker"
  member   = "allUsers"
}
```

`variables.tf` 만들기

```hcl
variable "gcp_project" {
  description = "GCP project ID"
  type        = string
}

variable "gcp_region" {
  description = "GCP region"
  type        = string
  default     = "us-central1"
}

variable "agent_image" {
  description = "Container image for Strands agent"
  type        = string
}

variable "openai_api_key" {
  description = "OpenAI API key"
  type        = string
  sensitive   = true
}
```

`outputs.tf` 만들기

```hcl
output "agent_url" {
  description = "Google Cloud Run service URL"
  value       = google_cloud_run_service.agent.status[0].url
}
```
**▶ Azure Container Instances**
`main.tf` 만들기

```hcl
terraform {
  required_providers {
    azurerm = {
      source  = "hashicorp/azurerm"
      version = "~> 3.0"
    }
  }
}

provider "azurerm" {
  features {}
}

data "azurerm_container_registry" "acr" {
  name                = var.acr_name
  resource_group_name = var.acr_resource_group
}

resource "azurerm_resource_group" "main" {
  name     = "strands-agent"
  location = var.azure_location
}

resource "azurerm_container_group" "agent" {
  name                = "strands-agent"
  location            = azurerm_resource_group.main.location
  resource_group_name = azurerm_resource_group.main.name
  ip_address_type     = "Public"
  os_type             = "Linux"

  image_registry_credential {
    server   = "${var.acr_name}.azurecr.io"
    username = var.acr_name
    password = data.azurerm_container_registry.acr.admin_password
  }

  container {
    name   = "agent"
    image  = var.agent_image
    cpu    = "0.5"
    memory = "1.5"

    ports {
      port = 8080
    }

    environment_variables = {
      OPENAI_API_KEY = var.openai_api_key
    }
  }
}
```

`variables.tf` 만들기

```hcl
variable "azure_location" {
  description = "Azure location"
  type        = string
  default     = "East US"
}

variable "agent_image" {
  description = "Container image for Strands agent"
  type        = string
}

variable "openai_api_key" {
  description = "OpenAI API key"
  type        = string
  sensitive   = true
}

variable "acr_name" {
  description = "Azure Container Registry name"
  type        = string
}

variable "acr_resource_group" {
  description = "Azure Container Registry resource group"
  type        = string
}
```

`outputs.tf` 만들기

```hcl
output "agent_url" {
  description = "Azure Container Instance URL"
  value       = "http://${azurerm_container_group.agent.ip_address}:8080"
}
```
## 3단계: 변수 설정

선택한 프로바이더에 맞는 값으로 `terraform/terraform.tfvars`를 만듭니다.
**▶ AWS App Runner**
```hcl
agent_image = "your-account.dkr.ecr.us-east-1.amazonaws.com/my-image:latest"
openai_api_key = "<your-openai-api-key>"
```

이 예제는 OpenAI를 사용하지만, 지원되는 어떤 모델 프로바이더(model provider)든 설정할 수 있습니다. 지원되는 모든 모델 프로바이더는 [Strands 문서](https://strandsagents.com/latest/documentation/docs/user-guide/sdk/model-providers)를 참고하세요.

**참고:** Bedrock 모델 프로바이더의 자격 증명은 App Runner의 IAM 역할을 통해 자동으로 전달되므로 Terraform에서 지정하지 않습니다.
**▶ AWS Lambda**
```hcl
agent_image = "your-account.dkr.ecr.us-east-1.amazonaws.com/my-image:latest"
openai_api_key = "<your-openai-api-key>"
```

이 예제는 OpenAI를 사용하지만, 지원되는 어떤 모델 프로바이더(model provider)든 설정할 수 있습니다. 지원되는 모든 모델 프로바이더는 [Strands 문서](https://strandsagents.com/latest/documentation/docs/user-guide/sdk/model-providers)를 참고하세요.

**참고:** Bedrock 모델 프로바이더의 자격 증명은 Lambda의 IAM 역할을 통해 자동으로 전달되므로 Terraform에서 지정하지 않습니다.
**▶ Google Cloud Run**
```hcl
gcp_project = "your-project-id"
agent_image = "gcr.io/your-project/my-image:latest"
openai_api_key = "<your-openai-api-key>"
```

이 예제는 OpenAI를 사용하지만, 지원되는 어떤 모델 프로바이더(model provider)든 설정할 수 있습니다. 지원되는 모든 모델 프로바이더는 [Strands 문서](https://strandsagents.com/latest/documentation/docs/user-guide/sdk/model-providers)를 참고하세요. 대신 Bedrock을 사용하려면 `main.tf`에서 AWS 자격 증명을 환경 변수로 전달합니다.

```hcl
aws_access_key_id = "<your-aws-access-key-id>"
aws_secret_access_key = "<your-aws-secret-key>"
```
**▶ Azure Container Instances**
```hcl
agent_image = "your-registry.azurecr.io/my-image:latest"
openai_api_key = "<your-openai-api-key>"
acr_name = "<your-registry>"
acr_resource_group = "<your-resource-group>"
```

이 예제는 OpenAI를 사용하지만, 지원되는 어떤 모델 프로바이더(model provider)든 설정할 수 있습니다. 지원되는 모든 모델 프로바이더는 [Strands 문서](https://strandsagents.com/latest/documentation/docs/user-guide/sdk/model-providers)를 참고하세요. 대신 Bedrock을 사용하려면 `main.tf`에서 AWS 자격 증명을 환경 변수로 전달합니다.

```hcl
aws_access_key_id = "<your-aws-access-key-id>"
aws_secret_access_key = "<your-aws-secret-key>"
```
## 4단계: 인프라 배포

```bash
# Initialize Terraform
terraform init

# Review the deployment plan
terraform plan

# Deploy the infrastructure
terraform apply

# Get the endpoints
terraform output
```

## 5단계: 배포 테스트

출력된 URL로 엔드포인트를 테스트합니다.

```bash
# Health check
curl http://<your-service-url>/ping

# Test agent invocation
curl -X POST http://<your-service-url>/invocations \
  -H "Content-Type: application/json" \
  -d '{"input": {"prompt": "What is artificial intelligence?"}}'
```

## 6단계: 변경 사항 반영

코드를 변경했다면 이미지를 다시 빌드하고 다시 적용합니다.

```bash
# Rebuild and push image
docker build -t <your-registry>/my-image:latest .
docker push <your-registry>/my-image:latest

# Update infrastructure
terraform apply
```

## 정리

작업이 끝나면 인프라를 삭제합니다.

```bash
terraform destroy
```

## 추가 리소스

-   [Strands Docker 배포 문서](deploy_to_docker.md)
-   [Terraform 문서](https://www.terraform.io/docs/)
-   [Terraform AWS 프로바이더](https://registry.terraform.io/providers/hashicorp/aws/latest/docs)
-   [Terraform Google 프로바이더](https://registry.terraform.io/providers/hashicorp/google/latest/docs)
-   [Terraform Azure 프로바이더](https://registry.terraform.io/providers/hashicorp/azurerm/latest/docs)

## 관련 페이지

- [Kubernetes에 배포하기](deploy_to_kubernetes.md) (공유 태그 1개)
- [프로덕션에 배포하기](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy/) (공유 태그 1개)
- [AWS용 Nx 플러그인으로 배포하기](deploy_with_nx_plugin_for_aws.md) (공유 태그 1개)
- [Strands 에이전트를 Docker에 배포하기](deploy_to_docker.md) (공유 태그 1개)
- [Python을 Docker에 배포하기](deploy_to_docker/python.md) (공유 태그 1개)
- [TypeScript를 Docker에 배포하기](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_docker/typescript/) (공유 태그 1개)
- [Strands Agents SDK 에이전트를 Amazon EC2에 배포하기](deploy_to_amazon_ec2.md) (공유 태그 1개)
- [Strands Agents SDK 에이전트를 Amazon EKS에 배포하기](deploy_to_amazon_eks.md) (공유 태그 1개)
- [Strands Agents SDK 에이전트를 AWS App Runner에 배포하기](deploy_to_aws_apprunner.md) (공유 태그 1개)
- [Strands Agents SDK 에이전트를 AWS Fargate에 배포하기](deploy_to_aws_fargate.md) (공유 태그 1개)
