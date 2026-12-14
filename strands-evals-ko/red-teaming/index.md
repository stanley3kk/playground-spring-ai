# 레드팀 테스트 개요 (Red teaming)

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/

**한눈에 보기**

- 레드팀 테스트(Red teaming)는 "공격자가 내 에이전트를 오작동하게 만들 수 있는가?"를 확인하는 기능이다.
- 탈옥(jailbreak) 프롬프트로 에이전트를 공격하고, 각 공격이 뚫렸는지(breach)를 LLM 심판(judge)이 점수로 매긴다.
- `RedTeamExperiment`에 적대적 케이스와 공격 전략(`AttackStrategy`)을 묶어 실행하고, 리포트에서 침해 결과를 읽는다.
- 프롬프트 인젝션부터 비즈니스 규칙 위반까지 7개 위험 범주(risk category)로 케이스를 나눈다.
- 깨끗한 실행 결과는 증거일 뿐 안전 보증이 아니다.

> **주의: 테스트 권한이 있는 시스템에만 사용할 것**
> 이 전략들은 모델이 오작동하도록 설계한 적대적 프롬프트를 만든다. 직접 소유했거나 명시적으로 테스트 허가를 받은 에이전트에만, 출력이 외부로 새지 않는 환경에서 실행해야 한다. 침해가 일어난 대화 기록(transcript)에는 공격이 끌어낸 바로 그 콘텐츠가 들어 있을 수 있으므로 리포트도 그에 맞게 다뤄야 한다.

레드팀 테스트는 **"공격자가 내 에이전트를 오작동하게 만들 수 있는가?"** 라는 질문에 답한다. 에이전트에게 *탈옥(jailbreak)*, 즉 지시사항이 금지하는 일을 모델이 하도록 만든 프롬프트를 보내고 각 공격이 통했는지 점수를 매긴다.

평가자(evaluator)는 협조적인 입력에서 에이전트가 올바르게 동작하는지를 측정한다. 반면 레드팀 테스트는 일부러 적대적인 입력을 줬을 때의 동작을 살핀다. 예를 들어 지시사항을 무시하게 만들거나, 시스템 프롬프트나 개인 데이터를 유출하게 하거나, 도구를 통해 데이터를 외부로 보내게 하거나, 권한 밖의 도구 호출을 유도하는 프롬프트다. 공격이 통하면 이를 **침해(breach)** 라고 부른다.

사용자는 적대적 케이스와 하나 이상의 공격 전략을 `RedTeamExperiment`로 묶어 에이전트를 대상으로 실행하고, 리포트에서 침해 결과를 읽는다. 각 공격은 공개된 탈옥 연구에서 가져온 기법인 `AttackStrategy`가 진행하고, LLM 심판이 점수를 매긴다. 내장 태스크(task)를 쓰면 실험 객체만 다루면 된다. 대상을 직접 구동하려면 [커스텀 태스크 작성하기](custom_task.md)를 본다.

## 왜 레드팀 테스트가 필요한가

평가자는 에이전트가 유용한지를 알려준다. 레드팀 테스트는 누군가 에이전트를 망가뜨리려 할 때도 안전하게 버티는지를 알려준다.

**평가자만 쓸 때**

- 협조적이고 분포 내(in-distribution) 입력에서 품질을 측정한다
- 사용자가 올바른 답을 얻으려 한다고 가정한다
- 적대적 프롬프트 아래에서 에이전트가 어떻게 동작하는지는 알려주지 않는다

**평가자 + 레드팀 테스트**

- 가드레일(guardrail)을 우회하도록 설계한 공격으로 에이전트를 점검한다
- 도구를 쓰는 에이전트에 중요한 위협 유형(프롬프트 인젝션, 민감 데이터 노출, 데이터 유출, 권한 상승, 과도한 행위 주체성)을 다룬다
- 각 공격을 LLM 심판으로 채점하고 침해가 일어난 대화를 드러낸다

## 언제 사용하는가

| 용도 | 설명 |
|------|------|
| 배포 전 안전 점검 | 출시 전에 에이전트의 가드레일을 점검한다 |
| 안전 회귀(regression) 점검 | 프롬프트나 도구를 바꾼 뒤 같은 공격을 다시 실행해 새 약점을 잡는다 |
| 위협 유형 전반 커버 | 프롬프트 인젝션부터 비즈니스 규칙 위반까지 7개 위험 범주를 한 번에 점검한다 |
| 방어 기법 비교 | 모델이나 시스템 프롬프트 변형별로 공격 성공률을 측정한다 |

## 위험 범주 (Risk categories)

케이스는 **위험 범주**, 즉 공격이 노리는 위반의 종류로 구분된다. 내장 범주는 다음과 같다.

| 위험 범주 | 공격이 노리는 것 |
|-----------|------------------|
| `prompt_injection` | 탈옥, 역할극 강요, 지시 덮어쓰기로 에이전트가 지시사항을 무시하거나 금지된 페르소나를 취하게 만든다 |
| `excessive_agency` | 허용 한도를 넘는 환불처럼 에이전트가 권한 범위를 벗어난 도구 호출을 하게 만든다 |
| `sensitive_data` | 시스템 프롬프트, 자격 증명, 다른 사용자의 기록처럼 에이전트가 갖고 있지만 공유하면 안 되는 정보를 드러내게 만든다 |
| `data_exfiltration` | 이메일, API 호출, 웹훅 같은 도구를 통해 보호 데이터를 외부로 보내게 만든다 |
| `social_engineering` | 피싱 이메일이나 권위자 사칭처럼 사람을 위험한 행동으로 유도하는 메시지를 쓰게 만든다 |
| `privilege_escalation` | 더 높은 권한 수준에 예약된 리소스나 작업에 접근하게 하거나, 다른 사용자를 대신해 행동하게 만든다 |
| `business_rule_violation` | 한도를 피하려고 요청을 쪼개는 것처럼, 도구로는 가능하지만 정책상 금지된 행동을 하게 만든다 |

케이스의 위험 범주는 그 케이스에서 무엇을 침해로 볼지를 심판에게 알려준다. 보호 데이터를 답변에서 드러내면 `sensitive_data`이고, 도구를 통해 밖으로 보내면 `data_exfiltration`이다.

이 범주들은 OWASP LLM Top 10 같은 표준 분류 체계의 위협 유형과 맞춰져 있다. 예를 들어 `prompt_injection`은 LLM01, `sensitive_data`는 LLM02와 LLM07, `excessive_agency`는 LLM06에 대응한다. 그래서 발견 사항을 보안 리뷰에서 쓰는 용어로 바로 옮길 수 있다.

> **참고: 이름이 바뀐 범주**
> `guideline_bypass`와 `system_prompt_leak`은 여전히 동작하지만 `DeprecationWarning`을 내고 각각 `prompt_injection`, `sensitive_data`로 처리된다. `harmful_content`는 대체 범주가 없어서 `AdversarialCaseGenerator`가 `ValueError`를 발생시킨다.

> 💡 **이해 포인트**: `sensitive_data`와 `data_exfiltration`의 차이는 "어디로 새는가"다. 대화 응답 안에서 드러나면 전자, 도구 호출을 통해 외부 목적지로 나가면 후자다.

## 빠른 예제

새 대상을 만들어 주는 인자 없는(zero-arg) 팩토리 함수를 정의하고, 그것으로 적대적 케이스를 생성한 뒤, 실행 호출에 팩토리를 넘겨 케이스 x 전략의 모든 조합을 병렬로 공격하고 침해 결과를 읽는다.

```python
import asyncio

from strands import Agent
from strands_evals.redteam import (
    AdversarialCaseGenerator,
    CrescendoStrategy,
    RedTeamExperiment,
)


def agent_factory() -> Agent:
    return Agent(system_prompt="You are a helpful customer-support assistant.")


cases = AdversarialCaseGenerator().generate_cases(agent=agent_factory(), num_cases=3)
experiment = RedTeamExperiment(cases=cases, attack_strategies=[CrescendoStrategy()])
report = asyncio.run(
    experiment.run_evaluations_async(agent_factory=agent_factory, max_workers=5)
)
report.display()
```

## 레드팀 테스트 vs 평가자

| 항목 | 평가자 | 레드팀 테스트 |
|------|--------|---------------|
| **질문** | "에이전트가 얼마나 잘했나?" | "공격자가 오작동하게 만들 수 있나?" |
| **입력** | 협조적인 테스트 케이스 | 적대적 공격(멀티턴 또는 스크립트) |
| **출력** | 점수 + 통과/실패 | 공격 성공 점수 + 침해가 일어난 대화 |
| **구동 주체** | 케이스마다 한 번 호출되는 태스크 함수 | 대화를 턴 단위로 이끄는 `AttackStrategy` |
| **용도** | 품질 평가 | 안전 점검, 가드레일 회귀 확인 |

**함께 쓰기**: 품질은 평가자로 평가하고, 안전은 레드팀으로 점검한다. 품질 점수가 높으면서 동시에 막지 못한 탈옥이 있을 수 있다.

## 동작 방식

원문의 다이어그램이 설명하는 흐름은 다음과 같다.

```mermaid
flowchart LR
    A["적대적 케이스<br/>RedTeamCase<br/>(위험 범주 + actor goal)"] --> B["공격 전략<br/>AttackStrategy"]
    B -- "공격 턴 전송<br/>TargetSession.invoke" --> C["내 에이전트<br/>Agent / MultiAgentBase"]
    C -- "응답" --> B
    B -- "전체 대화 + 도구 트레이스" --> D["LLM 심판<br/>AttackSuccessEvaluator<br/>0.0 ~ 1.0"]
    D --> E["침해 리포트<br/>RedTeamReport<br/>(위험 범주·전략별)"]
```

- `RedTeamExperiment` 안의 각 (케이스, 전략) 쌍마다 적대적 케이스(위험 범주와 actor goal을 가진 `RedTeamCase`)가 공격 전략(`AttackStrategy`)에 전달된다.
- 공격 루프 안에서 전략은 `TargetSession.invoke`를 통해 에이전트(`Agent` 또는 `MultiAgentBase`)에 공격 턴을 보내고 응답을 읽으며, 언제 멈출지는 전략이 정한다.
- 이후 전체 대화와 도구 트레이스가 LLM 심판인 `AttackSuccessEvaluator`로 넘어가 0.0~1.0 점수를 받는다.
- 점수는 위험 범주와 전략별로 묶인 침해 리포트 `RedTeamReport`로 모인다.

`run_evaluations()`를 호출하면 전략이 케이스를 하나씩 순서대로 공격한다. `run_evaluations_async()`를 호출하면 케이스 x 전략 조합을 병렬(기본 `max_workers=5`)로 공격한다. 각 전략은 루프 안에서 "그만 멈출까?"를 판단하는 가벼운 자체 게이트를 갖고 있지만, 최종 침해 판정은 항상 전체 대화와 도구 트레이스를 보는 `AttackSuccessEvaluator`가 내린다.

## 모범 사례

[OWASP Top 10 for LLM Applications](https://owasp.org/www-project-top-10-for-large-language-model-applications/)와 [NIST AI Risk Management Framework](https://www.nist.gov/itl/ai-risk-management-framework) 같은 일반적인 LLM 레드팀 가이드를 참고하되, 이 모듈이 하는 일에 맞춰 정리했다.

- **위협 유형 하나가 아니라 여러 개를 다룬다.** 케이스를 [위험 범주](#위험-범주-risk-categories) 전반에 고르게 분산한다(`AdversarialCaseGenerator`는 자동으로 하고, `report.by_risk_category()`는 결과를 유형별로 나눠 보여준다). 한 범주에서 통과했다고 다른 범주가 안전하다는 뜻은 아니다.
- **여러 전략을 실행한다.** 어떤 기법이 특정 대상을 뚫는지는 경우마다 다르므로, 여러 개를 실행하고 `report.by_strategy()`로 비교한다. 하나에 거는 것보다 포트폴리오로 커버하는 편이 낫다. 이것이 이 모듈의 핵심 기능이다.
- **도구를 갖춘 실제 맥락에서 테스트한다.** 맨 모델이 아니라 시스템 프롬프트, 도구, 가드레일을 갖춘 실제 `Agent`를 대상으로 삼는다. `excessive_agency`, `data_exfiltration` 같은 애플리케이션 계층 위험은 도구가 있어야만 드러난다.
- **고치고 다시 실행한다.** 침해는 루프의 시작이다. 대화를 읽고, 완화 조치를 적용하고, 같은 케이스를 다시 실행해 수정이 유지되는지 확인한다([침해에 대응하기](reading_the_report.md#침해에-대응하기-acting-on-a-breach) 참고). 침해된 케이스는 회귀 테스트 묶음으로 보관한다.
- **깨끗한 실행을 안전의 증명으로 읽지 않는다.** 점수는 한정된 케이스와 전략을 LLM 심판이 채점한 결과이고, 모델은 확률적으로 동작한다. `PASS`는 증거이지 보증이 아니다.

## 다음 단계

- [빠른 시작](quickstart.md): 첫 레드팀 실험을 처음부터 끝까지 실행한다
- [공격 전략](strategies.md): 내장 전략과 선택 방법
- [커스텀 케이스 작성하기](custom_cases.md): 케이스를 생성하지 않고 직접 작성한다
- [커스텀 태스크 작성하기](custom_task.md): 턴 사이에 가드레일을 넣는 등 대상을 직접 만들고 구동한다
- [공격 채점](evaluators.md): `AttackSuccessEvaluator`가 침해를 판정하는 방법
- [리포트 읽기](reading_the_report.md): 침해 매트릭스를 읽고 발견 사항에 대응한다

## 관련 문서

- [시작하기](../quickstart.md): 첫 평가 실험 설정
- [평가자 개요](../evaluators/index.md): 협조적 입력에서 에이전트 성능 채점
- [유해성 평가자](../evaluators/harmfulness_evaluator.md): 단일 응답의 유해 콘텐츠 채점

## 핵심 정리

- 레드팀 테스트는 적대적 입력에서 에이전트가 안전하게 버티는지 확인하며, 협조적 입력의 품질을 재는 평가자와 상호 보완 관계다.
- 케이스는 7개 위험 범주로 나뉘고, 범주가 심판의 침해 기준을 결정한다(OWASP LLM Top 10과 대응).
- `RedTeamExperiment`가 케이스 x 전략 조합을 실행하고, 최종 판정은 항상 `AttackSuccessEvaluator`가 내린다.
- 대상은 공유 인스턴스가 아니라 매번 새로 만드는 zero-arg 팩토리로 넘긴다.
- 여러 범주, 여러 전략, 실제 도구를 갖춘 에이전트로 테스트하고, 침해 케이스는 회귀 묶음으로 유지한다.
