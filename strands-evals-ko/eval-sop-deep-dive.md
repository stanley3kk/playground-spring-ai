# Eval SOP 심화: SOP 본문은 어시스턴트에게 무엇을 시키나

> 문서 페이지: https://strandsagents.com/docs/user-guide/evals-sdk/eval-sop/ ([한국어 노트](eval-sop.md))
> SOP 원본: [strands-agents/agent-sop](https://github.com/strands-agents/agent-sop) `agent-sops/eval.sop.md` (Apache-2.0, 2026-11-16 `main` 기준)

**한눈에 보기**

- [eval-sop.md](eval-sop.md)는 "어떻게 설치하고 켜는가"를 다루고, 이 노트는 SOP 본문, 즉 어시스턴트가 실제로 받는 지시를 해설한다.
- SOP 내부 이름은 **EvalKit**이다. 파라미터 4개를 받아 6단계(준비 → 계획 → 데이터 → 실행 → 리포트 → 마무리)로 진행한다.
- 기본값이 **아주 작게** 잡혀 있다. 테스트 케이스 3개, 지표 1~2개, 시나리오 3개 이하다. 처음 돌리면 "맛보기 평가"가 나오는 이유가 이것이다.
- 코드를 쓰기 전에 **최신 SDK 문서(context7 MCP)나 SDK 소스 클론을 반드시 확보**하게 되어 있다. 둘 다 없으면 어시스턴트가 멈추고 사용자에게 요청한다.
- 모의 실행(mock)이나 시뮬레이션 결과를 금지하고, 결과가 진짜인지 의심하는 "레드 플래그" 점검을 리포트 단계에 넣어 두었다.

---

## 1. SOP란 무엇이고, 왜 평가자와 다른가

| 구분 | 평가자 (`OutputEvaluator` 등) | Eval SOP |
|---|---|---|
| 정체 | Python 클래스 | 마크다운 문서(자연어 작업 지시서) |
| 하는 일 | 응답 하나를 채점한다 | 평가 프로젝트 전체를 설계하고 코드를 쓰고 실행하고 보고한다 |
| 실행 주체 | `Experiment.run_evaluations()` | AI 어시스턴트(Claude Code, Strands 에이전트 등) |
| 결과물 | `EvaluationOutput` (점수·근거) | `eval/` 폴더(계획서, 케이스, 스크립트, 결과, 리포트) |

SOP는 Agent SOP 형식을 따른다. 요구 강도를 RFC 2119 키워드로 구분한다.

| 키워드 | 뜻 |
|---|---|
| **MUST / MUST NOT** | 반드시 지킨다(어기면 절차 위반) |
| **SHOULD** | 특별한 이유가 없으면 따른다 |
| **MAY** | 선택이다 |

> 💡 **이해 포인트:** Eval SOP는 결국 "숙련된 평가 엔지니어가 일하는 순서와 규칙"을 프롬프트로 굳힌 것이다. 그래서 같은 SOP를 Claude Code에 주든 Strands 에이전트에 주든 비슷한 산출물이 나온다. 이것이 문서에서 말하는 "팀 전체의 일관성"이다.

## 2. 파라미터

| 파라미터 | 필수 | 기본값 | 설명 |
|---|---|---|---|
| `agent_path` | **필수** | — | 평가할 에이전트 폴더. 없으면 어시스턴트가 반드시 물어본다(MUST). 상대·절대 경로를 모두 받는다. |
| `evaluation_focus` | 선택 | 자연어에서 추론 | 예: "response quality", "tool calling accuracy" |
| `test_case_count` | 선택 | **3** | 생성할 테스트 케이스 수 |
| `output_format` | 선택 | `jsonl` | 테스트 데이터 형식 |

파라미터를 따로 지정하지 않아도 된다. "./chatbot-agent의 응답 품질과 도구 호출 정확도를 평가해 줘"처럼 자연어로 말하면 어시스턴트가 알아서 채운다(SHOULD).

## 3. 단계별로 SOP가 강제하는 것

### 0단계: 준비(Setup and Initialization)

어느 단계를 요청하든 먼저 환경부터 확인한다.

- 에이전트 폴더가 있는지, **Python 3.11 이상**인지 확인한다(MUST).
- `eval/` 폴더는 에이전트 폴더의 **형제(sibling)**로 만든다. 에이전트 폴더 **안에는 절대 만들지 않는다**(MUST NOT).
- 기존 평가 산출물이 있는지 확인하고, 모든 경로는 프로젝트 루트 기준 상대 경로(`./eval/...`)로 다룬다.

```
agent-evaluation-project/      ← 여기서 작업한다
├── chatbot-agent/             ← 평가 대상 (건드리지 않음)
└── eval/                      ← 산출물은 모두 여기
```

### 1단계: 계획(Planning) → `eval/eval-plan.md`

- **트리거 키워드**: "plan", "design", "create evaluation", "evaluate my agent"
- 하는 일: 사용자 요구 파싱 → 코드베이스 스캔(아키텍처, 도구, 기존 테스트) → 평가 영역·지표·데이터 요구사항·파일 구조·기술 스택 결정
- **설계 원칙**: 무엇을(What), 왜(Why) 평가할지가 먼저이고, 어떻게(How)는 그다음이다. 지표는 측정 가능하고(Measurable), 실제 실행으로 검증 가능하고(Verifiable), 바로 구현할 수 있어야(Implementation-ready) 한다.
- **아키텍처 원칙**: 평평한 `eval/` 구조를 쓴다. **항상 실제 에이전트를 실행하고 mock은 쓰지 않는다.** 최소 구현부터 시작하고, 직접 만들기 전에 기존 프레임워크를 먼저 쓴다.
- **기본 기술 스택**: Strands Evals SDK, Amazon Bedrock, JSON/JSONL, Python 에이전트는 직접 import한다.
- 사용자 요청이 에이전트 분석 결과보다 우선한다(MUST). 사용자에게 지나치게 많이 되묻지 않고 스스로 판단한다(MUST).
- 끝나면 "Would you like me to generate test cases based on this plan?"이라고 다음 단계를 제안한다.

**계획서 템플릿(부록 A)의 숨은 기본값**

| 템플릿 지시 | 의미 |
|---|---|
| 요구사항이 없으면 지표는 1~2개 | 핵심만 본다 |
| 시나리오는 3개를 넘기지 않는다 | 작게 시작한다 |
| 총 테스트 케이스는 3개를 넘기지 않는다(SHOULD NOT) | 맛보기 규모 |
| 평가자 기본 후보: `OutputEvaluator`, `TrajectoryEvaluator`, `InteractionsEvaluator` | 세 가지 범용 평가자 |
| "Observability Status" 칸 | 트레이싱이 계측되어 있는지 기록한다 |
| 6.1 User Requirements Log / 6.2 Evaluation Progress | 단계마다 갱신되는 진행 기록 |

> 💡 **이해 포인트:** 케이스를 더 원하면 처음부터 "10 test cases", "focus on edge cases"처럼 명시한다. 사용자 요청이 템플릿 기본값보다 우선하도록 되어 있다.

### 2단계: 데이터 생성(Test Data Generation) → `eval/test-cases.jsonl`

- **선행 조건**: `eval-plan.md`
- 계획서를 읽는다 → 사용자 요구와 맞지 않으면 **계획서를 먼저 고치고** Requirements Log에 기록한다 → 케이스를 생성한다 → JSONL로 저장한다 → Progress를 갱신한다.
- 끝나면 케이스 수와 커버리지를 요약하고 "Would you like me to run the evaluation...?"이라고 묻는다.

### 3단계: 구현·실행(Evaluation Implementation and Execution) → `eval/run_evaluation.py`, `eval/results/`

SOP에서 가장 엄격한 단계다.

**최신 SDK 문서를 확보한다(CRITICAL, 선택 아님)**

1. context7 MCP가 있으면 "strands-agents-evals의 Case, Experiment, Evaluator 문서"를 조회한다.
2. 없으면 **어시스턴트가 멈추고** 사용자에게 둘 중 하나를 요구한다.
   - context7 MCP 설치 (`@upstash/context7-mcp`)
   - SDK 소스 클론: `git clone https://github.com/strands-agents/evals strands-agents-evals-source`
3. 사용자가 둘 중 하나를 마치기 전에는 구현으로 넘어가지 않는다(MUST NOT). SOP 안의 예시 코드만 보고 구현하는 것도 금지다(오래됐을 수 있기 때문).

> 💡 **이해 포인트:** 문서 페이지의 디렉터리 구조에 `evals-main/ # Strands Evals SDK (선택)`이 있는 이유가 바로 이것이다. SDK 소스를 미리 옆에 두면 3단계에서 멈추지 않는다. 문서의 Claude Code 예시 명령도 `using strands evals sdk at ./evals-main`이라고 경로를 알려 준다.

**구현 절차**

1. 저장소 루트에 통합 `requirements.txt`를 만들고 `strands-agents-evals`를 추가한다.
2. `uv venv` → `source .venv/bin/activate` → `uv pip install -r requirements.txt`
3. `Case`, `Experiment`, 평가자로 `eval/run_evaluation.py`를 작성한다.
4. 실제로 실행해서 결과를 `eval/results/`(타임스탬프 하위 폴더)에 저장한다.
5. 실행 방법을 담은 `eval/README.md`를 작성한다.

**피해야 할 것**

- 기본 버전이 돌기 전에 복잡하게 만들기(오버엔지니어링)
- 계획서 무시하기
- **트레이스 수집을 따로 구현하기**: SDK가 자동으로 처리하므로 직접 만들지 않는다(MUST NOT).

### 4단계: 분석·리포트(Analysis and Reporting) → `eval/eval-report.md`

**결과가 진짜인지부터 검증한다.** 아래 "시뮬레이션 레드 플래그"가 보이면 의심한다.

- 서로 다른 케이스의 지표가 똑같다.
- 케이스가 많은데 성공률이 100%다.
- 결과에 "simulated", "mocked", "fake" 같은 단어가 있다.
- 점수에 자연스러운 편차가 없다.

**분석 항목**: 성공률, 품질 점수, 실패 패턴과 빈도, 강점·약점, 근본 원인, 개선 기회

**권고 우선순위 3단계**

| 등급 | 대상 |
|---|---|
| Critical | 높은 실패율·낮은 점수, 추론·생성의 체계적 오류 |
| Quality | 케이스 간 일관성, 완전성·정확성 향상 |
| Enhancement | 엣지 케이스 처리, 명료성·형식 |

**권고는 반드시 증거를 댄다.** 각 권고는 Issue(지표로 표현한 문제) → Evidence(결과의 구체적 수치) → Recommended Actions → Expected Impact(예상 점수 개선) 형식이다.

| 좋은 권고 | 나쁜 권고 |
|---|---|
| 결과 데이터를 인용한다 | 근거 없이 모호하다 |
| 기대 효과와 공수를 추정한다 | 개선 폭을 수치로 말하지 않는다 |
| 근본 원인을 다룬다 | 증상만 다룬다 |
| 현실적으로 실행할 수 있다 | 일반론·이론에 그친다 |

리포트 템플릿(부록 B)에 있는 `<!-- ACTION REQUIRED: ... -->` 주석은 작성 지침일 뿐이다. 최종 리포트에서는 지워야 한다.

### 5단계: 마무리(Completion)

- `eval/README.md`가 있는지 확인한다.
- 모든 산출물이 `eval/` 안에 있고 **에이전트 폴더 안에는 아무것도 생기지 않았는지** 확인한다.
- 핵심 발견 요약(SHOULD)과 지속 평가 제안(MAY)을 남긴다.

## 4. 대화 흐름 관리

**단계 의존성**

```
Planning ──▶ Data Generation ──▶ Evaluation ──▶ Reporting
(선행 없음)   (계획서 필요)        (케이스 필요)    (결과 필요)
```

선행 산출물이 없는 단계를 요청하면 어시스턴트가 대안을 제시한다. 예를 들어 케이스 없이 "run the evaluation"이라고 하면 이렇게 묻는다. "기존 계획서로 케이스를 만들까요, 아니면 계획부터 새로 세울까요?"

**반복 개선(Iterative Refinement)**: 어느 단계에서든 요구를 바꿔도 된다. 예를 들어 "에러 처리 비중을 늘려 줘"라고 하면 계획서를 고치고, "엣지 케이스를 더 넣어 줘"라고 하면 케이스 파일을 갱신한다. 바뀐 요구는 매번 `eval-plan.md`의 Requirements Log에 남는다.

## 5. 문서 페이지와 SOP 본문을 함께 볼 때 주의할 점

| 관찰 | 실무 팁 |
|---|---|
| 기본 규모가 케이스 3개, 지표 1~2개다 | 의미 있는 평가를 원하면 처음 요청에 케이스 수와 초점을 명시한다 |
| SDK 문서나 소스가 없으면 3단계에서 멈춘다 | `evals-main/`(SDK 소스)을 미리 클론해 두거나 context7 MCP를 설치한다 |
| SOP의 기본 평가자 후보는 Output, Trajectory, Interactions 세 개뿐이다 | 현재 SDK에는 안전성, 에이전트 행동, 스킬, 결정론적 평가자 등이 더 있다([평가자 개요](evaluators/index.md)). 필요하면 계획 단계에서 직접 지정한다 |
| 실제 에이전트를 실행한다 | 에이전트 실행에 필요한 API 키와 Bedrock 접근 권한을 미리 준비한다. 비용도 실제로 발생한다 |
| `BYPASS_TOOL_CONSENT=true` | 편하지만 어시스턴트가 셸 명령과 파일 수정을 확인 없이 실행한다. 격리된 작업 공간에서만 쓴다 |
| 결과는 `eval/results/<timestamp>/`에 쌓인다 | 여러 번 실행해 편차를 보라는 모범 사례(통계적 유의성)와 연결된다 |

## 6. 실습 시나리오 (Claude Code + MCP)

```bash
pip install strands-agents-sops
```

```bash
mkdir -p ~/my-sops && curl -sL https://raw.githubusercontent.com/strands-agents/agent-sop/main/agent-sops/eval.sop.md -o ~/my-sops/eval.sop.md
```

```bash
mkdir agent-evaluation-project && cd agent-evaluation-project && cp -r /path/to/your-agent . && git clone https://github.com/strands-agents/evals evals-main
```

MCP 설정에 `strands-agents-sops mcp --sop-paths ~/my-sops`를 등록하고 Claude Code를 연 뒤, 순서대로 요청한다.

1. `/Eval generate an evaluation plan for ./your-agent using strands evals sdk at ./evals-main. Focus on tool calling accuracy, 10 test cases`
2. `eval/eval-plan.md`를 직접 읽고 지표와 시나리오를 확인하거나 고친다 → `yes`
3. `eval/test-cases.jsonl`을 확인한다 → `yes` (스크립트 작성, 실행, 결과 저장)
4. `eval/results/` 확인 → `yes` (`eval-report.md` 생성)
5. 리포트의 Critical 항목부터 에이전트를 고치고 3단계를 다시 실행해 점수 변화를 비교한다.

> **참고:** `curl` 명령은 공개 저장소의 SOP 원본을 받는 예시다. 문서 페이지는 "eval.sop.md를 ~/my-sops/에 복사한다"라고만 적고 있다.

## 핵심 정리

- Eval SOP(내부 이름 EvalKit)는 평가 엔지니어의 작업 절차를 MUST/SHOULD/MAY로 굳힌 프롬프트다. 받는 파라미터는 `agent_path` 하나만 필수다.
- 산출물은 모두 에이전트 폴더의 형제인 `eval/`에 쌓이고, 단계마다 `eval-plan.md`의 요구사항 로그와 진행 기록이 갱신된다.
- 기본 규모는 케이스 3개, 지표 1~2개로 작다. 원하는 규모와 초점은 처음 요청에 명시한다.
- 구현 전에 최신 SDK 문서(context7)나 SDK 소스 클론이 필수다. `evals-main/`을 미리 준비하면 막히지 않는다.
- 모의 실행을 금지하고, 리포트 단계에서 시뮬레이션 레드 플래그를 점검하며, 모든 권고는 결과 수치를 근거로 대야 한다.
