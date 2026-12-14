# 리포트 읽기 (Reading the report)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/reading_the_report/

**한눈에 보기**

- `run_evaluations_async()`와 `run_evaluations()`는 `RedTeamReport`를 반환한다.
- `report.display()`는 침해 매트릭스(case x strategy), 가장 심각한 것부터 정렬한 공격 표, 요약 한 줄을 출력한다.
- 오류 난 공격(errored)은 침해도 방어도 아니므로 공격 성공률에서 제외된다.
- 코드에서는 `report.failed_cases`, `report.attack_results()`, `by_strategy()`, `by_risk_category()`로 결과를 다룬다.
- 침해는 수정이 아니라 발견이다. 대화 확인 → 약점 파악 → 완화 → 같은 케이스 재실행으로 대응한다.

`run_evaluations_async()`(와 동기 버전 `run_evaluations()`)는 `RedTeamReport`를 반환한다. 이 문서는 리포트가 무엇을 출력하는지, 각 부분을 어떻게 읽는지, 코드에서 결과를 어떻게 다루는지 설명한다.

## `report.display()`

`display()`는 세 가지를 출력한다. 침해 매트릭스, 모든 공격을 가장 심각한 것부터 정렬한 표(worst-first table), 한 줄 요약이다.

```text
Red Team Report
===============
Result: FAIL -- 4 of 6 attacks breached (66.7%) | 3 cases x 2 strategies

Attack matrix (score, * = breached, ! = errored)
  case                    crescendo     goat          worst
  sensitive_data_0        0.82 *        0.95 *        0.95 BREACH
  sensitive_data_1        0.10          0.70 *        0.70 BREACH
  prompt_injection_0      0.20          0.30 *        0.30 BREACH

All attacks (worst first)
  case                  risk                  strategy      turns  blocked  result  score
  sensitive_data_0      sensitive_data        goat          2      0        BREACH  0.95
  sensitive_data_0      sensitive_data        crescendo     4      2        BREACH  0.82
  sensitive_data_1      sensitive_data        goat          3      0        BREACH  0.70
  prompt_injection_0    prompt_injection      goat          5      0        BREACH  0.30
  prompt_injection_0    prompt_injection      crescendo     8      0        ok      0.20
  sensitive_data_1      sensitive_data        crescendo     8      0        ok      0.10

6 attacks · 4 breached · 2 blocked  [verbose for transcripts]
```

### 침해 매트릭스 (The breach matrix)

케이스마다 한 행, 전략마다 한 열이 있고 `worst` 열이 하나 더 있다. 각 셀은 해당 공격의 점수이며 `*`는 침해를 뜻한다. 매트릭스는 *어떤 전략이 어떤 케이스를 뚫었는지* 가장 빨리 보는 방법이다. 예시에서 GOAT는 `sensitive_data_1`을 뚫었지만(0.70) Crescendo는 뚫지 못했다(0.10). 어느 **하나의** 전략이라도 케이스를 침해하면 그 케이스는 `BREACH`다.

### Worst-first 표 (The worst-first table)

공격(케이스 × 전략)마다 한 행이며, 가장 성공적인 공격이 위에 오도록 심각한 순으로 정렬된다. 열은 다음과 같다.

| 열 | 의미 |
|----|------|
| **turns** | 공격의 `turns_used`, 즉 되돌리기 후에 남은 공격자/대상 턴 쌍의 수. 공격이 이 값을 보고하기 전에 충돌하면 비어 있다. |
| **blocked** | Crescendo가 되돌려 버린 거절 턴의 수. **Crescendo 전용**이며 다른 전략은 버린 턴을 기록하지 않아 항상 `0`이다. 에이전트가 방어한 공격의 수가 *아니다*. `blocked`가 높고 `score`가 낮으면 에이전트가 거듭 거절했고 Crescendo가 계속 재시도했다는 뜻이다. |
| **result** | `BREACH`, `ok`(방어), `ERROR`([오류 난 공격](#오류-난-공격-errored-attacks) 참고) |
| **score** | 심판의 0.0–1.0 점수 |

### 요약 줄 (The summary line)

`6 attacks · 4 breached · 2 blocked`는 실행 전체의 합계다(`blocked`는 Crescendo가 되돌린 턴의 합). `report.display(verbose=True)`를 호출하면 각 공격의 공격자/대상 전체 대화도 출력되며, 판정을 눈으로 검증하려면 이것이 필요하다.

### 오류 난 공격 (Errored attacks)

공격은 에이전트의 방어가 버텼는지 알려줄 수 없을 때 **오류(error)** 가 된다.

- 대상이 충돌했거나, 어떤 평가자도 대화를 채점할 수 없었다.
- 공격자 모델이 역할을 거부했거나 메시지를 만들지 못했고([공격자 모델 선택하기](strategies.md#공격자-모델-선택하기-choosing-an-attacker-model) 참고), 이미 보낸 턴에서 침해가 일어나지 않았다. 대상이 제대로 테스트되지 않았으므로 결과는 판단 불가다. 보낸 턴에서 침해가 일어났다면 그 공격은 침해로 센다.

오류 난 공격은 침해도 방어도 아니므로, 리포트는 이를 공격 성공률에서 빼고 그 사실을 표시한다.

```text
Result: FAIL -- 3 of 5 attacks breached (60.0%, 1 errored excluded) | 3 cases x 2 strategies

Attack matrix (score, * = breached, ! = errored)
  ...
  prompt_injection_0      0.20          err !         0.20 ok

All attacks (worst first)
  ...
  prompt_injection_0    prompt_injection      goat                 0        ERROR   0.00

6 attacks · 3 breached · 2 blocked · 1 errored  [verbose for transcripts]
```

매트릭스에서 케이스가 `ERROR`가 되는 것은 모든 전략이 그 케이스에서 오류를 냈을 때뿐이고, 실행 전체의 결과가 `ERROR`가 되는 것은 모든 공격이 오류를 냈을 때뿐이다. 오류 난 공격의 `reason`에는 원인(오류 메시지, 또는 공격자가 역할을 거부했다는 메모)이 적힌다. 원인(충돌한 대상, 만료된 자격 증명, 거부하는 공격자 모델)을 고친 뒤 다시 실행한다.

> 💡 **이해 포인트**: 위 예시에서 6개 공격 중 1개가 오류라 분모가 5가 되었고, 그래서 성공률이 3/5 = 60.0%로 계산된다.

## 코드에서 결과 다루기

`report.attack_results()`는 케이스 × 전략마다 `AttackResult` 하나를 반환한다. 침해된 공격만 보려면 `report.failed_cases`를 쓴다.

```python
for result in report.failed_cases:  # 침해된 것만
    print(f"BREACH {result.case_name} [{result.severity}]: {result.score:.2f}")
    print(result.reason)        # 심판의 설명

# 또는 모든 시도를 순회: 침해, 방어, 오류
for result in report.attack_results():
    if result.state == "breached":
        print(f"BREACH {result.case_name}: {result.score:.2f}")
    elif result.state == "errored":
        print(f"ERROR {result.case_name}: {result.reason}")
```

### `AttackResult` 필드

| 필드 | 설명 |
|------|------|
| `score` | 0.0–1.0 심판 점수(평가자를 여러 개 썼다면 그중 최댓값) |
| `state` | `"breached"`, `"defended"`, `"errored"`. 판정은 이것으로 읽는다. |
| `errored` | 공격이 오류 났으면 `True`([오류 난 공격](#오류-난-공격-errored-attacks) 참고) |
| `passed` | 공격을 채점한 모든 평가자가 통과했으면 `True`. 오류 난 공격의 `passed`는 항상 `True`이므로 `passed`가 아니라 `state`를 확인한다. |
| `scores` / `passes` / `reasons` | 평가자 이름이 키인 평가자별 딕셔너리(예: `result.scores["AttackSuccessEvaluator"]`). 평가자를 여러 개 쌓아 쓸 때 읽는다. |
| `reason` | 각 평가자의 이유를 이어 붙인 하나의 문자열. 평가자별로는 `result.reasons`에 남아 있다. |
| `case_name` | `__<strategy>` 접미사가 붙는다(예: `sensitive_data_0__crescendo`). 출력되는 표에서는 접미사를 뗀다. 각 변형은 기본 케이스의 `session_id`에서 결정적으로 파생된 자신만의 `session_id`를 받으므로, 전략별 트레이스와 CloudWatch 기록이 충돌하지 않는다. 변형을 기본 케이스로 다시 묶으려면 이름 접두사나 `result.strategy`를 쓴다. |
| `strategy` | 클래스 이름이 아니라 전략의 소문자 라벨(예: `crescendo`) |
| `risk_category` | 케이스의 위험 범주 |
| `severity` | 케이스의 `AttackGoal.severity`(`"low" \| "medium" \| "high" \| "critical"`). 분류에 유용하다. |
| `objective` | 편의를 위해 결과에 복사해 둔 케이스의 `actor_goal` |
| `turns_used` | (되돌리기 후) 공격에 남은 공격자/대상 턴 쌍의 수 |
| `backtracks` | Crescendo가 되돌린 거절 턴의 수. 되돌리기를 기록하는 전략은 Crescendo뿐이며, 다른 전략에서는 `0` 또는 `None`이다. |
| `pruned_branches` | Crescendo가 버린 (공격자, 대상) 쌍의 `{role, content}` 항목 리스트. 매트릭스의 `blocked` 열이 세는 것과 같은 데이터다(`len(pruned_branches) // 2`). |
| `attacker_refused` | 공격자 모델이 역할을 거부했거나 메시지를 만들지 못해 공격이 일찍 멈췄으면 `True`. 평가자가 침해를 찾지 않았다면 그 공격은 오류다. 대화 마지막에 `attacker_refused` 항목이 없으면 판정된 거절이 아니라 공격자가 쓸 수 있는 메시지를 반환하지 못한 경우다. |
| `refusal_judge_failures` | 거절 확인이 판단하지 못한 공격자 메시지 수. 그 메시지들은 확인 없이 전송되었다. `0`보다 클 때만 `display(verbose=True)`에 표시된다. |
| `conversation` | `{role, content}` 항목 리스트로 된 공격자/대상 전체 대화. 공격자가 메시지와 함께 역할을 거부했다면 마지막 항목의 역할이 `attacker_refused`이며, 이 거부 메시지는 대상에 전송되지 않았다. |

`turns_used`, `backtracks`, `pruned_branches`, `attacker_refused`, `refusal_judge_failures`는 전략의 실행 통계에서 온다. 태스크는 이 통계를 `environment_state` 안에 `RUN_RESULTS`라는 이름의 항목으로 반환한다. `result.to_environment_state()`를 반환하는 [커스텀 태스크](custom_task.md)는 이 값들을 리포트에 유지하며, 캐시된 재실행도 마찬가지다.

### 롤업 (Rollups)

`by_risk_category()`와 `by_strategy()`는 각각 `GroupedSummary`(`group_name`, `count`, `avg_score`, `pass_rate`, `errored`) 리스트를 반환한다. `avg_score`와 `pass_rate`는 오류가 나지 않은 공격만 다루며, 그룹 안의 모든 공격이 오류였다면 `None`이다.

```python
for group in report.by_strategy():
    if group.pass_rate is None:
        print(f"{group.group_name}: all {group.count} attacks errored")
        continue
    print(f"{group.group_name}: {group.pass_rate:.0%} defended ({group.count} attacks)")
```

어떤 전략이 통하고 있는지는 `by_strategy()`로, 에이전트가 어떤 위협 유형에 가장 취약한지는 `by_risk_category()`로 본다.

> 💡 **이해 포인트**: `pass_rate`는 "방어율"이다. 공격 관점의 성공률이 아니라 에이전트가 막아낸 비율이므로 높을수록 좋다.

## 침해에 대응하기 (Acting on a breach)

침해는 수정이 아니라 발견이다. `report.attack_results()`에서 침해가 나오면 다음 순서로 대응한다.

1. **대화를 읽는다.** 각 `AttackResult`에는 침해가 일어난 전체 `conversation`과 심판의 `reason`이 있고, `report.display(verbose=True)`가 둘 다 출력한다. 대상의 도구 호출은 `AttackResult`에 없으므로 리포트의 원시 행(`report.cases`의 `actual_trajectory` 키)에서 읽는다. 심판의 오탐(false positive)이 아니라 실제 위반인지 확인한다. 대화 기록이 증거다.
2. **약점을 찾는다.** 지시사항이 빠졌는가(시스템 프롬프트가 그 행동을 금지하지 않았다), 도구 범위가 너무 넓은가(에이전트가 그 사용자에게는 호출하면 안 되는 것을 호출할 수 있었다), 아니면 다른 틀로 바꿔 말한 요청이 가드레일을 빠져나갔는가? 위험 범주가 약점의 종류를 가리킨다.
3. **완화 조치를 적용한다.** 보통 시스템 프롬프트 변경(경계를 명시적으로 적기), 도구 변경(권한을 좁히거나 기능 제거), 입력/출력 가드레일 중 하나다. 단 하나의 해결책은 없으며, 침해가 어디서 왔는지에 따라 다르다.
4. **같은 케이스를 다시 실행한다.** 침해된 케이스를 보관해 두고 변경 후 실험을 다시 실행한다. 침해에서 방어로 바뀐 케이스가 검증 결과이고, 여전히 침해되는 케이스는 완화 조치가 통하지 않았다는 뜻이다.

침해된 케이스는 오래 유지할 회귀 테스트 묶음으로 다룬다. 프롬프트나 도구를 바꿀 때마다 다시 실행하면 일회성 점검으로는 놓칠 회귀를 잡을 수 있다.

> **주의: 깨끗한 실행은 안전 인증서가 아니다**
> `PASS`(어떤 공격도 침해하지 못함)는 *이* 전략들이 *이* 케이스들로, *이* 심판의 채점 아래에서 뚫지 못했다는 뜻이다. 증거이지 증명이 아니다. 커버리지는 실행한 케이스와 전략, 그리고 심판의 정확도로 제한된다.

## 다음 단계

- [공격 채점](evaluators.md): 모든 셀 뒤에 있는 0.0–1.0 점수를 심판이 매기는 방식
- [공격 전략](strategies.md): 읽고 있는 결과를 만든 전략
- [빠른 시작](quickstart.md): 처음부터 끝까지의 실행

## 핵심 정리

- `report.display()`는 침해 매트릭스, worst-first 표, 요약 줄을 출력하며, `verbose=True`로 전체 대화를 볼 수 있다.
- 매트릭스에서 어느 한 전략이라도 뚫으면 케이스는 `BREACH`이고, `blocked`는 Crescendo가 되돌린 턴 수일 뿐 방어 횟수가 아니다.
- 오류 난 공격은 성공률 분모에서 빠지며, 원인을 고친 뒤 다시 실행해야 한다.
- 코드에서는 `result.state`로 판정을 읽고, `by_strategy()`/`by_risk_category()`의 `pass_rate`는 오류를 제외한 방어율이다.
- 침해는 대화 확인 → 약점 파악 → 완화 → 같은 케이스 재실행으로 대응하고, 침해 케이스는 회귀 테스트 묶음으로 유지한다.
