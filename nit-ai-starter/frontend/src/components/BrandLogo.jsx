export function BrandLogo({ compact = false }) {
  return (
    <span className={`brand-lockup ${compact ? 'compact' : ''}`}>
      <span className="brand-mark" aria-hidden="true">
        <svg viewBox="0 0 32 32" fill="none" focusable="false">
          <path
            d="M8 23V9l16 14V9"
            stroke="currentColor"
            strokeWidth="2.6"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
          <circle cx="8" cy="9" r="2.2" fill="currentColor" />
          <circle cx="24" cy="9" r="2.2" fill="#a5b4fc" />
          <circle cx="24" cy="23" r="2.2" fill="currentColor" />
        </svg>
      </span>
      <span className="brand-wordmark">
        NIT <strong>AI</strong>
      </span>
    </span>
  );
}
