# run: 실험 실행하기 (run: Execute an Experiment)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/cli/run/

**한눈에 보기**

- `strands-evals run`은 평가를 실행하고 `EvaluationReport`를 출력하거나 파일로 쓴다.
- 실험 파일 모드와 임시(ad-hoc) 모드가 있으며, 둘은 함께 쓸 수 없다.
- 보통은 새 `Agent`를 반환하는 팩토리를 `--agent`로 넘기고, 특수한 경우에만 `--task`를 쓴다.
- `--max-workers`, `--data-store`, `--fail-on`, `--exit-zero`, `-o`로 병렬성·캐싱·종료 코드·출력을 제어한다.
- `--diagnose`로 실행 중 실패 원인 분석을, `--trace-attributes`/`--custom-evaluator`로 트레이스 속성과 커스텀 평가자를 추가한다.

---

`strands-evals run`은 평가를 실행하고 `EvaluationReport`를 출력하거나 파일로 쓴다. 두 가지 모드가 있다.

| 모드 | 사용법 |
| --- | --- |
| **실험 파일 모드** | `EXPERIMENT_FILE`(`Experiment.to_file`이 만든 JSON 문서)을 넘긴다. |
| **임시(ad-hoc) 모드** | 파일을 생략하고 `--input`과 함께 `--evaluator`, `--expected-output`, `--rubric` 중 하나 이상을 넘긴다. 실험을 따로 작성하지 않고 단일 케이스를 실행한다. |

두 모드는 서로 배타적이라 섞어 쓰면 argparse가 거부한다.

## `--agent`와 `--task` 중 고르기

`--agent`가 표준 경로다. 호출할 때마다 새 `strands.Agent`를 반환하는 팩토리 호출 가능 객체를 받는다.

```python
# my_pkg/agents.py
from strands import Agent
from strands.vended_tools import notebook

def build_agent():
    return Agent(tools=[notebook], callback_handler=None)
```

CLI는 이 팩토리를 감싸는 표준 태스크 래퍼를 자동으로 만든다. 흐름은 다음과 같다.

1. 텔레메트리 설정
2. 케이스별 OTel 컨텍스트 설정(`session.id`, `gen_ai.conversation.id`)
3. 팩토리 호출
4. `case.input`으로 에이전트 호출
5. 스팬을 `Session`으로 매핑
6. `{"output", "trajectory"}` 반환

트레이스 기반 평가자(`HelpfulnessEvaluator`, `FaithfulnessEvaluator`, `GoalSuccessRateEvaluator` 등)는 이 `trajectory`를 바로 읽는다.

팩토리는 케이스별 커스터마이징을 위해 `Case` 인자 하나를 받을 수도 있다.

```python
def build_agent(case):
    tools = [notebook] if (case.metadata or {}).get("use_notebook") else []
    return Agent(tools=tools, callback_handler=None)
```

이미 만들어 둔 `strands.Agent` 인스턴스나 `Agent` 하위 클래스는 거부된다. 대화 상태가 케이스 사이로 새어 나가기 때문이다.

`--task`는 표준 형태에 맞지 않는 태스크(멀티턴 루프, 커스텀 세션 매핑 등)를 위한 탈출구다. `Callable[[Case], dict|str]`을 받는다. `--task`를 쓰면 에이전트 생성은 사용자가 책임지며, `--trace-attributes`는 아무 효과가 없고 경고 로그만 남긴다.

| 플래그 | 받는 대상 | 용도 |
| --- | --- | --- |
| `--agent` | 새 `strands.Agent`를 반환하는 팩토리 (인자 없음 또는 `Case` 하나) | 표준 경로. 텔레메트리와 `trajectory`를 CLI가 처리 |
| `--task` | `Callable[[Case], dict\|str]` | 비표준 태스크. 에이전트 생성과 세션 매핑을 직접 처리 |

두 플래그 모두 `MODULE:ATTR` 참조를 받는다. [엔트리 포인트 규칙](index.md)을 참고한다.

> 💡 **이해 포인트:** `--agent` 팩토리는 [태스크 데코레이터](../how-to/eval_task.md)의 `@eval_task(TracedHandler())`와 같은 역할을 CLI에서 해 준다고 보면 된다.

## 실험 파일로 실행하기

```bash
# 먼저 스키마를 검사한 뒤, 팩토리로 실행한다
strands-evals validate experiments/customer_service.json
strands-evals run experiments/customer_service.json \
  --agent my_pkg.agents:build_agent \
  --display
```

`--display`는 입력, 기대 출력, 실제 출력, 평가자별 점수를 담은 Rich 표를 stdout에 그린다.

`run`은 기본 stdout 출력이 전역 `--rich`/`--json` TTY 자동 감지를 따르지 **않는** 유일한 서브커맨드다. Rich 표를 만들려면 모든 케이스 행을 미리 순회해야 하는데, 큰 실험에서는 출력을 보통 `strands-evals report`로 파이프하거나 `-o`로 파일에 쓰기 때문에 낭비가 된다. 구체적으로, `--display`와 `-o`가 둘 다 없을 때는 다음과 같다.

| 상황 | stdout 동작 |
| --- | --- |
| `--json` 지정 (또는 stdout이 파이프) | 평탄화된(flattened) 리포트 JSON을 stdout에 출력 |
| TTY이고 `--json`/`--rich` 없음 | stdout에 아무것도 출력하지 않음 (결과를 보려면 `--display`) |
| `-o PATH` 지정 | JSON을 파일에 쓰고, stdout에는 아무것도 출력하지 않음 |

## 임시(ad-hoc) 실행

실험 파일 없이 한 번만 확인할 때 쓴다.

```bash
# 에이전트 응답에 대한 부분 문자열 일치 검사
strands-evals run \
  --input "What is the capital of France?" \
  --expected-output "Paris" \
  --agent my_pkg.agents:build_agent

# 루브릭을 쓰는 LLM-as-judge
strands-evals run \
  --input "Explain recursion in one paragraph." \
  --rubric "Score 1.0 if accurate and one paragraph. Score 0.0 otherwise." \
  --agent my_pkg.agents:build_agent

# 기본 제공 단축 이름 평가자
strands-evals run \
  --input "Is 17 prime?" \
  --evaluator helpfulness \
  --agent my_pkg.agents:build_agent
```

임시 모드의 자동 연결(auto-wiring) 규칙은 다음과 같다.

| 지정한 플래그 | 자동으로 붙는 평가자 |
| --- | --- |
| `--expected-output TEXT` (`--evaluator` 없음) | `Contains(value=TEXT)` |
| `--rubric TEXT` (`--evaluator` 없음) | `OutputEvaluator(rubric=TEXT)` |
| `--expected-output`과 `--rubric` 함께 | 두 자동 평가자가 모두 추가된다 |
| `--evaluator` 명시 | 자동 연결이 꺼진다. 더 추가하려면 `--evaluator`를 반복한다 |

`--evaluator`는 기본 제공 단축 이름(shortname)이나 커스텀 `Evaluator` 하위 클래스를 가리키는 `MODULE:CLASS`를 받는다. 단축 이름 평가자는 인자 없이 생성된다. 커스텀 루브릭, 심사(judge) 모델, 대상 도구 이름 같은 세부 설정은 실험 파일에 넣어야 한다.

기본 제공 단축 이름: `coherence`, `conciseness`, `correctness`, `equals`, `faithfulness`, `goal-success-rate`, `harmfulness`, `helpfulness`, `instruction-following`, `refusal`, `response-relevance`, `stereotyping`, `tool-parameter-accuracy`, `tool-selection-accuracy`.

## 동시성, 캐싱, 종료 코드

```bash
strands-evals run experiments/regression.json \
  --agent my_pkg.agents:build_agent \
  --max-workers 8 \
  --data-store ./.cache/regression \
  --fail-on threshold:0.8 \
  -o reports/regression.json
```

| 플래그 | 기본값 | 설명 |
| --- | --- | --- |
| `--max-workers` | `1` | `run_evaluations_async`의 병렬 수 |
| `--data-store DIR` | - | `LocalFileTaskResultStore`를 켜서, 캐시된 태스크 출력이 있으면 재실행을 건너뛴다. 자세한 내용은 [결과 캐싱](../how-to/result_caching.md) 참고 |
| `--fail-on` | `any` | 종료 코드 규칙. `any`: 케이스가 하나라도 실패하면 0이 아닌 코드로 종료. `none`: 완료되면 항상 0. `threshold:0.X`: 리포트의 전체 점수가 임계값보다 낮으면 0이 아닌 코드로 종료 |
| `--exit-zero` | - | `--fail-on`을 무시하고 항상 0을 반환한다. 빌드를 깨지 않고 리포트만 기록하고 싶을 때 유용하다 |
| `-o PATH` | - | 평탄화된 리포트 JSON을 파일에 쓴다. `-o`가 없으면 JSON은 stdout으로 간다 |

모든 서브커맨드가 공유하는 종료 코드 체계는 [CLI 개요](index.md)의 "종료 코드" 절에 있다.

## 실행 중 진단

`run`에 실패 시 진단을 붙이면 점수와 함께 근본 원인도 기록할 수 있다.

```bash
strands-evals run experiments/regression.json \
  --agent my_pkg.agents:build_agent \
  --diagnose on_failure \
  --confidence medium \
  --display
```

`--diagnose`는 `on_failure` 또는 `always`를 받는다. 진단에는 `Session` 궤적이 필요한데, 이것은 `--agent`를 쓸 때만 만들어진다. `--display`와 함께 쓰면 권장 사항(recommendations)이 Rich 표에 표시된다.

| 플래그 | 값 | 설명 |
| --- | --- | --- |
| `--diagnose` | `on_failure` \| `always` | 실패한 케이스만, 또는 모든 케이스를 진단 |
| `--confidence` | 예: `medium` | 실패 감지의 최소 신뢰도 임계값 ([diagnose](diagnose.md) 참고) |

## 트레이스 속성과 커스텀 평가자

```bash
strands-evals run experiments/regression.json \
  --agent my_pkg.agents:build_agent \
  --trace-attributes service.name=billing \
  --trace-attributes deployment.env=staging \
  --custom-evaluator my_pkg.evaluators:DomainSafetyEvaluator
```

| 플래그 | 반복 가능 | 설명 |
| --- | --- | --- |
| `--trace-attributes KEY=VALUE` | 예 | 케이스별 컨텍스트에 W3C Baggage로 설정되어 에이전트가 내보내는 모든 스팬에 찍힌다. `session.id`와 `gen_ai.conversation.id`는 항상 케이스에서 설정되므로, 이 플래그는 추가 키용이다. `--task`를 쓸 때는 효과가 없다. |
| `--custom-evaluator MODULE:CLASS` | 예 | `Experiment.from_file` 전에 커스텀 `Evaluator` 하위 클래스를 등록해 역직렬화기가 복원할 수 있게 한다. 임시 모드에서는 무시된다(이때는 `--evaluator`에 `MODULE:CLASS`를 직접 넘긴다). |

## 다음 단계

- [태스크 데코레이터(Task Decorator)](../how-to/eval_task.md): `--agent`가 자동으로 만드는 태스크 래퍼의 Python 버전. 스크립트에서 쓴다.
- [결과 캐싱(Result Caching)](../how-to/result_caching.md): `--data-store`가 무엇을 쓰고 캐시 적중이 어떻게 동작하는지.
- [`report`](report.md): `run`이 내보낸 리포트 JSON 렌더링.

## 핵심 정리

- `run`은 실험 파일 모드와 `--input` 기반 임시 모드가 있으며 둘은 함께 쓸 수 없다.
- `--agent`는 케이스마다 새 `Agent`를 반환하는 팩토리를 받아 텔레메트리와 `trajectory`를 자동 처리한다. 미리 만든 인스턴스는 거부되고, 비표준 태스크는 `--task`로 넘긴다.
- `run`은 TTY 자동 감지를 따르지 않아, 터미널에서는 `--display`를 붙여야 결과가 보인다.
- 임시 모드에서 `--expected-output`은 `Contains`, `--rubric`은 `OutputEvaluator`로 자동 연결되고, `--evaluator`를 명시하면 자동 연결이 꺼진다.
- `--fail-on`(`any`/`none`/`threshold:0.X`)과 `--exit-zero`로 CI 종료 코드를, `--data-store`로 캐싱을, `--max-workers`로 병렬성을 제어한다.
- `--diagnose`는 `--agent`와 함께 쓸 때만 동작하며, `--trace-attributes`와 `--custom-evaluator`는 반복 지정할 수 있다.
