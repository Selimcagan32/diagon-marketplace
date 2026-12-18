import { useState } from 'react'
import { api } from '../api/client'
import { ConfirmDialog } from './ConfirmDialog'
import { formatDateTime, formatPhone } from '../utils/format'

const STATUS_LABELS = { PENDING: 'Bekliyor', APPROVED: 'Onaylandı', REJECTED: 'Reddedildi' }

// Başvurunun durum rozeti.
export function ApplicationStatus({ status }) {
  return <span className={`status-badge application-${status.toLowerCase()}`}>{STATUS_LABELS[status] ?? status}</span>
}

// Başvurunun bütün bilgileri; ayrıntı sayfasında gösterilir.
export function ApplicationDetails({ application }) {
  return (
    <dl className="details application-details">
      <dt>Başvuran</dt>
      <dd>{application.applicantName ?? '-'}</dd>
      <dt>E-posta</dt>
      <dd>
        {application.applicantEmail ? (
          <a href={`mailto:${application.applicantEmail}`}>{application.applicantEmail}</a>
        ) : (
          '-'
        )}
      </dd>
      <dt>Telefon</dt>
      <dd>{formatPhone(application.phone)}</dd>
      <dt>Başvuru</dt>
      <dd>{formatDateTime(application.createdAt)}</dd>
      <dt>Açıklama</dt>
      <dd>{application.description || '-'}</dd>
      {application.reviewedAt && (
        <>
          <dt>İnceleme</dt>
          <dd>{formatDateTime(application.reviewedAt)}</dd>
        </>
      )}
      {application.rejectionReason && (
        <>
          <dt>Red gerekçesi</dt>
          <dd>{application.rejectionReason}</dd>
        </>
      )}
    </dl>
  )
}

// Bekleyen başvuruyu onaylama ya da gerekçeyle reddetme; iş bitince onChanged çağrılır.
export function ApplicationActions({ application, onChanged }) {
  const [rejecting, setRejecting] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const run = (request) => {
    setBusy(true)
    setError(null)
    request()
      .then(onChanged)
      .catch((err) => {
        setError(err.fieldErrors.reason ?? err.message)
        setBusy(false)
      })
  }

  const approve = () => {
    setConfirming(false)
    run(() => api.post(`/admin/seller-applications/${application.id}/approve`))
  }
  const reject = (e) => {
    e.preventDefault()
    run(() => api.post(`/admin/seller-applications/${application.id}/reject`, { reason }))
  }

  return (
    <div className="application-actions" aria-busy={busy}>
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      {application.status === 'PENDING' &&
        (rejecting ? (
          <form className="reject-form" onSubmit={reject} noValidate>
            <div className="form-field">
              <label htmlFor={`reason-${application.id}`}>Red gerekçesi (başvurana gösterilir)</label>
              <textarea
                id={`reason-${application.id}`}
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                maxLength={255}
                rows={2}
              />
            </div>
            <div className="form-actions">
              <button type="submit" className="button button-secondary" disabled={busy || !reason.trim()}>
                {busy ? 'Kaydediliyor…' : 'Başvuruyu reddet'}
              </button>
              <button type="button" className="button-link" disabled={busy} onClick={() => setRejecting(false)}>
                Vazgeç
              </button>
            </div>
          </form>
        ) : (
          <div className="form-actions">
            <button type="button" className="button button-secondary" disabled={busy} onClick={() => setConfirming(true)}>
              {busy ? 'Onaylanıyor…' : 'Onayla'}
            </button>
            <button type="button" className="button-link" disabled={busy} onClick={() => setRejecting(true)}>
              Reddet
            </button>
          </div>
        ))}
      <ConfirmDialog
        open={confirming}
        title="Başvuru onaylansın mı?"
        confirmLabel="Onayla"
        onConfirm={approve}
        onCancel={() => setConfirming(false)}
      >
        <p>
          <strong>{application.storeName}</strong> mağazası açılır ve başvuran satıcı panelini kullanmaya başlar.
        </p>
      </ConfirmDialog>
    </div>
  )
}
