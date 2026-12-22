import { useState } from 'react'
import { api } from '../api/client'
import { DISTRICTS_BY_CITY } from '../utils/cities'
import { maskPhoneInput } from '../utils/format'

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
  { name: 'phone', label: 'Telefon', type: 'tel', maxLength: 16, autoComplete: 'tel', placeholder: '0555 000 00 00' },
  { name: 'city', label: 'İl', select: true, autoComplete: 'address-level1' },
  { name: 'district', label: 'İlçe', select: true, autoComplete: 'address-level2' },
  { name: 'addressLine', label: 'Açık adres', maxLength: 255, autoComplete: 'street-address', wide: true },
  { name: 'postalCode', label: 'Posta kodu (isteğe bağlı)', maxLength: 10, autoComplete: 'postal-code', optional: true },
]

// Adres formu: address verilirse onu düzenler, verilmezse yeni adres ekler.
// Kaydedilen adres onSaved ile geri verilir.
export function AddressForm({ address, onSaved, onCancel }) {
  const [values, setValues] = useState(() =>
    address
      ? { ...Object.fromEntries(Object.keys(EMPTY).map((key) => [key, address[key] ?? ''])), phone: maskPhoneInput(address.phone ?? '') }
      : EMPTY,
  )
  const [fieldErrors, setFieldErrors] = useState({})
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const change = (e) => {
    const { name, value } = e.target
    setValues((v) => {
      if (name === 'phone') return { ...v, phone: maskPhoneInput(value) }
      // İl değişince eski ilçe yeni ilde olmayabilir; ilçe yeniden seçilir.
      if (name === 'city') return { ...v, city: value, district: '' }
      return { ...v, [name]: value }
    })
  }

  // Açılır listelerin seçenekleri. Eski bir adreste listede olmayan değer varsa kaybolmasın diye eklenir.
  const optionsFor = (name) => {
    const list = name === 'city' ? Object.keys(DISTRICTS_BY_CITY) : (DISTRICTS_BY_CITY[values.city] ?? [])
    const current = values[name]
    return current && !list.includes(current) ? [current, ...list] : list
  }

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
      <p className="form-hint">Bu bir demo site; gerçek ad, telefon ve adres girmeyin.</p>
      <div className="form-grid">
        {FIELDS.map((field) => {
          const fieldError = fieldErrors[field.name]
          const id = `address-${address?.id ?? 'new'}-${field.name}`
          return (
            <div key={field.name} className={field.wide ? 'form-field form-field-wide' : 'form-field'}>
              <label htmlFor={id}>{field.label}</label>
              {field.select ? (
                <select
                  id={id}
                  name={field.name}
                  value={values[field.name]}
                  onChange={change}
                  required
                  autoComplete={field.autoComplete}
                  disabled={field.name === 'district' && !values.city}
                  aria-invalid={fieldError ? true : undefined}
                  aria-describedby={fieldError ? `${id}-error` : undefined}
                >
                  <option value="">{field.name === 'district' && !values.city ? 'Önce il seçin' : 'Seçin'}</option>
                  {optionsFor(field.name).map((option) => (
                    <option key={option} value={option}>
                      {option}
                    </option>
                  ))}
                </select>
              ) : (
                <input
                  id={id}
                  name={field.name}
                  type={field.type}
                  value={values[field.name]}
                  onChange={change}
                  required={!field.optional}
                  maxLength={field.maxLength}
                  autoComplete={field.autoComplete}
                  placeholder={field.placeholder}
                  aria-invalid={fieldError ? true : undefined}
                  aria-describedby={fieldError ? `${id}-error` : undefined}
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
