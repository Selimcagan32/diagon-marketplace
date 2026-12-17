import { useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api/client'
import { useResource } from '../api/useResource'
import { useAuth } from '../auth/useAuth'
import { formatDateTime, formatPhone, maskPhoneInput } from '../utils/format'
import { ErrorState } from './ErrorState'
import { PanelSkeleton } from './Skeletons'

const FIELDS = [
  { name: 'storeName', label: 'Mağaza adı', maxLength: 100, autoComplete: 'organization' },
  { name: 'phone', label: 'Telefon', type: 'tel', maxLength: 16, autoComplete: 'tel', placeholder: '0555 000 00 00' },
  { name: 'description', label: 'Mağaza açıklaması (isteğe bağlı)', maxLength: 500, optional: true, multiline: true },
]

// Hesabım'daki satıcılık bölümü: başvuru yoksa form, varsa durumu.
// Reddedilen kullanıcı aynı formla yeniden başvurur. Onaydan sonra satıcı rolü yeni token'la gelir.
export function SellerApplication() {
  const { hasRole } = useAuth()
  const { status, data, error, errorStatus, retry } = useResource('/seller-applications/me')
  const [saved, setSaved] = useState(null)

  if (status === 'loading') return <PanelSkeleton panels={1} lines={4} />
  // 404: kullanıcı henüz başvurmamış.
  const notApplied = status === 'error' && errorStatus === 404
  if (status === 'error' && !notApplied) return <ErrorState message={error} onRetry={retry} />

  const application = saved ?? (notApplied ? null : data)

  return (
    <div className="checkout-panel seller-application">
      {application?.status === 'APPROVED' ? (
        <Approved application={application} isSeller={hasRole('seller')} />
      ) : application?.status === 'PENDING' ? (
        <Pending application={application} />
      ) : (
        <>
          {application?.status === 'REJECTED' ? (
            <div className="seller-application-rejected" role="status">
              <p>
                <strong>Başvurunuz reddedildi.</strong> Gerekçe: {application.rejectionReason || '-'}
              </p>
              <p>Bilgileri düzeltip yeniden başvurabilirsiniz.</p>
            </div>
          ) : (
            <p className="seller-application-intro">
              Diagon'da kendi mağazanızı açıp ürün satabilirsiniz. Başvurunuz incelendikten sonra satıcı paneli
              açılır.
            </p>
          )}
          <ApplicationForm initial={application} onSaved={setSaved} />
        </>
      )}
    </div>
  )
}

function Approved({ application, isSeller }) {
  const { refreshUser } = useAuth()
  const [refreshing, setRefreshing] = useState(false)

  return (
    <>
      <p>
        <strong>{application.storeName}</strong> mağazanız açık.
      </p>
      {isSeller ? (
        <Link to="/satici" className="button button-secondary">
          Satıcı paneline git
        </Link>
      ) : (
        // Rol, onaydan önce alınmış token'da yok; token yenilenince menüde "Satıcı paneli" görünür.
        <button
          type="button"
          className="button button-secondary"
          disabled={refreshing}
          onClick={() => {
            setRefreshing(true)
            refreshUser().finally(() => setRefreshing(false))
          }}
        >
          {refreshing ? 'Açılıyor…' : 'Satıcı panelini aç'}
        </button>
      )}
    </>
  )
}

function Pending({ application }) {
  return (
    <>
      <p>Başvurunuz inceleniyor. Onaylanınca satıcı paneli açılır.</p>
      <dl className="details application-details">
        <dt>Mağaza adı</dt>
        <dd>{application.storeName}</dd>
        <dt>Telefon</dt>
        <dd>{formatPhone(application.phone)}</dd>
        <dt>Açıklama</dt>
        <dd>{application.description || '-'}</dd>
        <dt>Başvuru tarihi</dt>
        <dd>{formatDateTime(application.createdAt)}</dd>
      </dl>
    </>
  )
}

function ApplicationForm({ initial, onSaved }) {
  const [values, setValues] = useState({
    storeName: initial?.storeName ?? '',
    phone: maskPhoneInput(initial?.phone ?? ''),
    description: initial?.description ?? '',
  })
  const [fieldErrors, setFieldErrors] = useState({})
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const change = (e) => {
    const { name, value } = e.target
    setValues((v) => ({ ...v, [name]: name === 'phone' ? maskPhoneInput(value) : value }))
  }

  const submit = (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setFieldErrors({})
    const body = {
      storeName: values.storeName.trim(),
      // Boşluklar backend'in telefon kalıbına takılmasın diye atılır.
      phone: values.phone.replace(/\s/g, ''),
      description: values.description.trim() || null,
    }
    api
      .post('/seller-applications', body)
      .then(onSaved)
      .catch((err) => {
        // Mağaza adı alınmışsa hata alanın altında gösterilir.
        const errors = err.code === 'STORE_NAME_TAKEN' ? { storeName: err.message } : err.fieldErrors
        setFieldErrors(errors)
        setError(Object.keys(errors).length > 0 ? 'İşaretli alanları düzeltin.' : err.message)
        setBusy(false)
      })
  }

  return (
    <form className="seller-application-form" onSubmit={submit} noValidate>
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      <div className="form-grid">
        {FIELDS.map((field) => {
          const fieldError = fieldErrors[field.name]
          const id = `seller-${field.name}`
          const props = {
            id,
            name: field.name,
            value: values[field.name],
            onChange: change,
            required: !field.optional,
            maxLength: field.maxLength,
            'aria-invalid': fieldError ? true : undefined,
            'aria-describedby': fieldError ? `${id}-error` : undefined,
          }
          return (
            <div key={field.name} className={field.multiline ? 'form-field form-field-wide' : 'form-field'}>
              <label htmlFor={id}>{field.label}</label>
              {field.multiline ? (
                <textarea {...props} rows={3} />
              ) : (
                <input
                  {...props}
                  type={field.type}
                  autoComplete={field.autoComplete}
                  placeholder={field.placeholder}
                />
              )}
              {fieldError && (
                <span id={`${id}-error`} className="field-error">
                  {fieldError}
                </span>
              )}
            </div>
          )
        })}
      </div>
      <div className="form-actions">
        <button type="submit" className="button button-secondary" disabled={busy}>
          {busy ? 'Gönderiliyor…' : initial ? 'Yeniden başvur' : 'Başvuruyu gönder'}
        </button>
      </div>
    </form>
  )
}
