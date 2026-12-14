# Strands Agents Harness SDK 한글 학습 문서

원문 https://strandsagents.com/docs/user-guide/sdk/ 의 각 페이지를 한국어로 옮긴 문서입니다. 목차는 원문 사이트의 사이드바 순서를 따릅니다. Python 기준으로 정리했으며(TypeScript 예제·전용 페이지는 제외), 코드 예제는 원문 그대로 두었고, 각 문서 맨 위에 원문 링크가 있습니다.

## 1. 시작하기

- [Strands Harness SDK 개요](index.md)
- [퀵스타트 개요](quickstart/overview.md)
- [Python 빠른 시작](quickstart/python.md)

## 2. 빌드 가이드

### 도구

- [도구(Tools)](tools.md)
- [도구 연결 및 호출](tools/using-tools.md)
- [에이전트를 MCP 도구에 연결하기](tools/mcp-tools.md)
- [사용자 지정 도구 만들기](tools/custom-tools.md)

### 세션

- [세션 관리 (Session Management)](agents/session-management.md)

### 메모리

- [메모리 개요](memory/overview.md)
- [메모리 관리하기](memory/managing-memory.md)

### 응답

- [구조화된 출력(Structured Output)](agents/structured-output.md)
- [스트리밍](streaming.md)

### 기타 빌드 가이드

- [컨텍스트 관리](context-management.md)
- [Human-in-the-Loop](agents/interventions/human-in-the-loop.md)
- [멀티 에이전트 패턴](multi-agent/multi-agent-patterns.md)

## 3. 운영 가이드

### 프로덕션 배포

- [프로덕션에서 에이전트 운영하기](deploy/operating-agents-in-production.md)
- [Amazon Bedrock AgentCore Runtime에 배포하기](deploy/deploy_to_bedrock_agentcore.md)
- [Python으로 Amazon Bedrock AgentCore Runtime에 배포하기](deploy/deploy_to_bedrock_agentcore/python.md)
- [AWS Lambda에 배포하기](deploy/deploy_to_aws_lambda.md)
- [Strands Agents SDK 에이전트를 AWS Fargate에 배포하기](deploy/deploy_to_aws_fargate.md)
- [Strands Agents SDK 에이전트를 AWS App Runner에 배포하기](deploy/deploy_to_aws_apprunner.md)
- [Amazon EKS에 Strands Agents SDK 에이전트 배포하기](deploy/deploy_to_amazon_eks.md)
- [Amazon EC2에 Strands Agents SDK 에이전트 배포하기](deploy/deploy_to_amazon_ec2.md)
- [Docker에 배포하기](deploy/deploy_to_docker.md)
- [Docker에 Python 에이전트 배포하기](deploy/deploy_to_docker/python.md)
- [Kubernetes에 배포하기](deploy/deploy_to_kubernetes.md)
- [Terraform으로 배포하기](deploy/deploy_to_terraform.md)
- [Nx Plugin for AWS로 배포하기](deploy/deploy_with_nx_plugin_for_aws.md)

### 관측성(Observability)

- [관찰 가능성(Observability)](observability-evaluation/observability.md)
- [메트릭](observability-evaluation/metrics.md)
- [트레이스 (Traces)](observability-evaluation/traces.md)
- [로그 (Logs)](observability-evaluation/logs.md)

### 보안·안전

- [책임 있는 AI](safety-security/responsible-ai.md)
- [가드레일 (Guardrails)](safety-security/guardrails.md)
- [프롬프트 엔지니어링](safety-security/prompt-engineering.md)
- [신뢰할 수 있는 메시지 히스토리](safety-security/trusted-message-history.md)
- [PII 마스킹(PII Redaction)](safety-security/pii-redaction.md)

## 4. 컴포넌트

### 에이전트 핵심

- [에이전트 루프](agents/agent-loop.md)
- [라이프사이클 제어(Lifecycle Controls)](agents/lifecycle-controls.md)
- [상태(State)](agents/state.md)
- [스토리지](storage.md)
- [검색 전략](storage/search-strategies.md)
- [스냅샷(Snapshots)](agents/snapshots.md)
- [프롬프트](agents/prompts.md)
- [훅(Hooks)](agents/hooks.md)
- [훅 이벤트(Hook events)](agents/hooks-events.md)
- [미들웨어 (Middleware)](agents/middleware.md)
- [재시도 전략(Retry Strategies)](agents/retry-strategies.md)
- [구조화된 출력 동작 방식](agents/structured-output-behavior.md)
- [대화 관리](agents/conversation-management.md)

### 컨텍스트 관리

- [내장 컨텍스트 관리 모드](context-management/built-in-modes.md)
- [커스텀 전략 (Custom Strategies)](context-management/custom-strategies.md)
- [전략 프리셋](context-management/presets.md)
- [컨텍스트 추정](context-management/context-estimation.md)

### 인터럽트

- [인터럽트(Interrupts)](interrupts.md)
- [멀티 에이전트 인터럽트](interrupts-multi-agent.md)

### 모델 프로바이더

- [모델 프로바이더](model-providers.md)
- [모델 라우팅](model-providers/model-routing.md)
- [Amazon Bedrock](model-providers/amazon-bedrock.md)
- [Amazon Bedrock 프롬프트 캐싱](model-providers/amazon-bedrock-prompt-caching.md)
- [Amazon Nova](model-providers/amazon-nova.md)
- [Anthropic](model-providers/anthropic.md)
- [Google Gemini](model-providers/google.md)
- [LiteLLM](model-providers/litellm.md)
- [llama.cpp](model-providers/llamacpp.md)
- [Llama API](model-providers/llamaapi.md)
- [Mistral AI](model-providers/mistral.md)
- [Ollama](model-providers/ollama.md)
- [OpenAI](model-providers/openai.md)
- [OpenAI Responses API](model-providers/openai-responses.md)
- [Amazon SageMaker](model-providers/sagemaker.md)
- [Writer](model-providers/writer.md)
- [커스텀 모델 프로바이더 만들기](model-providers/custom_model_provider.md)

### 도구 심화

- [도구 결과](tools/tool-results.md)
- [MCP 전송 방식(Transports)](tools/mcp-transports.md)
- [도구 실행기 (Tool Executors)](tools/executors.md)
- [커뮤니티 도구 패키지](tools/community-tools-package.md)

### 기본 제공 도구(Vended Tools)

- [벤디드 도구(Vended Tools)](tools/vended-tools.md)
- [Edit](tools/vended-tools/edit.md)
- [파일 편집기(File editor)](tools/vended-tools/file-editor.md)
- [Read](tools/vended-tools/read.md)
- [Write](tools/vended-tools/write.md)
- [HTTP 요청](tools/vended-tools/http-request.md)
- [노트북(Notebook)](tools/vended-tools/notebook.md)
- [Bash / Shell](tools/vended-tools/shell.md)
- [MCP Router](tools/vended-tools/mcp-router.md)
- [Sleep](tools/vended-tools/sleep.md)
- [사용자에게 넘기기 (Handoff to User)](tools/vended-tools/handoff-to-user.md)
- [Stop](tools/vended-tools/stop.md)
- [Web Fetch](tools/vended-tools/web-fetch.md)
- [A2A Client](tools/vended-tools/a2a-client.md)
- [Python REPL](tools/vended-tools/python-repl.md)
- [Subagent](tools/vended-tools/subagent.md)
- [Swarm](tools/vended-tools/swarm.md)
- [Graph](tools/vended-tools/graph.md)

### 메모리 저장소

- [Test Memory Store](memory/test-memory-store.md)
- [파일 메모리 스토어(File Memory Store)](memory/file-memory-store.md)
- [Bedrock Knowledge Base 스토어](memory/bedrock-knowledge-base.md)

### 플러그인

- [플러그인(Plugins)](plugins.md)
- [스킬(Skills)](plugins/skills.md)
- [Context Offloader](plugins/context-offloader.md)
- [Context Injector](plugins/context-injector.md)
- [Goal Loop](plugins/goal-loop.md)
- [사용자 지정 플러그인](plugins/custom-plugins.md)

### 인터벤션(Interventions)

- [인터벤션(Interventions)](agents/interventions.md)
- [Cedar 인가](agents/interventions/cedar-authorization.md)
- [스티어링 (Steering)](agents/interventions/steering.md)

### 샌드박스

- [샌드박스 (Sandbox)](sandbox.md)
- [사용 가능한 샌드박스](sandbox/available-sandboxes.md)
- [커스텀 샌드박스](sandbox/custom-sandbox.md)

### 멀티 에이전트

- [Agent-to-Agent (A2A) 프로토콜](multi-agent/agent-to-agent.md)
- [A2A 서버 구성](multi-agent/a2a-server-configuration.md)
- [도구로서의 에이전트(Agents as Tools)](multi-agent/agents-as-tools.md)
- [스웜 (Swarm)](multi-agent/swarm.md)
- [그래프 멀티 에이전트 패턴](multi-agent/graph.md)
- [그래프 구성 요소](multi-agent/graph-components.md)
- [워크플로](multi-agent/workflow.md)

### 스트리밍

- [비동기 이터레이터 스트리밍](streaming/async-iterators.md)
- [콜백 핸들러(Callback Handlers)](streaming/callback-handlers.md)
- [스트리밍 이벤트](streaming/events.md)

### 음성(Bidi 스트리밍)

- [양방향 스트리밍(Bidirectional Streaming)](bidi.md)
- [양방향 스트리밍 퀵스타트](bidi/quickstart.md)
- [BidiAgent](bidi/agent.md)
- [양방향 스트리밍 모델](bidi/models.md)
- [Amazon Nova Sonic](bidi/models/bedrock.md)
- [Google Gemini Live](bidi/models/google.md)
- [OpenAI Realtime](bidi/models/openai/realtime.md)
- [OpenAI Live](bidi/models/openai/live.md)
- [도구(Tools)](bidi/tools.md)
- [I/O 스트림](bidi/io.md)
- [양방향 스트리밍 입력 콘텐츠](bidi/content.md)
- [이벤트 (Events)](bidi/events.md)
- [훅(Hooks)](bidi/hooks.md)
- [세션 관리 (Session Management)](bidi/session-management.md)
- [BidiAgent 인터럽트](bidi/interrupts.md)
- [옵저버빌리티 (Observability)](bidi/observability.md)

### 실험적 기능

- [에이전트 설정 (Agent Config)](experimental/agent-config.md)

## 5. 참고

- [버전 관리 및 지원](versioning-and-support.md)
