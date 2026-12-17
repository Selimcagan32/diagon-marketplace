import { useParams } from 'react-router'
import { useResource } from '../api/useResource'
import { Breadcrumbs } from '../components/Breadcrumbs'
import { ErrorState } from '../components/ErrorState'
import { ApplicationActions, ApplicationDetails, ApplicationStatus } from '../components/AdminApplication'
import { PanelSkeleton } from '../components/Skeletons'
import { useDocumentTitle } from '../utils/useDocumentTitle'

// Tek satıcı başvurusunun ayrıntısı; bekleyen başvuru buradan onaylanır ya da reddedilir.
export function AdminSellerApplicationPage() {
  const { id } = useParams()
  const { status, data, error, errorStatus, retry } = useResource(`/admin/seller-applications/${id}`)
  useDocumentTitle(data ? `${data.storeName} · Başvuru` : 'Başvuru · Yönetim')

  return (
    <section aria-labelledby="application-title">
      <Breadcrumbs
        items={[
          { label: 'Satıcı başvuruları', to: '/admin/basvurular' },
          { label: data?.storeName ?? 'Başvuru', to: `/admin/basvurular/${id}` },
        ]}
      />
      {status === 'loading' && <PanelSkeleton />}
      {status === 'error' &&
        (errorStatus === 404 || errorStatus === 400 ? (
          <div className="state-box">
            <h1 id="application-title">Başvuru bulunamadı</h1>
          </div>
        ) : (
          <ErrorState message={error} onRetry={retry} />
        ))}
      {status === 'ready' && (
        <div className="checkout-panel application">
          <div className="checkout-panel-head">
            <h1 id="application-title" className="page-title">
              {data.storeName}
            </h1>
            <ApplicationStatus status={data.status} />
          </div>
          <ApplicationDetails application={data} />
          <ApplicationActions application={data} onChanged={retry} />
        </div>
      )}
    </section>
  )
}
