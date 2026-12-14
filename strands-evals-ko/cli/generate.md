# generate: 실험 합성하기 (generate: Synthesize an Experiment)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/cli/generate/

**한눈에 보기**

- `strands-evals generate`는 `ExperimentGenerator`를 감싸 시작용 실험 파일을 LLM으로 만들어 준다.
- 원천은 자유 형식 컨텍스트(`--context`)나 기존 실험 파일(`--experiment`) 중 하나이며, 둘은 함께 쓸 수 없다.
- 컨텍스트 모드에서는 `--num-topics`로 토픽 계획을 써서 케이스를 여러 주제에 고르게 분산할 수 있다.
- 결과는 `-o`로 파일에 쓰거나 stdout으로 보내고, 그대로 `run`에 넣어 실행할 수 있다.

---

`strands-evals generate`는 [`ExperimentGenerator`](../experiment_generator.md)를 감싸서, 자유 형식 컨텍스트나 기존 실험 파일로부터 시작용 실험을 만든다. 두 원천 플래그(`--context`, `--experiment`)는 서로 배타적이다.

## 컨텍스트 설명으로 생성하기

가장 단순한 형태는 에이전트의 도구와 작업에 대한 설명을 받아 실험 파일을 쓰는 것이다.

```bash
strands-evals generate \
  --context "$(cat tools.txt)" \
  --task-description "Calculation and time-aware assistant" \
  --num-cases 10 \
  --evaluator TrajectoryEvaluator \
  -o experiments/generated.json
```

| 플래그 | 기본값 | 설명 |
| --- | --- | --- |
| `--context` | - | 자유 형식 텍스트. 파일 내용은 셸 치환(`"$(cat tools.txt)"`)으로 넣는다 |
| `--task-description` | - | 에이전트가 하는 작업 설명 (예시에서 사용) |
| `--num-cases` | `5` | 생성할 테스트 케이스 수 |
| `--evaluator` | - | (컨텍스트 모드 전용) 생성된 루브릭을 가진 기본 평가자를 붙인다. 선택지: `OutputEvaluator`, `TrajectoryEvaluator`, `InteractionsEvaluator`. 생략하면 자리표시자(placeholder) `Evaluator`가 들어간 실험이 만들어진다 |

## 토픽 계획과 함께 생성하기

큰 실험을 만들 때는 `--num-topics`를 넘긴다. 생성을 N개의 토픽별 프롬프트로 나눠서, 케이스가 한 주제에 몰리지 않고 에이전트가 하는 여러 일에 고르게 퍼지게 한다.

```bash
strands-evals generate \
  --context "$(cat tools.txt)" \
  --task-description "Customer service assistant" \
  --num-cases 15 \
  --num-topics 3 \
  --evaluator TrajectoryEvaluator \
  -o experiments/generated.json
```

`--num-topics`는 컨텍스트 모드에서만 적용된다. 토픽 계획이 케이스를 어떻게 분배하는지, Python에서 계획된 토픽을 어떻게 확인하는지는 [커버리지를 위한 토픽 계획(Plan topics for coverage)](../topic_planning.md)을 참고한다.

## 기존 실험으로 생성하기

```bash
strands-evals generate \
  --experiment experiments/baseline.json \
  --num-cases 20 \
  --extra-information "Focus on edge cases involving timezone handling." \
  -o experiments/expanded.json
```

- 새 케이스는 원본 실험에서 영감을 받아 만들어진다. 평가자는 원본의 기본값을 물려받으므로 `--evaluator`와 `--num-topics`는 거부된다.

| 플래그 | 반복 가능 | 설명 |
| --- | --- | --- |
| `--experiment` | - | 원본 실험 파일 |
| `--custom-evaluator MODULE:CLASS` | 예 | (실험 모드 전용) 원본을 불러오기 전에 커스텀 평가자를 등록한다 |
| `--extra-information` | - | (실험 모드 전용) 새 케이스와 루브릭을 위한 추가 컨텍스트 |

## 출력과 모델 선택

| 플래그 | 설명 |
| --- | --- |
| `--model MODEL_ID` | 생성기가 쓰는 심사(judge) 모델을 바꾼다 |
| `-o` | `Experiment.to_file`로 실험을 쓴다(`.json` 확장자가 강제된다). 없으면 JSON 문서를 stdout으로 쓴다 |

케이스 수와 평가자 수를 알려 주는 한 줄 요약이 stderr에 출력된다.

> 💡 **이해 포인트:** 요약이 stdout이 아니라 stderr로 가므로, `-o` 없이 stdout을 다른 명령으로 파이프해도 JSON이 깨지지 않는다.

## 생성한 뒤 실행하기

생성된 파일은 바로 [`run`](run.md)에 넣을 수 있다.

```bash
strands-evals generate \
  --context "$(cat tools.txt)" \
  --num-cases 10 \
  --evaluator OutputEvaluator \
  -o experiment.json
strands-evals run experiment.json --agent my_pkg.agents:build_agent --display
```

## 다음 단계

- [실험 생성기(Experiment Generator)](../experiment_generator.md): `strands-evals generate` 뒤에 있는 API
- [커버리지를 위한 토픽 계획(Plan topics for coverage)](../topic_planning.md): `--num-topics`가 내부에서 하는 일
- [직렬화(Serialization)](../how-to/serialization.md): 실험 파일의 디스크 저장 형식

## 핵심 정리

- `generate`는 `ExperimentGenerator`를 감싸 LLM으로 시작용 실험을 만들며, `--context`와 `--experiment` 중 하나만 쓴다.
- `--num-cases`의 기본값은 `5`이고, 컨텍스트 모드에서 `--evaluator`로 `OutputEvaluator`/`TrajectoryEvaluator`/`InteractionsEvaluator` 중 하나를 붙인다.
- `--num-topics`는 컨텍스트 모드 전용이며 케이스를 여러 토픽에 분산한다.
- 실험 모드는 원본의 평가자를 물려받으므로 `--evaluator`와 `--num-topics`를 거부하고, `--custom-evaluator`와 `--extra-information`을 받는다.
- `-o`는 `.json` 파일로 쓰고, 생략하면 stdout으로 출력하며, 요약은 stderr로 간다.
