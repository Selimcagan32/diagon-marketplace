import { useId, useState } from 'react'
import { useNavigate } from 'react-router'
import { SearchIcon } from './Icons'

// Sayfanın yerini alan durum ekranı (404, erişim yok): ortada başlık, açıklama, isteğe bağlı arama
// kutusu ve yönlendiren düğmeler. Kullanıcı boş bir kartla baş başa kalmaz, bir sonraki adımı görür.
export function PageState({ kicker, title, message, search = false, children }) {
  const titleId = useId()
  return (
    <section className="page-state" aria-labelledby={titleId}>
      {kicker && <p className="page-state-kicker">{kicker}</p>}
      <h1 id={titleId} className="page-state-title">
        {title}
      </h1>
      {message && <p className="page-state-message">{message}</p>}
      {search && <PageStateSearch />}
      {children && <div className="page-state-actions">{children}</div>}
    </section>
  )
}

function PageStateSearch() {
  const navigate = useNavigate()
  const inputId = useId()
  const [text, setText] = useState('')

  const submit = (e) => {
    e.preventDefault()
    const query = text.trim()
    if (query) navigate(`/arama?q=${encodeURIComponent(query)}`)
  }

  return (
    <form className="page-state-search" role="search" onSubmit={submit}>
      <label htmlFor={inputId} className="visually-hidden">
        Ürün ara
      </label>
      <input
        id={inputId}
        type="search"
        value={text}
        onChange={(e) => setText(e.target.value)}
        placeholder="Ürün ya da marka ara"
      />
      <button type="submit" className="button button-primary">
        <SearchIcon aria-hidden="true" />
        Ara
      </button>
    </form>
  )
}
