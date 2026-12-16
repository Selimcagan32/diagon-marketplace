import { useState } from 'react'
import { api } from '../api/client'

// Backend'deki kullanıcı başına adres sınırı (AddressService.MAX_ADDRESSES_PER_USER).
export const MAX_ADDRESSES = 10

const EMPTY = {
  title: '',
  recipientName: '',
  phone: '',
  city: '',
  district: '',
  addressLine: '',
  postalCode: '',
}

const FIELDS = [
  { name: 'title', label: 'Adres başlığı', placeholder: 'Ev, İş…', maxLength: 50, autoComplete: 'off' },
  { name: 'recipientName', label: 'Alıcı adı soyadı', maxLength: 100, autoComplete: 'name' },
  { name: 'phone', label: 'Telefon', maxLength: 16, autoComplete: 'tel', inputMode: 'tel', placeholder: '05xxxxxxxxx' },
  { name: 'city', label: 'İl', maxLength: 50, autoComplete: 'address-level1' },
  { name: 'district', label: 'İlçe', maxLength: 50, autoComplete: 'address-level2' },
  { name: 'addressLine', label: 'Açık adres', maxLength: 255, autoComplete: 'street-address', wide: true },
  { name: 'postalCode', label: 'Posta kodu (isteğe bağlı)', maxLength: 10, autoComplete: 'postal-code', optional: true },
]

// Adres formu: address verilirse onu düzenler, verilmezse yeni adres ekler.
// Kaydedilen adres onSaved ile geri verilir.
export function AddressForm({ address, onSaved, onCancel }) {
  const [values, setValues] = useState(() =>
    address ? Object.fromEntries(Object.keys(EMPTY).map((key) => [key, address[key] ?? ''])) : EMPTY,
  )
  const [fieldErrors, setFieldErrors] = useState({})
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const change = (e) => setValues((v) => ({ ...v, [e.target.name]: e.target.value }))

  const submit = (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setFieldErrors({})
    // Boşluklar backend'in telefon kalıbına takılmasın diye atılır.
    const body = { ...values, phone: values.phone.replace(/\s/g, ''), postalCode: values.postalCode || null }
    const request = address ? api.put(`/addresses/${address.id}`, body) : api.post('/addresses', body)
    request
      .then(onSaved)
      .catch((err) => {
        setFieldErrors(err.fieldErrors)
        setError(Object.keys(err.fieldErrors).length > 0 ? 'İşaretli alanları düzeltin.' : err.message)
        setBusy(false)
      })
  }

  return (
    <form className="address-form" onSubmit={submit} noValidate>
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      <div className="form-grid">
        {FIELDS.map((field) => {
          const fieldError = fieldErrors[field.name]
          const id = `address-${address?.id ?? 'new'}-${field.name}`
          return (
            <div key={field.name} className={field.wide ? 'form-field form-field-wide' : 'form-field'}>
              <label htmlFor={id}>{field.label}</label>
              <input
                id={id}
                name={field.name}
                value={values[field.name]}
                onChange={change}
                required={!field.optional}
                maxLength={field.maxLength}
                autoComplete={field.autoComplete}
                inputMode={field.inputMode}
                placeholder={field.placeholder}
                aria-invalid={fieldError ? true : undefined}
                aria-describedby={fieldError ? `${id}-error` : undefined}
              />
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
          {busy ? 'Kaydediliyor…' : address ? 'Değişiklikleri kaydet' : 'Adresi kaydet'}
        </button>
        {onCancel && (
          <button type="button" className="button-link" onClick={onCancel} disabled={busy}>
            Vazgeç
          </button>
        )}
      </div>
    </form>
  )
}
