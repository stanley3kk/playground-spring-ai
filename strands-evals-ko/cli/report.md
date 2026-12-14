# report와 validate: 파일 렌더링과 검사 (report and validate: Render and Check Files)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/cli/report/

**한눈에 보기**

- `strands-evals report`는 이전 `run`이 만든 `EvaluationReport` JSON을 Rich로 렌더링하거나 JSON으로 다시 출력한다.
- `report`는 `-`로 stdin을 받아 `run`과 파이프로 이을 수 있고, `-o`는 항상 JSON을 쓴다.
- `strands-evals validate`는 돈을 들여 실행하기 전에 `Experiment` JSON의 스키마를 검사한다.
- `validate`는 스키마·I/O 오류 시 0이 아닌 코드로 종료하므로 `run` 앞의 빠른 CI 게이트로 쓴다.

---

`strands-evals report`는 앞선 [`run`](run.md)이 만든 `EvaluationReport` JSON을 렌더링하고, `strands-evals validate`는 비용을 들여 실행하기 전에 `Experiment` JSON의 스키마를 검사한다.

## `report`: 기존 리포트 렌더링

```bash
# stdout에 정적 Rich 렌더링 (TTY에서는 Rich, 파이프에서는 JSON. 강제하려면 --rich)
strands-evals report reports/regression.json --rich

# 대화형 Rich 표 (행 펼치기/접기)
strands-evals report reports/regression.json --interactive

# 진단 권장 사항 포함
strands-evals report reports/regression.json --recommendations

# JSON으로 다시 출력
strands-evals report reports/regression.json --json
```

| 플래그 | 설명 |
| --- | --- |
| `--rich` | 정적 Rich 렌더링을 강제한다 (기본은 TTY에서 Rich, 파이프에서 JSON) |
| `--interactive` | 행을 펼치고 접을 수 있는 대화형 Rich 표 |
| `--recommendations` | 진단 권장 사항(recommendations)을 함께 보여 준다 |
| `--json` | JSON으로 다시 출력한다 |
| `-o PATH` | `--interactive`/`--rich`와 상관없이 항상 JSON을 파일에 쓴다 |
| `-` (입력 위치) | 파일 대신 stdin에서 리포트를 읽는다 |

`report`는 `-`를 받아 stdin에서 읽을 수 있으므로 `run`과 조합된다.

```bash
strands-evals run experiments/regression.json --agent my_pkg.agents:build_agent \
  | strands-evals report - --recommendations
```

`-o PATH`는 `--interactive`/`--rich`와 관계없이 항상 JSON을 쓴다. 그래서 `report`를 거쳐 안정적인 디스크 형식으로 저장할 수 있다.

> 💡 **이해 포인트:** 위 파이프 예시에서 `run`의 stdout은 파이프라 TTY가 아니므로, `run`은 평탄화된 리포트 JSON을 stdout으로 내보낸다. `report -`가 이를 받아 렌더링한다.

## `validate`: 실험 스키마 검사

```bash
strands-evals validate experiments/customer_service.json
# valid: 12 case(s), 3 evaluator(s) [OutputEvaluator, TrajectoryEvaluator, HelpfulnessEvaluator]
```

`validate`는 `Experiment.from_file`로 파일을 불러와 케이스 수와 평가자(Evaluator) 수를 알려 준다. 스키마 오류나 I/O 오류가 있으면 0이 아닌 코드로 종료하므로, `run` 전에 빠른 CI 게이트로 쓸 수 있다. 실험이 커스텀 평가자를 참조한다면 `--custom-evaluator MODULE:CLASS`(반복 가능)를 함께 넘긴다.

| 플래그 | 반복 가능 | 설명 |
| --- | --- | --- |
| `--custom-evaluator MODULE:CLASS` | 예 | 실험이 참조하는 커스텀 평가자 클래스를 등록한다 |

## 다음 단계

- [`run`](run.md): 이 명령들이 소비하는 리포트 JSON을 만든다.
- [직렬화(Serialization)](../how-to/serialization.md): `validate`와 `report`가 읽는 디스크 저장 형식
- [CI 연동(CI integration)](index.md): `validate`와 `run`을 워크플로에 연결하기("CI 연동" 절)

## 핵심 정리

- `report`는 `EvaluationReport` JSON을 Rich(정적/`--interactive`) 또는 JSON으로 출력하며, `--recommendations`로 진단 권장 사항을 함께 본다.
- `report -`로 stdin을 받아 `run ... | report -` 형태로 조합할 수 있다.
- `report`의 `-o`는 출력 형식 플래그와 관계없이 항상 JSON을 쓴다.
- `validate`는 `Experiment.from_file`로 불러와 케이스·평가자 수를 보고하고, 오류 시 0이 아닌 코드로 종료한다.
- 커스텀 평가자를 쓰는 실험은 `validate --custom-evaluator MODULE:CLASS`로 검사한다.
