# diagnose와 fetch: 세션 실패 분석하기 (diagnose and fetch: Analyze Session Failures)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/cli/diagnose/

**한눈에 보기**

- `strands-evals diagnose`는 직렬화된 `Session`에 대해 감지기(Detector) 파이프라인을 실행해 실패를 찾고 근본 원인을 분석한다.
- `strands-evals fetch`는 원격 트레이스 프로바이더에서 `Session` JSON을 가져온다.
- 두 명령을 파이프로 이으면 프로덕션 세션 하나를 한 줄로 진단할 수 있다.
- `fetch`는 `cloudwatch`, `langfuse`, `opensearch` 하위 명령을 제공하며, 자격 증명은 플래그가 아니라 환경 변수로 받는다.

---

`strands-evals diagnose`는 직렬화된 `Session`에 대해 [감지기(Detectors)](../detectors/index.md) 파이프라인을 실행하고, `strands-evals fetch`는 원격 트레이스 프로바이더에서 그 `Session` JSON을 만들어 낸다. 둘을 함께 쓰면 프로덕션 세션 하나를 파이프 한 번으로 진단할 수 있다.

## `diagnose`: 실패 감지와 근본 원인 분석

`diagnose`는 직렬화된 `Session`(트레이스 기반 평가자가 소비하는 것과 같은 `Session` 객체)을 대상으로 동작한다. 세 가지 모드가 있다.

```bash
# 전체 파이프라인: 실패를 감지하고 근본 원인을 분석한다
strands-evals diagnose session.json --confidence medium

# 감지만
strands-evals diagnose session.json --detect-only --confidence high

# 근본 원인 분석만
strands-evals diagnose session.json --rca-only

# stdin에서 읽고, JSON을 파일로 쓴다
cat session.json | strands-evals diagnose - --output diagnosis.json
```

| 모드 | 플래그 | 동작 |
| --- | --- | --- |
| 전체 파이프라인 | (둘 다 생략) | 실패 감지 + 근본 원인 분석(RCA) |
| 감지만 | `--detect-only` | 실패 감지만 수행 |
| 근본 원인 분석만 | `--rca-only` | RCA만 수행 |

| 플래그 | 기본값 | 설명 |
| --- | --- | --- |
| `--confidence` | `low` | 실패 감지의 최소 신뢰도 임계값 (`low` \| `medium` \| `high`) |
| `--model MODEL_ID` | - | 감지와 RCA에 쓰는 심사(judge) 모델을 바꾼다 |
| `--detect-only` / `--rca-only` | - | 서로 배타적이다. 둘 다 생략하면 전체 파이프라인을 실행한다 |
| `--output` | - | 결과 JSON을 파일로 쓴다 (예시에서 사용) |
| `-` (입력 위치) | - | 파일 대신 stdin에서 `Session`을 읽는다 |

결과가 TTY에 Rich로 출력되더라도 스크립트에서 쓸 수 있도록, 한 줄 요약(`diagnosis: N failure(s), M root cause(s)`)이 항상 stderr에 기록된다.

기반 API는 [감지기(Detectors)](../detectors/index.md)를 참고한다.

> 💡 **이해 포인트:** RCA는 Root Cause Analysis(근본 원인 분석)의 약자다. 감지 단계가 "무엇이 실패했는지"를 찾는다면, RCA는 "왜 실패했는지"를 설명한다.

## `fetch`: 프로바이더에서 Session 가져오기

`fetch`는 `TraceProvider`를 감싸서, 세션 ID 하나에 대한 `Session` JSON을 쓴다. 출력은 `strands-evals diagnose -`로 바로 파이프할 수 있다. 프로바이더마다 별도의 하위 서브커맨드가 있으며, 자격 증명은 플래그가 아니라 환경 변수에서 읽는다.

```bash
# CloudWatch: --log-group 또는 --agent-name 중 하나 (둘 다는 안 됨)
strands-evals fetch cloudwatch \
  --session-id abc123 \
  --agent-name customer-service \
  --region us-east-1 \
  -o session.json

# Langfuse (langfuse extra 필요)
strands-evals fetch langfuse --session-id abc123 -o session.json

# OpenSearch (opensearch extra 필요)
strands-evals fetch opensearch \
  --session-id abc123 \
  --host https://localhost:9200 \
  --username admin --password "$OS_PASSWORD" \
  -o session.json

# 한 번의 파이프로 가져와서 진단하기
strands-evals fetch cloudwatch --session-id abc123 --agent-name customer-service \
  | strands-evals diagnose - --confidence medium
```

| 하위 명령 | 설치 요구 사항 | 주요 플래그·설정 |
| --- | --- | --- |
| `cloudwatch` | 항상 사용 가능 (boto3가 런타임 의존성) | `--log-group`과 `--agent-name` 중 정확히 하나를 지정한다. `--agent-name`은 `describe_log_groups`로 로그 그룹을 찾는다. `--lookback-days` 기본값은 `30`. `--region`으로 리전을 지정한다 |
| `langfuse` | `pip install strands-agents-evals[langfuse]` | 환경 변수 `LANGFUSE_PUBLIC_KEY` / `LANGFUSE_SECRET_KEY`를 읽는다 |
| `opensearch` | `pip install strands-agents-evals[opensearch]` | `--host`로 엔드포인트를 지정한다. 기본 인증은 `--username`과 `--password`를 함께 넘기고, 로컬 엔드포인트에는 `--no-verify-certs`를 쓴다 |

공통 플래그로 `--session-id`(대상 세션 ID)와 `-o`(출력 파일)가 있다. 출력은 항상 JSON이며, `-o`가 없으면 `Session` JSON이 stdout으로 간다.

> 💡 **이해 포인트:** 예시에서 비밀번호를 `"$OS_PASSWORD"`처럼 환경 변수로 넘기는 이유는 비밀번호를 명령줄이나 셸 기록에 직접 남기지 않기 위해서다.

## 다음 단계

- [감지기(Detectors)](../detectors/index.md): `strands-evals diagnose` 뒤에 있는 API와 `fetch`가 만드는 `Session`의 형태
- [원격 트레이스 평가(Evaluating remote traces)](../how-to/trace_providers.md): `fetch` 뒤에 있는 프로바이더와, 원격 트레이스를 평가자로 채점하는 방법
- [`run`](run.md): 실험 중 실패한 케이스를 자동으로 진단하기("실행 중 진단" 절)

## 핵심 정리

- `diagnose`는 `Session` JSON에 대해 전체 파이프라인, `--detect-only`, `--rca-only` 세 모드로 실행되며, 뒤의 두 플래그는 함께 쓸 수 없다.
- `--confidence`의 기본값은 `low`이고, `-`를 넘기면 stdin에서 읽는다.
- stderr에 항상 `diagnosis: N failure(s), M root cause(s)` 요약이 출력되어 스크립트에서 쓰기 쉽다.
- `fetch`는 `cloudwatch`/`langfuse`/`opensearch` 하위 명령으로 세션을 가져오며, 자격 증명은 환경 변수로 받는다.
- `fetch ... | diagnose -`로 프로덕션 세션을 한 번에 가져와 진단할 수 있다.
