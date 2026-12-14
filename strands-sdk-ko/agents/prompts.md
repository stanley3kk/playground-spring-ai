> 원문: https://strandsagents.com/docs/user-guide/sdk/agents/prompts/

# 프롬프트

시스템 프롬프트와 사용자 메시지는 모델과 소통하는 방법입니다. 이 가이드에서는 두 가지를 작성하는 방법, 멀티모달 입력을 보내는 방법, 도구(tool)를 직접 호출하는 방법, 복잡한 지침을 에이전트 SOP로 구조화하는 방법을 다룹니다.

## 시스템 프롬프트

시스템 프롬프트는 모델의 역할, 기능, 제약에 대한 상위 수준의 지침을 제공하여 대화 전체에서 모델이 어떻게 동작할지를 정합니다. 에이전트를 생성할 때 설정합니다.
```python
from strands import Agent

agent = Agent(
    system_prompt=(
        "You are a financial advisor specialized in retirement planning. "
        "Use tools to gather information and provide personalized advice. "
        "Always explain your reasoning and cite sources when possible."
    )
)
```
시스템 프롬프트가 없으면 모델은 기본 설정에 따라 동작합니다.

## 사용자 메시지

사용자 메시지는 에이전트에 대한 질의와 요청입니다. 여러 가지 방식으로 보낼 수 있습니다.
신뢰할 수 없는 출처의 메시지 목록 전달하기

일반 텍스트가 아니라 전체 메시지 목록으로 에이전트를 호출하면 해당 목록에 도구 호출 콘텐츠가 담길 수 있으며, 마지막 메시지가 도구 호출 블록이면 다음 호출 시 도구가 곧바로 실행됩니다. 목록이 통제할 수 없는 출처에서 만들어졌다면 먼저 도구 호출 콘텐츠를 제거하십시오. [신뢰할 수 있는 메시지 히스토리](../safety-security/trusted-message-history.md)를 참고하십시오.

### 텍스트 프롬프트

에이전트와 상호작용하는 가장 간단한 방법은 텍스트 프롬프트입니다.
```python
response = agent("What is the time in Seattle")
```
### 멀티모달 프롬프트

하나의 메시지에 텍스트와 함께 이미지, 문서 등 다른 콘텐츠 유형을 포함할 수 있습니다.
```python
with open("path/to/image.png", "rb") as fp:
    image_bytes = fp.read()

response = agent([
    {"text": "What can you see in this image?"},
    {
        "image": {
            "format": "png",
            "source": {
                "bytes": image_bytes,
            },
        },
    },
])
```
지원되는 콘텐츠 유형의 전체 목록은 API 레퍼런스를 참고하십시오: [Python](https://strandsagents.com/docs/api/python/strands.types.content#ContentBlock) | [TypeScript](https://strandsagents.com/docs/api/typescript/ContentBlock/).

### 직접 도구 호출

도구를 호출하는 일반적인 방법은 자연어 프롬프트입니다. 대신 프로그래밍 방식의 제어가 필요하다면 도구를 직접 호출하십시오.
```python
result = agent.tool.current_time(timezone="US/Pacific")
```
직접 도구 호출은 자연어 인터페이스를 우회하여 전달한 파라미터로 도구를 실행합니다. Strands는 기본적으로 이를 대화 히스토리에 기록하며, `record_direct_tool_call=False`로 기록을 끌 수 있습니다.

## 프롬프트 엔지니어링

기본적인 작업에는 간단한 텍스트 지침으로 충분합니다. 에이전트에서 복잡하고 반복 가능한 동작을 얻으려면 더 많은 구조가 도움이 됩니다.

### 에이전트 SOP로 프롬프트 작성하기

[에이전트 SOP](https://strandsagents.com/blog/introducing-strands-agent-sops/)(Standard Operating Procedures, 표준 운영 절차)는 에이전트 워크플로를 자연어로 정의하기 위한 표준화된 마크다운 형식입니다. 코드로 완전히 정의된 워크플로와 개방형 모델 주도 에이전트 사이에서 "determin-ish-tic"(결정적인 듯 아닌 듯한) 균형점을 제공하여, 일관성을 위한 구조를 갖추면서도 에이전트의 추론 능력을 유지합니다.

다음은 에이전트 SOP의 최소 예제입니다.

```markdown
# Code Review SOP

## Parameters
- repo_path (REQUIRED): Path to the repository to review

## Steps

### Step 1: Understand the Changes
- MUST read the diff of all changed files
- SHOULD summarize what the changes are doing at a high level

### Step 2: Review for Issues
- MUST check for bugs, security vulnerabilities, and logic errors
- SHOULD flag any style or readability concerns
- MAY suggest alternative approaches where appropriate

### Step 3: Provide Feedback
- MUST output a structured review with file-level comments
- SHOULD categorize findings by severity (critical, warning, suggestion)
```

[에이전트 SOP 형식](https://strandsagents.com/blog/introducing-strands-agent-sops/)으로 작성하면 에이전트의 동작을 이해하기 쉽고, 지침에서 벗어났을 때 디버깅하기 쉬우며, 서로 다른 기반 모델에서도 조정할 수 있습니다.

SOP로 디버깅하기

에이전트가 SOP의 1단계와 2단계는 따르지만 곁길로 빠진다면, 어느 단계를 개선해야 하는지 즉시 알 수 있으므로 디버깅이 추측이 아니라 목표가 분명한 작업이 됩니다.

시스템 프롬프트 디버깅은 어렵고 비용이 많이 듭니다. 에이전트가 여전히 기대대로 동작하는지 확인하려면 보통 비용이 큰 평가가 필요하기 때문입니다. 시스템 프롬프트를 SOP로 구조화하면 이 편집 과정이 단계별로 목표가 분명한 변경으로 바뀝니다.

멀티 페이즈 워크플로를 위한 SOP 체이닝을 포함해 에이전트 SOP를 작성하고 사용하는 방법에 대한 자세한 내용은 [Agent SOPs GitHub 저장소](https://github.com/strands-agents/agent-sop)를 참고하십시오.

### 안전 및 보안

프롬프트 인젝션과 적대적 공격에 대한 방어를 포함해 안전하고 책임 있는 프롬프트를 작성하는 방법은 [안전 및 보안 - 프롬프트 엔지니어링](../safety-security/prompt-engineering.md) 문서를 참고하십시오.

### 추가 자료

-   [Agent SOPs GitHub 저장소](https://github.com/strands-agents/agent-sop)
-   [Prompt Engineering Guide](https://www.promptingguide.ai)
-   [Amazon Bedrock - Prompt engineering concepts](https://docs.aws.amazon.com/bedrock/latest/userguide/prompt-engineering-guidelines.html)
-   [Llama - Prompting](https://www.llama.com/docs/how-to-guides/prompting/)
-   [Anthropic - Prompt engineering overview](https://docs.anthropic.com/en/docs/build-with-claude/prompt-engineering/overview)
-   [OpenAI - Prompt engineering](https://platform.openai.com/docs/guides/prompt-engineering/six-strategies-for-getting-better-results)

## 관련 페이지

- [프롬프트 엔지니어링](../safety-security/prompt-engineering.md) (공유 태그 3개)
- [지시 따르기 평가기(Instruction following evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/instruction_following_evaluator/) (공유 태그 2개)
- [신뢰할 수 있는 메시지 히스토리](../safety-security/trusted-message-history.md) (공유 태그 2개)
- [일관성 평가기(Coherence evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/coherence_evaluator/) (공유 태그 1개)
- [간결성 평가기(Conciseness evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/conciseness_evaluator/) (공유 태그 1개)
- [목표 달성률 평가기(Goal success rate evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/goal_success_rate_evaluator/) (공유 태그 1개)
- [유용성 평가기(Helpfulness evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/helpfulness_evaluator/) (공유 태그 1개)
- [상호작용 평가기(Interactions evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/interactions_evaluator/) (공유 태그 1개)
- [출력 평가기(Output evaluator)](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/output_evaluator/) (공유 태그 1개)
- [공격 전략(Attack strategies)](https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/strategies/) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/agent/agent.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/agent/agent.py)

