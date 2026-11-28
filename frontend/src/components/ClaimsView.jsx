import React, { useMemo, useState } from 'react';
import { claimsApi } from '../api/client';
import { AlertIcon, CheckIcon, ClaimIcon, EyeIcon, PlusIcon, SearchIcon } from './Icons';
import { EmptyState, formatMoney, Modal, StatusBadge } from './Shared';

const CLAIM_FILTERS = ['ALL', 'VALIDATED', 'APPROVED', 'REJECTED', 'SUBMITTED'];

export default function ClaimsView({
  claims,
  policies,
  settlements,
  canManage,
  token,
  onRefresh,
  onNotify,
  externalSubmitOpen,
  onCloseExternalSubmit,
}) {
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [submitOpen, setSubmitOpen] = useState(false);
  const [inspectClaim, setInspectClaim] = useState(null);
  const [busyId, setBusyId] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [claimForm, setClaimForm] = useState({
    policyId: policies[0]?.policyId ? String(policies[0].policyId) : '1',
    claimAmount: '5000',
  });

  const isSubmitVisible = submitOpen || externalSubmitOpen;

  const policyMap = useMemo(() => {
    const map = {};
    for (const p of policies) map[p.policyId] = p;
    return map;
  }, [policies]);

  const settlementByClaim = useMemo(() => {
    const map = {};
    for (const s of settlements) map[s.claimId] = s;
    return map;
  }, [settlements]);

  const selectedPolicy = policyMap[Number(claimForm.policyId)];
  const claimAmtNum = Number(claimForm.claimAmount || 0);
  const coveragePreview = useMemo(() => {
    if (!selectedPolicy) return null;
    if (selectedPolicy.policyStatus !== 'ACTIVE') {
      return {
        ok: false,
        text: `Policy is ${selectedPolicy.policyStatus}. Claim Service will mark this REJECTED.`,
      };
    }
    if (claimAmtNum > Number(selectedPolicy.coverageAmount)) {
      return {
        ok: false,
        text: `Exceeds coverage limit of ${formatMoney(selectedPolicy.coverageAmount)}. Claim Service will mark this REJECTED.`,
      };
    }
    if (claimAmtNum > 0) {
      return {
        ok: true,
        text: `Within ${formatMoney(selectedPolicy.coverageAmount)} ACTIVE coverage. Will auto-validate to VALIDATED.`,
      };
    }
    return null;
  }, [selectedPolicy, claimAmtNum]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return claims
      .filter((c) => (statusFilter === 'ALL' ? true : c.status === statusFilter))
      .filter((c) => {
        if (!q) return true;
        const code = `clm-${String(c.claimId).padStart(4, '0')}`;
        const polCode = `pol-${String(c.policyId).padStart(4, '0')}`;
        return (
          code.includes(q) ||
          polCode.includes(q) ||
          String(c.claimId).includes(q) ||
          String(c.policyId).includes(q) ||
          String(c.status).toLowerCase().includes(q)
        );
      })
      .sort((a, b) => (b.claimId || 0) - (a.claimId || 0));
  }, [claims, search, statusFilter]);

  function openSubmit() {
    setClaimForm({
      policyId: policies.find((p) => p.policyStatus === 'ACTIVE')?.policyId
        ? String(policies.find((p) => p.policyStatus === 'ACTIVE').policyId)
        : policies[0]?.policyId
          ? String(policies[0].policyId)
          : '1',
      claimAmount: '5000',
    });
    setSubmitOpen(true);
  }

  function closeSubmit() {
    setSubmitOpen(false);
    if (externalSubmitOpen && onCloseExternalSubmit) {
      onCloseExternalSubmit();
    }
  }

  async function handleSubmitClaim(event) {
    event.preventDefault();
    setSubmitting(true);
    try {
      const result = await claimsApi.submit(
        {
          policyId: Number(claimForm.policyId),
          claimAmount: Number(claimForm.claimAmount),
        },
        token
      );
      onNotify(result.message || 'Claim submitted and validated', 'success');
      closeSubmit();
      await onRefresh();
    } catch (err) {
      // ClaimService saves REJECTED claims even when returning HTTP 400
      onNotify(err.message, 'error');
      if (err.payload?.claim) {
        closeSubmit();
        await onRefresh();
      }
    } finally {
      setSubmitting(false);
    }
  }

  async function handleApprove(claimId) {
    setBusyId(claimId);
    try {
      const result = await claimsApi.approve(claimId, token);
      const settlementId = result?.settlement?.settlementId;
      onNotify(
        settlementId
          ? `Claim approved — Settlement SET-${String(settlementId).padStart(4, '0')} created`
          : result.message || 'Claim approved and settlement created',
        'success'
      );
      await onRefresh();
    } catch (err) {
      onNotify(err.message, 'error');
    } finally {
      setBusyId(null);
    }
  }

  async function handleReject(claimId) {
    setBusyId(claimId);
    try {
      await claimsApi.reject(claimId, token);
      onNotify(`Claim CLM-${String(claimId).padStart(4, '0')} rejected`, 'success');
      await onRefresh();
    } catch (err) {
      onNotify(err.message, 'error');
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div className="content">
      <div className="section-toolbar">
        <div>
          <p className="eyebrow">CLAIMS QUEUE</p>
          <h2>Decisions that matter</h2>
          <p>
            Submit claims for automated Policy Service verification, then approve or reject validated
            claims.
          </p>
        </div>
        <button type="button" className="button button-primary" onClick={openSubmit}>
          <PlusIcon />
          <span>Submit claim</span>
        </button>
      </div>

      <div className="controls-bar">
        <div className="search-box">
          <SearchIcon />
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search by claim ID or policy ID…"
          />
        </div>
        <div className="pill-tabs">
          {CLAIM_FILTERS.map((status) => (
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
          <span>Claim</span>
          <span>Policy</span>
          <span>Claim Amount</span>
          <span>Status</span>
          <span className="align-right">Actions</span>
        </div>

        {filtered.length > 0 ? (
          filtered.map((claim) => {
            const pol = policyMap[claim.policyId];
            const isBusy = busyId === claim.claimId;
            return (
              <div className="table-row table-5" key={claim.claimId}>
                <div>
                  <strong className="id-cell">CLM-{String(claim.claimId).padStart(4, '0')}</strong>
                  {settlementByClaim[claim.claimId] && (
                    <small className="sub-meta">
                      SET-{String(settlementByClaim[claim.claimId].settlementId).padStart(4, '0')}
                    </small>
                  )}
                </div>
                <div>
                  <span>POL-{String(claim.policyId).padStart(4, '0')}</span>
                  {pol && <small className="sub-meta">Limit {formatMoney(pol.coverageAmount)}</small>}
                </div>
                <b>{formatMoney(claim.claimAmount)}</b>
                <StatusBadge value={claim.status} />
                <div className="row-actions">
                  <button
                    type="button"
                    className="small-button"
                    onClick={() => setInspectClaim(claim)}
                    title="Inspect claim details"
                  >
                    <EyeIcon />
                  </button>
                  {canManage && claim.status === 'VALIDATED' && (
                    <button
                      type="button"
                      className="small-button approve"
                      disabled={isBusy}
                      onClick={() => handleApprove(claim.claimId)}
                    >
                      {isBusy ? 'Working…' : 'Approve'}
                    </button>
                  )}
                  {canManage && !['APPROVED', 'REJECTED'].includes(claim.status) && (
                    <button
                      type="button"
                      className="small-button reject"
                      disabled={isBusy}
                      onClick={() => handleReject(claim.claimId)}
                    >
                      Reject
                    </button>
                  )}
                </div>
              </div>
            );
          })
        ) : (
          <EmptyState
            icon={<ClaimIcon />}
            title={claims.length ? 'No matching claims' : 'Your queue is clear'}
            text={
              claims.length
                ? 'Try adjusting your search or status filter.'
                : 'Submit a new claim to run automated coverage verification.'
            }
            action={
              !claims.length && (
                <button type="button" className="button button-primary" onClick={openSubmit}>
                  Submit first claim
                </button>
              )
            }
          />
        )}
      </section>

      <Modal
        open={isSubmitVisible}
        onClose={closeSubmit}
        title="Submit a new claim"
        subtitle="Claim Service will automatically verify coverage with Policy Service."
      >
        <form onSubmit={handleSubmitClaim} className="stack-form">
          {policies.length > 0 ? (
            <label className="field">
              <span>Select Policy</span>
              <select
                value={claimForm.policyId}
                onChange={(e) => setClaimForm({ ...claimForm, policyId: e.target.value })}
              >
                {policies.map((p) => (
                  <option key={p.policyId} value={p.policyId}>
                    POL-{String(p.policyId).padStart(4, '0')} — Customer #{p.userId} (
                    {formatMoney(p.coverageAmount)} · {p.policyStatus})
                  </option>
                ))}
              </select>
            </label>
          ) : (
            <label className="field">
              <span>Policy ID</span>
              <input
                required
                type="number"
                min="1"
                value={claimForm.policyId}
                onChange={(e) => setClaimForm({ ...claimForm, policyId: e.target.value })}
              />
            </label>
          )}

          <label className="field">
            <span>Claim Amount (USD)</span>
            <input
              required
              type="number"
              min="1"
              step="0.01"
              value={claimForm.claimAmount}
              onChange={(e) => setClaimForm({ ...claimForm, claimAmount: e.target.value })}
              placeholder="e.g. 5000"
            />
          </label>

          {coveragePreview && (
            <div className={`preview-banner ${coveragePreview.ok ? 'preview-ok' : 'preview-warn'}`}>
              {coveragePreview.ok ? <CheckIcon /> : <AlertIcon />}
              <span>{coveragePreview.text}</span>
            </div>
          )}

          <div className="modal-actions">
            <button type="button" className="button button-secondary" onClick={closeSubmit}>
              Cancel
            </button>
            <button type="submit" className="button button-primary" disabled={submitting}>
              {submitting ? 'Validating…' : 'Submit claim'}
            </button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(inspectClaim)}
        onClose={() => setInspectClaim(null)}
        title={inspectClaim ? `Claim CLM-${String(inspectClaim.claimId).padStart(4, '0')}` : ''}
        subtitle="Cross-service claim audit details"
      >
        {inspectClaim && (
          <div className="detail-grid">
            <div className="detail-item">
              <span>Status</span>
              <StatusBadge value={inspectClaim.status} />
            </div>
            <div className="detail-item">
              <span>Claim Amount</span>
              <strong>{formatMoney(inspectClaim.claimAmount)}</strong>
            </div>
            <div className="detail-item">
              <span>Policy Reference</span>
              <strong>POL-{String(inspectClaim.policyId).padStart(4, '0')}</strong>
            </div>
            <div className="detail-item">
              <span>Policy Coverage</span>
              <strong>
                {policyMap[inspectClaim.policyId]
                  ? `${formatMoney(policyMap[inspectClaim.policyId].coverageAmount)} (${policyMap[inspectClaim.policyId].policyStatus})`
                  : 'Not loaded'}
              </strong>
            </div>
            {settlementByClaim[inspectClaim.claimId] && (
              <div className="detail-item detail-span">
                <span>Linked Settlement</span>
                <div className="inline-detail">
                  <strong>
                    SET-{String(settlementByClaim[inspectClaim.claimId].settlementId).padStart(4, '0')}
                  </strong>
                  <span>{formatMoney(settlementByClaim[inspectClaim.claimId].approvedAmount)}</span>
                  <StatusBadge value={settlementByClaim[inspectClaim.claimId].paymentStatus} />
                </div>
              </div>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}
