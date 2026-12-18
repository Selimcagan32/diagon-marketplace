import { Link, useNavigate, useSearchParams } from 'react-router'
import { useResource } from '../api/useResource'
import { ApplicationStatus } from '../components/AdminApplication'
import { ErrorState } from '../components/ErrorState'
import { Pagination } from '../components/Pagination'
import { TableSkeleton } from '../components/Skeletons'
import { formatDateTime, formatPhone } from '../utils/format'
import { pageFromParams } from '../utils/page'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const PAGE_SIZE = 20

// Adresteki Türkçe durum değeri ve API'nin beklediği karşılığı.
const STATUSES = [
  { value: 'bekliyor', api: 'PENDING', label: 'Bekleyen', empty: 'Bekleyen başvuru yok' },
  { value: 'onaylandi', api: 'APPROVED', label: 'Onaylanan', empty: 'Onaylanan başvuru yok' },
  { value: 'reddedildi', api: 'REJECTED', label: 'Reddedilen', empty: 'Reddedilen başvuru yok' },
]

// Satıcı başvuruları tablosu; ?durum= (varsayılan bekliyor), ?q= arama, ?sayfa= sayfa.
export function AdminSellersPage() {
  useDocumentTitle('Satıcı başvuruları · Yönetim')
  const navigate = useNavigate()
  const [params, setParams] = useSearchParams()
  const status = STATUSES.find((s) => s.value === params.get('durum')) ?? STATUSES[0]
  const query = params.get('q') ?? ''
  const page = pageFromParams(params)
  const { status: loadStatus, data, error, retry } = useResource(
    `/admin/seller-applications?status=${status.api}&page=${page}&size=${PAGE_SIZE}${
      query ? `&q=${encodeURIComponent(query)}` : ''
    }`,
  )

  // Süzgeç değişince ilk sayfaya dönülür; varsayılan ve boş değerler adrese yazılmaz.
  const update = (changes) => {
    const next = { durum: status.value, q: query, ...changes }
    if (next.durum === STATUSES[0].value) next.durum = ''
    setParams(Object.fromEntries(Object.entries(next).filter(([, value]) => value)))
  }

  const search = (e) => {
    e.preventDefault()
    update({ q: new FormData(e.currentTarget).get('q').trim(), sayfa: '' })
  }

  return (
    <section aria-labelledby="admin-sellers-title">
      <header className="listing-head">
        <div>
          <h1 id="admin-sellers-title" className="page-title">
            Satıcı başvuruları
          </h1>
          <p className="listing-count" aria-live="polite">
            {loadStatus === 'ready'
              ? `${data.totalElements} ${status.label.toLocaleLowerCase('tr-TR')} başvuru`
              : ' '}
          </p>
        </div>
        <label className="sort-control">
          <span>Durum</span>
          <select value={status.value} onChange={(e) => update({ durum: e.target.value, sayfa: '' })}>
            {STATUSES.map((s) => (
              <option key={s.value} value={s.value}>
                {s.label}
              </option>
            ))}
          </select>
        </label>
      </header>

      <form className="admin-search" role="search" onSubmit={search} key={query}>
        <label htmlFor="admin-application-search" className="visually-hidden">
          Mağaza, başvuran ya da e-posta
        </label>
        <input
          id="admin-application-search"
          name="q"
          type="search"
          defaultValue={query}
          placeholder="Mağaza, başvuran ya da e-posta ara"
        />
        <button type="submit" className="button button-secondary">
          Ara
        </button>
      </form>

      {loadStatus === 'loading' && <TableSkeleton rows={8} columns={4} />}
      {loadStatus === 'error' && <ErrorState message={error} onRetry={retry} />}
      {loadStatus === 'ready' && data.content.length === 0 && (
        <div className="state-box">
          <h2>{query ? 'Sonuç bulunamadı' : status.empty}</h2>
          <p>
            {query
              ? `"${query}" ile eşleşen başvuru yok.`
              : 'Kullanıcılar satıcı olmak için başvurduğunda burada görünür.'}
          </p>
        </div>
      )}
      {loadStatus === 'ready' && data.content.length > 0 && (
        <>
          <div className="admin-table-wrap">
            <table className="admin-table">
              <thead>
                <tr>
                  <th scope="col">Mağaza</th>
                  <th scope="col">Başvuran</th>
                  <th scope="col">Telefon</th>
                  <th scope="col">Başvuru</th>
                  <th scope="col">Durum</th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((application) => {
                  const to = `/admin/basvurular/${application.id}`
                  return (
                    // Satırın tamamı tıklanır; klavyede mağaza adındaki bağlantı kullanılır.
                    <tr key={application.id} className="is-clickable" onClick={() => navigate(to)}>
                      <td>
                        <Link to={to} className="admin-table-link" onClick={(e) => e.stopPropagation()}>
                          {application.storeName}
                        </Link>
                      </td>
                      <td>
                        {application.applicantName ?? '-'}
                        {application.applicantEmail && (
                          <span className="admin-table-sub">{application.applicantEmail}</span>
                        )}
                      </td>
                      <td>{formatPhone(application.phone)}</td>
                      <td>{formatDateTime(application.createdAt)}</td>
                      <td>
                        <ApplicationStatus status={application.status} />
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
          <Pagination
            page={page}
            totalPages={data.totalPages}
            onChange={(next) => {
              update({ sayfa: next === 0 ? '' : String(next + 1) })
              window.scrollTo({ top: 0 })
            }}
          />
        </>
      )}
    </section>
  )
}
