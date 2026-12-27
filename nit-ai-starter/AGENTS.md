# Agent working rules

- Never invent, alter, or present fabricated command output, test results, database rows, provider responses, citations, metrics, screenshots, or completion reports.
- Run the check before reporting it. Record the exact command and the observed pass/fail result; if a check was not run or could not run, label it **NOT RUN** or **BLOCKED** and state why.
- Clearly distinguish unit/integration tests using mocks or fixtures from live database, provider, messaging, or voice verification. A mocked success is not evidence of a real external operation.
- Use mocks only for deterministic automated tests. Do not use mock results to claim an integration works, and never trigger real outbound sends/calls during tests.
- Do not add success-shaped fallback data or weaken assertions to make a report green. Preserve failing output and fix the root cause.
- Never print or include credentials, message content, recipient data, or provider response bodies in logs, reports, or documentation. Report only redacted metadata needed to explain the result.
- Before changing persistent database state, verify the target and migration plan, preserve existing rows, and require a backup for non-disposable databases. Do not reset credentials or perform destructive database changes without explicit authorization.
