# Accessibility & Supported-Browser Review

This record summarizes the supported browser matrix, automated accessibility checks, manual review findings, and known limitations for the **NIT AI** web workspace.

## 1. Supported Browser Matrix

- **Desktop:** Current and previous major versions of Google Chrome / Chromium, Microsoft Edge, Mozilla Firefox, and Safari.
- **Mobile:** Current iOS Safari and Android Chrome.
- **Preferences:** Supports system color scheme (`Auto (Light)` / `Auto (Dark)` plus explicit Light and Dark toggles) and `prefers-reduced-motion: reduce`.

## 2. Automated Accessibility & Layout Coverage

Playwright suites (`npm test --prefix .\frontend`) verify:
- **Keyboard & Landmark Navigation** (`tests/e2e/navigation-operations.spec.js`): `Skip to content` link (`#main-content`), `aria-current` navigation state across all workspace views (`Overview`, `Approval inbox`, `AI providers`, `Connected channels`, `Outbound actions`, `Activity report`, `Profile & account`), and narrow-viewport menu usability.
- **Reduced Motion** (`tests/e2e/navigation-operations.spec.js`): Verifies `prefers-reduced-motion: reduce` disables unnecessary transitions/animations.
- **Responsive & Touch Optimization** (`tests/e2e/theme-platform-ux.spec.js`, `tests/e2e/visual-responsive-lan.spec.js`): Verifies Light and Dark themes across Desktop (`1280x800`), Tablet (`768x1024`), and Mobile (`390x844`) viewports with no horizontal overflow.
- **Live Status & Error Announcements** (`tests/e2e/ai-chat.spec.js`, `tests/e2e/message-create.spec.js`, `tests/e2e/local-authentication.spec.js`): Verifies `role="status"` and `role="alert"` regions announce loading, provider failures, form validation, and correlation IDs.

## 3. Manual Review Findings & Known Limitations

- **Reviewed Flows (2026-12-27 on Chromium Desktop & Mobile viewports):**
  - Sign-in / Create account / Reset password tabs (`tablist` / `tab`), password visibility toggle, and password strength feedback are keyboard-accessible and properly labeled.
  - Approval inbox create-message form, status filters (`aria-pressed`), draft generation, approval/rejection, and delete controls maintain logical focus order and clear labels.
  - AI chat studio (`Chat` / `Image prompt studio` toggle, `Web search` checkbox, quick prompts, message input, `Copy`, and image download) announces thinking/status states via `role="status"`.
- **Known Limitations:**
  - Browser testing was performed on Chromium (Playwright) and Windows Edge/Chrome; Safari (macOS/iOS) and Firefox manual screen-reader (NVDA/VoiceOver) pass-throughs are not yet recorded and remain a pre-release verification item.
  - AI chat replies render paragraph blocks rather than full rich-markdown ASTs (inline `**bold**` markers appear as plain text).
