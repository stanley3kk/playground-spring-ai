# AI로 평가하기 (Evaluate with AI)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/eval-sop/

**한눈에 보기**

- AI 어시스턴트에게 에이전트를 맡기면, 평가 계획 → 테스트 데이터 생성 → Evals SDK로 채점 → 리포트 작성까지 전체 과정을 대신 수행한다.
- 이 워크플로는 Eval SOP라는 이름의 Agent SOP(자연어로 작성한 에이전트 작업 절차서)로 배포된다.
- 사용 방법은 MCP 연동(권장), Strands 에이전트에 직접 연동, Anthropic Skills 변환 세 가지다.
- 결과물은 `eval/` 디렉터리 아래 `eval-plan.md`, `test-cases.jsonl`, `results/`, `eval-report.md`로 남는다.

AI 어시스턴트가 에이전트를 가리키게 하면 평가 전체를 대신 실행한다. 평가를 계획하고, 테스트 데이터를 생성하고, Strands Evals SDK로 에이전트에 점수를 매기고, 리포트를 작성한다. 이것은 LLM을 심판으로 쓰는 평가자 하나가 아니라, 어시스턴트가 워크플로 전체를 주도하는 방식이다. 이 워크플로는 Eval SOP라는 이름으로 제공되며, [Agent SOP](https://github.com/strands-agents/agent-sop) 형식을 따른다. Agent SOP는 에이전트 워크플로를 자연어 지시로 기술하는 마크다운 표준으로, 파라미터화된 입력과 RFC 2119 제약(MUST, SHOULD, MAY)을 사용한다.

> 💡 **이해 포인트:** SOP는 Standard Operating Procedure(표준 작업 절차)의 약자다. RFC 2119는 "반드시(MUST)", "권장(SHOULD)", "선택(MAY)"처럼 요구 강도를 구분하는 키워드 규약이다.

에이전트 평가를 손으로 설계하면 느리고 실수하기 쉽다. 알맞은 평가자 고르기, 엣지 케이스와 실패 유형 커버하기, SDK 코드 작성하기, 팀 전체에서 결과 일관성 유지하기 모두 상당한 노력이 든다. Eval SOP는 이 작업을 네 단계(Plan, Data, Eval, Report)로 구조화해 서로 다른 AI 어시스턴트에서도 같은 방식으로 실행되게 하고, MCP 서버, Anthropic Skills, Strands 에이전트 직접 연동을 통해 배포한다.

## 설치와 준비

### strands-agents-sops 설치

```bash
# pip 사용
pip install strands-agents-sops

# 또는 Homebrew 사용
brew install strands-agents-sops
```

### 평가 프로젝트 준비

독립된(self-contained) 평가 작업 공간을 만든다.

```bash
mkdir agent-evaluation-project
cd agent-evaluation-project

# 평가할 에이전트를 복사한다(외부 의존 없이 자체 완결적이어야 한다)
cp -r /path/to/your/agent .
```

기대하는 디렉터리 구조는 다음과 같다.

```
agent-evaluation-project/
├── your-agent/           # 평가할 에이전트
├── evals-main/          # Strands Evals SDK (선택)
└── eval/                # 생성되는 평가 산출물
    ├── eval-plan.md
    ├── test-cases.jsonl
    ├── results/
    ├── run_evaluation.py
    └── eval-report.md
```

## 사용 방법

### 방법 1: MCP 연동 (권장)

AI 어시스턴트와 연동할 MCP 서버를 설정한다.

```bash
# Eval SOP 내려받기
mkdir ~/my-sops
# eval.sop.md를 ~/my-sops/에 복사한다

# MCP 서버 설정
strands-agents-sops mcp --sop-paths ~/my-sops
```

AI 어시스턴트의 MCP 설정에 다음을 추가한다.

```json
{
  "mcpServers": {
    "Eval": {
      "command": "strands-agents-sops",
      "args": ["mcp", "--sop-paths", "~/my-sops"]
    }
  }
}
```

#### Claude Code에서 사용하기

```bash
cd agent-evaluation-project
claude

# Claude 세션 안에서:
 /my-sops:eval (MCP) generate an evaluation plan for this agent at ./your-agent using strands evals sdk at ./evals-main
```

워크플로는 네 단계로 진행된다.

| 단계 | 입력 예시 |
|------|-----------|
| 1. 계획(Planning) | `/Eval generate an evaluation plan` |
| 2. 데이터 생성(Data Generation) | (물어보면) `yes` 또는 `/Eval generate the test data` |
| 3. 평가(Evaluation) | (물어보면) `yes` 또는 `/Eval evaluate the agent using strands evals` |
| 4. 리포트(Reporting) | `/Eval generate an evaluation report based on /path/to/results.json` |

### 방법 2: Strands 에이전트에 직접 연동

```python
from strands import Agent
from strands.vended_tools import file_editor, shell
from strands_agents_sops import eval 

agent = Agent(
    system_prompt=eval,
    tools=[file_editor, shell],
)

# 평가를 시작하는 첫 메시지
agent("Start Eval sop for evaluating my QA agent")

# 멀티턴 대화 루프
while True:
    user_input = input("\nYou: ")
    if user_input.lower() in ("exit", "quit", "done"):
        print("Evaluation session ended.")
        break

    agent(user_input)
```

> 💡 **이해 포인트:** `strands_agents_sops`가 제공하는 `eval`은 SOP 본문(문자열)이다. 이를 `system_prompt`로 넣고 파일 편집·셸 도구를 주면, 에이전트가 SOP 절차대로 평가 작업을 수행한다.

다음 환경 변수를 설정하면 Eval SOP 실행 중 도구 사용 동의(tool consent) 확인을 건너뛸 수 있다.

```python
import os 

os.environ["BYPASS_TOOL_CONSENT"] = "true"
```

### 방법 3: Anthropic Skills

Claude Skills 형식으로 변환한다.

```bash
strands-agents-sops skills --sop-paths ~/my-sops --output-dir ./skills
```

생성된 `skills/eval/SKILL.md`를 Claude.ai에 업로드하거나 Claude API를 통해 사용한다.

## 평가 워크플로

### 1단계: 계획(Planning)

Eval이 에이전트를 분석하고 평가 계획을 세운다.

- **아키텍처 분석**: 에이전트 코드, 도구, 기능을 검토한다.
- **사용 사례 식별**: 주요(primary) 사용 사례와 부차적(secondary) 사용 사례를 정한다.
- **평가자 선택**: 알맞은 평가자(output, trajectory, helpfulness)를 추천한다.
- **성공 기준**: 측정 가능한 성공 지표를 정의한다.
- **위험 평가**: 발생 가능한 실패 유형과 엣지 케이스를 찾는다.

**산출물**: 구조화된 평가 방법론이 담긴 `eval/eval-plan.md`

### 2단계: 테스트 데이터 생성

다양한 테스트 케이스를 만든다.

- **시나리오 커버리지**: 정상 동작, 엣지 케이스, 실패 유형에 대한 테스트를 생성한다.
- **난이도 단계화**: 단순한 시나리오부터 복잡한 시나리오까지 테스트를 만든다.
- **도메인 적합성**: 테스트 케이스가 에이전트의 의도된 사용 사례와 맞도록 한다.
- **편향 완화**: 평가 편향을 피하도록 다양한 입력을 생성한다.

**산출물**: 구조화된 테스트 케이스가 담긴 `eval/test-cases.jsonl`

### 3단계: 평가 실행

평가를 구현하고 실행한다.

- **스크립트 생성**: Strands Evaluation SDK 모범 사례에 맞춰 평가 스크립트를 만든다.
- **평가자 구성**: 알맞은 루브릭과 파라미터로 평가자를 올바르게 설정한다.
- **실행 관리**: 오류 복구를 포함해 평가 실행을 관리한다.
- **결과 수집**: 모든 테스트 케이스와 평가자의 결과를 모은다.

**산출물**: 상세 평가 데이터가 담긴 `eval/results/` 디렉터리

### 4단계: 리포트(Reporting)

인사이트와 권고 사항을 만든다.

- **성능 분석**: 여러 차원과 시나리오에 걸쳐 결과를 분석한다.
- **실패 패턴 식별**: 흔한 실패 유형과 그 원인을 찾는다.
- **개선 권고**: 에이전트 개선을 위한 구체적이고 실행 가능한 제안을 한다.
- **이해관계자 커뮤니케이션**: 대상 독자에 맞는 리포트를 만든다.

**산출물**: 분석과 권고가 담긴 `eval/eval-report.md`

| 단계 | 하는 일 | 산출물 |
|------|---------|--------|
| Plan | 에이전트 분석, 평가자·성공 기준 결정 | `eval/eval-plan.md` |
| Data | 다양한 테스트 케이스 생성 | `eval/test-cases.jsonl` |
| Eval | 평가 스크립트 작성·실행, 결과 수집 | `eval/results/` |
| Report | 결과 분석, 개선 권고 | `eval/eval-report.md` |

## 출력 예시

### 생성된 평가 계획

평가 계획은 분석과 구현 지침이 담긴 구조화된 형식을 따른다(원문 예시를 그대로 싣는다).

```markdown
# Evaluation Plan for QA+Search Agent

## 1. Evaluation Requirements
- **User Input:** "generate an evaluation plan for this qa agent..."
- **Interpreted Evaluation Requirements:** Evaluate the QA agent's ability to answer questions using web search capabilities...

## 2. Agent Analysis
| **Attribute**         | **Details**                                                 |
| :-------------------- | :---------------------------------------------------------- |
| **Agent Name**        | QA+Search                                                   |
| **Purpose**           | Answer questions by searching the web using Tavily API... |
| **Core Capabilities** | Web search integration, information synthesis...            |

**Agent Architecture Diagram:**
(Mermaid diagram showing User Query → Agent → WebSearchTool → Tavily API flow)

## 3. Evaluation Metrics
### Answer Quality Score
- **Evaluation Area:** Final response quality
- **Method:** LLM-as-Judge (using OutputEvaluator with custom rubric)
- **Scoring Scale:** 0.0 to 1.0
- **Pass Threshold:** 0.75 or higher

## 4. Test Data Generation
- **Simple Factual Questions**: Questions requiring basic web search...
- **Multi-Step Reasoning Questions**: Questions requiring synthesis...

## 5. Evaluation Implementation Design
### 5.1 Evaluation Code Structure
./                           # Repository root directory
├── requirements.txt         # Consolidated dependencies
└── eval/                    # Evaluation workspace
    ├── README.md            # Running instructions
    ├── run_evaluation.py    # Strands Evals SDK implementation
    └── results/             # Evaluation outputs

## 6. Progress Tracking
### 6.1 User Requirements Log
| **Timestamp** | **Source** | **Requirement** |
| :------------ | :--------- | :-------------- |
| 2025-12-01    | eval sop    | Generate evaluation plan... |
```

계획서는 평가 요구 사항, 에이전트 분석(아키텍처 다이어그램 포함), 평가 지표(방법·점수 척도·통과 기준), 테스트 데이터 생성 방향, 평가 코드 구조, 진행 추적(요구 사항 로그) 순으로 구성된다.

### 생성된 테스트 케이스

테스트 케이스는 구조화된 메타데이터를 가진 JSONL 형식으로 생성된다.

```json
{
  "name": "factual-question-1",
  "input": "What is the capital of France?",
  "expected_output": "The capital of France is Paris.",
  "metadata": {"category": "factual", "difficulty": "easy"}
}
```

### 생성된 평가 리포트

평가 리포트는 분석과 구체적인 권고를 담는다(원문 예시를 그대로 싣는다).

```markdown
# Agent Evaluation Report for QA+Search Agent

## Executive Summary
- **Test Scale**: 2 test cases
- **Success Rate**: 100%
- **Overall Score**: 1.000 (Perfect)
- **Status**: Excellent
- **Action Priority**: Continue monitoring; consider expanding test coverage...

## Evaluation Results
### Test Case Coverage
- **Simple Factual Questions (Geography)**: Questions requiring basic factual information...
- **Simple Factual Questions (Sports/Time-sensitive)**: Questions requiring current event information...

### Results
| **Metric**              | **Score** | **Target** | **Status** |
| :---------------------- | :-------- | :--------- | :--------- |
| Answer Quality Score    | 1.00      | 0.75+      | Pass      |
| Overall Test Pass Rate  | 100%      | 75%+       | Pass      |

## Agent Success Analysis
### Strengths
- **Perfect Accuracy**: The agent correctly answered 100% of test questions...
- **Evidence**: Both test cases scored 1.0/1.0 (perfect scores)
- **Contributing Factors**: Effective use of web search tool...

## Agent Failure Analysis
### No Failures Detected
The evaluation identified zero failures across all test cases...

## Action Items & Recommendations
### Expand Test Coverage - Priority 1 (Enhancement)
- **Description**: Increase the number and diversity of test cases...
- **Actions**:
  - [ ] Add 5-10 additional test cases covering edge cases
  - [ ] Include multi-step reasoning scenarios
  - [ ] Add test cases for error conditions

## Artifacts & Reproduction
### Reference Materials
- **Agent Code**: `qa_agent/qa_agent.py`
- **Test Cases**: `eval/test-cases.jsonl`
- **Results**: `eval/results/.../evaluation_report.json`

### Reproduction Steps
source .venv/bin/activate
python eval/run_evaluation.py

## Evaluation Limitations and Improvement
### Test Data Improvement
- **Current Limitations**: Only 2 test cases, limited scenario diversity...
- **Recommended Improvements**: Increase test case count to 10-20 cases...
```

리포트는 요약(Executive Summary), 평가 결과, 성공 분석, 실패 분석, 조치 항목과 권고, 산출물과 재현 방법, 평가의 한계와 개선 방향 순으로 구성된다.

## 모범 사례

### 평가 설계

- **단순하게 시작**: 엣지 케이스를 테스트하기 전에 기본 기능부터 확인한다.
- **자주 반복**: 개발 중에 평가를 정기적으로 실행한다.
- **가정 문서화**: 평가의 근거와 한계를 명확히 기록한다.
- **결과 검증**: 평가 결과 일부를 사람이 직접 검토해 정확한지 확인한다.

### 에이전트 준비

- **자체 완결적 코드**: 에이전트 디렉터리에 외부 의존성이 없도록 한다.
- **도구 의존성**: 필요한 도구와 그 목적을 모두 문서화한다.

### 결과 해석

- **통계적 유의성**: 신뢰성을 위해 평가를 여러 번 돌리는 것을 고려한다.
- **실패 분석**: 실패 횟수를 세는 데 그치지 말고 왜 실패했는지 이해하는 데 집중한다.
- **비교 분석**: 서로 다른 에이전트 구성의 결과를 비교한다.
- **이해관계자 정렬**: 평가 지표가 비즈니스 목표와 맞는지 확인한다.

## 문제 해결

### 자주 겪는 문제

| 문제 | 해결 방법 |
|------|-----------|
| "Agent directory not found" | 에이전트 경로가 맞는지, 디렉터리가 자체 완결적인지 확인한다 |
| "Evaluation script fails to run" | 의존성이 모두 설치됐는지, 에이전트 코드가 유효한지 확인한다 |
| "Poor test case quality" | 더 자세한 에이전트 문서와 사용 예시를 제공한다 |
| "Inconsistent evaluation results" | 평가자 설정을 검토하고, 평가를 여러 번 실행하는 것을 고려한다 |

### 도움 받기

- **Agent SOP 저장소**: [https://github.com/strands-agents/agent-sop](https://github.com/strands-agents/agent-sop)
- **Strands Eval SDK**: [Eval SDK 문서](quickstart.md)

## 관련 도구

- [**Strands Evaluation SDK**](quickstart.md): 핵심 평가 프레임워크와 평가자
- [**실험 생성기(Experiment Generator)**](experiment_generator.md): 테스트 케이스 자동 생성
- [**Output Evaluator**](evaluators/output_evaluator.md): 커스텀 루브릭 기반 평가
- [**Trajectory Evaluator**](evaluators/trajectory_evaluator.md): 도구 사용과 호출 순서 분석
- [**Agent SOP 저장소**](https://github.com/strands-agents/agent-sop): AI 에이전트를 위한 표준 작업 절차

## 핵심 정리

- Eval SOP는 AI 어시스턴트가 평가 계획부터 리포트까지 전체 워크플로를 주도하게 하는 Agent SOP다. LLM 심판 평가자와는 다른 개념이다.
- `pip install strands-agents-sops`(또는 `brew`)로 설치하고, 평가할 에이전트를 자체 완결적인 작업 공간에 복사해 둔다.
- MCP 연동(권장), `system_prompt=eval`로 Strands 에이전트에 직접 연동, `strands-agents-sops skills`로 Claude Skills 변환 중 하나를 고른다.
- 워크플로는 Plan → Data → Eval → Report 네 단계이며, 단계별 산출물이 `eval/` 아래에 남는다.
- 결과는 사람이 일부 직접 검토하고, 여러 번 실행해 일관성을 확인하며, 실패 원인 이해에 집중한다.
