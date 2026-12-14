> 원문: https://strandsagents.com/docs/user-guide/sdk/versioning-and-support/

# 버전 관리 및 지원

## 개요

Strands Harness SDK는 예측 가능하고 안정적인 릴리스를 제공하기 위해 시맨틱 버저닝(semantic versioning)을 따르는 오픈 소스 프로젝트입니다. 이 페이지에서는 SDK 개발의 지침이 되는 버전 관리 방식, 실험적 기능, 지원 중단(deprecation) 정책을 설명합니다.

## 시맨틱 버저닝

SDK는 `MAJOR.MINOR.PATCH` 형식의 [Semantic Versioning 2.0.0](https://semver.org/)을 따릅니다.

-   **Major (X.0.0)**: 기존 코드에 영향을 주는 호환성 파괴 변경, 기능 제거, API 변경
-   **Minor (1.Y.0)**: 새로운 기능, 지원 중단 경고, 하위 호환되는 추가 사항
-   **Patch (1.1.Z)**: 버그 수정, 보안 패치, 문서 업데이트

### 안정성 보장

새로운 minor 또는 patch 버전으로 업그레이드할 때 기존 코드는 수정 없이 계속 동작해야 합니다. 호환성을 깨는 변경은 major 버전 릴리스에서만 이루어지며, 항상 명확한 마이그레이션 가이드가 함께 제공됩니다.

## 엄격한 버저닝의 예외

### 빠르게 진화하는 AI 표준

AI 생태계는 빠르게 진화하며 새로운 표준과 프로토콜이 정기적으로 등장합니다. SDK는 아직 변화 중인 여러 표준과 통합됩니다.

-   OpenTelemetry GenAI Semantic Conventions
-   Model Context Protocol (MCP)
-   Agent-to-Agent (A2A) 프로토콜

**모범 사례**: 빠르게 진화하는 표준에 의존하는 기능을 사용할 때는 프로덕션 애플리케이션에서 특정 minor 버전으로 고정(pinning)하면 안정성을 확보할 수 있습니다.

### 옵트인 방식의 호환성 파괴 변경

"pay for play" 원칙을 따르는 작은 호환성 파괴 변경은 minor 버전에 포함될 수 있습니다. 이 원칙은 다음과 같습니다. 프로그램은 새로운 API를 호출하여 새로운 기능을 사용할 수 있지만, 그렇게 하지 않기로 한 프로그램은 영향을 받지 않으며 기존 코드는 이전과 동일하게 동작합니다.

**적용되는 경우:**

-   호환성 파괴 변경이 명시적으로 도입해야 하는 새로운 기능 뒤에 게이트되어 있는 경우
-   기존 코드 경로가 전혀 영향을 받지 않는 경우
-   새로운 기능을 적극적으로 사용할 때에만 해당 변경을 접하게 되는 경우
-   변경 사항이 명백하며 새로 추가된 기능과 직접 연결되어 있는 경우

**예시**: 새로운 도구나 기능을 도입한 사용자에게만 영향을 주는 선택적 필드를 설정 객체에 추가하는 경우.

참고: [API 설계에서의 "pay for play"에 대한 Raymond Chen의 글](https://devblogs.microsoft.com/oldnewthing/20260127-00/?p=112018)

## 실험적 기능

### 실험적 기능이란?

실험적 기능은 `strands.experimental` 모듈(Python) 또는 experimental 네임스페이스(TypeScript)로 릴리스되는 새로운 기능입니다. 이러한 기능을 통해 다음이 가능합니다.

-   실제 환경의 피드백으로 혁신적인 아이디어 테스트
-   커뮤니티 의견에 기반한 빠른 반복
-   장기 지원을 약속하기 전에 기능 설계 검증

### 실험적 기능 사용하기

프로덕션 사용

실험적 기능은 테스트, 프로토타이핑, 피드백 제공을 위해 설계되었습니다. 이러한 기능은 **시맨틱 버저닝 보장 대상이 아니며** minor 버전 사이에 변경될 수 있습니다.

프로덕션에서 실험적 기능을 사용하기로 했다면 다음을 지키십시오.

-   특정 minor 버전으로 고정합니다(예: `strands-agents==1.5.0`)
-   업그레이드 전에 충분히 테스트합니다
-   변경 사항은 릴리스 노트로 모니터링합니다

### 정식 편입(Graduation) 과정

실험적 기능은 안정성 기준을 충족하면 메인 SDK로 편입됩니다.

-   API가 안정적이며 호환성을 깨는 변경이 예상되지 않음
-   전체 테스트 커버리지와 문서화
-   실제 사용 사례를 통한 검증
-   긍정적인 커뮤니티 피드백

**타임라인:**

-   **버전 X.Y-1**: 기능이 experimental 모듈에만 존재
-   **버전 X.Y**: 기능이 메인 SDK로 편입되고, experimental 버전은 마이그레이션 가이드와 함께 지원 중단
-   **버전 X.Y+1**: experimental 버전 제거

## 지원 중단 정책

기능은 새로운 대안으로 옮겨 갈 충분한 시간을 제공하도록 책임감 있게 지원 중단됩니다.

### 절차

1.  **대안 도입**: 동일한 목표를 달성하는 새롭고 개선된 방법을 릴리스합니다
2.  **기존 방식 지원 중단**: 기존 기능이 명확한 마이그레이션 안내와 함께 지원 중단 경고를 출력합니다
3.  **Major 버전에서 제거**: 지원 중단된 기능은 다음 major 버전에서 제거됩니다

### 타임라인 예시

-   **버전 1.Y**: 새로운 기능 도입, 기존 기능은 경고와 함께 지원 중단 표시
-   **버전 1.Y+1**: (선택 사항) 마이그레이션 예제를 포함한 강화된 경고
-   **버전 2.0**: 지원 중단된 기능 제거

### 지원 중단 경고
```python
import warnings

@warnings.deprecated(
    "deprecated_function() is deprecated and will be removed in v2.0.0. "
    "Use new_function() instead. See: https://strandsagents.com/...",
    category=DeprecationWarning,
    stacklevel=2
)
def deprecated_function():
    pass
```
## 지침 원칙

### 예측 가능성

-   지원 중단부터 제거까지 명확한 버전 전환
-   minor 또는 patch 버전에서는 기능을 제거하지 않음
-   가능한 경우 마이그레이션 도구와 명확한 오류 메시지 제공

### 투명성

-   모든 경고에 지원 중단 일정 명시
-   완전한 마이그레이션 문서
-   릴리스 노트와 변경 로그를 통한 정기적인 공지

### 안정성

-   major 버전 내 하위 호환성
-   호환성을 깨는 변경에 대한 사전 공지
-   지원 중단과 제거 사이에 여러 minor 버전 유지

### 커뮤니티 주도

-   중요한 변경에 대한 공개 논의
-   피드백을 기능 설계에 반영
-   SDK 발전을 위한 협력적 접근

## 릴리스 주기

-   **Patch 릴리스**: 중요한 버그 수정과 보안 패치가 필요할 때 수시로
-   **Minor 릴리스**: 새로운 기능과 지원 중단 경고를 위한 정기 주기
-   **Major 릴리스**: 사전 공지와 상세한 마이그레이션 가이드와 함께

## 최신 정보 확인하기

다음 채널을 통해 SDK 변경 사항을 최신 상태로 파악하십시오.

-   **릴리스 노트**: 상세한 변경 로그는 [GitHub Releases](https://github.com/strands-agents/harness-sdk/releases)에서 확인하십시오
-   **지원 중단 경고**: 애플리케이션 로그의 경고를 모니터링하십시오
-   **토론**: 제안된 변경에 대한 논의는 [GitHub Discussions](https://github.com/strands-agents/harness-sdk/discussions)에서 참여하십시오
-   **문서**: 마이그레이션 가이드는 각 major 릴리스와 함께 게시됩니다

## 참여하기

Strands Harness SDK는 커뮤니티 기여를 환영하는 오픈 소스 프로젝트입니다. 참여 방법은 다음과 같습니다.

-   **질문하기**: [GitHub Discussion](https://github.com/strands-agents/harness-sdk/discussions)을 시작하거나 [Discord](https://discord.gg/strands)에서 질문하십시오
-   **이슈 보고**: [GitHub Issues](https://github.com/strands-agents/harness-sdk/issues)로 버그 리포트나 기능 요청을 제출하십시오
-   **코드 기여**: 시작하려면 [기여 가이드](https://strandsagents.com/docs/contribute/contributing/core-sdk/)를 검토하십시오
-   **피드백 공유**: 버저닝 및 지원 정책에 대한 의견이 SDK의 미래를 만들어 갑니다
