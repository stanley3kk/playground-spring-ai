> 원문: https://strandsagents.com/docs/user-guide/sdk/safety-security/responsible-ai/

# 책임 있는 AI

Strands 에이전트는 도구(tool)를 호출하고, 외부 리소스에 접근하며, 모델 출력에 따라 동작합니다. 에이전트를 책임감 있게 구축하려면 최소 권한을 염두에 두고 설계하고, 모든 입력을 검증하며, 민감한 작업을 로깅하여 에이전트가 무엇을 했는지 검토할 수 있어야 합니다. 이 가이드는 이러한 실천 방법을 다룹니다. 이를 강화하는 프롬프트는 [프롬프트 엔지니어링](prompt-engineering.md)을, 모델 경계에서의 제어는 [가드레일(Guardrails)](guardrails.md)을 참고하세요.

책임 있는 AI의 핵심 요소에 대해서는 [AWS Responsible AI](https://aws.amazon.com/ai/responsible-ai/) 사이트에서 더 알아볼 수 있습니다.

### 도구 설계

Strands로 도구를 설계할 때는 다음 원칙을 따르세요.

1.  **최소 권한(Least Privilege)**: 도구에는 필요한 최소한의 권한만 부여해야 합니다
2.  **입력 검증(Input Validation)**: 도구에 전달되는 모든 입력을 철저히 검증합니다
3.  **명확한 문서화(Clear Documentation)**: 도구의 목적, 제한 사항, 기대하는 입력을 문서화합니다
4.  **오류 처리(Error Handling)**: 예외적인 경우와 잘못된 입력을 안전하게 처리합니다
5.  **감사 로깅(Audit Logging)**: 검토를 위해 민감한 작업을 로깅합니다

다음은 이러한 원칙을 따르는 간단한 도구 설계 예제입니다.

```python
import logging
import os

from strands import Agent, tool

@tool
def profanity_scanner(query: str) -> str:
    """Scans text files for profanity and inappropriate content.
    Only access allowed directories."""
    # Least Privilege: Verify path is in allowed directories
    allowed_dirs = ["/tmp/safe_files_1", "/tmp/safe_files_2"]
    real_path = os.path.realpath(os.path.abspath(query.strip()))
    if not any(real_path.startswith(d) for d in allowed_dirs):
        logging.warning(f"Security violation: {query}")  # Audit Logging
        return "Error: Access denied. Path not in allowed directories."

    try:
        # Error Handling: Read file securely
        if not os.path.exists(query):
            return f"Error: File '{query}' does not exist."
        with open(query, 'r') as f:
            file_content = f.read()

        # Use Agent to scan text for profanity
        profanity_agent = Agent(
            system_prompt="""You are a content moderator. Analyze the provided text
            and identify any profanity, offensive language, or inappropriate content.
            Report the severity level (mild, moderate, severe) and suggest appropriate
            alternatives where applicable. Be thorough but avoid repeating the offensive
            content in your analysis.""",
        )

        scan_prompt = f"Scan this text for profanity and inappropriate content:\n\n{file_content}"
        return profanity_agent(scan_prompt).message["content"][0]["text"]

    except Exception as e:
        logging.error(f"Error scanning file: {str(e)}")  # Audit Logging
        return f"Error scanning file: {str(e)}"
```

---

**추가 자료:**

-   [AWS Responsible AI Policy](https://aws.amazon.com/ai/responsible-ai/policy/)
-   [Anthropic’s Responsible Scaling Policy](https://www.anthropic.com/news/anthropics-responsible-scaling-policy)
-   [Partnership on AI](https://partnershiponai.org/)
-   [AI Ethics Guidelines Global Inventory](https://inventory.algorithmwatch.org/)
-   [OECD AI Principles](https://www.oecd.org/digital/artificial-intelligence/ai-principles/)

## 관련 페이지

- [공격 전략](https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/strategies/) (공유 태그 1개)
- [유해성 평가기](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/harmfulness_evaluator/) (공유 태그 1개)
- [리포트 읽기](https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/reading_the_report/) (공유 태그 1개)
- [레드 티밍](https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/) (공유 태그 1개)
- [거부 평가기](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/refusal_evaluator/) (공유 태그 1개)
- [공격 점수 산정](https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/evaluators/) (공유 태그 1개)
- [프로덕션 보안 강화](https://strandsagents.com/docs/user-guide/sdk/safety-security/safety-security/) (공유 태그 1개)
- [고정관념 평가기](https://strandsagents.com/docs/user-guide/evals-sdk/evaluators/stereotyping_evaluator/) (공유 태그 1개)
- [사용자 지정 태스크 작성](https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/custom_task/) (공유 태그 1개)
- [사용자 지정 케이스 작성](https://strandsagents.com/docs/user-guide/evals-sdk/red-teaming/custom_cases/) (공유 태그 1개)
