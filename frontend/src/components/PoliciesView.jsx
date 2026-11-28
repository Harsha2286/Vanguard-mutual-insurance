import React, { useEffect, useMemo, useState } from 'react';
import { policiesApi } from '../api/client';
import { EditIcon, PlusIcon, SearchIcon, ShieldIcon, TrashIcon } from './Icons';
import { EmptyState, formatMoney, Modal, StatusBadge } from './Shared';

const STATUS_FILTERS = ['ALL', 'ACTIVE', 'EXPIRED', 'CANCELLED'];

export default function PoliciesView({
  policies,
  claims,
  canManage,
  userId,
  token,
  onRefresh,
  onNotify,
  externalModalOpen,
  onCloseExternalModal,
}) {
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [modalMode, setModalMode] = useState(null); // 'create' | 'edit' | null
  const [editingPolicy, setEditingPolicy] = useState(null);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [form, setForm] = useState({
    userId: String(userId || 1),
    coverageAmount: '25000',
    policyStatus: 'ACTIVE',
  });
  const [busy, setBusy] = useState(false);

  const isCreateOpen = canManage && (modalMode === 'create' || externalModalOpen);

  useEffect(() => {
    if (externalModalOpen && canManage) {
      setForm({
        userId: String(userId || 1),
        coverageAmount: '25000',
        policyStatus: 'ACTIVE',
      });
      setEditingPolicy(null);
      setModalMode('create');
    }
  }, [externalModalOpen, canManage, userId]);

  const claimsPerPolicy = useMemo(() => {
    const map = {};
    for (const c of claims) {
      map[c.policyId] = (map[c.policyId] || 0) + 1;
    }
    return map;
  }, [claims]);

  const usedCoverageByPolicy = useMemo(() => {
    const map = {};
    for (const c of claims) {
      if (c.status === 'VALIDATED' || c.status === 'APPROVED') {
        map[c.policyId] = (map[c.policyId] || 0) + Number(c.claimAmount || 0);
      }
    }
    return map;
  }, [claims]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return policies
      .filter((p) => (statusFilter === 'ALL' ? true : p.policyStatus === statusFilter))
      .filter((p) => {
        if (!q) return true;
        const code = `pol-${String(p.policyId).padStart(4, '0')}`;
        return (
          code.includes(q) ||
          String(p.policyId).includes(q) ||
          String(p.userId).includes(q) ||
          String(p.policyStatus).toLowerCase().includes(q)
        );
      })
      .sort((a, b) => (b.policyId || 0) - (a.policyId || 0));
  }, [policies, search, statusFilter]);

  function openCreate() {
    if (!canManage) return;
    setForm({ userId: String(userId || 1), coverageAmount: '25000', policyStatus: 'ACTIVE' });
    setEditingPolicy(null);
    setModalMode('create');
  }

  function openEdit(policy) {
    if (!canManage) return;
    setEditingPolicy(policy);
    setForm({
      userId: String(policy.userId ?? ''),
      coverageAmount: String(policy.coverageAmount ?? ''),
      policyStatus: policy.policyStatus || 'ACTIVE',
    });
    setModalMode('edit');
  }

  function closeModal() {
    setModalMode(null);
    setEditingPolicy(null);
    if (externalModalOpen && onCloseExternalModal) {
      onCloseExternalModal();
    }
  }

  async function handleSave(event) {
    event.preventDefault();
    setBusy(true);
    try {
      const payload = {
        userId: Number(form.userId),
        coverageAmount: Number(form.coverageAmount),
        policyStatus: form.policyStatus,
      };
      if (editingPolicy) {
        await policiesApi.update(editingPolicy.policyId, payload, token);
        onNotify(`Policy POL-${String(editingPolicy.policyId).padStart(4, '0')} updated`, 'success');
      } else {
        const created = await policiesApi.create(payload, token);
        onNotify(`Policy POL-${String(created.policyId).padStart(4, '0')} created`, 'success');
      }
      closeModal();
      await onRefresh();
    } catch (err) {
      onNotify(err.message, 'error');
    } finally {
      setBusy(false);
    }
  }

  async function handleDelete() {
    if (!deleteTarget) return;
    setBusy(true);
    try {
      await policiesApi.remove(deleteTarget.policyId, token);
      onNotify(`Policy POL-${String(deleteTarget.policyId).padStart(4, '0')} deleted`, 'success');
      setDeleteTarget(null);
      await onRefresh();
    } catch (err) {
      onNotify(err.message, 'error');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="content">
      <div className="section-toolbar">
        <div>
          <p className="eyebrow">POLICY PORTFOLIO</p>
          <h2>Coverage at a glance</h2>
          <p>
            {canManage
              ? 'Issue, update, and monitor policy coverage limits across customers.'
              : 'Review active policy coverage limits and remaining balances.'}
          </p>
        </div>
        {canManage && (
          <button type="button" className="button button-primary" onClick={openCreate}>
            <PlusIcon />
            <span>New policy</span>
          </button>
        )}
      </div>

      <div className="controls-bar">
        <div className="search-box">
          <SearchIcon />
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search by policy ID or customer ID…"
          />
        </div>
        <div className="pill-tabs">
          {STATUS_FILTERS.map((status) => (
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
          <span>Policy</span>
          <span>Customer</span>
          <span>Coverage Limit</span>
          <span>Status</span>
          <span className="align-right">Actions</span>
        </div>

        {filtered.length > 0 ? (
          filtered.map((policy) => {
            const used = usedCoverageByPolicy[policy.policyId] || 0;
            const remaining = Math.max(0, Number(policy.coverageAmount || 0) - used);
            const isOwned = userId != null && Number(policy.userId) === Number(userId);
            return (
              <div className="table-row table-5" key={policy.policyId}>
                <div>
                  <strong className="id-cell">POL-{String(policy.policyId).padStart(4, '0')}</strong>
                  <small className="sub-meta">{claimsPerPolicy[policy.policyId] || 0} linked claims</small>
                </div>
                <span>
                  Customer #{policy.userId}
                  {isOwned && <span className="you-tag">You</span>}
                </span>
                <div>
                  <b>{formatMoney(policy.coverageAmount)}</b>
                  <small className="sub-meta">Remaining {formatMoney(remaining)}</small>
                </div>
                <StatusBadge value={policy.policyStatus} />
                <div className="row-actions">
                  {canManage ? (
                    <>
                      <button
                        type="button"
                        className="small-button"
                        onClick={() => openEdit(policy)}
                        title="Edit policy"
                      >
                        <EditIcon />
                        <span>Edit</span>
                      </button>
                      <button
                        type="button"
                        className="small-button reject"
                        onClick={() => setDeleteTarget(policy)}
                        title="Delete policy"
                      >
                        <TrashIcon />
                      </button>
                    </>
                  ) : (
                    <span className="muted-dash">View only</span>
                  )}
                </div>
              </div>
            );
          })
        ) : (
          <EmptyState
            icon={<ShieldIcon />}
            title={policies.length ? 'No matching policies' : 'No policies found'}
            text={
              policies.length
                ? 'Try clearing your search or status filter.'
                : canManage
                  ? 'Issue a new policy to start underwriting coverage.'
                  : 'Ask an administrator or adjuster to issue a policy.'
            }
            action={
              !policies.length &&
              canManage && (
                <button type="button" className="button button-primary" onClick={openCreate}>
                  Create first policy
                </button>
              )
            }
          />
        )}
      </section>

      <Modal
        open={canManage && (isCreateOpen || modalMode === 'edit')}
        onClose={closeModal}
        title={editingPolicy ? `Edit POL-${String(editingPolicy.policyId).padStart(4, '0')}` : 'Issue new policy'}
        subtitle="Changes sync directly with Policy Service."
      >
        <form id="policy-form" onSubmit={handleSave} className="stack-form">
          <label className="field">
            <span>Customer / User ID</span>
            <input
              required
              type="number"
              min="1"
              value={form.userId}
              onChange={(e) => setForm({ ...form, userId: e.target.value })}
              placeholder="e.g. 1"
            />
          </label>
          <label className="field">
            <span>Coverage Amount (USD)</span>
            <input
              required
              type="number"
              min="1"
              step="0.01"
              value={form.coverageAmount}
              onChange={(e) => setForm({ ...form, coverageAmount: e.target.value })}
              placeholder="e.g. 25000"
            />
          </label>
          <label className="field">
            <span>Policy Status</span>
            <select
              value={form.policyStatus}
              onChange={(e) => setForm({ ...form, policyStatus: e.target.value })}
            >
              <option value="ACTIVE">ACTIVE</option>
              <option value="EXPIRED">EXPIRED</option>
              <option value="CANCELLED">CANCELLED</option>
            </select>
          </label>
          <div className="modal-actions">
            <button type="button" className="button button-secondary" onClick={closeModal}>
              Cancel
            </button>
            <button type="submit" className="button button-primary" disabled={busy}>
              {busy ? 'Saving…' : editingPolicy ? 'Save changes' : 'Create policy'}
            </button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(deleteTarget)}
        onClose={() => setDeleteTarget(null)}
        title="Delete policy"
        subtitle={
          deleteTarget
            ? `Are you sure you want to delete POL-${String(deleteTarget.policyId).padStart(4, '0')}?`
            : ''
        }
      >
        <p className="confirm-copy">
          This removes the policy record from Policy Service. Existing claims referencing this policy
          ID will remain in Claim Service.
        </p>
        <div className="modal-actions">
          <button type="button" className="button button-secondary" onClick={() => setDeleteTarget(null)}>
            Cancel
          </button>
          <button type="button" className="button button-danger" disabled={busy} onClick={handleDelete}>
            {busy ? 'Deleting…' : 'Delete policy'}
          </button>
        </div>
      </Modal>
    </div>
  );
}
