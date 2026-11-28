import React, { useMemo, useState } from 'react';
import { settlementsApi } from '../api/client';
import { AlertIcon, CheckIcon, PlusIcon, SearchIcon, SettlementIcon } from './Icons';
import { EmptyState, formatMoney, Modal, StatusBadge } from './Shared';

const SETTLEMENT_FILTERS = ['ALL', 'PENDING', 'PAID', 'FAILED'];

export default function SettlementsView({
  settlements,
  claims,
  canManage,
  token,
  onRefresh,
  onNotify,
}) {
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [busyId, setBusyId] = useState(null);
  const [createOpen, setCreateOpen] = useState(false);
  const [useCustomClaimId, setUseCustomClaimId] = useState(false);
  const [form, setForm] = useState({ claimId: '', approvedAmount: '', paymentStatus: 'PENDING' });
  const [submitting, setSubmitting] = useState(false);

  const settledClaimIds = useMemo(
    () => new Set(settlements.map((s) => Number(s.claimId))),
    [settlements]
  );

  const eligibleClaims = useMemo(() => {
    const statusOrder = { APPROVED: 0, VALIDATED: 1, SUBMITTED: 2 };
    return claims
      .filter((c) => c.status !== 'REJECTED' && !settledClaimIds.has(Number(c.claimId)))
      .slice()
      .sort((a, b) => {
        const rankDiff = (statusOrder[a.status] ?? 9) - (statusOrder[b.status] ?? 9);
        if (rankDiff !== 0) return rankDiff;
        return (b.claimId || 0) - (a.claimId || 0);
      });
  }, [claims, settledClaimIds]);

  const claimAlreadySettled = form.claimId !== '' && settledClaimIds.has(Number(form.claimId));

  const summary = useMemo(() => {
    const paid = settlements.filter((s) => s.paymentStatus === 'PAID');
    const pending = settlements.filter((s) => s.paymentStatus === 'PENDING');
    return {
      paidCount: paid.length,
      paidTotal: paid.reduce((sum, s) => sum + Number(s.approvedAmount || 0), 0),
      pendingCount: pending.length,
      pendingTotal: pending.reduce((sum, s) => sum + Number(s.approvedAmount || 0), 0),
    };
  }, [settlements]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return settlements
      .filter((s) => (statusFilter === 'ALL' ? true : s.paymentStatus === statusFilter))
      .filter((s) => {
        if (!q) return true;
        const code = `set-${String(s.settlementId).padStart(4, '0')}`;
        const claimCode = `clm-${String(s.claimId).padStart(4, '0')}`;
        return (
          code.includes(q) ||
          claimCode.includes(q) ||
          String(s.settlementId).includes(q) ||
          String(s.claimId).includes(q)
        );
      })
      .sort((a, b) => (b.settlementId || 0) - (a.settlementId || 0));
  }, [settlements, search, statusFilter]);

  async function handlePay(settlementId) {
    setBusyId(settlementId);
    try {
      const result = await settlementsApi.pay(settlementId, token);
      onNotify(result.message || 'Settlement payout executed', 'success');
      await onRefresh();
    } catch (err) {
      onNotify(err.message, 'error');
    } finally {
      setBusyId(null);
    }
  }

  async function handleCreate(event) {
    event.preventDefault();
    setSubmitting(true);
    try {
      const created = await settlementsApi.create(
        {
          claimId: Number(form.claimId),
          approvedAmount: Number(form.approvedAmount),
          paymentStatus: form.paymentStatus,
        },
        token
      );
      onNotify(`Settlement SET-${String(created.settlementId).padStart(4, '0')} created`, 'success');
      setCreateOpen(false);
      setForm({ claimId: '', approvedAmount: '', paymentStatus: 'PENDING' });
      await onRefresh();
    } catch (err) {
      onNotify(err.message, 'error');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="content">
      <div className="section-toolbar">
        <div>
          <p className="eyebrow">SETTLEMENTS &amp; PAYOUTS</p>
          <h2>Make good on every promise</h2>
          <p>Disburse approved claim settlements and track payment completion.</p>
        </div>
        {canManage && (
          <button
            type="button"
            className="button button-secondary"
            onClick={() => {
              const firstEligible = eligibleClaims[0];
              setUseCustomClaimId(!firstEligible);
              setForm({
                claimId: firstEligible ? String(firstEligible.claimId) : '',
                approvedAmount: firstEligible ? String(firstEligible.claimAmount) : '5000',
                paymentStatus: 'PENDING',
              });
              setCreateOpen(true);
            }}
          >
            <PlusIcon />
            <span>Manual settlement</span>
          </button>
        )}
      </div>

      <div className="mini-summary-row">
        <div className="mini-summary-card">
          <span>Pending Queue</span>
          <strong>
            {summary.pendingCount} payouts · {formatMoney(summary.pendingTotal)}
          </strong>
        </div>
        <div className="mini-summary-card">
          <span>Completed Disbursements</span>
          <strong>
            {summary.paidCount} paid · {formatMoney(summary.paidTotal)}
          </strong>
        </div>
      </div>

      <div className="controls-bar">
        <div className="search-box">
          <SearchIcon />
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search by settlement ID or claim ID…"
          />
        </div>
        <div className="pill-tabs">
          {SETTLEMENT_FILTERS.map((status) => (
            <button
              type="button"
              key={status}
              className={statusFilter === status ? 'pill-tab active' : 'pill-tab'}
              onClick={() => setStatusFilter(status)}
            >
              {status}
            </button>
          ))}
        </div>
      </div>

      <section className="panel table-panel">
        <div className="table-header table-5">
          <span>Settlement</span>
          <span>Claim Reference</span>
          <span>Approved Amount</span>
          <span>Payment Status</span>
          <span className="align-right">Action</span>
        </div>

        {filtered.length > 0 ? (
          filtered.map((settlement) => {
            const isBusy = busyId === settlement.settlementId;
            return (
              <div className="table-row table-5" key={settlement.settlementId}>
                <strong className="id-cell">
                  SET-{String(settlement.settlementId).padStart(4, '0')}
                </strong>
                <span>CLM-{String(settlement.claimId).padStart(4, '0')}</span>
                <b>{formatMoney(settlement.approvedAmount)}</b>
                <StatusBadge value={settlement.paymentStatus} />
                <div className="row-actions">
                  {canManage && settlement.paymentStatus === 'PENDING' ? (
                    <button
                      type="button"
                      className="small-button approve"
                      disabled={isBusy}
                      onClick={() => handlePay(settlement.settlementId)}
                    >
                      <CheckIcon />
                      <span>{isBusy ? 'Processing…' : 'Execute payout'}</span>
                    </button>
                  ) : (
                    <span className="muted-dash">
                      {settlement.paymentStatus === 'PAID' ? 'Disbursed' : '—'}
                    </span>
                  )}
                </div>
              </div>
            );
          })
        ) : (
          <EmptyState
            icon={<SettlementIcon />}
            title={settlements.length ? 'No matching settlements' : 'No settlements yet'}
            text={
              settlements.length
                ? 'Try clearing your search or status filter.'
                : 'Approving a validated claim automatically creates a pending settlement.'
            }
          />
        )}
      </section>

      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Create manual settlement"
        subtitle="Normally created automatically when an adjuster approves a claim."
      >
        <form onSubmit={handleCreate} className="stack-form">
          {eligibleClaims.length > 0 && !useCustomClaimId ? (
            <label className="field">
              <span>Select Unsettled Claim</span>
              <select
                value={form.claimId}
                onChange={(e) => {
                  const chosen = eligibleClaims.find((c) => String(c.claimId) === e.target.value);
                  setForm({
                    ...form,
                    claimId: e.target.value,
                    approvedAmount: chosen ? String(chosen.claimAmount) : form.approvedAmount,
                  });
                }}
              >
                {eligibleClaims.map((c) => (
                  <option key={c.claimId} value={c.claimId}>
                    CLM-{String(c.claimId).padStart(4, '0')} — {formatMoney(c.claimAmount)} ({c.status})
                  </option>
                ))}
              </select>
            </label>
          ) : (
            <label className="field">
              <span>Claim ID</span>
              <input
                required
                type="number"
                min="1"
                value={form.claimId}
                onChange={(e) => setForm({ ...form, claimId: e.target.value })}
                placeholder="e.g. 1"
              />
            </label>
          )}
          {eligibleClaims.length > 0 && (
            <button
              type="button"
              className="link-button"
              onClick={() => setUseCustomClaimId((prev) => !prev)}
            >
              {useCustomClaimId ? 'Pick from unsettled claims' : 'Enter a custom Claim ID instead'}
            </button>
          )}
          {claimAlreadySettled && (
            <div className="preview-banner preview-warn">
              <AlertIcon />
              <span>
                Claim CLM-{String(form.claimId).padStart(4, '0')} already has a settlement. Duplicate
                settlements will be rejected by Settlement Service.
              </span>
            </div>
          )}
          <label className="field">
            <span>Approved Amount (USD)</span>
            <input
              required
              type="number"
              min="1"
              step="0.01"
              value={form.approvedAmount}
              onChange={(e) => setForm({ ...form, approvedAmount: e.target.value })}
            />
          </label>
          <label className="field">
            <span>Initial Payment Status</span>
            <select
              value={form.paymentStatus}
              onChange={(e) => setForm({ ...form, paymentStatus: e.target.value })}
            >
              <option value="PENDING">PENDING</option>
              <option value="PAID">PAID</option>
            </select>
          </label>
          <div className="modal-actions">
            <button
              type="button"
              className="button button-secondary"
              onClick={() => setCreateOpen(false)}
            >
              Cancel
            </button>
            <button
              type="submit"
              className="button button-primary"
              disabled={submitting || claimAlreadySettled}
            >
              {submitting ? 'Creating…' : 'Create settlement'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
