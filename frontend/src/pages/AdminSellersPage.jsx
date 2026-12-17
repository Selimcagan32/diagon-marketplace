import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { api } from '../api/client'
import { useResource } from '../api/useResource'
import { ErrorState } from '../components/ErrorState'
import { formatDateTime } from '../utils/format'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const STATUSES = [
  { value: 'PENDING', label: 'Bekleyen' },
  { value: 'APPROVED', label: 'Onaylanan' },
  { value: 'REJECTED', label: 'Reddedilen' },
]

// Satıcı başvuruları; ?durum= ile süzülür, varsayılan bekleyenler.
export function AdminSellersPage() {
  useDocumentTitle('Satıcı başvuruları · Admin')
  const [params, setParams] = useSearchParams()
  const status = STATUSES.some((s) => s.value === params.get('durum')) ? params.get('durum') : 'PENDING'
  const applications = useResource(`/admin/seller-applications?status=${status}`)
  const label = STATUSES.find((s) => s.value === status).label.toLocaleLowerCase('tr-TR')

  return (
    <section aria-labelledby="admin-sellers-title">
      <header className="listing-head">
        <div>
          <h1 id="admin-sellers-title" className="page-title">
            Satıcı başvuruları
          </h1>
          <p className="listing-count" aria-live="polite">
            {applications.status === 'ready' ? `${applications.data.length} ${label} başvuru` : ' '}
          </p>
        </div>
        <label className="sort-control">
          <span>Durum</span>
          <select
            value={status}
            onChange={(e) => setParams(e.target.value === 'PENDING' ? {} : { durum: e.target.value })}
          >
            {STATUSES.map((s) => (
              <option key={s.value} value={s.value}>
                {s.label}
              </option>
            ))}
          </select>
        </label>
      </header>

      {applications.status === 'loading' && <p className="notice">Yükleniyor…</p>}
      {applications.status === 'error' && (
        <ErrorState message={applications.error} onRetry={applications.retry} />
      )}
      {applications.status === 'ready' && applications.data.length === 0 && (
        <div className="state-box">
          <h2>{status === 'PENDING' ? 'Bekleyen başvuru yok' : 'Bu durumda başvuru yok'}</h2>
          <p>Kullanıcılar satıcı olmak için başvurduğunda burada görünür.</p>
        </div>
      )}
      {applications.status === 'ready' && applications.data.length > 0 && (
        <ul className="seller-orders">
          {applications.data.map((application) => (
            <ApplicationCard key={application.id} application={application} onChanged={applications.retry} />
          ))}
        </ul>
      )}
    </section>
  )
}

function ApplicationCard({ application, onChanged }) {
  const [rejecting, setRejecting] = useState(false)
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

  const approve = () => run(() => api.post(`/admin/seller-applications/${application.id}/approve`))
  const reject = (e) => {
    e.preventDefault()
    run(() => api.post(`/admin/seller-applications/${application.id}/reject`, { reason }))
  }

  return (
    <li className="checkout-panel application" aria-busy={busy}>
      <div className="checkout-panel-head">
        <h2>{application.storeName}</h2>
        <span className={`status-badge application-${application.status.toLowerCase()}`}>
          {STATUSES.find((s) => s.value === application.status)?.label}
        </span>
      </div>
      <dl className="details application-details">
        <dt>Başvuru</dt>
        <dd>{formatDateTime(application.createdAt)}</dd>
        <dt>Telefon</dt>
        <dd>{application.phone}</dd>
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
            <button type="button" className="button button-secondary" disabled={busy} onClick={approve}>
              {busy ? 'Onaylanıyor…' : 'Onayla'}
            </button>
            <button type="button" className="button-link" disabled={busy} onClick={() => setRejecting(true)}>
              Reddet
            </button>
          </div>
        ))}
    </li>
  )
}
