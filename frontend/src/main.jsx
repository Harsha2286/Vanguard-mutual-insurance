import React, { useEffect, useMemo, useState } from 'react';
import { createRoot } from 'react-dom/client';
import './styles.css';

const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080';
const ROLES = ['POLICYHOLDER', 'ADJUSTER', 'ADMIN'];

async function api(path, options = {}) {
  const response = await fetch(`${API_URL}${path}`, {
    ...options,
    headers: {
      'Content-Type': 'application/json',
      ...(options.headers || {}),
    },
  });
  const payload = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new Error(payload.message || `Request failed (${response.status})`);
  }
  if (payload?.status === 'error') throw new Error(payload.message || 'Request failed');
  return payload;
}

function formatMoney(value) {
  return new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', maximumFractionDigits: 0 }).format(Number(value || 0));
}

function StatusBadge({ value }) {
  return <span className={`status status-${String(value || '').toLowerCase()}`}>{value || '—'}</span>;
}

function Login({ onAuthenticated }) {
  const [mode, setMode] = useState('login');
  const [form, setForm] = useState({ username: '', password: '', role: 'POLICYHOLDER' });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');

  async function submit(event) {
    event.preventDefault();
    setError('');
    setMessage('');
    setBusy(true);
    try {
      const result = await api(`/auth/${mode}`, {
        method: 'POST',
        body: JSON.stringify(mode === 'login'
          ? { username: form.username, password: form.password }
          : form),
      });
      if (mode === 'register') {
        setMessage('Account created. Sign in to open your console.');
        setMode('login');
      } else {
        onAuthenticated({ token: result.token, role: result.role, username: form.username });
      }
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="auth-shell">
      <section className="auth-visual">
        <div className="brand brand-light"><span className="brand-mark">V</span><span>Vanguard <b>Mutual</b></span></div>
        <div className="visual-copy">
          <p className="eyebrow">CLAIMS OPERATIONS</p>
          <h1>Clarity when it matters most.</h1>
          <p>One calm workspace for policies, claims, and settlement decisions.</p>
        </div>
        <div className="quote-card"><span className="quote-mark">“</span><p>Trust is built claim by claim.</p><small>Vanguard Mutual promise</small></div>
      </section>
      <section className="auth-panel">
        <div className="auth-card">
          <div className="brand brand-dark"><span className="brand-mark">V</span><span>Vanguard <b>Mutual</b></span></div>
          <div className="auth-heading">
            <p className="eyebrow">WELCOME BACK</p>
            <h2>{mode === 'login' ? 'Sign in to your console' : 'Create an account'}</h2>
            <p>{mode === 'login' ? 'Manage every decision with confidence.' : 'Set up access for your claims workflow.'}</p>
          </div>
          {error && <div className="alert alert-error">{error}</div>}
          {message && <div className="alert alert-success">{message}</div>}
          <form onSubmit={submit} className="stack-form">
            <label>Username<input required value={form.username} onChange={(e) => setForm({ ...form, username: e.target.value })} placeholder="e.g. alex.morgan" /></label>
            <label>Password<input required minLength="6" type="password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} placeholder="Enter your password" /></label>
            {mode === 'register' && <label>Access role<select value={form.role} onChange={(e) => setForm({ ...form, role: e.target.value })}>{ROLES.map((role) => <option key={role}>{role}</option>)}</select></label>}
            <button className="button button-primary button-wide" disabled={busy}>{busy ? 'Working…' : mode === 'login' ? 'Sign in' : 'Create account'} <span>→</span></button>
          </form>
          <button className="text-button" onClick={() => { setMode(mode === 'login' ? 'register' : 'login'); setError(''); setMessage(''); }}>
            {mode === 'login' ? 'Need an account? Create one' : 'Already registered? Sign in'}
          </button>
          <p className="api-note">Connected to <code>{API_URL}</code></p>
        </div>
      </section>
    </main>
  );
}

function App() {
  const [session, setSession] = useState(() => JSON.parse(localStorage.getItem('vanguard-session') || 'null'));
  if (!session) return <Login onAuthenticated={(value) => { localStorage.setItem('vanguard-session', JSON.stringify(value)); setSession(value); }} />;
  return <Console session={session} onLogout={() => { localStorage.removeItem('vanguard-session'); setSession(null); }} />;
}

function Console({ session, onLogout }) {
  const [section, setSection] = useState('overview');
  const [policies, setPolicies] = useState([]);
  const [claims, setClaims] = useState([]);
  const [settlements, setSettlements] = useState([]);
  const [loading, setLoading] = useState(true);
  const [toast, setToast] = useState('');
  const authHeaders = { Authorization: `Bearer ${session.token}` };
  const canManage = session.role === 'ADMIN' || session.role === 'ADJUSTER';

  async function refresh() {
    setLoading(true);
    try {
      const [policyData, claimData, settlementData] = await Promise.all([
        api('/policies', { headers: authHeaders }),
        api('/claims', { headers: authHeaders }),
        api('/settlements', { headers: authHeaders }),
      ]);
      setPolicies(Array.isArray(policyData) ? policyData : []);
      setClaims(Array.isArray(claimData) ? claimData : []);
      setSettlements(Array.isArray(settlementData) ? settlementData : []);
    } catch (error) {
      setToast(error.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { refresh(); }, []);

  async function runAction(path, label) {
    try {
      await api(path, { method: 'POST', headers: authHeaders });
      setToast(label);
      await refresh();
    } catch (error) { setToast(error.message); }
  }

  const stats = useMemo(() => ({
    activePolicies: policies.filter((policy) => policy.policyStatus === 'ACTIVE').length,
    openClaims: claims.filter((claim) => ['SUBMITTED', 'VALIDATED'].includes(claim.status)).length,
    pendingSettlements: settlements.filter((settlement) => settlement.paymentStatus === 'PENDING').length,
    paidValue: settlements.filter((settlement) => settlement.paymentStatus === 'PAID').reduce((sum, item) => sum + Number(item.approvedAmount || 0), 0),
  }), [policies, claims, settlements]);

  const navItems = [['overview', 'Overview', '⌂'], ['policies', 'Policies', '▣'], ['claims', 'Claims', '◈'], ['settlements', 'Settlements', '◇']];
  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand brand-dark sidebar-brand"><span className="brand-mark">V</span><span>Vanguard <b>Mutual</b></span></div>
        <nav>{navItems.map(([key, label, icon]) => <button key={key} className={section === key ? 'nav-item active' : 'nav-item'} onClick={() => setSection(key)}><span>{icon}</span>{label}</button>)}</nav>
        <div className="sidebar-bottom"><div className="service-state"><span className="live-dot" /> API gateway online<small>{API_URL.replace('http://', '')}</small></div><button className="nav-item" onClick={onLogout}><span>↪</span>Sign out</button></div>
      </aside>
      <main className="main-content">
        <header className="topbar"><div><p className="eyebrow">VANGUARD MUTUAL / CONSOLE</p><h1>{navItems.find(([key]) => key === section)?.[1]}</h1></div><div className="profile"><div className="avatar">{session.username[0].toUpperCase()}</div><div><strong>{session.username}</strong><small>{session.role}</small></div></div></header>
        {toast && <div className="toast" onClick={() => setToast('')}>{toast}<span>×</span></div>}
        {loading && <div className="loading-line" />}
        {section === 'overview' && <Overview stats={stats} claims={claims} policies={policies} onNavigate={setSection} />}
        {section === 'policies' && <Policies policies={policies} canManage={['ADMIN', 'ADJUSTER', 'POLICYHOLDER'].includes(session.role)} authHeaders={authHeaders} onRefresh={refresh} onNotify={setToast} />}
        {section === 'claims' && <Claims claims={claims} canManage={canManage} onAction={runAction} onNotify={setToast} />}
        {section === 'settlements' && <Settlements settlements={settlements} canManage={canManage} onAction={runAction} />}
      </main>
    </div>
  );
}

function Overview({ stats, claims, policies, onNavigate }) {
  const recentClaims = claims.slice().sort((a, b) => (b.claimId || 0) - (a.claimId || 0)).slice(0, 5);
  return <div className="content">
    <div className="welcome-row"><div><h2>Good morning, operator.</h2><p>Here’s what needs your attention today.</p></div><button className="button button-secondary" onClick={() => onNavigate('claims')}>Review claims <span>→</span></button></div>
    <div className="stat-grid">
      <Stat label="Active policies" value={stats.activePolicies} detail="Across your book" icon="▣" />
      <Stat label="Open claims" value={stats.openClaims} detail="Awaiting a decision" icon="◈" accent />
      <Stat label="Pending payouts" value={stats.pendingSettlements} detail="Ready to process" icon="◇" />
      <Stat label="Paid this cycle" value={formatMoney(stats.paidValue)} detail="Total settlements" icon="$" />
    </div>
    <div className="dashboard-grid">
      <section className="panel panel-large"><div className="panel-heading"><div><p className="eyebrow">LATEST ACTIVITY</p><h3>Recent claims</h3></div><button className="link-button" onClick={() => onNavigate('claims')}>View all →</button></div>{recentClaims.length ? <ClaimTable claims={recentClaims} compact /> : <EmptyState title="No claims yet" text="Submitted claims will appear here." />}</section>
      <section className="panel"><div className="panel-heading"><div><p className="eyebrow">PORTFOLIO</p><h3>Policy health</h3></div></div><div className="health-list"><Health label="Active" value={policies.filter((p) => p.policyStatus === 'ACTIVE').length} total={policies.length} color="green" /><Health label="Expired" value={policies.filter((p) => p.policyStatus === 'EXPIRED').length} total={policies.length} color="amber" /><Health label="Cancelled" value={policies.filter((p) => p.policyStatus === 'CANCELLED').length} total={policies.length} color="red" /></div></section>
    </div>
  </div>;
}

function Stat({ label, value, detail, icon, accent }) { return <div className={`stat-card ${accent ? 'stat-accent' : ''}`}><div className="stat-icon">{icon}</div><p>{label}</p><strong>{value}</strong><small>{detail}</small></div>; }
function Health({ label, value, total, color }) { const width = total ? `${(value / total) * 100}%` : '0%'; return <div className="health-row"><div><span>{label}</span><b>{value}</b></div><div className="progress"><i className={`bar-${color}`} style={{ width }} /></div></div>; }
function EmptyState({ title, text }) { return <div className="empty"><div className="empty-icon">○</div><strong>{title}</strong><p>{text}</p></div>; }

function Policies({ policies, canManage, authHeaders, onRefresh, onNotify }) {
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState({ userId: '', coverageAmount: '', policyStatus: 'ACTIVE' });
  async function createPolicy(event) { event.preventDefault(); try { await api('/policies', { method: 'POST', headers: authHeaders, body: JSON.stringify({ ...form, userId: Number(form.userId), coverageAmount: Number(form.coverageAmount) }) }); setShowForm(false); setForm({ userId: '', coverageAmount: '', policyStatus: 'ACTIVE' }); onNotify('Policy created successfully'); onRefresh(); } catch (error) { onNotify(error.message); } }
  return <div className="content"><div className="section-toolbar"><div><p className="eyebrow">POLICY PORTFOLIO</p><h2>Coverage at a glance</h2><p>Track active protection and policy health.</p></div>{canManage && <button className="button button-primary" onClick={() => setShowForm(!showForm)}>+ New policy</button>}</div>
    {showForm && <form className="inline-form panel" onSubmit={createPolicy}><label>Customer ID<input required type="number" value={form.userId} onChange={(e) => setForm({ ...form, userId: e.target.value })} /></label><label>Coverage amount<input required type="number" min="1" value={form.coverageAmount} onChange={(e) => setForm({ ...form, coverageAmount: e.target.value })} /></label><label>Status<select value={form.policyStatus} onChange={(e) => setForm({ ...form, policyStatus: e.target.value })}><option>ACTIVE</option><option>EXPIRED</option><option>CANCELLED</option></select></label><button className="button button-primary">Create</button></form>}
    <section className="panel table-panel"><TableHeader columns={['Policy', 'Customer', 'Coverage', 'Status']} />{policies.length ? policies.map((policy) => <div className="table-row" key={policy.policyId}><strong className="id-cell">POL-{String(policy.policyId).padStart(4, '0')}</strong><span>Customer #{policy.userId}</span><b>{formatMoney(policy.coverageAmount)}</b><StatusBadge value={policy.policyStatus} /></div>) : <EmptyState title="No policies found" text="Create a policy to start building your portfolio." />}</section>
  </div>;
}

function Claims({ claims, canManage, onAction }) {
  return <div className="content"><div className="section-toolbar"><div><p className="eyebrow">CLAIMS QUEUE</p><h2>Decisions that matter</h2><p>Validate coverage, approve outcomes, and keep customers moving.</p></div><div className="filter-chip">{claims.length} total claims</div></div><section className="panel table-panel"><TableHeader columns={['Claim', 'Policy', 'Amount', 'Status', 'Action']} />{claims.length ? <ClaimTable claims={claims} canManage={canManage} onAction={onAction} /> : <EmptyState title="Your queue is clear" text="New claims will appear here." />}</section></div>;
}
function ClaimTable({ claims, compact, canManage, onAction }) { return <div className={compact ? 'compact-table' : ''}>{!compact && null}{claims.map((claim) => <div className="table-row" key={claim.claimId}><strong className="id-cell">CLM-{String(claim.claimId).padStart(4, '0')}</strong><span>Policy #{claim.policyId}</span><b>{formatMoney(claim.claimAmount)}</b><StatusBadge value={claim.status} />{!compact && <div className="row-actions">{canManage && claim.status === 'VALIDATED' && <button className="small-button approve" onClick={() => onAction(`/claims/${claim.claimId}/approve`, 'Claim approved and settlement created')}>Approve</button>}{canManage && !['APPROVED', 'REJECTED'].includes(claim.status) && <button className="small-button reject" onClick={() => onAction(`/claims/${claim.claimId}/reject`, 'Claim rejected')}>Reject</button>}</div>}</div>)}</div>; }

function Settlements({ settlements, canManage, onAction }) { return <div className="content"><div className="section-toolbar"><div><p className="eyebrow">SETTLEMENTS</p><h2>Make good on every promise</h2><p>Monitor settlement creation and payout status.</p></div><div className="filter-chip">{settlements.filter((item) => item.paymentStatus === 'PAID').length} paid</div></div><section className="panel table-panel"><TableHeader columns={['Settlement', 'Claim', 'Approved amount', 'Payment status', 'Action']} />{settlements.length ? settlements.map((settlement) => <div className="table-row" key={settlement.settlementId}><strong className="id-cell">SET-{String(settlement.settlementId).padStart(4, '0')}</strong><span>Claim #{settlement.claimId}</span><b>{formatMoney(settlement.approvedAmount)}</b><StatusBadge value={settlement.paymentStatus} />{canManage && settlement.paymentStatus === 'PENDING' ? <button className="small-button approve" onClick={() => onAction(`/settlements/${settlement.settlementId}/pay`, 'Settlement marked as paid')}>Process payout</button> : <span />}</div>) : <EmptyState title="No settlements yet" text="Approved claims will create settlement records." />}</section></div>; }
function TableHeader({ columns }) { return <div className="table-header">{columns.map((column) => <span key={column}>{column}</span>)}</div>; }

createRoot(document.getElementById('root')).render(<App />);
