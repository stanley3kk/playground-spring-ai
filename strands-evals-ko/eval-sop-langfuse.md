# Eval SOP + Langfuse 연동: 진행 과정과 결과를 한 화면에서 보기

> 보충 노트다. 원문 사이트에는 이 주제의 페이지가 없다. 아래 내용은 Strands Evals SDK 소스(`strands-agents/evals`의 `experiment.py`, `telemetry/config.py`, `eval_task_handler.py`)와 Strands 트레이싱 문서를 근거로 구성했다. **코드는 실제 Langfuse 환경에서 실행해 보지 않았다.** 처음 적용할 때는 아래 "검증 체크리스트"부터 확인한다.

**한눈에 보기**

- 연동 방법은 OpenTelemetry(OTel)다. Strands 에이전트와 Evals SDK 모두 OTel 스팬을 만들고, Langfuse는 OTLP로 스팬을 받는다.
- Langfuse에서 볼 수 있는 것은 세 층이다. **① SOP 에이전트의 작업 과정**, **② 케이스별 평가 실행 트레이스**, **③ 평가 점수(Langfuse Scores)**.
- ①은 Eval SOP를 **Strands 에이전트로 직접 실행(방법 2)**할 때만 쉽게 된다. Claude Code(MCP 방식)로 실행하면 어시스턴트 자체의 작업 과정은 Langfuse 트레이스로 들어오지 않는다.
- ②는 OTLP 익스포터 한 줄이면 된다. ③은 평가자 스팬을 Langfuse Score로 바꿔 보내는 작은 스팬 프로세서를 하나 붙인다.
- 같은 `langfuse.session.id`를 쓰면 ①~③이 Langfuse의 **세션 하나**로 묶인다.

---

## 1. 전체 구조

```
┌──────────── Eval SOP 에이전트 (방법 2: Strands Agent) ────────────┐
│ Plan → Data → Eval → Report                                      │
│ LLM 호출, file_editor/shell 도구 호출 ── OTel ──┐  ①작업 과정     │
│   └─ shell: python eval/run_evaluation.py      │                 │
└──────────────────────┬─────────────────────────┼─────────────────┘
                       ▼                         │
┌──────── run_evaluation.py (별도 프로세스) ──────┼─────────────────┐
│ execute_case <case>                            │  ②평가 트레이스  │
│  ├─ task_execution <case>                      │                 │
│  │   └─ invoke_agent → LLM → tool …  ── OTel ──┤                 │
│  └─ evaluator <EvaluatorName>  (점수 속성) ─────┤                 │
│        └─ LangfuseEvalProcessor ── REST ───────┼──▶ ③Scores      │
└────────────────────────────────────────────────┼─────────────────┘
                                                 ▼
                         Langfuse  (같은 langfuse.session.id로 묶임)
```

## 2. Evals SDK가 이미 만들어 주는 스팬 (소스에서 확인)

`Experiment.run_evaluations()`와 `run_evaluations_async()`는 **전역 OTel TracerProvider가 설정되어 있으면** 케이스마다 아래 스팬을 만든다. 설정되어 있지 않으면 아무것도 내보내지 않는다(`NoOpTracerProvider`).

| 스팬 이름 | 주요 속성 | Langfuse에서 보이는 모습 |
|---|---|---|
| `execute_case {case_name}` | `gen_ai.evaluation.case.name`, `gen_ai.evaluation.case.input` | 케이스 하나 = 트레이스 하나(루트) |
| `task_execution {case_name}` | `gen_ai.evaluation.data.input` / `expected_output` / `actual_output`, `has_trajectory` | 입력, 기대 출력, 실제 출력 |
| (자식) 에이전트 스팬 | Strands 에이전트의 `invoke_agent`, 모델 호출, 도구 호출 | 토큰, 지연 시간, 도구 인자와 결과 |
| `evaluator {EvaluatorName}` | `gen_ai.evaluation.score.value`, `gen_ai.evaluation.score.label`, `gen_ai.evaluation.test_pass`, `gen_ai.evaluation.explanation` | 점수와 심판의 근거. 이 상태로는 **메타데이터**로만 보인다 |

> 💡 **이해 포인트:** 에이전트는 `task_execution` 스팬 안에서 실행된다. 그래서 같은 TracerProvider를 쓰기만 하면 에이전트의 LLM·도구 스팬이 자동으로 케이스 트레이스의 자식으로 붙는다. 점수는 스팬 속성에 들어 있을 뿐이라, Langfuse의 Scores 화면, 필터, 대시보드에서 쓰려면 Score 객체로 따로 보내야 한다. 3단계가 그 작업이다.

## 3. 준비

```bash
pip install "strands-agents[otel]" strands-agents-evals strands-agents-sops
```

환경 변수 (Langfuse 프로젝트 설정 → API Keys에서 발급):

```bash
export LANGFUSE_PUBLIC_KEY="pk-lf-..."
export LANGFUSE_SECRET_KEY="sk-lf-..."
export LANGFUSE_HOST="https://cloud.langfuse.com"   # 자체 호스팅이면 사내 Langfuse 주소
```

Langfuse의 OTLP 수신 경로는 `{LANGFUSE_HOST}/api/public/otel`이다. Python `OTLPSpanExporter`에 직접 넘길 때는 끝에 `/v1/traces`를 붙인다. 인증은 `public_key:secret_key`를 Base64로 인코딩한 `Basic` 헤더로 한다.

## 4. 공용 설정 모듈: `eval/langfuse_setup.py`

②와 ③을 담당한다. `run_evaluation.py`가 이 모듈을 import한다.

```python
"""Strands Evals 실행 트레이스와 점수를 Langfuse로 보낸다."""

import base64
import json
import os
import time
import urllib.request

from opentelemetry.sdk.trace import SpanProcessor
from strands_evals.telemetry import StrandsEvalsTelemetry


def _host() -> str:
    return os.environ.get("LANGFUSE_HOST", "https://cloud.langfuse.com").rstrip("/")


def _auth_header() -> dict[str, str]:
    raw = f"{os.environ['LANGFUSE_PUBLIC_KEY']}:{os.environ['LANGFUSE_SECRET_KEY']}"
    return {"Authorization": "Basic " + base64.b64encode(raw.encode()).decode()}


class LangfuseEvalProcessor(SpanProcessor):
    """스팬 시작 시 세션/태그를 찍고, evaluator 스팬이 끝나면 Langfuse Score를 만든다."""

    def __init__(self, session_id: str, tags: list[str]):
        self._session_id = session_id
        self._tags = tags

    def on_start(self, span, parent_context=None):
        # 주의: "session.id"는 덮어쓰지 않는다. Evals의 세션 매퍼가 케이스별 궤적을 나눌 때 쓰는 키다.
        span.set_attribute("langfuse.session.id", self._session_id)
        span.set_attribute("langfuse.trace.tags", self._tags)

    def on_end(self, span):
        attrs = span.attributes or {}
        if not span.name.startswith("evaluator ") or "gen_ai.evaluation.score.value" not in attrs:
            return
        ctx = span.get_span_context()
        payload = {
            "traceId": format(ctx.trace_id, "032x"),      # Langfuse는 OTel trace id를 그대로 trace id로 쓴다
            "observationId": format(ctx.span_id, "016x"),  # 점수를 evaluator 스팬에 붙인다
            "name": attrs.get("gen_ai.evaluation.name", span.name.removeprefix("evaluator ")),
            "value": float(attrs["gen_ai.evaluation.score.value"]),
            "dataType": "NUMERIC",
            "comment": attrs.get("gen_ai.evaluation.explanation") or None,
        }
        req = urllib.request.Request(
            f"{_host()}/api/public/scores",
            data=json.dumps(payload).encode(),
            headers={"Content-Type": "application/json", **_auth_header()},
            method="POST",
        )
        try:
            urllib.request.urlopen(req, timeout=10).close()
        except Exception as e:  # 점수 전송 실패가 평가 자체를 깨뜨리지 않게 한다
            print(f"[langfuse] score upload failed for {payload['name']}: {e}")

    def shutdown(self):
        pass

    def force_flush(self, timeout_millis: int = 30_000) -> bool:
        return True


def setup_langfuse(tags: list[str] | None = None) -> StrandsEvalsTelemetry:
    """반드시 Agent, TracedHandler, Experiment를 만들기 전에 한 번 호출한다."""
    session_id = os.environ.get("EVAL_LANGFUSE_SESSION") or time.strftime("eval-%Y%m%d-%H%M%S")
    telemetry = StrandsEvalsTelemetry().setup_otlp_exporter(
        endpoint=f"{_host()}/api/public/otel/v1/traces",
        headers=_auth_header(),
    )
    telemetry.tracer_provider.add_span_processor(LangfuseEvalProcessor(session_id, tags or ["strands-evals"]))
    print(f"[langfuse] session: {session_id}")
    return telemetry
```

**왜 Langfuse Python SDK 대신 REST를 쓰나:** Langfuse v3 SDK는 그 자체가 OTel 기반이라 전역 TracerProvider에 자기 프로세서를 붙일 수 있다. 그러면 같은 스팬이 두 번 올라갈 위험이 있다. 점수 하나 보내는 데는 `/api/public/scores` REST 호출이면 충분하다.

## 5. `run_evaluation.py`에 붙이기

```python
from eval.langfuse_setup import setup_langfuse

telemetry = setup_langfuse(tags=["strands-evals", "qa-agent"])   # ① 가장 먼저

from strands import Agent
from strands_evals import eval_task, Case, Experiment, TracedHandler
from strands_evals.evaluators import OutputEvaluator, HelpfulnessEvaluator

@eval_task(TracedHandler())          # 트레이스 기반 평가자를 쓸 때
def my_task():
    return Agent(callback_handler=None)

experiment = Experiment(cases=[...], evaluators=[OutputEvaluator(rubric="..."), HelpfulnessEvaluator()])
report = experiment.run_evaluations(my_task)
report.display()

telemetry.tracer_provider.force_flush()   # ② 끝에서 반드시. BatchSpanProcessor 버퍼를 비운다
```

- **순서가 중요하다.** OTel의 전역 TracerProvider는 한 번만 설정된다. `setup_langfuse()`를 먼저 호출하면 이후 `TracedHandler`가 만드는 `StrandsEvalsTelemetry()`와 Strands 에이전트가 모두 같은 전역 Provider를 쓴다. 그래서 in-memory 익스포터(궤적 수집용)와 OTLP 익스포터(Langfuse 전송용)가 함께 동작한다.
- `force_flush()`를 빼먹으면 스크립트가 끝날 때 마지막 몇 케이스의 스팬이 전송되지 않을 수 있다.
- **CLI를 쓸 때:** `strands-evals run ... --agent ...`는 CLI가 자체적으로 텔레메트리를 설정한다. 이 경우에는 표준 OTel 환경 변수(`OTEL_EXPORTER_OTLP_ENDPOINT`, `OTEL_EXPORTER_OTLP_HEADERS`)가 반영되는지 먼저 확인한다. 소스에서 확인하지는 않았다. 확실하게 하려면 Python 스크립트 방식을 쓴다.

## 6. SOP 진행 과정까지 보기: 방법 2 + 공통 세션 ID

Eval SOP를 Strands 에이전트로 직접 돌리면, SOP 에이전트의 LLM 호출과 `file_editor`/`shell` 도구 호출이 전부 트레이스로 남는다. 계획서를 언제 썼는지, 어떤 명령을 실행했는지, 어디서 실패하고 재시도했는지가 타임라인으로 보인다.

```python
# run_eval_sop.py — 평가 프로젝트 루트에서 실행
import base64, os, time

session_id = time.strftime("eval-sop-%Y%m%d-%H%M%S")
os.environ["EVAL_LANGFUSE_SESSION"] = session_id   # shell 도구로 띄우는 run_evaluation.py도 이 값을 물려받는다

host = os.environ.get("LANGFUSE_HOST", "https://cloud.langfuse.com").rstrip("/")
auth = base64.b64encode(f"{os.environ['LANGFUSE_PUBLIC_KEY']}:{os.environ['LANGFUSE_SECRET_KEY']}".encode()).decode()

from strands.telemetry import StrandsTelemetry
telemetry = StrandsTelemetry().setup_otlp_exporter(
    endpoint=f"{host}/api/public/otel/v1/traces",
    headers={"Authorization": f"Basic {auth}"},
)

from strands import Agent
from strands.vended_tools import file_editor, shell
from strands_agents_sops import eval as eval_sop

agent = Agent(
    system_prompt=eval_sop,
    tools=[file_editor, shell],
    trace_attributes={
        "langfuse.session.id": session_id,
        "langfuse.trace.tags": ["eval-sop"],
    },
)

agent(
    "Start Eval sop for ./qa-agent using strands evals sdk at ./evals-main. "
    "Requirement: in eval/run_evaluation.py, call setup_langfuse() from eval/langfuse_setup.py "
    "before creating any Agent/Experiment, and call telemetry.tracer_provider.force_flush() at the end."
)

while (user_input := input("\nYou: ")).lower() not in ("exit", "quit", "done"):
    agent(user_input)

telemetry.tracer_provider.force_flush()
print(f"Langfuse session: {session_id}")
```

동작 방식은 이렇다.

- `agent(...)`를 한 번 호출할 때마다 트레이스가 하나 생긴다. Plan, Data, Eval, Report 각 단계의 대화 턴이 같은 세션 안에 순서대로 쌓인다.
- Eval 단계에서 SOP 에이전트가 `shell`로 `python eval/run_evaluation.py`를 실행하면, 자식 프로세스가 `EVAL_LANGFUSE_SESSION`을 물려받는다. 그래서 케이스 트레이스와 점수가 **같은 Langfuse 세션**으로 들어온다.
- 4절의 `langfuse_setup.py`를 미리 `eval/`에 넣어 두고, 첫 요청에 사용 요구사항을 적는다. SOP는 사용자 요구가 기본 계획보다 우선한다(MUST). 다만 SOP에는 "트레이스 수집을 따로 구현하지 말라"는 규칙도 있다. 그래서 "수집"이 아니라 "기존 SDK 스팬을 Langfuse로 내보내기"라고 분명히 적는 편이 안전하다.

> **참고:** Claude Code(방법 1, MCP)로 SOP를 돌리면 ②와 ③은 똑같이 된다. 어시스턴트가 만든 `run_evaluation.py`가 이 모듈을 쓰기만 하면 된다. 하지만 ①, 즉 Claude Code 자신의 작업 과정은 Langfuse 트레이스로 들어오지 않는다. 단계별 기록이 필요하면 SOP가 매 단계 갱신하는 `eval/eval-plan.md`의 "Evaluation Progress" 표를 보거나, 방법 2를 쓴다.

## 7. Langfuse에서 보는 법

| 보고 싶은 것 | Langfuse 화면 |
|---|---|
| 한 번의 SOP 실행 전체 (①+②+③) | **Sessions** → `eval-sop-...` 세션 |
| 케이스 하나의 에이전트 동작 | **Traces** → `execute_case <name>` → 자식 스팬 트리 |
| 심판이 준 점수와 근거 | 트레이스 상세의 **Scores** 탭 (`comment`에 근거) |
| 평가자별 점수 분포·추이 | **Scores** 목록 필터(name = `OutputEvaluator` 등), 대시보드 |
| 실패한 케이스만 | Scores에서 value로 필터 → 해당 트레이스로 이동 |
| 실행 간 비교 | `langfuse.trace.tags`에 에이전트 버전·프롬프트 버전을 넣고 태그로 필터 |

## 8. 반대 방향: Langfuse에 이미 쌓인 운영 트레이스를 평가하기

운영 중인 에이전트가 이미 Langfuse로 트레이스를 보내고 있다면, Evals SDK가 그 트레이스를 **가져와서** 평가할 수도 있다([원격 트레이스 평가](how-to/trace_providers.md)).

```bash
pip install "strands-agents-evals[langfuse]"
```

```bash
strands-evals fetch langfuse --session-id abc123 -o session.json
```

Python에서는 `LangfuseProvider().get_evaluation_data(session_id)`로 같은 일을 한다. 그 결과를 평가자에 넣고, 4절의 방식으로 점수를 다시 Langfuse에 올리면 "운영 트레이스 → 오프라인 채점 → Langfuse에 점수 표시"의 순환이 만들어진다.

## 9. 검증 체크리스트 (처음 적용할 때)

1. 케이스 1개, 평가자 1개로 `run_evaluation.py`를 실행한다 → Langfuse Traces에 `execute_case ...`가 보이는지 확인한다.
2. 그 트레이스 아래에 에이전트 스팬(`invoke_agent` 등)이 **자식으로** 붙는지 확인한다. 따로 떨어진 트레이스로 보이면 `setup_langfuse()` 호출 순서를 확인한다.
3. 트레이스의 Scores 탭에 점수가 보이는지 확인한다. 안 보이면 콘솔의 `[langfuse] score upload failed` 메시지와 HTTP 상태 코드를 본다.
4. Sessions 화면에서 세션으로 묶이는지 확인한다. 안 묶이면 사용 중인 Langfuse 버전이 `langfuse.session.id` 속성을 지원하는지 확인한다.
5. `TracedHandler`를 쓰는 평가자(예: `HelpfulnessEvaluator`)의 점수가 연동 전과 같은지 확인한다. 궤적 매핑이 깨지지 않았다는 뜻이다.

## 핵심 정리

- Evals SDK는 이미 `execute_case` / `task_execution` / `evaluator` 스팬과 점수 속성을 만든다. 전역 TracerProvider에 Langfuse OTLP 익스포터만 붙이면 평가 실행 과정이 보인다.
- 점수를 Langfuse Scores로 쓰려면 `evaluator` 스팬이 끝날 때 `/api/public/scores`로 보내는 스팬 프로세서를 붙인다.
- 텔레메트리 설정은 Agent, TracedHandler, Experiment보다 먼저 하고, 끝에서는 `force_flush()`를 호출한다. `session.id`는 Evals가 쓰는 키이므로 그룹핑에는 `langfuse.session.id`를 쓴다.
- SOP 진행 과정까지 보려면 SOP를 Strands 에이전트(방법 2)로 돌리고, 환경 변수로 세션 ID를 평가 프로세스에 물려준다.
- 반대로 `LangfuseProvider` / `strands-evals fetch langfuse`로 Langfuse의 운영 트레이스를 가져와 평가할 수도 있다.
