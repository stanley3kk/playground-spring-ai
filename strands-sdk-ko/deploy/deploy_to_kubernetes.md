> 원문: https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_kubernetes/

# Kubernetes에 배포하기

이 가이드는 로컬 및 클라우드 개발 환경에서 Kind(Kubernetes in Docker)를 사용해 컨테이너화된 Strands 에이전트를 Kubernetes에 배포하는 방법을 다룹니다.

## 사전 요구 사항

-   **Docker 배포 가이드를 완료해야 합니다** - 진행하기 전에 동작하는 컨테이너화된 에이전트가 있어야 합니다.
    -   [Python Docker 가이드](deploy_to_docker/python.md)
    -   [TypeScript Docker 가이드](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_docker/typescript/)
-   [Kind](https://kind.sigs.k8s.io/docs/user/quick-start/) 설치
-   [kubectl](https://kubernetes.io/docs/tasks/tools/) 설치

## 1단계: Kind 클러스터 설정

Kind 클러스터를 생성합니다.

```bash
kind create cluster --name my-cluster
```

클러스터가 실행 중인지 확인합니다.

```bash
kubectl get nodes
```

## 2단계: Kubernetes 매니페스트 만들기

아래 내용은 [Docker 배포 가이드](deploy_to_docker.md)를 완료했고 다음과 같은 파일 구조를 가지고 있다고 가정합니다.

프로젝트 구조(Python):

```plaintext
my-python-app/
├── agent.py                # FastAPI application (from Docker tutorial)
├── Dockerfile              # Container configuration (from Docker tutorial)
├── pyproject.toml          # Created by uv init
└── uv.lock                 # Created automatically by uv
```

프로젝트 구조(TypeScript):

```plaintext
my-typescript-app/
├── index.ts                # Express application (from Docker tutorial)
├── Dockerfile              # Container configuration (from Docker tutorial)
├── package.json            # Created by npm init
├── tsconfig.json           # TypeScript configuration
└── package-lock.json       # Created automatically by npm
```

프로젝트에 k8s-deployment.yaml을 추가합니다.

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: my-app
spec:
  replicas: 1
  selector:
    matchLabels:
      app: my-app
  template:
    metadata:
      labels:
        app: my-app
    spec:
      containers:
      - name: my-app
        image: my-image:latest
        imagePullPolicy: Never
        ports:
        - containerPort: 8080
        env:
        - name: OPENAI_API_KEY
          value: "<your-api-key>"
---
apiVersion: v1
kind: Service
metadata:
  name: my-service
spec:
  selector:
    app: my-app
  ports:
  - port: 8080
    targetPort: 8080
  type: NodePort
```

이 k8s-deployment.yaml 예제는 OpenAI를 사용하지만, 지원되는 어떤 모델 프로바이더(model provider)든 설정할 수 있습니다. 지원되는 모든 모델 프로바이더는 [Strands 문서](https://strandsagents.com/latest/documentation/docs/user-guide/sdk/model-providers)를 참고하세요. 예를 들어 AWS 자격 증명을 포함하려면 다음과 같이 합니다.

```yaml
env:
  - name: AWS_ACCESS_KEY_ID
    value: "<your-access-key-id>"
  - name: AWS_SECRET_ACCESS_KEY
    value: "<your-secret-access-id>"
  - name: AWS_REGION
    value: "us-east-1"
```

## 3단계: Kubernetes에 배포

Docker 이미지를 빌드하고 클러스터에 로드합니다.

```bash
docker build -t my-image:latest .
kind load docker-image my-image:latest --name my-cluster
```

Kubernetes 매니페스트를 적용합니다.

```bash
kubectl apply -f k8s-deployment.yaml
```

배포를 확인합니다.

```bash
kubectl get pods
kubectl get services
```

## 4단계: 배포 테스트

포트 포워딩으로 서비스에 접근합니다.

```bash
kubectl port-forward svc/my-service 8080:8080
```

엔드포인트를 테스트합니다.

```bash
# Health check
curl http://localhost:8080/ping

# Test agent invocation
curl -X POST http://localhost:8080/invocations \
  -H "Content-Type: application/json" \
  -d '{"input": {"prompt": "What is artificial intelligence?"}}'
```

## 5단계: 변경 사항 반영

코드를 수정했다면 다음과 같이 다시 배포합니다.

```bash
# Rebuild image
docker build -t my-image:latest .

# Load into cluster
kind load docker-image my-image:latest --name my-cluster

# Restart deployment
kubectl rollout restart deployment my-app
```

## 정리

작업이 끝나면 Kind 클러스터를 삭제합니다.

```bash
kind delete cluster --name my-cluster
```

## 선택 사항: 클라우드 호스팅 Kubernetes에 배포

Kind에서 애플리케이션이 로컬로 잘 동작하면 어떤 클라우드 호스팅 Kubernetes 클러스터에도 배포할 수 있습니다.

예시로 [Strands 에이전트를 Amazon EKS에 배포하기](https://strandsagents.com/latest/documentation/docs/user-guide/sdk/deploy/deploy_to_amazon_eks/) 문서를 참고하세요.

### 1단계: 컨테이너를 레지스트리에 푸시

이미지를 컨테이너 레지스트리에 푸시합니다.

```bash
# Tag and push to your registry (Docker Hub, ECR, GCR, etc.)
docker tag my-image:latest <registry-url>/my-image:latest
docker push <registry-url>/my-image:latest
```

### 2단계: 배포 설정 업데이트

클라우드 배포를 위해 `k8s-deployment.yaml`을 업데이트합니다.

```yaml
# Change image pull policy from:
imagePullPolicy: Never
# To:
imagePullPolicy: Always

# Change image URL from:
image: my-image:latest
# To:
image: <registry-url>/my-image:latest

# Change service type from:
type: NodePort
# To:
type: LoadBalancer
```

### 3단계: 클라우드 클러스터에 적용

```bash
# Connect to your cloud cluster (varies by provider)
kubectl config use-context <cloud-context>

# Deploy your application
kubectl apply -f k8s-deployment.yaml
```

## 추가 리소스

-   [Docker 문서](https://docs.docker.com/)
-   [Strands Docker 배포 문서](deploy_to_docker.md)
-   [Kubernetes 문서](https://kubernetes.io/docs/)
-   [Kubectl 레퍼런스](https://kubernetes.io/docs/reference/kubectl/)
-   [Kubernetes Deployment 가이드](https://kubernetes.io/docs/concepts/workloads/controllers/deployment/)

## 관련 페이지

- [프로덕션에 배포하기](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy/) (공유 태그 1개)
- [Terraform으로 배포하기](deploy_to_terraform.md) (공유 태그 1개)
- [AWS용 Nx 플러그인으로 배포하기](deploy_with_nx_plugin_for_aws.md) (공유 태그 1개)
- [Strands 에이전트를 Docker에 배포하기](deploy_to_docker.md) (공유 태그 1개)
- [Python을 Docker에 배포하기](deploy_to_docker/python.md) (공유 태그 1개)
- [TypeScript를 Docker에 배포하기](https://strandsagents.com/docs/user-guide/sdk/deploy/deploy_to_docker/typescript/) (공유 태그 1개)
- [Strands Agents SDK 에이전트를 Amazon EC2에 배포하기](deploy_to_amazon_ec2.md) (공유 태그 1개)
- [Strands Agents SDK 에이전트를 Amazon EKS에 배포하기](deploy_to_amazon_eks.md) (공유 태그 1개)
- [Strands Agents SDK 에이전트를 AWS App Runner에 배포하기](deploy_to_aws_apprunner.md) (공유 태그 1개)
- [Strands Agents SDK 에이전트를 AWS Fargate에 배포하기](deploy_to_aws_fargate.md) (공유 태그 1개)
