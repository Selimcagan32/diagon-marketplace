import { useState } from 'react'
import { formatPrice } from '../utils/format'
import { parsePrice } from '../utils/parsePrice'
import { CloseIcon } from './Icons'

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

// Seçili süzgeçler, listenin üstünde çip olarak; çarpıyla tek tek, "Tümünü temizle" ile hepsi kaldırılır.
// Değer listeli süzgeçlerde her değer ayrı çiptir; fiyat aralığı tek çiptir.
const VALUE_PARAMS = ['marka', 'yazar', 'yayinevi']

export function FilterChips({ params, onChange, onClear }) {
  const chips = VALUE_PARAMS.flatMap((param) =>
    params.getAll(param).map((value) => ({
      key: `${param}-${value}`,
      label: value,
      remove: () => onChange({ [param]: params.getAll(param).filter((v) => v !== value) }),
    })),
  )
  const min = parsePrice(params.get('enaz'))
  const max = parsePrice(params.get('encok'))
  if (min != null || max != null) {
    const label =
      min != null && max != null
        ? `${formatPrice(min)} – ${formatPrice(max)}`
        : min != null
          ? `En az ${formatPrice(min)}`
          : `En çok ${formatPrice(max)}`
    chips.push({ key: 'fiyat', label, remove: () => onChange({ enaz: null, encok: null }) })
  }
  if (chips.length === 0) return null

  return (
    <div className="filter-chips">
      <ul aria-label="Seçili filtreler">
        {chips.map((chip) => (
          <li key={chip.key}>
            <button type="button" className="filter-chip" onClick={chip.remove} aria-label={`${chip.label} filtresini kaldır`}>
              <span>{chip.label}</span>
              <CloseIcon />
            </button>
          </li>
        ))}
      </ul>
      {chips.length > 1 && (
        <button type="button" className="button-link" onClick={onClear}>
          Tümünü temizle
        </button>
      )}
    </div>
  )
}

// Fiyat aralığı: iki kutu ve "Uygula"; boş bırakılan sınır uygulanmaz.
// En az, en çoktan büyükse uygulanmaz, kutuların altında uyarı çıkar.
export function PriceFilter({ min, max, onApply }) {
  const [values, setValues] = useState({ min: min ?? '', max: max ?? '' })
  const [error, setError] = useState(null)

  const submit = (e) => {
    e.preventDefault()
    const nextMin = parsePrice(values.min)
    const nextMax = parsePrice(values.max)
    if (nextMin != null && nextMax != null && Number(nextMin) > Number(nextMax)) {
      setError('En az fiyat, en çok fiyattan büyük olamaz.')
      return
    }
    setError(null)
    onApply(nextMin, nextMax)
  }

  const change = (field) => (e) => {
    setError(null)
    setValues((v) => ({ ...v, [field]: e.target.value }))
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
            onChange={change('min')}
            aria-invalid={error ? true : undefined}
            aria-describedby={error ? 'price-filter-error' : undefined}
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
            onChange={change('max')}
            aria-invalid={error ? true : undefined}
            aria-describedby={error ? 'price-filter-error' : undefined}
          />
        </label>
      </div>
      {error && (
        <p id="price-filter-error" className="field-error" role="alert">
          {error}
        </p>
      )}
      <button type="submit" className="button button-secondary price-apply">
        Uygula
      </button>
    </form>
  )
}
