> 원문: https://strandsagents.com/docs/user-guide/sdk/plugins/skills/

# 스킬(Skills)

스킬은 시스템 프롬프트를 부풀리지 않고도 에이전트가 전문화된 지침에 필요할 때 접근할 수 있게 해 줍니다. 가능한 모든 지침을 하나의 프롬프트에 미리 넣어 두는 대신, 모듈식 스킬 패키지를 정의하면 에이전트가 관련이 있을 때만 이를 찾아 활성화합니다.

`AgentSkills` 플러그인은 [Agent Skills 명세](https://agentskills.io/specification)를 따르며 점진적 공개(progressive disclosure) 방식을 사용합니다. 가벼운 메타데이터(이름과 설명)는 시스템 프롬프트에 주입되고, 전체 지침은 에이전트가 도구 호출로 스킬을 활성화할 때 필요에 따라 로드됩니다. 이렇게 하면 컨텍스트 윈도우를 가볍게 유지하면서도 에이전트가 깊이 있는 전문 지식에 접근할 수 있습니다.

## 스킬이란?

에이전트가 더 복잡한 작업을 맡을수록 시스템 프롬프트는 커집니다. PDF 처리, 데이터 분석, 코드 리뷰, 이메일 초안 작성을 모두 처리하는 단일 에이전트는 모든 기능에 대한 지침이 담긴 방대한 프롬프트를 갖게 될 수 있습니다. 이는 다음과 같은 문제를 일으킵니다.

-   **컨텍스트 윈도우 비대화**: 큰 프롬프트는 추론과 대화에 쓸 수 있는 토큰을 소모합니다
-   **지침 혼동**: 서로 관련 없는 수십 개의 지침이 하나의 프롬프트에 담기면 모델이 이를 따르기 어려워집니다
-   **유지 보수 부담**: 단일 구조(monolithic)의 프롬프트는 업데이트, 버전 관리, 팀 간 공유가 어렵습니다

스킬은 지침을 독립적인 패키지로 나누어 이 문제를 해결합니다. 에이전트는 사용 가능한 스킬의 목록을 보고, 필요할 때만 전체 지침을 로드합니다. 개발자가 특정 작업을 할 때만 참고 매뉴얼을 펼치는 것과 같습니다.

## 스킬의 동작 방식

`AgentSkills` 플러그인은 세 단계로 동작합니다.

> **다이어그램:** 스킬이 로드되는 방식입니다. 탐색(Discovery): 개발자가 스킬 소스를 구성하고 AgentSkills 플러그인을 등록하면, 플러그인은 각 스킬의 이름과 설명만 에이전트의 시스템 프롬프트에 주입합니다. 활성화(Activation): 작업에 스킬이 필요하면 에이전트가 skills 도구를 호출하고, 이 도구는 전체 지침과 리소스 목록을 반환합니다. 실행(Execution): 에이전트가 스킬을 사용합니다.

1.  **탐색(Discovery)**: 초기화 시 플러그인이 스킬 메타데이터(이름과 설명)를 읽어 XML 블록으로 에이전트의 시스템 프롬프트에 주입합니다. 에이전트는 전체 지침을 로드하지 않고도 어떤 스킬을 사용할 수 있는지 볼 수 있습니다.
    
2.  **활성화(Activation)**: 에이전트가 스킬이 필요하다고 판단하면 스킬 이름과 함께 `skills` 도구를 호출합니다. 이 도구는 전체 지침, 메타데이터, 사용 가능한 리소스 파일 목록을 반환합니다.
    
3.  **실행(Execution)**: 에이전트가 로드된 지침을 따릅니다. 스킬에 리소스 파일(스크립트, 참고 문서, 에셋)이 포함되어 있으면 에이전트는 사용자가 제공한 도구를 통해 이에 접근할 수 있습니다.
    

주입되는 시스템 프롬프트 메타데이터는 다음과 같습니다.

```xml
<available_skills>
<skill>
<name>pdf-processing</name>
<description>Extract text and tables from PDF files.</description>
<location>/path/to/pdf-processing/SKILL.md</location>
</skill>
</available_skills>
```

이 XML 블록은 호출 전마다 갱신되므로, (`set_available_skills`를 통한) 사용 가능한 스킬의 변경이 즉시 반영됩니다. 활성화된 스킬은 세션 영속화를 위해 [에이전트 상태](../agents/state.md)에서 추적됩니다.

## 사용법

`AgentSkills` 플러그인은 파일 시스템 경로, 상위 디렉터리, HTTPS URL, 프로그래밍 방식의 `Skill` 인스턴스 등 여러 형태의 스킬 소스를 받습니다. Python에서는 단일 소스 또는 리스트를 전달할 수 있고, TypeScript에서는 `skills` 매개변수가 항상 배열입니다.
```python
from strands import Agent, AgentSkills, Skill

# Single skill directory, no list needed
plugin = AgentSkills(skills="./skills/pdf-processing")

# Parent directory: loads all child directories containing SKILL.md
plugin = AgentSkills(skills="./skills/")

# Mixed sources
plugin = AgentSkills(skills=[
    "./skills/pdf-processing",     # Single skill directory
    "./skills/",                   # Parent directory (loads all children)
    Skill(                         # Programmatic skill
        name="custom-greeting",
        description="Generate custom greetings",
        instructions="Always greet the user by name with enthusiasm.",
    ),
])

agent = Agent(plugins=[plugin])
```
### 리소스 접근을 위한 도구 제공

`AgentSkills` 플러그인은 스킬의 탐색과 활성화만 처리합니다. 파일을 읽거나 스크립트를 실행하는 도구는 포함하지 않습니다. 이는 의도된 설계로, 플러그인이 스킬의 위치나 리소스에 접근하는 방식에 대한 어떤 가정과도 분리되도록 하기 위함입니다.

스킬이 활성화되면 도구 응답에는 (`scripts/`, `references/`, `assets/` 하위 디렉터리에 있는) 사용 가능한 리소스 파일의 목록이 포함되지만, 실제로 해당 파일을 읽거나 스크립트를 실행하려면 직접 도구를 제공해야 합니다. 이를 통해 에이전트가 접근할 수 있는 범위를 완전히 제어할 수 있습니다.
파일 시스템 기반 스킬에는 제공되는(vended) `file_editor`와 `shell` 도구로 시작하는 것이 가장 쉽습니다.

```python
from strands import Agent, AgentSkills
from strands.vended_tools import file_editor, shell

plugin = AgentSkills(skills="./skills/")

agent = Agent(
    plugins=[plugin],
    tools=[file_editor, shell],
)
```

환경에 따라 다른 도구를 사용할 수도 있습니다. 예를 들어 원격 리소스가 있는 스킬에는 HTTP 요청 도구를, 샌드박스 환경에서 스크립트를 실행하려면 코드 인터프리터 도구를 사용할 수 있습니다. 스킬의 리소스 접근 패턴과 보안 요구 사항에 맞는 도구를 선택하세요.

### 프로그래밍 방식의 스킬 생성

파일 시스템 디렉터리 없이 코드로 스킬을 만들려면 `Skill` 클래스를 사용합니다.
```python
from strands import Skill

# Create directly
skill = Skill(
    name="code-review",
    description="Review code for best practices and bugs",
    instructions="Review the provided code. Check for...",
)

# Parse from SKILL.md content
skill = Skill.from_content("""---
name: code-review
description: Review code for best practices and bugs
---
Review the provided code. Check for...
""")

# Load from a specific directory
skill = Skill.from_file("./skills/code-review")

# Load all skills from a parent directory
skills = Skill.from_directory("./skills/")
```
### 런타임에 스킬 관리하기

플러그인을 만든 후에도 스킬을 추가, 교체, 조회할 수 있습니다. 플러그인이 호출 전마다 시스템 프롬프트 XML을 갱신하므로, 변경 사항은 다음 에이전트 호출부터 적용됩니다.
```python
from strands import Agent, AgentSkills, Skill

plugin = AgentSkills(skills="./skills/pdf-processing")
agent = Agent(plugins=[plugin])

# View available skills
for skill in plugin.get_available_skills():
    print(f"{skill.name}: {skill.description}")

# Add a new skill at runtime
new_skill = Skill(
    name="summarize",
    description="Summarize long documents",
    instructions="Read the document and produce a concise summary...",
)
plugin.set_available_skills(
    plugin.get_available_skills() + [new_skill]
)

# Replace all skills
plugin.set_available_skills(["./skills/new-set/"])

# Check which skills the agent has activated
activated = plugin.get_activated_skills(agent)
print(f"Activated skills: {activated}")
```
## SKILL.md 형식

스킬은 [Agent Skills 명세](https://agentskills.io/specification)를 따릅니다. 스킬은 YAML 프론트매터(frontmatter)와 마크다운 지침이 담긴 `SKILL.md` 파일을 포함하는 디렉터리입니다. 스킬 작성에 대한 자세한 내용은 명세를 참고하세요.

```markdown
---
name: pdf-processing
description: Extract text and tables from PDF files
allowed-tools: file_editor shell
---
# PDF processing

You are a PDF processing expert. When asked to extract content from a PDF:

1. Use `shell` to run the extraction script at `scripts/extract.py`
2. Use `file_editor` to review the output
3. Summarize the extracted content for the user
```

프론트매터 필드는 다음과 같습니다.

| 필드 | 필수 여부 | 설명 |
| --- | --- | --- |
| `name` | 예 | 고유 식별자입니다. 소문자 영숫자와 하이픈, 1~64자입니다. |
| `description` | 예 | 스킬이 하는 일입니다. 이 텍스트가 시스템 프롬프트에 나타납니다. |
| `allowed-tools` | 아니요 | 스킬이 사용하는 도구 이름을 공백으로 구분한 목록입니다. |
| `metadata` | 아니요 | 사용자 정의 데이터를 위한 추가 키-값 쌍입니다. |
| `license` | 아니요 | 라이선스 식별자입니다(예: `Apache-2.0`). |
| `compatibility` | 아니요 | 호환성 정보 문자열입니다. |

`allowed-tools`의 동작

`allowed-tools` 필드는 현재 정보 제공용입니다. 스킬이 활성화되면 나열된 도구 이름이 에이전트에 반환되는 지침에 포함되지만, 런타임에 도구 접근이 강제되거나 제한되지는 않습니다. 이 필드는 Agent Skills 명세에서 아직 실험적(experimental)입니다.

이름 검증

스킬 이름은 상위 디렉터리 이름과 일치해야 합니다. 기본적으로 검증 문제는 오류가 아닌 경고를 발생시킵니다. 대신 예외를 발생시키려면 `strict=True`를 전달하세요.

### 리소스 디렉터리

스킬은 세 가지 표준 하위 디렉터리로 구성된 리소스 파일을 포함할 수 있습니다.

```plaintext
my-skill/
├── SKILL.md
├── scripts/       # Executable scripts the agent can run
│   └── process.py
├── references/    # Reference documents and guides
│   └── API.md
└── assets/        # Static files (templates, configs, data)
    └── template.json
```

에이전트가 스킬을 활성화하면 도구 응답에 이 디렉터리들에서 발견된 모든 리소스 파일의 목록이 포함됩니다. 그러면 에이전트는 사용자가 제공한 도구로 이 파일들에 접근할 수 있습니다.

## 구성

`AgentSkills` 생성자는 다음 매개변수를 받습니다.
| 매개변수 | 타입 | 기본값 | 설명 |
| --- | --- | --- | --- |
| `skills` | `SkillSources` | 필수 | 하나 이상의 스킬 소스(경로, HTTPS URL, `Skill` 인스턴스 또는 이들의 혼합)입니다. 단일 값 또는 리스트를 받습니다. |
| `state_key` | `str` | `"agent_skills"` | 플러그인 상태를 `agent.state`에 저장하는 키입니다. |
| `max_resource_files` | `int` | `20` | 스킬 활성화 응답에 나열되는 리소스 파일의 최대 개수입니다. |
| `strict` | `bool` | `False` | `True`이면 검증 문제를 경고로 로깅하는 대신 예외를 발생시킵니다. |
활성화된 스킬은 구성된 상태 키 아래 [에이전트 상태](../agents/state.md)에서 추적됩니다. 즉, 활성화된 스킬은 같은 세션 내 호출 간에 유지되며 [세션 관리](../agents/session-management.md)를 위해 직렬화될 수 있습니다.

## 다른 접근 방식과의 비교

스킬은 에이전트가 **여러 전문 도메인**을 처리해야 하지만 모든 지침을 한꺼번에 로드할 필요는 없을 때 가장 잘 맞습니다. 다음 비교를 참고하세요.

| 접근 방식 | 적합한 경우 | 트레이드오프 |
| --- | --- | --- |
| 시스템 프롬프트 | 작고 항상 관련 있는 지침 | 기능이 많아지면 감당하기 어려워짐 |
| [스티어링(Steering)](../agents/interventions/steering.md) | 동적이고 컨텍스트를 인식하는 안내와 검증 | 설정이 더 복잡함 |
| 스킬 | 모듈식이고 도메인별로 특화된 지침 세트 | 활성화하려면 도구 호출이 필요함 |
| 멀티 에이전트 | 근본적으로 다른 역할이나 모델 | 복잡도와 지연 시간이 높음 |

멀티 에이전트 아키텍처의 오버헤드 없이, 적절한 시점에 적절한 지침을 로드하여 다양한 작업을 처리할 수 있는 단일 에이전트를 원할 때 스킬을 사용하세요.

## 관련 주제

-   [플러그인](../plugins.md): 스킬을 구동하는 플러그인 시스템
-   [스티어링(Steering)](../agents/interventions/steering.md): 복잡한 작업을 위한 컨텍스트 인식 안내
-   [에이전트 상태](../agents/state.md): 활성화된 스킬이 영속화되는 방식
-   [세션 관리](../agents/session-management.md): 세션 간에 스킬 유지
-   [Agent Skills 명세](https://agentskills.io/specification): 스킬의 기반이 되는 오픈 명세

## 관련 페이지

- [컨텍스트 인젝터](context-injector.md) (공유 태그 1개)
- [지시 따르기 평가기](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/instruction_following_evaluator/) (공유 태그 1개)
- [내장 모드](../context-management/built-in-modes.md) (공유 태그 1개)
- [컨텍스트 추정](../context-management/context-estimation.md) (공유 태그 1개)
- [컨텍스트 관리](../context-management.md) (공유 태그 1개)
- [사용자 지정 전략](../context-management/custom-strategies.md) (공유 태그 1개)
- [전략 프리셋](../context-management/presets.md) (공유 태그 1개)
- [프롬프트 엔지니어링](../safety-security/prompt-engineering.md) (공유 태그 1개)
- [프롬프트](../agents/prompts.md) (공유 태그 1개)
- [에이전트 구성](../experimental/agent-config.md) (공유 태그 1개)

## 구현

### Python

- [harness-sdk/strands-py/src/strands/vended_plugins/skills/agent_skills.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_plugins/skills/agent_skills.py)
- [harness-sdk/strands-py/src/strands/vended_plugins/skills/skill.py](https://github.com/strands-agents/harness-sdk/blob/main/strands-py/src/strands/vended_plugins/skills/skill.py)

