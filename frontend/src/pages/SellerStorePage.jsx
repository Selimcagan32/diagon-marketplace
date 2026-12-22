import { useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api/client'
import { useResource } from '../api/useResource'
import { ErrorState } from '../components/ErrorState'
import { PanelSkeleton } from '../components/Skeletons'
import { StoreMark } from '../components/StoreMark'
import { DISTRICTS_BY_CITY } from '../utils/cities'
import { IMAGE_URL_HINT } from '../utils/imageUrl'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const DESCRIPTION_MAX = 500

// Satıcının mağaza ayarları: logo, şehir ve açıklama. Mağaza adı değişmez; mağaza sayfasının adresi ondan üretilir.
export function SellerStorePage() {
  useDocumentTitle('Mağaza ayarları · Satıcı paneli')
  const { status, data, error, retry } = useResource('/seller/store')

  return (
    <section aria-labelledby="store-settings-title">
      <h1 id="store-settings-title" className="page-title">
        Mağaza ayarları
      </h1>
      {status === 'loading' && <PanelSkeleton panels={1} lines={4} />}
      {status === 'error' && <ErrorState message={error} onRetry={retry} />}
      {status === 'ready' && <StoreSettingsForm store={data} />}
    </section>
  )
}

function StoreSettingsForm({ store }) {
  const [values, setValues] = useState({
    description: store.description ?? '',
    city: store.city ?? '',
    logoUrl: store.logoUrl ?? '',
  })
  const [fieldErrors, setFieldErrors] = useState({})
  const [state, setState] = useState({ status: 'idle', message: null })

  const change = (e) => {
    setValues((v) => ({ ...v, [e.target.name]: e.target.value }))
    setState({ status: 'idle', message: null })
  }

  const submit = (e) => {
    e.preventDefault()
    setState({ status: 'saving', message: null })
    setFieldErrors({})
    const body = {
      description: values.description.trim() || null,
      city: values.city || null,
      logoUrl: values.logoUrl.trim() || null,
    }
    api
      .put('/seller/store', body)
      .then(() => setState({ status: 'saved', message: 'Mağaza bilgileri kaydedildi.' }))
      .catch((err) => {
        setFieldErrors(err.fieldErrors)
        const message = Object.keys(err.fieldErrors).length > 0 ? 'İşaretli alanları düzeltin.' : err.message
        setState({ status: 'error', message })
      })
  }

  const errorProps = (name) =>
    fieldErrors[name] ? { 'aria-invalid': true, 'aria-describedby': `store-${name}-error` } : {}
  const errorText = (name) =>
    fieldErrors[name] && (
      <span id={`store-${name}-error`} className="field-error">
        {fieldErrors[name]}
      </span>
    )

  return (
    <form className="store-settings" onSubmit={submit} noValidate>
      <div className="store-settings-head">
        <StoreMark name={store.storeName} logoUrl={values.logoUrl.trim() || null} />
        <div>
          <p className="store-settings-name">{store.storeName}</p>
          <Link to={`/magaza/${store.slug}`}>Mağaza sayfasını görüntüle</Link>
        </div>
      </div>

      {state.status === 'error' && (
        <p className="form-error" role="alert">
          {state.message}
        </p>
      )}

      <div className="form-grid">
        <div className="form-field form-field-wide">
          <label htmlFor="store-logoUrl">Logo adresi (isteğe bağlı)</label>
          <input
            id="store-logoUrl"
            name="logoUrl"
            type="url"
            value={values.logoUrl}
            onChange={change}
            maxLength={300}
            placeholder="https://images.unsplash.com/…"
            {...errorProps('logoUrl')}
          />
          <span className="field-hint">
            {IMAGE_URL_HINT} Kare bir görsel en iyi sonucu verir. Boş bırakılırsa mağaza adının baş harfleri görünür.
          </span>
          {errorText('logoUrl')}
        </div>

        <div className="form-field">
          <label htmlFor="store-city">Şehir (isteğe bağlı)</label>
          <select id="store-city" name="city" value={values.city} onChange={change} {...errorProps('city')}>
            <option value="">Seçin</option>
            {Object.keys(DISTRICTS_BY_CITY).map((city) => (
              <option key={city} value={city}>
                {city}
              </option>
            ))}
          </select>
          {errorText('city')}
        </div>

        <div className="form-field form-field-wide">
          <label htmlFor="store-description">Mağaza açıklaması (isteğe bağlı)</label>
          <textarea
            id="store-description"
            name="description"
            rows={4}
            value={values.description}
            onChange={change}
            maxLength={DESCRIPTION_MAX}
            {...errorProps('description')}
          />
          <span className="field-hint">
            {values.description.length} / {DESCRIPTION_MAX}
          </span>
          {errorText('description')}
        </div>
      </div>

      <div className="form-actions">
        <button type="submit" className="button button-primary" disabled={state.status === 'saving'}>
          {state.status === 'saving' ? 'Kaydediliyor…' : 'Kaydet'}
        </button>
        {state.status === 'saved' && (
          <span className="form-saved" role="status">
            {state.message}
          </span>
        )}
      </div>
    </form>
  )
}
