import React, { useState } from 'react';
import { authApi, DISPLAY_API_URL } from '../api/client';
import { ArrowRightIcon, CheckIcon, EyeIcon, ShieldIcon } from './Icons';

const ROLE_OPTIONS = [
  {
    value: 'POLICYHOLDER',
    label: 'Policyholder',
    description: 'View policies, file claims, and track payout status.',
  },
  {
    value: 'ADJUSTER',
    label: 'Claims Adjuster',
    description: 'Validate claims, approve or reject payouts, manage policies.',
  },
  {
    value: 'ADMIN',
    label: 'Administrator',
    description: 'Full operational access across policies, claims, and settlements.',
  },
];

export default function AuthView({ onAuthenticated }) {
  const [mode, setMode] = useState('login');
  const [form, setForm] = useState({ username: '', password: '', role: 'POLICYHOLDER' });
  const [showPassword, setShowPassword] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');

  async function handleSubmit(event) {
    event.preventDefault();
    setError('');
    setMessage('');
    setBusy(true);
    try {
      if (mode === 'register') {
        const created = await authApi.register({
          username: form.username.trim(),
          password: form.password,
          role: form.role,
        });
        const idNote = created?.userId ? ` (ID #${created.userId})` : '';
        setMessage(`Account "${form.username.trim()}"${idNote} created as ${form.role}. Sign in below.`);
        setMode('login');
      } else {
        const result = await authApi.login({
          username: form.username.trim(),
          password: form.password,
        });
        onAuthenticated({
          token: result.token,
          role: result.role,
          username: result.username || form.username.trim(),
          userId: result.userId ?? null,
        });
      }
    } catch (err) {
      setError(err.message || 'Authentication failed');
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="auth-shell">
      <section className="auth-visual">
        <div className="auth-visual-glow" />
        <div className="brand brand-light">
          <span className="brand-mark">V</span>
          <span>
            Vanguard <b>Mutual</b>
          </span>
        </div>

        <div className="visual-copy">
          <p className="eyebrow">CLAIMS &amp; SETTLEMENT ENGINE</p>
          <h1>Clarity when it matters most.</h1>
          <p>
            A unified operational console for policy underwriting, automated coverage verification,
            claims adjudication, and instant settlement payouts.
          </p>
          <div className="visual-pillars">
            <div>
              <ShieldIcon />
              <span>Real-time policy coverage checks</span>
            </div>
            <div>
              <CheckIcon />
              <span>Automated claim-to-settlement orchestration</span>
            </div>
          </div>
        </div>

        <div className="quote-card">
          <span className="quote-mark">“</span>
          <p>Trust is built claim by claim, with transparent decisions and timely payouts.</p>
          <small>Vanguard Mutual Underwriting Promise</small>
        </div>
      </section>

      <section className="auth-panel">
        <div className="auth-card">
          <div className="brand brand-dark mobile-brand">
            <span className="brand-mark">V</span>
            <span>
              Vanguard <b>Mutual</b>
            </span>
          </div>

          <div className="auth-tabs" role="tablist">
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'login'}
              className={mode === 'login' ? 'auth-tab active' : 'auth-tab'}
              onClick={() => {
                setMode('login');
                setError('');
                setMessage('');
              }}
            >
              Sign in
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'register'}
              className={mode === 'register' ? 'auth-tab active' : 'auth-tab'}
              onClick={() => {
                setMode('register');
                setError('');
                setMessage('');
              }}
            >
              Create account
            </button>
          </div>

          <div className="auth-heading">
            <p className="eyebrow">{mode === 'login' ? 'WELCOME BACK' : 'GET STARTED'}</p>
            <h2>{mode === 'login' ? 'Sign in to your console' : 'Register an operator or policyholder'}</h2>
            <p>
              {mode === 'login'
                ? 'Enter your credentials to access policies, claims, and settlements.'
                : 'Choose an access role tailored to your workflow.'}
            </p>
          </div>

          {error && <div className="alert alert-error">{error}</div>}
          {message && <div className="alert alert-success">{message}</div>}

          <form onSubmit={handleSubmit} className="stack-form">
            <label className="field">
              <span>Username</span>
              <input
                required
                autoComplete="username"
                value={form.username}
                onChange={(e) => setForm({ ...form, username: e.target.value })}
                placeholder="e.g. admin_user or john_doe"
              />
            </label>

            <label className="field">
              <span>Password</span>
              <div className="input-with-action">
                <input
                  required
                  minLength={4}
                  type={showPassword ? 'text' : 'password'}
                  autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
                  value={form.password}
                  onChange={(e) => setForm({ ...form, password: e.target.value })}
                  placeholder="Enter your password"
                />
                <button
                  type="button"
                  className="icon-toggle"
                  onClick={() => setShowPassword((prev) => !prev)}
                  title={showPassword ? 'Hide password' : 'Show password'}
                >
                  <EyeIcon />
                </button>
              </div>
            </label>

            {mode === 'register' && (
              <div className="field">
                <span>Access role</span>
                <div className="role-picker">
                  {ROLE_OPTIONS.map((option) => (
                    <button
                      type="button"
                      key={option.value}
                      className={form.role === option.value ? 'role-card selected' : 'role-card'}
                      onClick={() => setForm({ ...form, role: option.value })}
                    >
                      <div className="role-card-top">
                        <strong>{option.label}</strong>
                        <span className="role-pill">{option.value}</span>
                      </div>
                      <small>{option.description}</small>
                    </button>
                  ))}
                </div>
              </div>
            )}

            <button className="button button-primary button-wide" disabled={busy}>
              <span>{busy ? 'Authenticating…' : mode === 'login' ? 'Sign in to console' : 'Create account'}</span>
              <ArrowRightIcon />
            </button>
          </form>

          <p className="api-note">
            API Gateway: <code>{DISPLAY_API_URL}</code>
          </p>
        </div>
      </section>
    </main>
  );
}
