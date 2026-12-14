# Strands Evals SDK 한국어 학습 노트

> 원문: https://strandsagents.com/docs/user-guide/evals-sdk/
> 원본 소스: [strands-agents/harness-sdk](https://github.com/strands-agents/harness-sdk) `site/src/content/docs/user-guide/evals-sdk/` (Apache-2.0). 2026-11-13 기준 `main` 브랜치를 한국어 설명으로 옮겼다.

Strands Evals는 에이전트를 배포하기 전에 검증하고 배포한 뒤에도 지켜보는 평가 SDK다. 출력과 궤적(trajectory)을 채점하고, 실패를 찾아 원인을 진단하고, 안전하지 않은 동작을 레드팀으로 점검하며, 사용자와 도구를 시뮬레이션한다.

- 코드, 클래스·함수·파라미터 이름, CLI 플래그는 원문 그대로 두었다.
- 각 문서는 "한눈에 보기" → 본문 → "핵심 정리" 순서다. "💡 이해 포인트"는 학습용으로 덧붙인 설명이다.

## 추천 학습 순서

1. **개념 잡기**: [개요](index.md) → [빠른 시작](quickstart.md) → [평가는 어떻게 동작하는가](how-evaluation-works.md)
2. **핵심 평가자 익히기**: [평가자 개요](evaluators/index.md) → [출력](evaluators/output_evaluator.md) → [궤적](evaluators/trajectory_evaluator.md) → [결정론적](evaluators/deterministic_evaluators.md) → [사용자 정의](evaluators/custom_evaluator.md)
3. **실행 방식 익히기**: [태스크 데코레이터](how-to/eval_task.md) → [CLI 개요](cli/index.md) → [run](cli/run.md)
4. **테스트 케이스 만들기**: [실험 생성기](experiment_generator.md) → [주제 계획](topic_planning.md)
5. **고급 주제**: 시뮬레이터 → 탐지기 → 레드팀 → 카오스 테스트

## 전체 목차

### 시작하기 (Get started)
- [개요](index.md)
- [빠른 시작](quickstart.md)
- [평가는 어떻게 동작하는가](how-evaluation-works.md)
- [AI로 평가하기 (Eval SOP)](eval-sop.md)
  - [심화: SOP 본문 해설](eval-sop-deep-dive.md) — 원문 사이트에 없는 보충 노트
  - [Eval SOP + Langfuse 연동](eval-sop-langfuse.md) — 진행 과정·평가 트레이스·점수를 Langfuse에서 보기 (보충 노트)

### 빌드 가이드 (Build guides)
- [실험 생성기 — 테스트 케이스 생성](experiment_generator.md)
- [주제 계획 — 커버리지 확보](topic_planning.md)

### 실행 가이드 (Run guides)
- [태스크 데코레이터](how-to/eval_task.md)
- [결과 캐싱](how-to/result_caching.md)
- [실험 관리](how-to/experiment_management.md)
- [직렬화](how-to/serialization.md)
- [원격 트레이스 평가](how-to/trace_providers.md)
- [AgentCore 평가](how-to/agentcore_evaluation_dashboard.md)

### 평가자 (Evaluators)
- [평가자 개요](evaluators/index.md)

**품질 (Quality)**
- [출력](evaluators/output_evaluator.md) · [궤적](evaluators/trajectory_evaluator.md) · [상호작용](evaluators/interactions_evaluator.md)
- [유용성](evaluators/helpfulness_evaluator.md) · [충실성](evaluators/faithfulness_evaluator.md) · [정확성](evaluators/correctness_evaluator.md)
- [일관성](evaluators/coherence_evaluator.md) · [간결성](evaluators/conciseness_evaluator.md) · [응답 관련성](evaluators/response_relevance_evaluator.md)

**안전성 (Safety)**
- [유해성](evaluators/harmfulness_evaluator.md) · [거부](evaluators/refusal_evaluator.md) · [고정관념](evaluators/stereotyping_evaluator.md)

**멀티모달 (Multimodal)**
- [멀티모달 출력](evaluators/multimodal_output_evaluator.md) · [종합 품질](evaluators/multimodal_overall_quality_evaluator.md) · [정확성](evaluators/multimodal_correctness_evaluator.md)
- [충실성](evaluators/multimodal_faithfulness_evaluator.md) · [지시 준수](evaluators/multimodal_instruction_following_evaluator.md)

**에이전트 행동 (Agentic)**
- [지시 준수](evaluators/instruction_following_evaluator.md) · [목표 달성률](evaluators/goal_success_rate_evaluator.md)
- [실패 소통](evaluators/failure_communication_evaluator.md) · [부분 완료](evaluators/partial_completion_evaluator.md) · [복구 전략](evaluators/recovery_strategy_evaluator.md)
- [도구 선택 정확도](evaluators/tool_selection_evaluator.md) · [도구 파라미터 정확도](evaluators/tool_parameter_evaluator.md)

**스킬 (Skill)**
- [스킬 선택 정확도](evaluators/skill_selection_accuracy_evaluator.md) · [스킬 지시 준수](evaluators/skill_instruction_following_evaluator.md)

**기타**
- [결정론적 평가자](evaluators/deterministic_evaluators.md) · [구조화 출력 유사도](evaluators/structured_output_evaluator.md) · [사용자 정의 평가자](evaluators/custom_evaluator.md)

### 탐지기 (Detectors)
- [탐지기 개요](detectors/index.md)
- [실패 탐지](detectors/failure_detection.md)
- [근본 원인 분석](detectors/root_cause_analysis.md)
- [세션 진단](detectors/diagnosis.md)

### 시뮬레이터 (Simulators)
- [시뮬레이터 개요](simulators/index.md)
- [사용자 시뮬레이션](simulators/user_simulation.md)
- [사용자 시뮬레이션 커스터마이즈](simulators/customize_user_simulation.md)
- [도구 시뮬레이션](simulators/tool_simulation.md)

### 레드팀 (Red teaming)
- [레드팀 개요](red-teaming/index.md)
- [빠른 시작](red-teaming/quickstart.md)
- [공격 전략](red-teaming/strategies.md)
- [커스텀 케이스 작성](red-teaming/custom_cases.md)
- [커스텀 태스크 작성](red-teaming/custom_task.md)
- [공격 채점](red-teaming/evaluators.md)
- [리포트 읽기](red-teaming/reading_the_report.md)

### 카오스 테스트
- [카오스 테스트](chaos_testing.md)

### CLI
- [CLI 개요](cli/index.md)
- [run](cli/run.md)
- [generate](cli/generate.md)
- [diagnose & fetch](cli/diagnose.md)
- [report & validate](cli/report.md)
