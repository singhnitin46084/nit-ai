import { createContext, useCallback, useEffect, useState } from 'react';
import { Auth0Provider, useAuth0 } from '@auth0/auth0-react';
import { ThemeToggle } from '../theme/ThemeContext.jsx';
import { BrandLogo } from '../components/BrandLogo.jsx';
import {
  authenticateLocalUser,
  getApiBaseUrl,
  getLocalUserSession,
  logoutLocalUser,
  registerLocalUser,
  resetLocalPassword,
  setCustomApiBaseUrl
} from '../services/api.js';

export const SOCIAL_CONNECTIONS = [
  {
    id: 'google-oauth2',
    label: 'Google',
    mark: 'G',
    icon: (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path fill="#EA4335" d="M12 10.2v3.9h5.5c-.2 1.3-1.5 3.8-5.5 3.8-3.3 0-6-2.7-6-6s2.7-6 6-6c1.9 0 3.1.8 3.9 1.5l2.6-2.5C16.8 3.4 14.6 2.5 12 2.5 6.8 2.5 2.5 6.8 2.5 12s4.3 9.5 9.5 9.5c5.5 0 9.1-3.8 9.1-9.2 0-.6-.1-1.1-.2-1.6H12z" />
      </svg>
    )
  },
  {
    id: 'windowslive',
    label: 'Microsoft',
    mark: 'M',
    icon: (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path fill="#F25022" d="M3 3h8.5v8.5H3z" />
        <path fill="#7FBA00" d="M12.5 3H21v8.5h-8.5z" />
        <path fill="#00A4EF" d="M3 12.5h8.5V21H3z" />
        <path fill="#FFB900" d="M12.5 12.5H21V21h-8.5z" />
      </svg>
    )
  },
  {
    id: 'linkedin',
    label: 'LinkedIn',
    mark: 'in',
    icon: (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path fill="#0A66C2" d="M19 3a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h14m-.5 15.5v-5.3a3.26 3.26 0 0 0-3.26-3.26c-.85 0-1.84.52-2.28 1.3v-1.11h-2.79v8.37h2.79v-4.93c0-.77.62-1.4 1.39-1.4a1.4 1.4 0 0 1 1.4 1.4v4.93h2.75M6.88 8.56a1.68 1.68 0 0 0 1.68-1.68c0-.93-.75-1.69-1.68-1.69a1.69 1.69 0 0 0-1.69 1.69c0 .93.76 1.68 1.69 1.68m1.39 9.94v-8.37H5.5v8.37h2.77z" />
      </svg>
    )
  },
  {
    id: 'github',
    label: 'GitHub',
    mark: 'GH',
    icon: (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path fill="currentColor" d="M12 2A10 10 0 0 0 2 12c0 4.42 2.87 8.17 6.84 9.5.5.08.66-.23.66-.5v-1.69c-2.77.6-3.36-1.34-3.36-1.34-.46-1.16-1.11-1.47-1.11-1.47-.91-.62.07-.6.07-.6 1 .07 1.53 1.03 1.53 1.03.87 1.52 2.34 1.07 2.91.83.09-.65.35-1.09.63-1.34-2.22-.25-4.55-1.11-4.55-4.92 0-1.11.38-2 1.03-2.71-.1-.25-.45-1.29.1-2.64 0 0 .84-.27 2.75 1.02.79-.22 1.65-.33 2.5-.33.85 0 1.71.11 2.5.33 1.91-1.29 2.75-1.02 2.75-1.02.55 1.35.2 2.39.1 2.64.65.71 1.03 1.6 1.03 2.71 0 3.82-2.34 4.66-4.57 4.91.36.31.69.92.69 1.85V21c0 .27.16.59.67.5C19.14 20.16 22 16.42 22 12A10 10 0 0 0 12 2z" />
      </svg>
    )
  },
  {
    id: 'facebook',
    label: 'Facebook',
    mark: 'f',
    icon: (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path fill="#1877F2" d="M22 12a10 10 0 1 0-11.56 9.88v-6.99H7.9V12h2.54V9.8c0-2.51 1.49-3.89 3.78-3.89 1.09 0 2.24.2 2.24.2v2.46h-1.26c-1.24 0-1.63.77-1.63 1.56V12h2.77l-.44 2.89h-2.33v6.99A10 10 0 0 0 22 12z" />
      </svg>
    )
  }
];

const API_SCOPES = [
  'messages:read',
  'messages:write',
  'messages:draft',
  'messages:review',
  'messages:delete',
  'providers:read',
  'providers:chat',
  'channels:read',
  'channels:send',
  'activity:read'
].join(' ');

export const AuthContext = createContext({ getAccessToken: null, logout: null, user: null });

export function isLocalOrLanHostname(hostname) {
  if (!hostname) {
    return false;
  }
  const normalized = hostname.trim().toLowerCase();
  if (['localhost', '127.0.0.1', '::1', '[::1]', '0.0.0.0'].includes(normalized)) {
    return true;
  }
  if (normalized.endsWith('.local')
      || normalized.endsWith('.devtunnels.ms')
      || normalized.endsWith('.app.github.dev')
      || normalized.endsWith('.githubpreview.dev')) {
    return true;
  }
  const ipv4Match = normalized.match(/^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/);
  if (!ipv4Match) {
    return false;
  }
  const [a, b] = [Number(ipv4Match[1]), Number(ipv4Match[2])];
  return a === 10
    || (a === 172 && b >= 16 && b <= 31)
    || (a === 192 && b === 168);
}

export function AuthBoundary({ children }) {
  const domain = import.meta.env.VITE_AUTH0_DOMAIN;
  const clientId = import.meta.env.VITE_AUTH0_CLIENT_ID;
  const audience = import.meta.env.VITE_AUTH0_AUDIENCE;

  if (!domain || !clientId || !audience) {
    return (
      <LocalDevelopmentSession isPublicHost={!isLocalOrLanHostname(window.location.hostname)}>
        {children}
      </LocalDevelopmentSession>
    );
  }

  return (
    <Auth0Provider
      domain={domain}
      clientId={clientId}
      authorizationParams={{
        redirect_uri: new URL(import.meta.env.BASE_URL || '/', window.location.origin).href,
        audience,
        scope: `openid profile email ${API_SCOPES}`
      }}
    >
      <AuthenticatedSession audience={audience}>{children}</AuthenticatedSession>
    </Auth0Provider>
  );
}

function LocalDevelopmentSession({ children, isPublicHost = false }) {
  const [session, setSession] = useState({ checking: true, token: '', username: '', displayName: '', error: '' });
  const [credentials, setCredentials] = useState({ username: '', displayName: '', password: '', newPassword: '' });
  const [authMode, setAuthMode] = useState('login');
  const [showPassword, setShowPassword] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [backendUrlInput, setBackendUrlInput] = useState(() => getApiBaseUrl());
  const [backendNotice, setBackendNotice] = useState('');
  const getAccessToken = useCallback(async () => session.token, [session.token]);

  useEffect(() => {
    const token = window.sessionStorage.getItem('nit-ai:local-access-token');
    if (!token) {
      setSession({ checking: false, token: '', username: '', displayName: '', error: '' });
      return;
    }

    let active = true;
    getLocalUserSession(token)
      .then((result) => {
        if (active) {
          setSession({
            checking: false,
            token,
            username: result.username,
            displayName: result.displayName,
            error: ''
          });
        }
      })
      .catch((error) => {
        window.sessionStorage.removeItem('nit-ai:local-access-token');
        if (active) {
          setSession({
            checking: false,
            token: '',
            username: '',
            displayName: '',
            error: localAuthErrorMessage(error, 'The local session could not be restored. Sign in again.')
          });
        }
      });

    return () => {
      active = false;
    };
  }, []);

  async function submitCredentials(event) {
    event.preventDefault();
    setSession((current) => ({ ...current, error: '' }));
    setSubmitting(true);
    try {
      const result = authMode === 'signup'
        ? await registerLocalUser(credentials.username, credentials.displayName, credentials.password)
        : authMode === 'reset'
          ? await resetLocalPassword(credentials.username, credentials.password, credentials.newPassword)
          : await authenticateLocalUser(credentials.username, credentials.password);
      window.sessionStorage.setItem('nit-ai:local-access-token', result.accessToken);
      setSession({
        checking: false,
        token: result.accessToken,
        username: result.username,
        displayName: result.displayName,
        error: ''
      });
      setCredentials({ username: '', displayName: '', password: '', newPassword: '' });
      setAuthMode('login');
    } catch (error) {
      setSession((current) => ({
        ...current,
        checking: false,
        error: localAuthErrorMessage(error, 'Local sign-in failed. Check the backend and try again.')
      }));
    } finally {
      setSubmitting(false);
    }
  }

  function switchAuthMode(mode) {
    setSession((current) => ({ ...current, error: '' }));
    setShowPassword(false);
    setAuthMode(mode);
  }

  const logout = useCallback(async () => {
    try {
      await logoutLocalUser(session.token);
      setSession({ checking: false, token: '', username: '', displayName: '', error: '' });
      setCredentials({ username: '', displayName: '', password: '', newPassword: '' });
      setAuthMode('login');
    } catch {
      setSession({
        checking: false,
        token: '',
        username: '',
        displayName: '',
        error: 'This tab was signed out, but the backend did not confirm session revocation.'
      });
    } finally {
      window.sessionStorage.removeItem('nit-ai:local-access-token');
    }
  }, [session.token]);

  if (session.checking) {
    return <main className="auth-screen auth-loading" role="status"><span className="loading-orb" aria-hidden="true" />Checking your local sign-in…</main>;
  }

  if (!session.token) {
    return (
      <AuthLanding
        onSignIn={() => switchAuthMode('login')}
        onSignUp={() => switchAuthMode('signup')}
        mode="local"
      >
        <div className="auth-mode-tabs" role="tablist" aria-label="Account access mode">
          <button
            type="button"
            role="tab"
            aria-selected={authMode === 'login'}
            className={`auth-mode-tab ${authMode === 'login' ? 'active' : ''}`}
            onClick={() => switchAuthMode('login')}
          >
            Sign in
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={authMode === 'signup'}
            className={`auth-mode-tab ${authMode === 'signup' ? 'active' : ''}`}
            onClick={() => switchAuthMode('signup')}
          >
            Create account
          </button>
        </div>
        <span className="hero-tag auth-tag">LOCAL ACCOUNT</span>
        <h2>
          {authMode === 'signup'
            ? 'Create your account'
            : authMode === 'reset'
              ? 'Reset your password'
              : 'Welcome back'}
        </h2>
        <p className="auth-intro">
          {authMode === 'signup'
            ? 'Your account is stored in the local application database. Your password is protected with a one-way hash.'
            : authMode === 'reset'
              ? 'Verify your current password to set a new 12+ character password in the local database.'
              : 'Sign in with the account you created for this local workspace.'}
        </p>
        <form className="local-login-form" onSubmit={(event) => void submitCredentials(event)}>
          {authMode === 'signup' && (
            <>
              <label htmlFor="local-display-name">Name</label>
              <input
                id="local-display-name"
                autoComplete="name"
                value={credentials.displayName}
                onChange={(event) => setCredentials((current) => ({ ...current, displayName: event.target.value }))}
                maxLength={120}
                required
              />
            </>
          )}
          <label htmlFor="local-username">Username</label>
          <input
            id="local-username"
            autoComplete="username"
            placeholder="e.g. alex.dev"
            value={credentials.username}
            onChange={(event) => setCredentials((current) => ({ ...current, username: event.target.value }))}
            minLength={3}
            maxLength={64}
            pattern="[A-Za-z0-9._\-]{3,64}"
            required
          />
          {authMode === 'signup' && (
            <p className="field-hint">3–64 characters using letters, numbers, dots, underscores, or hyphens.</p>
          )}
          <label htmlFor="local-password">{authMode === 'reset' ? 'Current password' : 'Password'}</label>
          <div className="password-field-wrap">
            <input
              id="local-password"
              type={showPassword ? 'text' : 'password'}
              autoComplete={authMode === 'signup' ? 'new-password' : 'current-password'}
              value={credentials.password}
              onChange={(event) => setCredentials((current) => ({ ...current, password: event.target.value }))}
              minLength={authMode === 'signup' ? 12 : undefined}
              maxLength={72}
              required
            />
            <button
              type="button"
              className="password-visibility-toggle"
              aria-pressed={showPassword}
              onClick={() => setShowPassword((current) => !current)}
            >
              {showPassword ? 'Hide' : 'Show'}
            </button>
          </div>
          {authMode === 'reset' && (
            <>
              <label htmlFor="local-new-password">New password</label>
              <input
                id="local-new-password"
                type={showPassword ? 'text' : 'password'}
                autoComplete="new-password"
                value={credentials.newPassword}
                onChange={(event) => setCredentials((current) => ({ ...current, newPassword: event.target.value }))}
                minLength={12}
                maxLength={72}
                required
              />
            </>
          )}
          {(authMode === 'signup' || authMode === 'reset') && (
            <div className="password-strength" aria-live="polite">
              <div className="password-strength-track">
                <span
                  className={`password-strength-fill ${
                    (authMode === 'reset' ? credentials.newPassword : credentials.password).length >= 16
                    && /[A-Z]/.test(authMode === 'reset' ? credentials.newPassword : credentials.password)
                    && /[0-9!@#$%^&*]/.test(authMode === 'reset' ? credentials.newPassword : credentials.password)
                      ? 'strong'
                      : (authMode === 'reset' ? credentials.newPassword : credentials.password).length >= 12
                        ? 'good'
                        : (authMode === 'reset' ? credentials.newPassword : credentials.password).length > 0
                          ? 'weak'
                          : ''
                  }`}
                />
              </div>
              <p className="password-hint">
                {(authMode === 'reset' ? credentials.newPassword : credentials.password).length >= 12
                  ? 'Length requirement met (12+ characters).'
                  : `Use at least 12 characters (${(authMode === 'reset' ? credentials.newPassword : credentials.password).length}/12).`}
              </p>
            </div>
          )}
          <button className="email-login-button" type="submit" disabled={submitting}>
            {submitting
              ? (authMode === 'signup' ? 'Creating account…' : authMode === 'reset' ? 'Updating password…' : 'Signing in…')
              : (authMode === 'signup' ? 'Create account' : authMode === 'reset' ? 'Reset password' : 'Sign in')}
          </button>
        </form>
        <p className="auth-signup">
          {authMode === 'signup' ? 'Already have an account?' : 'New to NIT AI?'}{' '}
          <button type="button" onClick={() => switchAuthMode(authMode === 'signup' ? 'login' : 'signup')}>
            {authMode === 'signup' ? 'Sign in' : 'Create an account'}
          </button>
          {' · '}
          <button type="button" onClick={() => switchAuthMode(authMode === 'reset' ? 'login' : 'reset')}>
            {authMode === 'reset' ? 'Back to sign in' : 'Reset password'}
          </button>
        </p>
        <div className="auth-divider"><span>OR</span></div>
        <div className="social-login-grid" role="group" aria-label="Social sign-in options">
          {SOCIAL_CONNECTIONS.map((connection) => (
            <button
              className="social-login-button"
              key={connection.id}
              type="button"
              disabled
              title="Configure Auth0 to enable social sign-in"
            >
              <span className="social-icon" aria-hidden="true">{connection.icon || connection.mark}</span>
              <span>Continue with {connection.label}</span>
            </button>
          ))}
        </div>
        <p className="auth-provider-note">Social sign-in uses Auth0 and is enabled after its public application settings are configured. Local account passwords stay in the backend database as one-way hashes.</p>
        {isPublicHost && (
          <details className="public-backend-config" open={getApiBaseUrl() === '/api/v1'}>
            <summary>Connect backend API URL</summary>
            <p className="field-hint">
              Enter your HTTPS Spring Boot backend URL (for example, a Cloudflare Tunnel) to sign in from this public host.
            </p>
            <div className="password-field-wrap">
              <input
                type="url"
                aria-label="Backend API URL"
                placeholder="https://api.example.com/api/v1"
                value={backendUrlInput}
                onChange={(event) => setBackendUrlInput(event.target.value)}
              />
              <button
                type="button"
                className="password-visibility-toggle"
                onClick={() => {
                  try {
                    const saved = setCustomApiBaseUrl(backendUrlInput);
                    setBackendUrlInput(saved);
                    setBackendNotice(`Connected API endpoint: ${saved}`);
                  } catch (err) {
                    setBackendNotice(err.message);
                  }
                }}
              >
                Save
              </button>
            </div>
            {backendNotice && <p className="field-hint" role="status">{backendNotice}</p>}
          </details>
        )}
        {session.error && <p className="auth-error" role="alert">{session.error}</p>}
      </AuthLanding>
    );
  }

  const user = {
    sub: `local|${session.username}`,
    nickname: session.username,
    name: session.displayName,
    username: session.username,
    isLocalAccount: true
  };

  return (
    <AuthContext.Provider value={{ getAccessToken, logout, user }}>
      {children}
    </AuthContext.Provider>
  );
}

function localAuthErrorMessage(error, fallback) {
  if (error.code === 'RESOURCE_NOT_FOUND') {
    return 'The backend is running without local authentication routes. Restart the app with npm run dev from the project folder.';
  }
  return error.message || fallback;
}

function AuthLanding({ children, mode, onSignIn, onSignUp }) {
  return (
    <main className="auth-landing">
      <header className="auth-header">
        <a className="auth-brand" href={import.meta.env.BASE_URL || '/'} aria-label="NIT AI home"><BrandLogo /></a>
        <nav aria-label="Public navigation">
          <ThemeToggle />
          <a href="#features">Features</a>
          {mode !== 'unconfigured' && (
            <>
              <button type="button" onClick={onSignIn}>Sign in</button>
              <button className="auth-header-cta" type="button" onClick={onSignUp}>Create account</button>
            </>
          )}
        </nav>
      </header>
      <div className="auth-landing-content">
        <section className="auth-marketing" id="features">
          <span className="marketing-kicker">YOUR PERSONAL AI WORKSPACE</span>
          <h1>Make every conversation more useful.</h1>
          <p>Bring thoughtful AI assistance, message review, and connected workflows together in one secure workspace.</p>
          <ul>
            <li><span aria-hidden="true">✓</span> Work across the AI providers you choose</li>
            <li><span aria-hidden="true">✓</span> Review and approve before anything is sent</li>
            <li><span aria-hidden="true">✓</span> Keep your account under your control</li>
          </ul>
          <div className="marketing-orbit" aria-hidden="true"><div>N<span>AI</span></div></div>
        </section>
        <section className="auth-card" id="auth-card" aria-label={mode === 'local' ? 'Local account access' : 'Account access'}>
          {children}
        </section>
      </div>
      <footer className="auth-footer">
        <BrandLogo compact />
        <span>Personal AI, thoughtfully connected.</span>
        <span>{mode === 'local' ? 'Local & LAN development · Approval-first' : 'Secure sign-in · Auth0'}</span>
      </footer>
    </main>
  );
}

function AuthenticatedSession({ audience, children }) {
  const { isLoading, isAuthenticated, loginWithRedirect, logout, getAccessTokenSilently, user } = useAuth0();
  const [loginError, setLoginError] = useState('');
  const getAccessToken = useCallback(
    () => getAccessTokenSilently({ authorizationParams: { audience, scope: API_SCOPES } }),
    [audience, getAccessTokenSilently]
  );

  async function beginLogin(options) {
    setLoginError('');
    try {
      await loginWithRedirect(options);
    } catch {
      setLoginError('The sign-in request could not be started. Check the Auth0 connection configuration and try again.');
    }
  }

  if (isLoading) {
    return <main className="auth-screen auth-loading" role="status"><span className="loading-orb" aria-hidden="true" />Checking your sign-in…</main>;
  }

  if (!isAuthenticated) {
    return (
      <AuthLanding
        onSignIn={() => void beginLogin()}
        onSignUp={() => void beginLogin({ authorizationParams: { screen_hint: 'signup' } })}
        mode="auth0"
      >
          <span className="hero-tag auth-tag">YOUR AI, YOUR CONTROL</span>
          <h2>Welcome back</h2>
          <p className="auth-intro">Sign in to your workspace. Choose one of the identity providers enabled for this application.</p>
          <div className="social-login-grid" role="group" aria-label="Social sign-in options">
            {SOCIAL_CONNECTIONS.map((connection) => (
              <button
                className="social-login-button"
                key={connection.id}
                type="button"
                onClick={() => void beginLogin({ authorizationParams: { connection: connection.id } })}
              >
                <span className="social-icon" aria-hidden="true">{connection.icon || connection.mark}</span>
                <span>Continue with {connection.label}</span>
              </button>
            ))}
          </div>
          <div className="auth-divider"><span>OR</span></div>
          <button className="email-login-button" type="button" onClick={() => void beginLogin()}>
            Continue with email
          </button>
          <p className="auth-signup">New here? <button type="button" onClick={() => void beginLogin({ authorizationParams: { screen_hint: 'signup' } })}>Create an account</button></p>
          <p className="auth-provider-note">Only the owner identity authorized by the backend can access workspace data. Social connections and signup are managed in Auth0; creating an account does not grant workspace access.</p>
          {loginError && <p className="auth-error" role="alert">{loginError}</p>}
      </AuthLanding>
    );
  }

  return (
    <AuthContext.Provider value={{
      getAccessToken,
      logout: () => logout({
        logoutParams: {
          returnTo: new URL(import.meta.env.BASE_URL || '/', window.location.origin).href
        }
      }),
      user
    }}>
      {children}
    </AuthContext.Provider>
  );
}
