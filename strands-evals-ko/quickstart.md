# Strands 평가 빠른 시작 (Strands evaluation quickstart)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/quickstart/

**한눈에 보기**

- SDK를 설치하고, 실험(Experiment)을 하나 작성하고, 내장 평가자로 에이전트 출력에 점수를 매기고, 결과를 읽기까지의 과정을 따라간다.
- 기본 심판 모델(judge model)은 Amazon Bedrock의 Claude이므로 AWS 자격 증명이 필요하다.
- 평가는 태스크(task), 케이스(case), 평가자(evaluator) 세 부분으로 이루어진다.
- `@eval_task()` 데코레이터를 쓰면 `Agent`만 반환해도 태스크가 된다.

Strands Evaluation은 에이전트를 배포하기 전과 후에 그 품질을 측정한다. 이 빠른 시작 문서는 첫 평가를 실행하는 데까지 안내한다. SDK를 설치하고, 실험 하나를 작성하고, 내장 평가자로 에이전트 출력에 점수를 매기고, 결과를 읽는다. 그다음 단계로는 [다음 단계](#다음-단계)에서 궤적·유용성(helpfulness) 점수 산정, CLI, 커스텀 평가자, 테스트 자동 생성을 소개한다.

## SDK 설치

먼저 Python 3.10 이상이 설치되어 있는지 확인한다.

가상 환경을 만들고 활성화한다.

```bash
python -m venv .venv
```

| 환경 | 활성화 명령 |
|------|-------------|
| macOS / Linux | `source .venv/bin/activate` |
| Windows (CMD) | `.venv\Scripts\activate.bat` |
| Windows (PowerShell) | `.venv\Scripts\Activate.ps1` |

평가 SDK를 핵심 Strands Agents SDK, 도구와 함께 설치한다.

```bash
pip install strands-agents-evals strands-agents
```

## 자격 증명 설정

Strands Evaluation은 Strands Agents와 같은 모델 공급자(model provider)를 쓴다. 기본적으로 평가자는 Amazon Bedrock의 Claude를 심판 모델로 사용한다.

> 💡 **이해 포인트:** "심판 모델"은 LLM-as-a-Judge 방식에서 에이전트의 답을 읽고 점수를 매기는 모델이다. 평가 대상 에이전트와는 별개다.

아래 예제를 실행하려면 Claude를 호출(invoke)할 권한이 있는 AWS 자격 증명을 다음 중 한 가지 방법으로 설정한다.

1. **환경 변수**: `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, 필요하면 `AWS_SESSION_TOKEN`
2. **AWS 자격 증명 파일**: `aws configure`
3. **IAM 역할**: EC2, ECS, Lambda 같은 AWS 서비스에서 실행할 때

그리고 [AWS 문서](https://docs.aws.amazon.com/bedrock/latest/userguide/model-access-modify.html)를 따라 Amazon Bedrock 콘솔에서 모델 접근(model access)을 활성화한다.

## 첫 평가 실행

평가는 세 부분으로 이루어진다.

| 구성 요소 | 역할 |
|-----------|------|
| 태스크(task) | 에이전트의 출력을 만들어 낸다 |
| 케이스(case) | 입력과 기대하는 결과를 정의한다 |
| 평가자(evaluator) | 각 결과에 점수를 매긴다 |

`OutputEvaluator`는 사용자가 작성한 루브릭(rubric, 채점 기준)에 맞춰 응답에 점수를 매긴다.

`basic_eval.py`를 만든다.

```python
from strands import Agent
from strands_evals import eval_task, Case, Experiment
from strands_evals.evaluators import OutputEvaluator

# @eval_task 데코레이터가 반복 코드를 처리한다: Agent만 반환하면 된다
@eval_task()
def get_response():
    return Agent(
        system_prompt="You are a helpful assistant that provides accurate information.",
        callback_handler=None
    )

# 테스트 케이스 생성
test_cases = [
    Case[str, str](
        name="knowledge-1",
        input="What is the capital of France?",
        expected_output="The capital of France is Paris.",
        metadata={"category": "knowledge"}
    ),
    Case[str, str](
        name="knowledge-2", 
        input="What is 2 + 2?",
        expected_output="4",
        metadata={"category": "math"}
    ),
    Case[str, str](
        name="reasoning-1",
        input="If it takes 5 machines 5 minutes to make 5 widgets, how long does it take 100 machines to make 100 widgets?",
        expected_output="5 minutes",
        metadata={"category": "reasoning"}
    )
]

# 커스텀 루브릭으로 평가자 생성
evaluator = OutputEvaluator(
    rubric="""
    Evaluate the response based on:
    1. Accuracy - Is the information factually correct?
    2. Completeness - Does it fully answer the question?
    3. Clarity - Is it easy to understand?
    
    Score 1.0 if all criteria are met excellently.
    Score 0.5 if some criteria are partially met.
    Score 0.0 if the response is inadequate or incorrect.
    """,
    include_inputs=True
)

# 실험 생성 및 실행
experiment = Experiment[str, str](cases=test_cases, evaluators=[evaluator])
report = experiment.run_evaluations(get_response)

# 결과 출력
report.display()

# 나중에 분석할 수 있도록 실험 저장
experiment.to_file("basic_evaluation")
print("\nExperiment saved to ./basic_evaluation.json")
```

위 루브릭이 정한 점수 척도는 다음과 같다.

| 점수 | 기준 |
|------|------|
| 1.0 | 정확성(Accuracy), 완전성(Completeness), 명확성(Clarity)을 모두 훌륭하게 충족 |
| 0.5 | 일부 기준만 부분적으로 충족 |
| 0.0 | 응답이 부적절하거나 틀림 |

> 💡 **이해 포인트:** `Case[str, str]`의 두 타입 파라미터는 각각 입력 타입과 출력 타입이다. `include_inputs=True`는 심판 모델이 채점할 때 케이스의 입력(질문)도 함께 보게 한다는 의미다.

실행한다.

```bash
python -u basic_eval.py
```

`display()`는 터미널을 지우고 전체 점수와 통과율(pass rate)을 출력한 뒤, 케이스별 점수와 통과 여부를 표로 보여 준다. 심판 모델이 왜 그렇게 채점했는지 읽고 싶다면 대신 `report.run_display()`를 호출한다. 대화형 화면이 열리며, 케이스 번호를 입력하면 해당 케이스가 펼쳐지고 `q`를 입력하면 종료한다.

실험은 `basic_evaluation.json`으로 저장되므로 나중에 다시 불러오거나 다른 실행 결과와 비교할 수 있다. 케이스가 많다면 `Experiment`의 `run_evaluations_async`로 케이스를 동시에 실행할 수 있으며, 반환되는 리포트는 동일하다.

> **참고: @eval_task 데코레이터**
> `@eval_task()` 데코레이터는 반복 코드(boilerplate)를 없애 준다. 함수는 `Agent`(자동으로 `case.input`을 넣어 호출된다), `str`, `dict` 중 하나를 반환하면 된다. 트레이스 기반 평가자를 쓸 때는 `@eval_task(TracedHandler())`로 스팬(span)을 자동 수집한다. 자세한 내용은 [태스크 데코레이터 가이드](how-to/eval_task.md)를 참고한다.

## 다음 단계

이제 동작하는 평가가 하나 생겼다. 자연스러운 다음 경로는 다음과 같다.

1. [Eval SOP](eval-sop.md) — 에이전트를 평가하고 개선하는 반복 가능한 절차를 따른다.
2. [평가자 개요](evaluators/index.md) — 측정하려는 것에 맞는 내장 채점기(궤적, 유용성, 정확성, 결정적(deterministic) 평가자)를 고른다.
3. [커스텀 평가자](evaluators/custom_evaluator.md) — 내장 평가자가 맞지 않을 때 도메인 특화 채점을 만든다.
4. [명령줄 인터페이스](cli/index.md) — 셸에서 실험을 실행하고 평가를 CI에 연결한다.
5. [실험 생성기](experiment_generator.md) — 폭넓은 테스트 스위트를 자동으로 생성한다.

## 핵심 정리

- Python 3.10+ 가상 환경에서 `pip install strands-agents-evals strands-agents`로 설치한다.
- 기본 심판 모델은 Bedrock의 Claude이므로 AWS 자격 증명과 Bedrock 모델 접근 활성화가 필요하다.
- 평가 = 태스크(`@eval_task`) + 케이스(`Case`) + 평가자(`OutputEvaluator` 등)이며, `Experiment.run_evaluations()`로 실행한다.
- `report.display()`는 요약 표를, `report.run_display()`는 심판의 판단 근거까지 볼 수 있는 대화형 화면을 보여 준다.
- `experiment.to_file()`로 저장해 나중에 비교할 수 있고, 케이스가 많으면 `run_evaluations_async`를 쓴다.
