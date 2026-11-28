import React, { useCallback, useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import {
  claimsApi,
  DISPLAY_API_URL,
  gatewayApi,
  policiesApi,
  setUnauthorizedHandler,
  settlementsApi,
} from './api/client';
import AuthView from './components/AuthView';
import ClaimsView from './components/ClaimsView';
import {
  ClaimIcon,
  CloseIcon,
  LogoutIcon,
  OverviewIcon,
  RefreshIcon,
  ServerIcon,
  SettlementIcon,
  ShieldIcon,
} from './components/Icons';
import OverviewView from './components/OverviewView';
import PoliciesView from './components/PoliciesView';
import SettlementsView from './components/SettlementsView';
import { Modal } from './components/Shared';
import './styles.css';

const SESSION_KEY = 'vanguard-session';

const NAV_ITEMS = [
  { key: 'overview', label: 'Overview', icon: OverviewIcon },
  { key: 'policies', label: 'Policies', icon: ShieldIcon },
  { key: 'claims', label: 'Claims', icon: ClaimIcon },
  { key: 'settlements', label: 'Settlements', icon: SettlementIcon },
];

function App() {
  const [session, setSession] = useState(() => {
    try {
      return JSON.parse(localStorage.getItem(SESSION_KEY) || 'null');
    } catch {
      return null;
    }
  });

  const handleLogin = useCallback((value) => {
    localStorage.setItem(SESSION_KEY, JSON.stringify(value));
    setSession(value);
  }, []);

  const handleLogout = useCallback(() => {
    localStorage.removeItem(SESSION_KEY);
    setSession(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(handleLogout);
    return () => setUnauthorizedHandler(null);
  }, [handleLogout]);

  if (!session) {
    return <AuthView onAuthenticated={handleLogin} />;
  }

  return <Console session={session} onLogout={handleLogout} />;
}

function Console({ session, onLogout }) {
  const [section, setSection] = useState('overview');
  const [policies, setPolicies] = useState([]);
  const [claims, setClaims] = useState([]);
  const [settlements, setSettlements] = useState([]);
  const [gatewayStats, setGatewayStats] = useState(null);
  const [gatewayOnline, setGatewayOnline] = useState(true);
  const [statsModalOpen, setStatsModalOpen] = useState(false);
  const [loading, setLoading] = useState(true);
  const [toast, setToast] = useState(null);
  const [quickNewPolicy, setQuickNewPolicy] = useState(false);
  const [quickSubmitClaim, setQuickSubmitClaim] = useState(false);

  const canManage = session.role === 'ADMIN' || session.role === 'ADJUSTER';

  const notify = useCallback((message, type = 'info') => {
    setToast({ id: Date.now(), message, type });
  }, []);

  useEffect(() => {
    if (!toast) return;
    const timer = setTimeout(() => setToast(null), 5000);
    return () => clearTimeout(timer);
  }, [toast]);

  const refreshAll = useCallback(async () => {
    setLoading(true);
    try {
      const [policyData, claimData, settlementData, lbStats] = await Promise.all([
        policiesApi.list(session.token),
        claimsApi.list(session.token),
        settlementsApi.list(session.token),
        gatewayApi.stats().catch(() => null),
      ]);
      setPolicies(Array.isArray(policyData) ? policyData : []);
      setClaims(Array.isArray(claimData) ? claimData : []);
      setSettlements(Array.isArray(settlementData) ? settlementData : []);
      setGatewayStats(lbStats);
      setGatewayOnline(true);
    } catch (err) {
      setGatewayOnline(false);
      notify(err.message, 'error');
    } finally {
      setLoading(false);
    }
  }, [session.token, notify]);

  useEffect(() => {
    refreshAll();
  }, [refreshAll]);

  const currentNav = NAV_ITEMS.find((item) => item.key === section) || NAV_ITEMS[0];

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand brand-dark sidebar-brand">
          <span className="brand-mark">V</span>
          <span>
            Vanguard <b>Mutual</b>
          </span>
        </div>

        <nav aria-label="Primary navigation">
          {NAV_ITEMS.map(({ key, label, icon: Icon }) => {
            const count =
              key === 'policies'
                ? policies.length
                : key === 'claims'
                  ? claims.filter((c) => c.status === 'VALIDATED').length
                  : key === 'settlements'
                    ? settlements.filter((s) => s.paymentStatus === 'PENDING').length
                    : null;
            return (
              <button
                type="button"
                key={key}
                className={section === key ? 'nav-item active' : 'nav-item'}
                onClick={() => setSection(key)}
              >
                <Icon />
                <span className="nav-label">{label}</span>
                {count !== null && count > 0 && <span className="nav-badge">{count}</span>}
              </button>
            );
          })}
        </nav>

        <div className="sidebar-bottom">
          <button
            type="button"
            className="service-state"
            onClick={() => setStatsModalOpen(true)}
            title="View API Gateway & Load Balancer stats"
          >
            <div className="service-state-row">
              <span className={`live-dot ${gatewayOnline ? 'online' : 'offline'}`} />
              <span>{gatewayOnline ? 'Gateway online' : 'Gateway unreachable'}</span>
            </div>
            <small>{DISPLAY_API_URL.replace(/^https?:\/\//, '')}</small>
          </button>

          <button type="button" className="nav-item signout-btn" onClick={onLogout}>
            <LogoutIcon />
            <span className="nav-label">Sign out</span>
          </button>
        </div>
      </aside>

      <main className="main-content">
        {loading && <div className="loading-line" />}

        <header className="topbar">
          <div>
            <p className="eyebrow">VANGUARD MUTUAL / {currentNav.label.toUpperCase()}</p>
            <h1>{currentNav.label}</h1>
          </div>

          <div className="topbar-right">
            <button
              type="button"
              className="icon-pill-btn"
              onClick={refreshAll}
              disabled={loading}
              title="Refresh all data"
            >
              <RefreshIcon className={loading ? 'spin' : ''} />
              <span>Sync</span>
            </button>

            <div className="profile">
              <div className="avatar">{session.username?.[0]?.toUpperCase() || 'U'}</div>
              <div>
                <strong>{session.username}</strong>
                <small>{session.role}</small>
              </div>
            </div>
          </div>
        </header>

        {section === 'overview' && (
          <OverviewView
            session={session}
            policies={policies}
            claims={claims}
            settlements={settlements}
            onNavigate={setSection}
            onOpenNewPolicy={() => {
              setSection('policies');
              setQuickNewPolicy(true);
            }}
            onOpenSubmitClaim={() => {
              setSection('claims');
              setQuickSubmitClaim(true);
            }}
          />
        )}

        {section === 'policies' && (
          <PoliciesView
            policies={policies}
            claims={claims}
            token={session.token}
            onRefresh={refreshAll}
            onNotify={notify}
            externalModalOpen={quickNewPolicy}
            onCloseExternalModal={() => setQuickNewPolicy(false)}
          />
        )}

        {section === 'claims' && (
          <ClaimsView
            claims={claims}
            policies={policies}
            settlements={settlements}
            canManage={canManage}
            token={session.token}
            onRefresh={refreshAll}
            onNotify={notify}
            externalSubmitOpen={quickSubmitClaim}
            onCloseExternalSubmit={() => setQuickSubmitClaim(false)}
          />
        )}

        {section === 'settlements' && (
          <SettlementsView
            settlements={settlements}
            claims={claims}
            canManage={canManage}
            token={session.token}
            onRefresh={refreshAll}
            onNotify={notify}
          />
        )}
      </main>

      {toast && (
        <div
          className={`toast toast-${toast.type}`}
          role="status"
          onClick={() => setToast(null)}
        >
          <span>{toast.message}</span>
          <CloseIcon />
        </div>
      )}

      <Modal
        open={statsModalOpen}
        onClose={() => setStatsModalOpen(false)}
        title="API Gateway & Load Balancer"
        subtitle={`Connected to ${DISPLAY_API_URL}`}
      >
        <div className="gateway-info">
          <div className="gateway-status-row">
            <ServerIcon />
            <div>
              <strong>Status: {gatewayOnline ? 'Connected' : 'Unreachable'}</strong>
              <p>Routes /auth, /policies, /claims, /settlements via Eureka discovery.</p>
            </div>
          </div>
          <pre className="json-box">
            {gatewayStats ? JSON.stringify(gatewayStats, null, 2) : 'No load balancer stats available yet.'}
          </pre>
        </div>
      </Modal>
    </div>
  );
}

createRoot(document.getElementById('root')).render(<App />);
