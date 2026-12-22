import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../api/client'
import { useResource } from '../api/useResource'
import { useCategories } from '../catalog/useCategories'
import { ErrorState } from '../components/ErrorState'
import { ProductAttributeFields } from '../components/ProductAttributeFields'
import { PanelSkeleton } from '../components/Skeletons'
import { NotFoundPage } from './NotFoundPage'
import { IMAGE_URL_HINT, isAllowedImageUrl } from '../utils/imageUrl'
import { attributesToForm, formToAttributes } from '../utils/productAttributes'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const EMPTY_VARIANT = { sku: '', name: '', price: '' }

// "1.299,90" ya da "1299.90" gibi girişleri backend'in beklediği "1299.90" biçimine çevirir.
function toPrice(text) {
  const value = text.trim()
  return value.includes(',') ? value.replaceAll('.', '').replace(',', '.') : value
}

// Kategori ağacı seçim listesine düzleştirilir: "Elektronik › Telefon". Kök kategorinin adresi de tutulur.
// Ürün sadece en alttaki kategoriye eklenir; üst kategoriler başlık olarak görünür ama seçilemez.
function categoryOptions(tree) {
  const options = []
  const visit = (node, prefix, rootSlug) => {
    const label = prefix ? `${prefix} › ${node.name}` : node.name
    options.push({ id: node.id, label, rootSlug, leaf: node.children.length === 0 })
    node.children.forEach((child) => visit(child, label, rootSlug))
  }
  tree.forEach((node) => visit(node, '', node.slug))
  return options
}

// Kitap kategorisindeki ürünlerde marka yerine yazar ve yayınevi sorulur.
function useIsBook(categoryId) {
  const { status, tree } = useCategories()
  if (status !== 'ready' || !categoryId) return false
  return categoryOptions(tree).find((option) => option.id === categoryId)?.rootSlug === 'kitap'
}

function FieldError({ id, message }) {
  if (!message) return null
  return (
    <span id={id} className="field-error">
      {message}
    </span>
  )
}

// /satici/urunler/yeni: ürün varyantlarıyla eklenir, sonra stok için düzenleme sayfasına geçilir.
export function SellerProductNewPage() {
  useDocumentTitle('Yeni ürün · Satıcı paneli')
  const navigate = useNavigate()
  const [details, setDetails] = useState({
    categoryId: '',
    name: '',
    description: '',
    imageUrl: '',
    attributes: attributesToForm(),
  })
  const isBook = useIsBook(details.categoryId)
  const [variants, setVariants] = useState([EMPTY_VARIANT])
  const [fieldErrors, setFieldErrors] = useState({})
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const changeVariant = (index, field, value) =>
    setVariants((list) => list.map((v, i) => (i === index ? { ...v, [field]: value } : v)))

  const submit = (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setFieldErrors({})
    const body = {
      categoryId: details.categoryId || null,
      name: details.name,
      description: details.description || null,
      imageUrl: details.imageUrl.trim() || null,
      attributes: formToAttributes(details.attributes, isBook),
      variants: variants.map((v) => ({ sku: v.sku, name: v.name, price: toPrice(v.price) || null, attributes: {} })),
    }
    api
      .post('/seller/products', body)
      .then((product) => navigate(`/satici/urunler/${product.id}`, { replace: true, state: { created: true } }))
      .catch((err) => {
        setFieldErrors(err.fieldErrors)
        setError(Object.keys(err.fieldErrors).length > 0 ? 'İşaretli alanları düzeltin.' : err.message)
        setBusy(false)
      })
  }

  return (
    <section aria-labelledby="new-product-title">
      <p className="back-link">
        <Link to="/satici/urunler">← Ürünler</Link>
      </p>
      <h1 id="new-product-title" className="page-title">
        Yeni ürün
      </h1>
      <form className="seller-form" onSubmit={submit} noValidate>
        {error && (
          <p className="form-error" role="alert">
            {error}
          </p>
        )}
        <div className="checkout-panel">
          <h2>Ürün bilgileri</h2>
          <ProductFields values={details} onChange={setDetails} fieldErrors={fieldErrors} />
          <ProductAttributeFields
            values={details.attributes}
            onChange={(attributes) => setDetails((d) => ({ ...d, attributes }))}
            isBook={isBook}
          />
        </div>

        <div className="checkout-panel">
          <h2>Varyantlar</h2>
          <p className="form-hint">Stok, ürün kaydedildikten sonra her varyant için girilir.</p>
          {variants.map((variant, index) => (
            <div key={index} className="variant-row">
              <VariantFields
                idPrefix={`new-variant-${index}`}
                values={variant}
                onChange={(field, value) => changeVariant(index, field, value)}
                errorOf={(field) => fieldErrors[`variants[${index}].${field}`]}
              />
              {variants.length > 1 && (
                <button
                  type="button"
                  className="button-link variant-row-remove"
                  onClick={() => setVariants((list) => list.filter((_, i) => i !== index))}
                >
                  Kaldır
                </button>
              )}
            </div>
          ))}
          <button
            type="button"
            className="button button-secondary"
            onClick={() => setVariants((list) => [...list, EMPTY_VARIANT])}
          >
            Varyant ekle
          </button>
        </div>

        <div className="form-actions">
          <button type="submit" className="button button-primary" disabled={busy}>
            {busy ? 'Kaydediliyor…' : 'Ürünü kaydet'}
          </button>
          <Link to="/satici/urunler" className="button-link">
            Vazgeç
          </Link>
        </div>
      </form>
    </section>
  )
}

// /satici/urunler/:id: ürün bilgileri, varyantlar ve stok ayrı ayrı kaydedilir.
export function SellerProductEditPage() {
  const { id } = useParams()
  const { status, data: product, error, errorStatus, retry } = useResource(`/seller/products/${id}`)
  useDocumentTitle('Ürünü düzenle · Satıcı paneli')

  if (status === 'error' && errorStatus === 404)
    return <NotFoundPage title="Ürün bulunamadı" message="Bu ürün mağazanıza ait değil ya da silinmiş." />
  if (status === 'error') return <ErrorState message={error} onRetry={retry} />
  if (status === 'loading') return <PanelSkeleton lines={4} />

  return <ProductEditor key={product.id} product={product} onSaved={retry} />
}

function ProductEditor({ product, onSaved }) {
  const [details, setDetails] = useState({
    categoryId: product.categoryId,
    name: product.name,
    description: product.description ?? '',
    imageUrl: product.imageUrl ?? '',
    attributes: attributesToForm(product.attributes),
    active: product.active,
  })
  const isBook = useIsBook(details.categoryId)
  const [form, setForm] = useState({ busy: false, error: null, fieldErrors: {}, saved: false })

  const save = (e) => {
    e.preventDefault()
    setForm({ busy: true, error: null, fieldErrors: {}, saved: false })
    const body = {
      ...details,
      description: details.description || null,
      imageUrl: details.imageUrl.trim() || null,
      attributes: formToAttributes(details.attributes, isBook, product.attributes),
    }
    api
      .put(`/seller/products/${product.id}`, body)
      .then(() => setForm({ busy: false, error: null, fieldErrors: {}, saved: true }))
      .catch((err) =>
        setForm({ busy: false, error: err.message, fieldErrors: err.fieldErrors, saved: false }),
      )
  }

  return (
    <section aria-labelledby="edit-product-title">
      <p className="back-link">
        <Link to="/satici/urunler">← Ürünler</Link>
      </p>
      <h1 id="edit-product-title" className="page-title">
        {product.name}
      </h1>
      {product.active && (
        <p className="form-hint">
          <Link to={`/urun/${product.id}`}>Mağazadaki sayfasını gör</Link>
        </p>
      )}

      <form className="checkout-panel seller-block" onSubmit={save} noValidate>
        <h2>Ürün bilgileri</h2>
        {form.error && (
          <p className="form-error" role="alert">
            {form.error}
          </p>
        )}
        <ProductFields values={details} onChange={setDetails} fieldErrors={form.fieldErrors} />
        <ProductAttributeFields
          values={details.attributes}
          onChange={(attributes) => setDetails((d) => ({ ...d, attributes }))}
          isBook={isBook}
        />
        <label className="checkbox-field">
          <input
            type="checkbox"
            checked={details.active}
            disabled={product.blockedByAdmin}
            aria-describedby={product.blockedByAdmin ? 'product-blocked-hint' : undefined}
            onChange={(e) => setDetails((d) => ({ ...d, active: e.target.checked }))}
          />
          Satışta (müşteriler görebilir ve satın alabilir)
        </label>
        {product.blockedByAdmin && (
          <p id="product-blocked-hint" className="form-hint">
            Bu ürünü yönetici satıştan kaldırdı. Bilgilerini düzenleyebilirsiniz, yeniden satışa sadece yönetici açabilir.
          </p>
        )}
        <div className="form-actions">
          <button type="submit" className="button button-secondary" disabled={form.busy}>
            {form.busy ? 'Kaydediliyor…' : 'Bilgileri kaydet'}
          </button>
          {form.saved && (
            <span className="form-saved" role="status">
              Kaydedildi
            </span>
          )}
        </div>
      </form>

      <section className="checkout-panel seller-block" aria-labelledby="variants-title">
        <h2 id="variants-title">Varyantlar ve stok</h2>
        <p className="form-hint">
          Stok, depodaki toplam adettir. Ödenmemiş siparişlere ayrılan adet satılabilir adetten düşülür.
        </p>
        <ul className="variant-editors">
          {product.variants.map((variant) => (
            <VariantEditor key={variant.id} productId={product.id} variant={variant} />
          ))}
        </ul>
        <NewVariantForm productId={product.id} onAdded={onSaved} />
      </section>
    </section>
  )
}

function ProductFields({ values, onChange, fieldErrors }) {
  const { status, tree } = useCategories()
  const set = (field) => (e) => onChange((v) => ({ ...v, [field]: e.target.value }))
  const options = status === 'ready' ? categoryOptions(tree) : []

  return (
    <div className="form-grid">
      <div className="form-field">
        <label htmlFor="product-category">Kategori</label>
        <select
          id="product-category"
          value={values.categoryId}
          onChange={set('categoryId')}
          aria-invalid={fieldErrors.categoryId ? true : undefined}
        >
          <option value="">Kategori seçin</option>
          {options.map((option) => (
            <option key={option.id} value={option.id} disabled={!option.leaf}>
              {option.label}
            </option>
          ))}
        </select>
        <FieldError message={fieldErrors.categoryId} />
      </div>
      <div className="form-field">
        <label htmlFor="product-name">Ürün adı</label>
        <input
          id="product-name"
          value={values.name}
          onChange={set('name')}
          maxLength={200}
          aria-invalid={fieldErrors.name ? true : undefined}
        />
        <FieldError message={fieldErrors.name} />
      </div>
      <div className="form-field form-field-wide">
        <label htmlFor="product-description">Açıklama (isteğe bağlı)</label>
        <textarea
          id="product-description"
          value={values.description}
          onChange={set('description')}
          maxLength={2000}
          rows={4}
        />
        <FieldError message={fieldErrors.description} />
      </div>
      <div className="form-field form-field-wide">
        <label htmlFor="product-image">Görsel adresi (isteğe bağlı)</label>
        <div className="product-image-field">
          <input
            id="product-image"
            type="url"
            value={values.imageUrl}
            onChange={set('imageUrl')}
            maxLength={300}
            placeholder="https://images.unsplash.com/…"
            aria-invalid={fieldErrors.imageUrl ? true : undefined}
            aria-describedby="product-image-hint"
          />
          <ImagePreview url={values.imageUrl.trim()} />
        </div>
        <span id="product-image-hint" className="field-hint">
          {IMAGE_URL_HINT} Beyaz zeminli, kare bir görsel en iyi sonucu verir.
        </span>
        <FieldError message={fieldErrors.imageUrl} />
      </div>
    </div>
  )
}

// Girilen adresin küçük önizlemesi; adres kabul edilmiyorsa ya da görsel yüklenemezse gizlenir.
function ImagePreview({ url }) {
  const [failedUrl, setFailedUrl] = useState(null)
  if (!isAllowedImageUrl(url) || url === failedUrl) return null
  return <img className="product-image-preview" src={url} alt="" onError={() => setFailedUrl(url)} />
}

function VariantFields({ idPrefix, values, onChange, errorOf }) {
  const field = (name, label, props = {}) => (
    <div className="form-field">
      <label htmlFor={`${idPrefix}-${name}`}>{label}</label>
      <input
        id={`${idPrefix}-${name}`}
        value={values[name]}
        onChange={(e) => onChange(name, e.target.value)}
        aria-invalid={errorOf(name) ? true : undefined}
        {...props}
      />
      <FieldError message={errorOf(name)} />
    </div>
  )

  return (
    <div className="variant-fields">
      {field('name', 'Varyant adı', { maxLength: 100, placeholder: 'Siyah, 42 numara…' })}
      {field('sku', 'SKU', { maxLength: 64, placeholder: 'URUN-SIYAH-42' })}
      {field('price', 'Fiyat (₺)', { inputMode: 'decimal', placeholder: '0,00', className: 'tabular' })}
    </div>
  )
}

// Var olan varyant: bilgileri ve stoğu ayrı kaydedilir.
function VariantEditor({ productId, variant }) {
  const [values, setValues] = useState({
    sku: variant.sku,
    name: variant.name,
    price: Number(variant.price).toFixed(2).replace('.', ','),
  })
  const [form, setForm] = useState({ busy: false, error: null, fieldErrors: {}, saved: false })

  const save = (e) => {
    e.preventDefault()
    setForm({ busy: true, error: null, fieldErrors: {}, saved: false })
    const body = { ...values, price: toPrice(values.price) || null, attributes: variant.attributes }
    api
      .put(`/seller/products/${productId}/variants/${variant.id}`, body)
      .then(() => setForm({ busy: false, error: null, fieldErrors: {}, saved: true }))
      .catch((err) =>
        setForm({ busy: false, error: err.message, fieldErrors: err.fieldErrors, saved: false }),
      )
  }

  return (
    <li className="variant-editor">
      <form onSubmit={save} noValidate>
        {form.error && (
          <p className="form-error" role="alert">
            {form.error}
          </p>
        )}
        <VariantFields
          idPrefix={`variant-${variant.id}`}
          values={values}
          onChange={(field, value) => setValues((v) => ({ ...v, [field]: value }))}
          errorOf={(field) => form.fieldErrors[field]}
        />
        <div className="form-actions">
          <button type="submit" className="button button-secondary" disabled={form.busy}>
            {form.busy ? 'Kaydediliyor…' : 'Varyantı kaydet'}
          </button>
          {form.saved && (
            <span className="form-saved" role="status">
              Kaydedildi
            </span>
          )}
        </div>
      </form>
      <StockEditor productId={productId} variantId={variant.id} />
    </li>
  )
}

function StockEditor({ productId, variantId }) {
  const path = `/seller/products/${productId}/variants/${variantId}/stock`
  const { status, data: level, error, retry } = useResource(path)
  const [quantity, setQuantity] = useState(null)
  const [form, setForm] = useState({ busy: false, error: null, saved: null })

  if (status === 'loading') return <p className="stock-editor form-hint">Stok yükleniyor…</p>
  if (status === 'error')
    return (
      <p className="stock-editor text-error">
        {error}{' '}
        <button type="button" className="button-link" onClick={retry}>
          Tekrar dene
        </button>
      </p>
    )

  const shown = form.saved ?? level
  const value = quantity ?? String(shown.quantity)

  const save = (e) => {
    e.preventDefault()
    setForm({ busy: true, error: null, saved: form.saved })
    api
      .put(path, { quantity: Number(value) })
      .then((saved) => {
        setForm({ busy: false, error: null, saved })
        setQuantity(null)
      })
      .catch((err) => setForm({ busy: false, error: err.message, saved: form.saved }))
  }

  return (
    <form className="stock-editor" onSubmit={save} noValidate>
      <dl className="stock-levels">
        <div>
          <dt>Depoda</dt>
          <dd>{shown.quantity}</dd>
        </div>
        <div>
          <dt>Ayrılan</dt>
          <dd>{shown.reserved}</dd>
        </div>
        <div>
          <dt>Satılabilir</dt>
          <dd>{shown.available}</dd>
        </div>
      </dl>
      <div className="form-field">
        <label htmlFor={`stock-${variantId}`}>Depodaki adet</label>
        <input
          id={`stock-${variantId}`}
          type="number"
          min={shown.reserved}
          max={1000000}
          value={value}
          onChange={(e) => setQuantity(e.target.value)}
          className="tabular"
        />
      </div>
      <button type="submit" className="button button-secondary" disabled={form.busy || value === ''}>
        {form.busy ? 'Kaydediliyor…' : 'Stoğu kaydet'}
      </button>
      {form.error && (
        <p className="text-error" role="alert">
          {form.error}
        </p>
      )}
    </form>
  )
}

function NewVariantForm({ productId, onAdded }) {
  const [open, setOpen] = useState(false)
  const [values, setValues] = useState(EMPTY_VARIANT)
  const [form, setForm] = useState({ busy: false, error: null, fieldErrors: {} })

  if (!open) {
    return (
      <button type="button" className="button button-secondary" onClick={() => setOpen(true)}>
        Varyant ekle
      </button>
    )
  }

  const save = (e) => {
    e.preventDefault()
    setForm({ busy: true, error: null, fieldErrors: {} })
    api
      .post(`/seller/products/${productId}/variants`, { ...values, price: toPrice(values.price) || null, attributes: {} })
      .then(onAdded)
      .catch((err) => setForm({ busy: false, error: err.message, fieldErrors: err.fieldErrors }))
  }

  return (
    <form className="variant-editor new-variant" onSubmit={save} noValidate>
      <h3>Yeni varyant</h3>
      {form.error && (
        <p className="form-error" role="alert">
          {form.error}
        </p>
      )}
      <VariantFields
        idPrefix="added-variant"
        values={values}
        onChange={(field, value) => setValues((v) => ({ ...v, [field]: value }))}
        errorOf={(field) => form.fieldErrors[field]}
      />
      <div className="form-actions">
        <button type="submit" className="button button-secondary" disabled={form.busy}>
          {form.busy ? 'Ekleniyor…' : 'Varyantı ekle'}
        </button>
        <button type="button" className="button-link" disabled={form.busy} onClick={() => setOpen(false)}>
          Vazgeç
        </button>
      </div>
    </form>
  )
}
