import { useState } from 'react'
import { parsePrice } from '../utils/parsePrice'

// Ürün listelerinin (arama ve kategori) ortak marka ve fiyat süzgeçleri.
// Seçimler adreste durur: marka=...&marka=...&enaz=...&encok=...

// Marka süzgeci: listedeki (arama metni ve kategoriye uyan) markalar, yanlarında ürün sayısı.
// Birden fazla marka seçilebilir; seçilen markalardan herhangi birinin ürünleri listelenir.
// Kitaplarda aynı süzgeç yazar ve yayınevi için de kullanılır (title).
export function BrandFilter({ brands, selected, onChange, title = 'Marka' }) {
  if (brands.length === 0) return null

  const toggle = (name) =>
    onChange(selected.includes(name) ? selected.filter((b) => b !== name) : [...selected, name])

  return (
    <fieldset className="side-group">
      <legend className="side-title">{title}</legend>
      <ul className="filter-options">
        {brands.map((brand) => (
          <li key={brand.name}>
            <label className="filter-option">
              <input type="checkbox" checked={selected.includes(brand.name)} onChange={() => toggle(brand.name)} />
              <span>{brand.name}</span>
              <span className="filter-count">{brand.count}</span>
            </label>
          </li>
        ))}
      </ul>
    </fieldset>
  )
}

// Fiyat aralığı: iki kutu ve "Uygula"; boş bırakılan sınır uygulanmaz.
export function PriceFilter({ min, max, onApply }) {
  const [values, setValues] = useState({ min: min ?? '', max: max ?? '' })

  const submit = (e) => {
    e.preventDefault()
    onApply(parsePrice(values.min), parsePrice(values.max))
  }

  return (
    <form className="side-group" onSubmit={submit} aria-labelledby="price-filter-title">
      <h2 id="price-filter-title" className="side-title">
        Fiyat (₺)
      </h2>
      <div className="price-range">
        <label>
          <span className="visually-hidden">En az</span>
          <input
            type="number"
            inputMode="decimal"
            min="0"
            step="any"
            placeholder="En az"
            value={values.min}
            onChange={(e) => setValues((v) => ({ ...v, min: e.target.value }))}
          />
        </label>
        <span aria-hidden="true">–</span>
        <label>
          <span className="visually-hidden">En çok</span>
          <input
            type="number"
            inputMode="decimal"
            min="0"
            step="any"
            placeholder="En çok"
            value={values.max}
            onChange={(e) => setValues((v) => ({ ...v, max: e.target.value }))}
          />
        </label>
      </div>
      <button type="submit" className="button button-secondary price-apply">
        Uygula
      </button>
    </form>
  )
}
