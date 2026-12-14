# 명령줄 인터페이스 (Command-line Interface)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/cli/

**한눈에 보기**

- `strands-agents-evals`를 설치하면 `strands-evals` 콘솔 스크립트가 함께 설치된다. 공개 Python API를 얇게 감싼 래퍼라서 CI에서의 동작이 Python 스크립트와 같다.
- 서브커맨드는 `run`, `validate`, `report`, `diagnose`, `generate`, `fetch` 여섯 개다.
- `--agent`, `--task`, `--evaluator`, `--custom-evaluator`는 모두 `MODULE:ATTR` 형식의 참조를 받는다.
- 전역 플래그(`--json`, `--rich`, `-v`, `--debug`)와 종료 코드(0~3)는 모든 서브커맨드에서 같다.

---

`strands-agents-evals`를 설치하면 `strands-evals` 콘솔 스크립트도 함께 설치된다. CI 게이트나 일회성 작업용으로 공개 Python API를 얇게 감싼 래퍼다. 여섯 개의 서브커맨드가 라이브러리 호출에 그대로 대응하므로, CI에서의 동작이 Python 스크립트로 실행할 때와 같다.

| 명령 | 용도 |
| --- | --- |
| [`strands-evals run`](run.md) | `--agent` 팩토리나 `--task` 호출 가능 객체로 `Experiment`를 실행한다. 또는 `--input` + `--evaluator`/`--expected-output`/`--rubric`으로 단일 임시(ad-hoc) 케이스를 실행한다. |
| [`strands-evals validate`](report.md) | 직렬화된 `Experiment` JSON 파일의 스키마를 검사한다. `run` 전에 CI 게이트로 쓰기 좋다. ("`validate`: 실험 스키마 검사" 절 참고) |
| [`strands-evals report`](report.md) | 기존 `EvaluationReport` JSON을 Rich로 렌더링하거나 JSON으로 출력한다. |
| [`strands-evals diagnose`](diagnose.md) | `Session` JSON 파일에 대해 `detect_failures`, `analyze_root_cause`, 또는 전체 `diagnose_session` 파이프라인을 실행한다. |
| [`strands-evals generate`](generate.md) | 자유 형식 `--context`나 기존 `--experiment` 파일로부터 `ExperimentGenerator`를 이용해 `Experiment`를 합성한다. |
| [`strands-evals fetch`](diagnose.md) | 프로바이더(`cloudwatch`, `langfuse`, `opensearch`)에서 한 세션의 트레이스를 가져와, `diagnose`로 바로 파이프할 수 있는 `Session` JSON을 출력한다. ("`fetch`: 프로바이더에서 Session 가져오기" 절 참고) |

전체 플래그 목록은 각 서브커맨드에 `--help`를 붙여 실행하면 볼 수 있다.

## 설치

```bash
pip install strands-agents-evals
```

`strands-evals` 스크립트는 콘솔 엔트리 포인트로 등록되므로, 설치하고 나면 `PATH`에서 바로 실행할 수 있다.

## 엔트리 포인트 규칙

`--agent`, `--task`, `--evaluator`, `--custom-evaluator`는 모두 `MODULE:ATTR` 참조를 받는다. `pytest --pyargs`, `gunicorn`, `inspect-ai eval`이 쓰는 것과 같은 규칙이다.

두 가지 형식을 받는다.

| 형식 | 예시 | 해석 방법 |
| --- | --- | --- |
| **점 표기 모듈(Dotted module)** | `pkg.module:attr` | `importlib.import_module`로 해석한다. 현재 작업 디렉터리가 `sys.path`에 추가되므로, 옆에 있는 `agent.py`를 `PYTHONPATH=.` 없이 `agent:build_agent`로 쓸 수 있다. |
| **경로 형식(Path-like)** | `./agent.py:build_agent`, `../sibling/agent:build_agent`, `/abs/path/agent.py:build_agent` | 경로 구분자가 들어 있거나, `./`/`../`/`~`로 시작하거나, `.py`로 끝나는 경우 경로로 취급한다. |

## 전역 플래그

모든 서브커맨드는 부모 파서(parent parser)에서 같은 전역 플래그를 받는다.

| 플래그 | 용도 |
| --- | --- |
| `--json` | 기계가 읽을 수 있는 JSON을 stdout으로 출력한다. |
| `--rich` | Rich로 렌더링한 출력을 stdout으로 내보낸다. stdout이 TTY일 때의 기본값이다. |
| `-v`, `--verbose` | 로그 상세도를 높인다. 반복하면(`-vv`) `DEBUG` 수준이 된다. |
| `--debug` | `DEBUG` 로깅에 더해, 오류 시 전체 트레이스백을 보여 준다. |

`--json`과 `--rich`는 함께 쓸 수 없다. 둘 다 지정하지 않으면 stdout이 TTY인지 여부로 형식을 자동 결정한다.

> 💡 **이해 포인트:** 터미널에서 직접 실행하면(TTY) 사람이 보기 좋은 Rich 출력이, 파이프(`|`)나 파일로 넘기면 JSON이 기본으로 선택되는 방식이다.

## 종료 코드

모든 서브커맨드가 같은 종료 코드 체계를 쓴다. 그래서 0이 아닌 종료 코드로 CI 단계가 실패할 때 그 이유가 정확히 드러난다.

| 코드 | 의미 |
| --- | --- |
| `0` | 성공 (`run`의 경우: 모든 케이스 통과, 또는 `--fail-on=none` / `--exit-zero`) |
| `1` | `run`의 `--fail-on` 규칙에 걸린 평가 실패 |
| `2` | 잘못된 입력 (잘못된 플래그, 엔트리 포인트 누락, 스키마 오류) |
| `3` | 예상하지 못한 런타임 오류 |

`0`과 `1`을 가르는 `--fail-on` 규칙은 [`run`](run.md) 문서의 "동시성, 캐싱, 종료 코드" 절에서 설명한다.

## CI 연동

일반적인 CI 흐름은 `validate`(빠른 스키마 게이트)와 `run`(실제 평가)을 조합한다.

```yaml
# .github/workflows/evals.yml (발췌)
- name: Validate experiments
  run: strands-evals validate experiments/regression.json

- name: Run evaluations
  run: |
    strands-evals run experiments/regression.json \
      --agent my_pkg.agents:build_agent \
      --max-workers 8 \
      --data-store ./.cache/regression \
      --fail-on threshold:0.85 \
      -o regression-report.json

- name: Upload report
  if: always()
  uses: actions/upload-artifact@v4
  with:
    name: eval-report
    path: regression-report.json
```

`validate`는 에이전트를 호출하기 전에 스키마 오류가 있으면 0이 아닌 코드로 종료하고, `run`은 `--fail-on` 규칙에 따라 평가 실패 시 0이 아닌 코드로 종료한다. `--data-store`로 캐시한 결과 덕분에, 평가자나 에이전트만 바뀐 경우 재실행 비용이 적다.

## 다음 단계

- [`run`](run.md): 실험 파일이나 일회성 임시 케이스를 실행한다.
- [`generate`](generate.md): 컨텍스트 설명으로 실험을 합성한다(토픽 계획 사용 여부 선택 가능).
- [`diagnose`와 `fetch`](diagnose.md): 프로바이더에서 세션을 가져와 실패를 분석한다.
- [`report`와 `validate`](report.md): 리포트를 렌더링하고 실험 파일의 스키마를 검사한다.

## 핵심 정리

- `strands-evals`는 공개 Python API를 얇게 감싼 CLI로, `run`/`validate`/`report`/`diagnose`/`generate`/`fetch` 여섯 서브커맨드를 제공한다.
- 엔트리 포인트는 `pkg.module:attr`(점 표기) 또는 `./agent.py:build_agent`(경로 형식)로 지정하며, 현재 디렉터리가 `sys.path`에 추가된다.
- 출력 형식은 `--json`/`--rich`로 고르며, 생략하면 TTY 여부로 자동 결정된다.
- 종료 코드는 0(성공), 1(`--fail-on` 평가 실패), 2(잘못된 입력), 3(런타임 오류)으로 통일되어 있다.
- CI에서는 `validate`로 먼저 스키마를 검사하고, `run`에 `--data-store`와 `--fail-on`을 붙여 평가한다.
