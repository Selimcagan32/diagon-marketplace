import { useState } from 'react'
import { api } from '../api/client'
import { useResource } from '../api/useResource'
import { AddressForm, MAX_ADDRESSES } from './AddressForm'
import { ErrorState } from './ErrorState'
import { AddressText } from './OrderLines'

// Hesap sayfasındaki adres defteri: adresleri listeler, ekler, düzenler ve siler.
// Siparişler adresin o anki kopyasını sakladığı için adres silmek eski siparişleri etkilemez.
export function AddressBook() {
  const { status, data, error, retry } = useResource('/addresses')
  // Sunucudan gelen listenin üzerine yapılan değişiklikler; liste yeniden yüklenince sıfırlanır.
  const [changed, setChanged] = useState(null)
  const [adding, setAdding] = useState(false)

  if (status === 'loading') return <p className="notice">Yükleniyor…</p>
  if (status === 'error') return <ErrorState message={error} onRetry={retry} />

  const addresses = changed ?? data
  const replace = (saved) => setChanged(addresses.map((a) => (a.id === saved.id ? saved : a)))
  const remove = (id) => setChanged(addresses.filter((a) => a.id !== id))
  const added = (saved) => {
    setChanged([...addresses, saved])
    setAdding(false)
  }

  return (
    <section className="checkout-panel address-book" aria-labelledby="address-book-title">
      <h2 id="address-book-title" className="section-title">
        Adreslerim
      </h2>

      {addresses.length === 0 && !adding && <p className="address-book-empty">Kayıtlı adresiniz yok.</p>}
      {addresses.length > 0 && (
        <ul className="address-book-list">
          {addresses.map((address) => (
            <AddressCard key={address.id} address={address} onSaved={replace} onDeleted={remove} />
          ))}
        </ul>
      )}

      {adding ? (
        <div className="address-book-new">
          <h3>Yeni adres</h3>
          <AddressForm onSaved={added} onCancel={() => setAdding(false)} />
        </div>
      ) : addresses.length < MAX_ADDRESSES ? (
        <button type="button" className="button button-secondary" onClick={() => setAdding(true)}>
          Yeni adres ekle
        </button>
      ) : (
        <p className="address-book-empty">
          En fazla {MAX_ADDRESSES} adres kaydedebilirsiniz. Yeni adres için birini silin.
        </p>
      )}
    </section>
  )
}

function AddressCard({ address, onSaved, onDeleted }) {
  const [editing, setEditing] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const saved = (updated) => {
    onSaved(updated)
    setEditing(false)
  }

  const remove = () => {
    setBusy(true)
    setError(null)
    api
      .delete(`/addresses/${address.id}`)
      .then(() => onDeleted(address.id))
      .catch((err) => {
        setError(err.message)
        setBusy(false)
      })
  }

  if (editing) {
    return (
      <li className="address-book-item address-book-item-editing">
        <h3>{address.title} adresini düzenle</h3>
        <AddressForm address={address} onSaved={saved} onCancel={() => setEditing(false)} />
      </li>
    )
  }

  return (
    <li className="address-book-item" aria-busy={busy}>
      <span className="address-option-title">{address.title}</span>
      <AddressText address={address} />
      <div className="address-book-actions">
        {confirming ? (
          <>
            <span>Silinsin mi?</span>
            <button type="button" className="button-link" disabled={busy} onClick={remove}>
              {busy ? 'Siliniyor…' : 'Evet, sil'}
            </button>
            <button type="button" className="button-link" disabled={busy} onClick={() => setConfirming(false)}>
              Vazgeç
            </button>
          </>
        ) : (
          <>
            <button type="button" className="button-link" onClick={() => setEditing(true)}>
              Düzenle
            </button>
            <button type="button" className="button-link" onClick={() => setConfirming(true)}>
              Sil
            </button>
          </>
        )}
      </div>
      {error && (
        <p className="text-error" role="alert">
          {error}
        </p>
      )}
    </li>
  )
}
