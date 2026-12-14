# 구조화 출력 유사도 평가자 (Structured Output Similarity Evaluator)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/structured_output_evaluator/

**한눈에 보기**

- **무엇을 평가하나**: 에이전트의 구조화된 출력(Pydantic 모델)을 정답(Ground Truth)과 객체 전체가 아니라 **필드 단위로** 비교해, 어느 필드를 고쳐야 하는지 알려 준다.
- **평가 레벨**: 케이스마다 `EvaluationOutput` 하나를 반환하고, 필드별 세부 정보는 `metadata`에 담는다. 실행 전체에 대해서는 필드 경로별 혼동 행렬(Confusion Matrix)을 집계한다.
- **점수 방식**: 필드별 점수의 가중 평균(`0.0`~`1.0`). 계산으로 내는 결정론적 점수라 LLM 심판이 없다. `test_pass`는 점수와 `recall`이 모두 `match_threshold`(기본 `0.7`)를 넘어야 한다.
- **준비물**: 선택 의존성 `stickler` extra가 필요하다.

`StructuredOutputSimilarity` 평가자는 에이전트의 구조화된 출력을 정답과 객체 전체로 비교하지 않고 **필드별로** 채점한다. [`Equals`](deterministic_evaluators.md)가 `0.0` 아니면 `1.0`만 돌려준다면, `StructuredOutputSimilarity`는 *어느 필드를 고쳐야 하는지* 알려 준다. 열 개 필드 중 아홉 개를 맞힌 추출 결과가 하나도 못 맞힌 결과와 같은 점수를 받는 일이 더는 없다.

이 평가자는 결정론적이고 오프라인으로 동작한다. LLM 심판도, 자격 증명도, 호출당 비용도 없다. 설정은 에이전트가 이미 `structured_output_model`로 넘기는 Pydantic 모델에서 가져오므로 스키마나 어노테이션 작업이 필요 없다. `explain()`으로 추론된 모든 결정을 확인할 수 있다. 전체 예제는 [GitHub](https://github.com/strands-agents/harness-sdk/blob/main/site/docs/examples/evals-sdk/structured_output_evaluator.py)에서 볼 수 있다.

이 평가자를 쓰려면 선택 의존성 `stickler` extra가 필요하다. 이 extra는 채점 엔진인 [stickler](https://github.com/awslabs/stickler)를 설치한다.

```bash
pip install "strands-agents-evals[stickler]"
```

설치하지 않으면 평가자를 생성할 때 위 명령을 안내하는 `ImportError`가 발생한다.

## 주요 기능

- **필드 레벨 채점**: 단일 통과/실패가 아니라 필드별 점수와 필드별 지표를 낸다.
- **순서 무관 리스트 매칭**: 순서만 바뀌고 내용이 같은 리스트는 `0.0`이 아니라 `1.0`을 받는다.
- **설정 불필요**: 비교기(Comparator)와 임계값을 Pydantic 모델에서 추론한다.
- **결정론적, 오프라인**: 순수 계산이라 LLM 심판, 자격 증명, 호출당 비용이 없다.
- **검사 가능**: `explain()`이 필드마다 어떤 비교기를 왜 골랐는지 보고한다.
- **데이터셋 지표**: 실행 전체에 걸쳐 점 표기(Dotted) 필드 경로별 혼동 행렬 카운트를 낸다.

## 언제 사용하나

- 부분적 정확성이 중요한 추출 작업이나 구조화 출력 작업을 평가할 때
- 케이스가 실패했다는 사실만이 아니라 *어느* 필드가 퇴행했는지 알아야 할 때
- 순서가 의미 없는, 중첩 객체 리스트를 담은 출력을 채점할 때
- 모델 자격 증명이나 추론 비용 없이 CI/CD에서 평가를 돌릴 때
- 데이터셋 전체의 필드별 정확도를 추적해 가장 성능이 나쁜 필드를 겨냥할 때

출력이 스칼라 값이고 정확한 일치만 중요하다면 [`Equals`](deterministic_evaluators.md)를 쓰는 편이 낫다.

## 파라미터

| 파라미터 | 필수 여부 | 타입 | 기본값 | 설명 |
|---|---|---|---|---|
| `model_cls` | 필수 | `type[BaseModel] \| str` | — | 채점 기준이 되는 Pydantic 모델. 에이전트가 `structured_output_model`로 내보내는 모델과 같은 것을 쓴다. |
| `match_threshold` | 선택 | `float` | `0.7` | 이 유사도 이상이면 객체를 일치로 본다. |
| `weight_hints` | 선택 | `bool` | `False` | 스키마에서 필드별 가중치를 추론할지 여부. |
| `name` | 선택 | `str \| None` | `None` | 평가자 이름. 기본 `Evaluator`로 전달된다. |

각 파라미터의 세부 동작은 다음과 같다.

**`model_cls`**
- 모든 케이스를 이 모델로 변환(Coerce)한다. 검증에 실패한 출력은 예외를 던지지 않고, 이유를 적은 점수 `0.0` 행을 반환한다.
- 클래스를 가리키는 점 표기 경로 문자열도 받으므로, 저장한 실험을 다시 불러올 수 있다.
- 출력 타입이 섞인 테스트 묶음이라면 스키마마다 별도의 `Experiment`를 돌린다. 한 `Experiment` 안에서는 모든 평가자가 모든 케이스를 채점하므로, 스키마가 맞지 않는 쌍은 점수 `0.0` 행이 된다.

**`match_threshold`**
- `list[Model]` 원소, 단일 중첩 `BaseModel` 필드, `dict` 필드를 일치로 볼 기준을 정한다.
- 가중 점수도 이 값과 비교하므로, `test_pass` 규칙의 두 조건 모두를 좌우한다(아래 "점수 체계" 참고).
- 스칼라 필드의 임계값은 타입과 필드 이름으로 추론하며, 이 값의 영향을 받지 않는다.

**`weight_hints`**
- 기본적으로 꺼져 있어 가중치가 균등하게 유지된다. 추측한 업무 중요도 때문에 지표가 왜곡되지 않게 하기 위해서다.

**`name`**
- 스키마가 섞인 실행에서는 `report.metrics(evaluator="invoice")`처럼 넘기는 키가 되어, 스키마별 집계를 따로 읽을 수 있다.
- 집계를 읽기 쉽게 해 줄 뿐 격리하지는 않는다. 채점은 여전히 모든 평가자가 모든 케이스에 대해 실행하므로, 스키마마다 `Experiment`를 하나씩 쓴다.

## 기본 사용법

```python
from pydantic import BaseModel
from strands import Agent
from strands_evals import Case, Experiment, StructuredOutputReport
from strands_evals.evaluators import StructuredOutputSimilarity


class LineItem(BaseModel):
    sku: str | None = None
    quantity: int | None = None


class Invoice(BaseModel):
    invoice_id: str
    vendor_name: str
    total_amount: float | None = None
    line_items: list[LineItem] = []


def extract(case: Case) -> Invoice:
    agent = Agent(callback_handler=None)
    result = agent(case.input, structured_output_model=Invoice)
    return result.structured_output


cases = [
    Case(
        name="invoice-0042",
        input="INVOICE #INV-2024-0042, Acme Corporation: 2x WM-100, 5x UC-050. Total: $124.93",
        expected_output=Invoice(
            invoice_id="INV-2024-0042",
            vendor_name="Acme Corporation",
            total_amount=124.93,
            line_items=[
                LineItem(sku="WM-100", quantity=2),
                LineItem(sku="UC-050", quantity=5),
            ],
        ),
    ),
]

# 에이전트가 이미 structured_output_model로 내보내는 것과 같은 모델.
evaluator = StructuredOutputSimilarity(Invoice)

# report_cls를 주면 보고서가 아래 "평가 결과"에서 설명하는 집계 기능을 갖는다.
experiment = Experiment(cases=cases, evaluators=[evaluator], report_cls=StructuredOutputReport)
report = experiment.run_evaluations(extract)
report.run_display()
```

## 평가 결과

평가자는 케이스마다 다음 필드를 가진 `EvaluationOutput`을 하나씩 반환한다.

| 필드 | 설명 |
|---|---|
| `score` | 필드별 점수의 가중 평균(`0.0`~`1.0`) |
| `test_pass` | 불리언. 가중 점수가 `match_threshold`를 넘어야 하고, 찾을 값이 하나라도 있었다면 `recall`도 이를 넘어야 한다. 필드별 임계값은 각 필드의 점수를 정할 뿐 그 자체로 통과 관문은 아니다. |
| `reason` | 불완전한 필드 중 가장 약한 것들. 예: `"weakest fields: line_items=0.75"`, 또는 `"all fields matched"` |
| `label` | 모델 클래스 이름 |
| `metadata` | 필드 레벨 세부 정보 |

세부 정보는 평가자가 아니라 `metadata`에 실리므로 보고서와 함께 남는다. `report.model_dump_json()`으로 저장해도 유지되고, 저장한 보고서를 `StructuredOutputReport`로 다시 불러와도 아래 집계 기능이 동작한다. `report.per_case()`는 채점된 케이스마다 항목 하나씩 이 정보를 읽어 온다.

| 키 | 값 |
|---|---|
| `case`, `evaluator`, `model` | 케이스 이름, 평가자 이름, 모델 클래스 이름 |
| `overall_score`, `test_pass` | 해당 행의 점수와 판정 |
| `field_scores` | 최상위 필드별 점수. 예: `{"invoice_id": 1.0, ..., "line_items": 0.75}` |
| `precision`, `recall`, `f1` | "올바르게 비어 있음"을 무시하므로, 희소(Sparse) 스키마에서도 의미가 유지된다 |
| `matched` | stickler의 점수 기반 판정: `score >= match_threshold` |

```python
for row in report.per_case():
    print(row["case"], row["overall_score"], row["recall"], row["field_scores"])
```

실행 전체에 대해서는 집계를 읽는다.

```python
report.metrics()       # 필드별 혼동 행렬
evaluator.explain()    # 필드마다 선택된 비교기와 그 이유

StructuredOutputReport.from_file("report.json").metrics()   # 저장된 보고서
```

### 집계 메서드 사용 시 주의점

- `metrics`와 `per_case`는 `StructuredOutputReport`의 메서드다. 실험에 `report_cls=StructuredOutputReport`를 넘겼을 때만 `run_evaluations`가 이 클래스를 반환한다. 넘기지 않으면 두 메서드가 모두 없는 일반 `EvaluationReport`를 받는다.
- CLI와 `Experiment.from_file`로 다시 불러온 실험은 `report_cls`를 갖고 있지 않으므로, 보고서가 기본 클래스다. 집계하려면 저장된 보고서를 `StructuredOutputReport.from_file`로 다시 불러온다.
- 두 메서드 모두 출력 검증에 실패한 행은 건너뛴다. 그런 케이스는 보고서에는 보이지만 집계에서는 빠진다. 케이스 두 개 중 하나가 검증에 실패하면 `document_count`가 `1`로 보고된다.

### `report.metrics()` 읽는 법

`report.metrics()`는 `ProcessEvaluation` 하나를 반환하며, 그 `field_metrics` 속성을 읽는다. 집계 결과는 매핑이 아니라 Pydantic 모델이므로 `report.metrics()["field_metrics"]`는 `TypeError`를 낸다.

`field_metrics` 자체는 `line_items.sku`, `line_items.quantity` 같은 점 표기 경로를 키로 하는 dict다. 그래서 테스트 묶음 전체에서 실패하는 필드를 정확히 짚을 수 있다. 각 항목에는 다음이 들어 있다.

- 카운트: `tp`/`tn`/`fn`/`fa`/`fd`, 그리고 `fp` = `fa` + `fd`
- `cm_` 접두어가 붙은 파생 지표: `cm_precision`, `cm_recall`, `cm_f1`, `cm_accuracy`
- `mean_score`: 대부분의 경로에 있지만, `list[Model]` 부모 아래의 리프(Leaf)에는 없다. `total_amount`에는 있고 `line_items.sku`에는 없다. 단일 중첩 `BaseModel` 아래의 리프에는 있다.

```python
metrics = report.metrics()
metrics.field_metrics["total_amount"]["cm_precision"]
```

> 💡 **이해 포인트:** 카운트의 의미는 아래 "점수 체계" 절 끝부분에 정리되어 있다. 요약하면 `tp`는 맞힌 값, `tn`은 양쪽 모두 비어 있음, `fn`은 놓친 값(Miss), `fd`는 틀린 값(Wrong Value), `fa`는 정답에 없는 값을 지어낸 것(Invention)이다.

어떤 하위 경로가 집계되는지는 필드가 어떻게 중첩되었는지에 따라 다르고, 자식 지표가 부모 지표의 문제를 가릴 수 있다.

| 필드 타입 | 집계되는 하위 경로 | 주의할 점 |
|---|---|---|
| `list[Model]` | `match_threshold` 이상으로 매칭된 원소 쌍만. 문서 단위가 아니라 원소 단위로 센다 | 크게 틀린 원소는 자식 카운트에서 빠지므로, 자식 지표가 완벽해 보일 수 있다 |
| 중첩 `BaseModel` | 양쪽 모두에 객체가 있으면 점수와 상관없이 항상 | 객체가 빠진 문서는 부모에만 반영되므로, 부모의 `cm_recall`이 `0.667`인데 자식은 `1.0`으로 보일 수 있다 |
| `dict[str, Model]` | 정확히 일치해도 절대 집계하지 않음 | 부모 경로만 존재한다 |

`line_items` 같은 부모 경로는 항상 자식 경로와 함께 읽는다.

> **주의: `per_case()`는 일부 행을 빼므로 위치로 짝짓지 말 것**
> `report.per_case()`는 케이스 순서를 따르지만, 출력 검증에 실패한 행은 뺀다. 그런 케이스는 `report.scores`에는 점수 0인 행으로 남아 있으므로 두 시퀀스의 길이가 다르다. 위치가 아니라 `case` 값으로 조인한다.

## 점수 체계

점수는 **필드별 점수의 가중 평균**이며 `0.0`~`1.0` 범위이고 높을수록 좋다. 판정이 아니라 계산으로 내므로 같은 입력은 항상 같은 점수를 낸다.

`Equals`와 가장 분명하게 다른 점은 순서 처리다. 위 송장(Invoice) 예제 기준으로 보면 다음과 같다.

| 시나리오 | `Equals` | `StructuredOutputSimilarity` |
|---|---|---|
| 리스트 순서만 바뀌고 내용은 같음 | `0.0` | `1.0` |
| 수량 하나가 틀리고 리스트 순서도 바뀜 | `0.0` | `0.9375` |

두 번째 행에서 `reason`은 `"weakest fields: line_items=0.75"`다. `field_scores`는 `invoice_id`, `vendor_name`, `total_amount`에 `1.0`, `line_items`에 `0.75`를 주므로, 실패한 필드를 추측할 필요 없이 이름으로 바로 알 수 있다.

> 💡 **이해 포인트:** 필드가 4개이고 가중치가 균등하므로 (1.0 + 1.0 + 1.0 + 0.75) / 4 = 0.9375가 된다.

### 희소 스키마: 점수만 보지 말고 f1을 볼 것

양쪽 모두 비어 있는 필드는 `1.0`을 받는다. 모델이 올바르게 비워 둔 값은 맞힌 값이기 때문이다. 그런데 대부분 비어 있는 스키마에서는 이 점수가 전체를 지배한다. 정답이 필드 두 개만 채워진 10필드 모델은, **아무것도** 반환하지 않은 예측에도 `0.80`을 준다.

`match_threshold`를 올려도 해결되지 않는다. 선택적 필드의 꼬리가 길어질수록 통과에 필요한 점수가 `1.0`에 가까워지기 때문이다. 그래서 `test_pass`는 점수와 함께 `recall`도 확인한다. 이 예에서 점수 `0.80`은 기본값 `0.7`을 넘지만 `recall`이 `0.0`이므로, 케이스는 recall만으로 실패한다. 각 행의 `metadata`에 recall, precision, f1이 나오므로 그 이유를 확인할 수 있다.

하지만 recall이 완벽한 안전망은 아니다. recall은 `tp / (tp + fn)`이므로 *틀리게* 찾은 값은 무시한다. 틀린 값은 `fd`로 가고, 분자에도 분모에도 들어가지 않는다. 위 10필드 예에서 값 하나는 맞고 하나는 틀린 예측은 점수 `0.90`, **`recall` `1.0`**으로 **통과한다**. 이때 `precision`은 `0.5`, `f1`은 `0.667`이다.

여기서 두 가지 결론이 나온다.

- 희소 스키마에서는 점수나 `recall`만 보고하지 말고 `f1`을 보고한다. `recall`은 **틀리게** 반환한 값을 무시하므로 틀린 값이 섞인 문서에서도 `1.0`이 나올 수 있다. 그런데 *모든* 값이 틀리면 `tp`가 0이 되어 `recall`이 `0.0`으로 급락한다. 최선일 때 `1.0`, 중간일 때도 `1.0`, 최악일 때 `0.0`이라 품질에 비례해 서서히 떨어지지 않는다.
- 어떤 스칼라 값도 퇴화된(Degenerate) 경우들을 *서로* 구분하지 못한다. 구분할 수 있는 것은 `report.metrics()`의 카운트뿐이다.

10필드 모델에서 문서 여섯 개를 비교하면 차이가 보인다.

| 예측 | 점수 | `test_pass` | precision / recall / f1 | 카운트 |
|---|---|---|---|---|
| 모든 값이 맞음 | `1.0` | 통과 | `1.0` / `1.0` / `1.0` | `tp: 2, tn: 8` |
| 아무것도 반환하지 않음 | `0.80` | **실패** | `0.0` / `0.0` / `0.0` | `tn: 8, fn: 2` |
| 모든 값이 틀림 | `0.80` | **실패** | `0.0` / `0.0` / `0.0` | `tn: 8, fd: 2` |
| 정답은 비어 있는데 값을 지어냄 | `0.80` | **실패** | `0.0` / `0.0` / `0.0` | `tn: 8, fa: 2` |
| 실제로 양쪽 모두 비어 있음 | `1.0` | 통과 | `0.0` / `0.0` / `0.0` | `tn: 10` |
| 모든 값을 찾았고, 두 개를 더 지어냄 | `0.80` | 통과 | `0.5` / `1.0` / `0.667` | `tp: 2, tn: 6, fa: 2` |

여섯 개 중 네 개가 세 스칼라 모두 `0.0` / `0.0` / `0.0`이다. 그중 하나는 완벽하게 올바른 문서, 즉 정답이 정당하게 비어 있던 문서다. 그래도 통과 관문은 이들을 구분한다. 관문은 찾아야 할 것이 *있었는지*를 `tp + fn + fd`로 세므로, 모든 값이 틀린 문서를 찾을 것이 없던 문서로 착각하지 않는다. 찾을 것이 없었을 때는 `fa`가 0이어야 하므로, 값을 지어낸 경우도 잡아낸다.

어떤 스칼라도 문서가 *왜* 실패했는지 보여 주지 않으므로 카운트를 읽는다.

| 카운트 | 의미 |
|---|---|
| `fn` | 놓친 값 |
| `fd` | 틀린 값 |
| `fa` | 지어낸 값 |
| `tn` | 양쪽 모두 비어 있음. 실제로 비어 있는 문서는 `tn`*만* 가진다 |

마지막 행은 두 번째 한계를 보여 주는데, 이것은 의도된 설계다. 찾을 것이 있을 때 관문은 recall만 보므로, 모든 값을 찾으면서 추가 필드를 지어낸 예측도 통과한다. 정답 주석(Annotation)은 듬성듬성 달린 경우가 많아서, precision을 관문으로 쓰면 주석에서 단지 빠뜨린 필드를 추출했다는 이유로 에이전트를 실패 처리하게 된다. 더 엄격한 검사가 필요하면 행의 `metadata`에서 `precision`을 읽는다.

> 💡 **이해 포인트:** `test_pass` 규칙을 정리하면 다음과 같다.
> - 찾을 값이 있었을 때(`tp + fn + fd > 0`): 가중 점수 `>= match_threshold` 그리고 `recall >= match_threshold`
> - 찾을 값이 없었을 때: 가중 점수 `>= match_threshold` 그리고 `fa == 0`

## 모범 사례

1. **스키마마다 `Experiment`를 하나씩 쓴다**: `Experiment` 안의 모든 평가자는 모든 케이스를 채점한다. 출력 타입이 섞인 실험 하나는 점수 `0.0`인 교차 쌍을 만들어 `overall_score`와 `test_passes`를 오염시킨다. 스키마마다 별도 `Experiment`를 돌리고 보고서도 따로 읽는다. `name=`은 집계를 읽기 쉽게 할 뿐 채점을 격리하지 않는다.
2. **고칠 대상은 `report.metrics()`로 고른다**: 필드별 혼동 행렬은 데이터셋 전체에서 각 경로를 얼마나 자주 놓쳤는지 보여 준다. `cm_recall`로 직접 정렬하거나, `mean_score`가 없는 `list[Model]` 자식을 빼고 `mean_score`로 정렬한다. 부모 경로는 중첩 경로와 함께 읽는다.
3. **추론 결과를 믿기 전에 검토한다**: `explain()`을 호출해 필드마다 선택된 비교기와 임계값을 확인한다.
4. **희소 스키마에서는 점수와 함께 `f1`을 보고한다**: 점수만 보면 올바른 비어 있음에 점수를 주고, `recall`만 보면 틀리게 반환한 값을 무시한다.
5. **LLM 평가자와 함께 쓴다**: `StructuredOutputSimilarity`를 빠른 결정론적 관문으로 쓰고, 판단이 필요한 품질은 LLM 기반 평가자에 맡긴다.

## 관련 평가자

- [**결정론적 평가자 (Deterministic Evaluators)**](deterministic_evaluators.md): `Equals`, `Contains`, `StartsWith` 등 코드 기반 검사
- [**OutputEvaluator**](output_evaluator.md): 사용자 정의 루브릭을 쓰는 LLM 기반 출력 평가
- [**CorrectnessEvaluator**](correctness_evaluator.md): 참조 유무와 관계없이 쓰는 LLM 기반 사실 정확성 평가
- [**CustomEvaluator**](custom_evaluator.md): 직접 평가 로직을 만든다

## 핵심 정리

- `StructuredOutputSimilarity`는 Pydantic 출력을 필드 단위로 비교하는 결정론적 평가자로, `model_cls`에 에이전트의 `structured_output_model`을 그대로 넘기면 된다(`stickler` extra 필요).
- 리스트 순서에 무관하게 매칭하고, `reason`과 `field_scores`로 약한 필드를 이름으로 알려 준다.
- `test_pass`는 가중 점수와 `recall`이 모두 `match_threshold`(기본 `0.7`)를 넘어야 하며, 찾을 값이 없을 때는 지어낸 값(`fa`)이 없어야 한다.
- 희소 스키마에서는 비어 있는 필드가 점수를 부풀리므로 `f1`과 `report.metrics()`의 카운트(`fn`/`fd`/`fa`/`tn`)를 함께 본다.
- 집계 기능(`metrics`, `per_case`)을 쓰려면 `report_cls=StructuredOutputReport`를 주거나 `StructuredOutputReport.from_file`로 다시 불러와야 하고, `per_case()`는 `case`로 조인해야 한다.
- 출력 스키마가 여러 개면 스키마마다 `Experiment`를 따로 돌린다.
