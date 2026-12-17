import { Link, useSearchParams } from 'react-router'
import { useResource } from '../api/useResource'
import { ApplicationStatus } from '../components/AdminApplication'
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
            <ApplicationCard key={application.id} application={application} />
          ))}
        </ul>
      )}
    </section>
  )
}

// Listedeki özet kart: mağaza adı, başvuran ve tarih. Kartın tamamı ayrıntı sayfasına götürür.
function ApplicationCard({ application }) {
  return (
    <li className="checkout-panel application application-summary">
      <div className="checkout-panel-head">
        <h2>
          <Link to={`/admin/basvurular/${application.id}`} className="application-link">
            {application.storeName}
          </Link>
        </h2>
        <ApplicationStatus status={application.status} />
      </div>
      <p className="application-applicant">
        {application.applicantName ?? 'Adı bilinmiyor'}
        {application.applicantEmail && <span> · {application.applicantEmail}</span>}
      </p>
      <p className="application-date">Başvuru: {formatDateTime(application.createdAt)}</p>
    </li>
  )
}
