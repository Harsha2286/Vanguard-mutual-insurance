import React, { useMemo } from 'react';
import {
  ArrowRightIcon,
  ClaimIcon,
  DollarIcon,
  PlusIcon,
  SettlementIcon,
  ShieldIcon,
} from './Icons';
import { EmptyState, formatMoney, StatusBadge } from './Shared';

function getGreeting() {
  const hour = new Date().getHours();
  if (hour < 12) return 'Good morning';
  if (hour < 17) return 'Good afternoon';
  return 'Good evening';
}

export default function OverviewView({
  session,
  canManage,
  policies,
  claims,
  settlements,
  onNavigate,
  onInspectClaim,
  onOpenSubmitClaim,
  onOpenNewPolicy,
}) {
  const stats = useMemo(() => {
    const activePolicies = policies.filter((p) => p.policyStatus === 'ACTIVE');
    const totalCoverage = activePolicies.reduce((s, p) => s + Number(p.coverageAmount || 0), 0);
    const validatedClaims = claims.filter((c) => c.status === 'VALIDATED').length;
    const approvedClaims = claims.filter((c) => c.status === 'APPROVED').length;
    const rejectedClaims = claims.filter((c) => c.status === 'REJECTED').length;
    const pendingSettlements = settlements.filter((s) => s.paymentStatus === 'PENDING');
    const paidSettlements = settlements.filter((s) => s.paymentStatus === 'PAID');
    const pendingValue = pendingSettlements.reduce((s, i) => s + Number(i.approvedAmount || 0), 0);
    const paidValue = paidSettlements.reduce((s, i) => s + Number(i.approvedAmount || 0), 0);

    return {
      activePoliciesCount: activePolicies.length,
      totalCoverage,
      validatedClaims,
      approvedClaims,
      rejectedClaims,
      pendingCount: pendingSettlements.length,
      pendingValue,
      paidValue,
      paidCount: paidSettlements.length,
    };
  }, [policies, claims, settlements]);

  const recentClaims = useMemo(
    () => claims.slice().sort((a, b) => (b.claimId || 0) - (a.claimId || 0)).slice(0, 6),
    [claims]
  );

  const totalClaims = claims.length || 1;
  const totalPolicies = policies.length || 1;

  return (
    <div className="content">
      <div className="welcome-row">
        <div>
          <p className="eyebrow">OPERATIONAL SUMMARY</p>
          <h2>
            {getGreeting()}, {session.username}.
          </h2>
          <p>
            Signed in as <strong>{session.role}</strong> — monitor live coverage, claims validation,
            and settlement disbursements.
          </p>
        </div>
        <div className="action-cluster">
          {canManage && (
            <button type="button" className="button button-secondary" onClick={onOpenNewPolicy}>
              <PlusIcon />
              <span>New policy</span>
            </button>
          )}
          <button type="button" className="button button-primary" onClick={onOpenSubmitClaim}>
            <PlusIcon />
            <span>Submit claim</span>
          </button>
        </div>
      </div>

      <div className="stat-grid">
        <div className="stat-card">
          <div className="stat-icon">
            <ShieldIcon />
          </div>
          <p>Active policies</p>
          <strong>{stats.activePoliciesCount}</strong>
          <small>{formatMoney(stats.totalCoverage)} active coverage</small>
        </div>

        <div className="stat-card stat-accent">
          <div className="stat-icon">
            <ClaimIcon />
          </div>
          <p>Awaiting adjudication</p>
          <strong>{stats.validatedClaims}</strong>
          <small>
            {claims.length} total claims ({stats.approvedClaims} approved)
          </small>
        </div>

        <div className="stat-card">
          <div className="stat-icon">
            <SettlementIcon />
          </div>
          <p>Pending payouts</p>
          <strong>{stats.pendingCount}</strong>
          <small>{formatMoney(stats.pendingValue)} queued</small>
        </div>

        <div className="stat-card">
          <div className="stat-icon">
            <DollarIcon />
          </div>
          <p>Total settled</p>
          <strong>{formatMoney(stats.paidValue)}</strong>
          <small>{stats.paidCount} completed payouts</small>
        </div>
      </div>

      <div className="dashboard-grid">
        <section className="panel panel-large">
          <div className="panel-heading">
            <div>
              <p className="eyebrow">LATEST ACTIVITY</p>
              <h3>Recent claims</h3>
            </div>
            <button type="button" className="link-button" onClick={() => onNavigate('claims')}>
              View all claims <ArrowRightIcon />
            </button>
          </div>
          {recentClaims.length > 0 ? (
            <div className="compact-table">
              <div className="table-header table-4">
                <span>Claim</span>
                <span>Policy</span>
                <span>Amount</span>
                <span>Status</span>
              </div>
              {recentClaims.map((claim) => (
                <div
                  className="table-row table-4 clickable-row"
                  key={claim.claimId}
                  onClick={() => (onInspectClaim ? onInspectClaim(claim.claimId) : onNavigate('claims'))}
                >
                  <strong className="id-cell">CLM-{String(claim.claimId).padStart(4, '0')}</strong>
                  <span>POL-{String(claim.policyId).padStart(4, '0')}</span>
                  <b>{formatMoney(claim.claimAmount)}</b>
                  <StatusBadge value={claim.status} />
                </div>
              ))}
            </div>
          ) : (
            <EmptyState
              icon={<ClaimIcon />}
              title="No claims filed yet"
              text="Submit a claim against an active policy to see real-time validation."
              action={
                <button type="button" className="button button-primary" onClick={onOpenSubmitClaim}>
                  Submit first claim
                </button>
              }
            />
          )}
        </section>

        <div className="side-panels">
          <section className="panel">
            <div className="panel-heading">
              <div>
                <p className="eyebrow">PORTFOLIO</p>
                <h3>Policy health</h3>
              </div>
              <button type="button" className="link-button" onClick={() => onNavigate('policies')}>
                Manage →
              </button>
            </div>
            <div className="health-list">
              <HealthBar
                label="Active"
                value={policies.filter((p) => p.policyStatus === 'ACTIVE').length}
                total={totalPolicies}
                color="green"
              />
              <HealthBar
                label="Expired"
                value={policies.filter((p) => p.policyStatus === 'EXPIRED').length}
                total={totalPolicies}
                color="amber"
              />
              <HealthBar
                label="Cancelled"
                value={policies.filter((p) => p.policyStatus === 'CANCELLED').length}
                total={totalPolicies}
                color="red"
              />
            </div>
          </section>

          <section className="panel">
            <div className="panel-heading">
              <div>
                <p className="eyebrow">PIPELINE</p>
                <h3>Claims breakdown</h3>
              </div>
              <button type="button" className="link-button" onClick={() => onNavigate('settlements')}>
                Payouts →
              </button>
            </div>
            <div className="health-list">
              <HealthBar label="Validated" value={stats.validatedClaims} total={totalClaims} color="amber" />
              <HealthBar label="Approved" value={stats.approvedClaims} total={totalClaims} color="green" />
              <HealthBar label="Rejected" value={stats.rejectedClaims} total={totalClaims} color="red" />
            </div>
          </section>
        </div>
      </div>
    </div>
  );
}

function HealthBar({ label, value, total, color }) {
  const width = `${Math.round((value / total) * 100)}%`;
  return (
    <div className="health-row">
      <div>
        <span>{label}</span>
        <b>{value}</b>
      </div>
      <div className="progress">
        <i className={`bar-${color}`} style={{ width }} />
      </div>
    </div>
  );
}
