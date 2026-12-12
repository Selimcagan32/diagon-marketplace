import { useState } from 'react'
import { useLocation, useNavigate, useSearchParams } from 'react-router'
import { SearchIcon } from './Icons'

// Backend de en fazla 100 karakter kabul eder.
const SEARCH_MAX_LENGTH = 100

// Üst bardaki arama kutusu. Arama sayfasındayken kutuda aranan metin durur;
// adres değişince (geri tuşu, başka arama) kutu adresteki metinle yeniden kurulur.
export function SearchBox() {
  const { pathname } = useLocation()
  const [params] = useSearchParams()
  const current = pathname === '/arama' ? (params.get('q') ?? '') : ''

  return <SearchForm key={current} initial={current} />
}

function SearchForm({ initial }) {
  const navigate = useNavigate()
  const [text, setText] = useState(initial)

  const submit = (event) => {
    event.preventDefault()
    const query = text.trim()
    if (!query) return
    navigate(`/arama?${new URLSearchParams({ q: query })}`)
  }

  return (
    <form role="search" className="rail-search" onSubmit={submit}>
      <label htmlFor="rail-search-input" className="visually-hidden">
        Ürün ara
      </label>
      <input
        id="rail-search-input"
        type="search"
        name="q"
        value={text}
        onChange={(e) => setText(e.target.value)}
        placeholder="Ürün ya da marka ara"
        maxLength={SEARCH_MAX_LENGTH}
        autoComplete="off"
        enterKeyHint="search"
      />
      <button type="submit" className="rail-search-button" aria-label="Ara">
        <SearchIcon />
      </button>
    </form>
  )
}
