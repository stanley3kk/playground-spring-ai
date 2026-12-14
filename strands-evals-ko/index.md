# Strands Evals SDK 개요 (Strands Evals SDK)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/

**한눈에 보기**

- Strands Evals는 에이전트(Agent)를 배포하기 전에 측정하고, 배포한 뒤에도 지켜보기 위한 SDK다.
- 평가자(Evaluator), 탐지기(Detector), 레드 티밍(Red teaming), 시뮬레이터(Simulator)를 하나의 SDK에서 제공한다.
- 가장 빠른 시작 방법은 패키지와 함께 설치되는 `strands-evals` CLI이고, 세밀한 제어가 필요하면 Python API를 쓴다.
- 레퍼런스 정보는 별도 섹션이 아니라 각 구성 요소를 설명하는 페이지에 들어 있다.

Strands Evals는 에이전트를 배포하기 전에 측정하고, 배포한 뒤에는 관찰하는 도구다. 에이전트의 출력(output)과 궤적(trajectory)에 점수를 매기고, 실패를 탐지하고 진단하며, 안전하지 않은 동작이 있는지 찔러 보고(probe), 운영 환경에서 마주칠 사용자와 도구를 시뮬레이션할 수 있다.

> 💡 **이해 포인트:** 궤적(trajectory)은 에이전트가 최종 답에 도달하기까지 거친 과정, 예를 들어 어떤 도구를 어떤 순서로 호출했는지에 대한 기록이다. 자세한 내용은 [평가는 어떻게 동작하는가](how-evaluation-works.md)에서 다룬다.

## 주요 문서

- [빠른 시작(Quickstart)](quickstart.md) — 첫 평가를 처음부터 끝까지 실행한다.
- [평가자(Evaluators)](evaluators/index.md) — 출력, 궤적, 상호작용(interaction)에 점수를 매긴다.
- [탐지기(Detectors)](detectors/index.md) — 실패를 찾아내고 근본 원인(root cause)을 추적한다.
- [레드 티밍(Red teaming)](red-teaming/index.md) — 에이전트에 안전하지 않은 동작이 있는지 찔러 본다.
- [시뮬레이터(Simulators)](simulators/index.md) — 에이전트가 만날 사용자와 도구를 시뮬레이션한다.
- [CLI](cli/index.md) — 명령줄에서 평가를 실행한다.

## CLI로 시작하기

Strands Evals를 가장 빨리 써 보는 방법은 패키지와 함께 설치되는 `strands-evals` 명령이다. 에이전트를 만드는 함수를 지정해 주면, 별도의 실행 스크립트(runner script) 없이 평가 전체를 실행한다.

```bash
pip install strands-agents-evals

# 일회성 검사: 에이전트의 답에 "Paris"가 들어 있는가?
strands-evals run \
  --input "What is the capital of France?" \
  --expected-output "Paris" \
  --agent my_agent:build_agent

# 에이전트 설명으로부터 시작용 실험을 생성한 뒤 실행한다
strands-evals generate \
  --context "$(cat tools.txt)" \
  --num-cases 10 \
  --evaluator OutputEvaluator \
  -o experiment.json
strands-evals run experiment.json --agent my_agent:build_agent --display
```

> 💡 **이해 포인트:** `--agent my_agent:build_agent`는 `모듈:함수` 형식이다. `my_agent.py` 모듈의 `build_agent` 함수가 에이전트를 만들어 반환한다는 뜻이다.

[CLI 섹션](cli/index.md)에는 실험 실행, 테스트 케이스 생성, 리포트 렌더링, 실패한 세션 진단 등 모든 하위 명령(subcommand)이 정리되어 있다.

## 에이전트에 점수 매기기

같은 평가를 Python API로도 쓸 수 있다. 커스텀 태스크, 평가자, 시뮬레이터가 필요할 때 이 방식을 쓴다. 평가는 세 가지로 이루어진다.

- 출력을 만들어 내는 **태스크(task)**
- 입력과 기대하는 결과를 정의하는 **케이스(case)**
- 각 결과에 점수를 매기는 **평가자(evaluator)**

```python
from strands import Agent
from strands_evals import eval_task, Case, Experiment
from strands_evals.evaluators import OutputEvaluator

@eval_task()
def get_response():
    return Agent(system_prompt="Answer accurately and concisely.")

cases = [
    Case[str, str](
        name="capital",
        input="What is the capital of France?",
        expected_output="Paris",
    )
]

evaluator = OutputEvaluator(rubric="Score 1.0 if the answer is correct, else 0.0.")

report = Experiment[str, str](cases=cases, evaluators=[evaluator]).run_evaluations(
    get_response
)
report.display()
```

[빠른 시작](quickstart.md)에서 이 코드를 처음부터 끝까지 실행하고 결과를 읽는 방법을 다룬다.

## 레퍼런스

Strands Evals는 레퍼런스 자료를 별도 섹션에 모으지 않고, 각 구성 요소를 설명하는 페이지에 둔다.

- 각 [평가자](evaluators/index.md) 페이지에 해당 평가자의 파라미터와 점수 산정 방식이 모두 정리되어 있다. [평가자 개요](evaluators/index.md)는 평가자마다 무엇을 검사하는지 요약하고 상세 페이지로 연결한다.
- [CLI 섹션](cli/index.md)이 `strands-evals` 명령의 레퍼런스다. 모든 하위 명령과 플래그, 종료 코드(exit code)가 들어 있다.

## 핵심 정리

- Strands Evals는 배포 전 측정과 배포 후 관찰을 위한 에이전트 평가 SDK다.
- 평가자, 탐지기, 레드 티밍, 시뮬레이터를 한곳에서 제공한다.
- `pip install strands-agents-evals`로 설치하면 `strands-evals` CLI가 함께 깔리며, `run`과 `generate`로 스크립트 없이 평가할 수 있다.
- Python API에서 평가는 태스크 + 케이스 + 평가자로 구성되고, `Experiment.run_evaluations()`로 실행한다.
- 파라미터와 플래그 같은 레퍼런스는 각 평가자 페이지와 CLI 섹션에 있다.
