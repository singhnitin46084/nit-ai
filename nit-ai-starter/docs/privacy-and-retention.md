# NIT AI Data Classification, Privacy Notice, and Retention Policy

This document defines data classification, external provider sharing, retention, and user-accessible deletion for NIT AI.

## 1. Data Classification

| Data Category | Storage / Handling | Shared Externally? |
|---|---|---|
| Local account credentials (`local_accounts`) | BCrypt hash only (`password_hash`) | Never |
| API keys, DB passwords, OAuth secrets | Backend environment / secret manager only | Only as auth headers to the matching provider |
| Incoming messages & AI drafts (`messages`) | Application DB (`PENDING`, `APPROVED`, `REJECTED`) | Only the prompt/draft sent when the owner explicitly triggers draft generation, AI chat, WhatsApp send, or Twilio Voice call |
| Outbound action audit (`outbound_actions`) | Owner subject, channel, idempotency key, state, redacted provider ref | Never stores recipient phone numbers, message bodies, or raw provider bodies |
| Activity events (`activity_events`) | Event type, outcome, timestamp, correlation ID | Never stores message bodies or recipient numbers |

## 2. External Provider Disclosure

- **AI Providers (OpenAI, Anthropic, Gemini, DeepSeek, Perplexity, NVIDIA NIM)**: Receive only the prompt/conversation text and attachments explicitly submitted by the owner.
- **Meta WhatsApp Business Cloud API & Twilio Voice**: Receive the approved draft text and recipient phone number only after explicit owner approval and send/call action. Operators must obtain recipient consent and follow WhatsApp template/messaging-window rules.

## 3. Retention & User-Accessible Deletion

- **Messages & Drafts**: Retained until deleted by the owner (`DELETE /api/v1/messages/{id}` or the **Delete** button in the Approval inbox).
- **Local Sessions**: In-memory bearer tokens expire after 8 hours (`SESSION_TOKEN_TTL_SECONDS`) and are revoked on logout or backend restart.
- **Audit & Outbound Action Records**: Retained for operational reconciliation without personal message content or recipient numbers.
- **Backups**: Production deployments must apply backup expiry and legal-hold rules before exposing the service to real users.
