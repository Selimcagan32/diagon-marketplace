import { useEffect, useId, useState } from 'react'
import { useLocation, useNavigate, useSearchParams } from 'react-router'
import { api } from '../api/client'
import { useCategories } from '../catalog/useCategories'
import { SearchIcon } from './Icons'

// Backend de en fazla 100 karakter kabul eder.
const SEARCH_MAX_LENGTH = 100
// Öneri en az 2 harften sonra ve yazmaya 200 ms ara verilince istenir.
const SUGGEST_MIN_LENGTH = 2
const SUGGEST_DELAY_MS = 200
const PRODUCT_COUNT = 5
const CATEGORY_COUNT = 3
const BRAND_COUNT = 3

// Üst bardaki arama kutusu. Arama sayfasındayken kutuda aranan metin durur;
// adres değişince (geri tuşu, başka arama) kutu adresteki metinle yeniden kurulur.
export function SearchBox() {
  const { pathname } = useLocation()
  const [params] = useSearchParams()
  const current = pathname === '/arama' ? (params.get('q') ?? '') : ''

  return <SearchForm key={current} initial={current} />
}

// Türkçe karakterleri sadeleştirir: "Kulaklık" ve "kulaklik" aynı sayılır.
function fold(text) {
  return text
    .toLocaleLowerCase('tr-TR')
    .replace(/ı/g, 'i')
    .replace(/ş/g, 's')
    .replace(/ğ/g, 'g')
    .replace(/ü/g, 'u')
    .replace(/ö/g, 'o')
    .replace(/ç/g, 'c')
}

function SearchForm({ initial }) {
  const navigate = useNavigate()
  const listId = useId()
  const [text, setText] = useState(initial)
  const [open, setOpen] = useState(false)
  const [active, setActive] = useState(-1)
  const [products, setProducts] = useState({ query: '', items: [] })
  const [brands, setBrands] = useState(null)
  const { byId, pathOf } = useCategories()

  const query = text.trim()
  const folded = fold(query)
  const suggesting = open && query.length >= SUGGEST_MIN_LENGTH

  // Ürün önerileri arama servisinden gelir (son kelime yarım olabilir: "kaza" → kazak).
  // Yazmaya ara verilince istenir; eski cevap yeni sorgunun üstüne yazılmaz.
  useEffect(() => {
    if (!suggesting) return
    let current = true
    const timer = setTimeout(() => {
      api
        .get('/search/suggestions', { params: { q: query, size: PRODUCT_COUNT } })
        .then((items) => current && setProducts({ query, items }))
        .catch(() => current && setProducts({ query, items: [] }))
    }, SUGGEST_DELAY_MS)
    return () => {
      current = false
      clearTimeout(timer)
    }
  }, [suggesting, query])

  // Marka listesi kutuya ilk odaklanınca bir kez yüklenir; süzme tarayıcıda yapılır.
  const loadBrands = () => {
    if (brands !== null) return
    setBrands([])
    api
      .get('/products/brands')
      .then(setBrands)
      .catch(() => setBrands([]))
  }

  const categories = suggesting
    ? [...byId.values()].filter((c) => fold(c.name).includes(folded)).slice(0, CATEGORY_COUNT)
    : []
  const brandMatches = suggesting
    ? (brands ?? []).filter((b) => fold(b.name).startsWith(folded)).slice(0, BRAND_COUNT)
    : []
  const productMatches = suggesting && products.query === query ? products.items : []

  // Klavyeyle gezilen düz liste: önce kategoriler, sonra markalar, sonra ürünler.
  const options = [
    ...categories.map((c) => ({
      key: `c-${c.id}`,
      group: 'Kategoriler',
      label: pathOf(c.id).map((p) => p.name).join(' › '),
      to: `/kategori/${c.slug}`,
    })),
    ...brandMatches.map((b) => ({
      key: `b-${b.name}`,
      group: 'Markalar',
      label: b.name,
      to: `/arama?${new URLSearchParams({ q: b.name })}`,
    })),
    ...productMatches.map((p) => ({
      key: `p-${p.id}`,
      group: 'Ürünler',
      label: p.name,
      imageUrl: p.imageUrl,
      to: `/urun/${p.id}`,
    })),
  ]
  const expanded = suggesting && options.length > 0

  // Ürün ya da kategori sayfasına gidilince kutu boşalır; arama sayfasında kutu adresteki metinle yeniden kurulur.
  const go = (to) => {
    setOpen(false)
    setActive(-1)
    if (!to.startsWith('/arama')) setText('')
    navigate(to)
  }

  const submit = (event) => {
    event.preventDefault()
    if (expanded && active >= 0) {
      go(options[active].to)
      return
    }
    if (!query) return
    go(`/arama?${new URLSearchParams({ q: query })}`)
  }

  const onKeyDown = (event) => {
    if (event.key === 'Escape') {
      setOpen(false)
      setActive(-1)
      return
    }
    if (!expanded) return
    if (event.key === 'ArrowDown') {
      event.preventDefault()
      setActive((i) => (i + 1) % options.length)
    } else if (event.key === 'ArrowUp') {
      event.preventDefault()
      setActive((i) => (i <= 0 ? options.length - 1 : i - 1))
    }
  }

  const optionId = (index) => `${listId}-${index}`

  return (
    <form role="search" className="rail-search" onSubmit={submit}>
      <label htmlFor="rail-search-input" className="visually-hidden">
        Ürün ara
      </label>
      <input
        id="rail-search-input"
        type="search"
        name="q"
        role="combobox"
        aria-autocomplete="list"
        aria-expanded={expanded}
        aria-controls={listId}
        aria-activedescendant={expanded && active >= 0 ? optionId(active) : undefined}
        value={text}
        onChange={(e) => {
          setText(e.target.value)
          setOpen(true)
          setActive(-1)
        }}
        onFocus={() => {
          setOpen(true)
          loadBrands()
        }}
        onBlur={() => setOpen(false)}
        onKeyDown={onKeyDown}
        placeholder="Ürün ya da marka ara"
        maxLength={SEARCH_MAX_LENGTH}
        autoComplete="off"
        enterKeyHint="search"
      />
      <button type="submit" className="rail-search-button" aria-label="Ara">
        <SearchIcon />
      </button>

      <ul id={listId} role="listbox" aria-label="Arama önerileri" className="search-suggest" hidden={!expanded}>
        {options.map((option, index) => (
          <li
            key={option.key}
            id={optionId(index)}
            role="option"
            aria-selected={index === active}
            className={index === active ? 'search-suggest-option is-active' : 'search-suggest-option'}
            // Tıklama kutudan odağı almadan önce işlenir; aksi halde liste blur ile kapanırdı.
            onMouseDown={(e) => {
              e.preventDefault()
              go(option.to)
            }}
            onMouseEnter={() => setActive(index)}
          >
            {(index === 0 || options[index - 1].group !== option.group) && (
              <span className="search-suggest-group" aria-hidden="true">
                {option.group}
              </span>
            )}
            <span className="search-suggest-row">
              {option.imageUrl !== undefined && (
                <span className="search-suggest-image">
                  {option.imageUrl && <img src={option.imageUrl} alt="" />}
                </span>
              )}
              <span className="search-suggest-label">{option.label}</span>
            </span>
          </li>
        ))}
      </ul>
    </form>
  )
}
