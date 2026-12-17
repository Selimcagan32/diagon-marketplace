import { useState } from 'react'
import { api } from '../api/client'
import { useCategories } from '../catalog/useCategories'
import { ErrorState } from '../components/ErrorState'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const TR_MAP = { ç: 'c', ğ: 'g', ı: 'i', ö: 'o', ş: 's', ü: 'u' }

// "Ev ve Yaşam" -> "ev-ve-yasam"; backend'in slug kuralına (küçük harf, rakam, tire) uyar.
function slugify(text) {
  return text
    .toLocaleLowerCase('tr-TR')
    .replace(/[çğıöşü]/g, (ch) => TR_MAP[ch])
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
}

// Kategori ağacı: ekleme, düzenleme (taşıma dahil) ve silme. Değişiklikten sonra üst menüdeki ağaç da yenilenir.
export function AdminCategoriesPage() {
  useDocumentTitle('Kategoriler · Admin')
  const { status, tree, error, reload } = useCategories()
  // Açık form: { mode: 'new' } ya da { mode: 'edit', category }
  const [editing, setEditing] = useState(null)

  const done = () => {
    setEditing(null)
    reload()
  }

  return (
    <section aria-labelledby="admin-categories-title">
      <header className="listing-head">
        <div>
          <h1 id="admin-categories-title" className="page-title">
            Kategoriler
          </h1>
        </div>
        {editing?.mode !== 'new' && (
          <button type="button" className="button button-primary" onClick={() => setEditing({ mode: 'new' })}>
            Yeni kategori
          </button>
        )}
      </header>

      {status === 'loading' && <p className="notice">Yükleniyor…</p>}
      {status === 'error' && <ErrorState message={error} onRetry={reload} />}
      {status === 'ready' && (
        <>
          {editing?.mode === 'new' && (
            <div className="checkout-panel category-form-panel">
              <h2>Yeni kategori</h2>
              <CategoryForm tree={tree} onDone={done} onCancel={() => setEditing(null)} />
            </div>
          )}
          <ul className="category-tree">
            {tree.map((node) => (
              <CategoryNode key={node.id} node={node} parentId={null} tree={tree} editing={editing} onEdit={setEditing} onDone={done} />
            ))}
          </ul>
        </>
      )}
    </section>
  )
}

function CategoryNode({ node, parentId, tree, editing, onEdit, onDone }) {
  const isEditing = editing?.mode === 'edit' && editing.category.id === node.id

  return (
    <li>
      {isEditing ? (
        <div className="checkout-panel category-form-panel">
          <h2>{node.name} kategorisini düzenle</h2>
          <CategoryForm
            tree={tree}
            category={{ ...node, parentId }}
            onDone={onDone}
            onCancel={() => onEdit(null)}
          />
        </div>
      ) : (
        <CategoryRow node={node} parentId={parentId} onEdit={onEdit} onDone={onDone} />
      )}
      {node.children.length > 0 && (
        <ul>
          {node.children.map((child) => (
            <CategoryNode
              key={child.id}
              node={child}
              parentId={node.id}
              tree={tree}
              editing={editing}
              onEdit={onEdit}
              onDone={onDone}
            />
          ))}
        </ul>
      )}
    </li>
  )
}

function CategoryRow({ node, parentId, onEdit, onDone }) {
  const [confirming, setConfirming] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const remove = () => {
    setBusy(true)
    setError(null)
    api
      .delete(`/admin/categories/${node.id}`)
      .then(onDone)
      .catch((err) => {
        setError(err.message)
        setBusy(false)
        setConfirming(false)
      })
  }

  return (
    <div className="category-row" aria-busy={busy}>
      <span className="category-row-name">{node.name}</span>
      <span className="category-row-meta">
        /{node.slug} · sıra {node.sortOrder}
      </span>
      <span className="category-row-actions">
        {confirming ? (
          <>
            <span>Silinsin mi?</span>
            <button type="button" className="button-link" disabled={busy} onClick={remove}>
              Evet, sil
            </button>
            <button type="button" className="button-link" disabled={busy} onClick={() => setConfirming(false)}>
              Vazgeç
            </button>
          </>
        ) : (
          <>
            <button type="button" className="button-link" onClick={() => onEdit({ mode: 'edit', category: { ...node, parentId } })}>
              Düzenle
            </button>
            <button type="button" className="button-link" onClick={() => setConfirming(true)}>
              Sil
            </button>
          </>
        )}
      </span>
      {error && (
        <p className="text-error category-row-error" role="alert">
          {error}
        </p>
      )}
    </div>
  )
}

// Kendisi ve alt kategorileri üst kategori olarak seçilemez (döngü olur).
function parentOptions(tree, excludedId) {
  const options = []
  const visit = (node, prefix) => {
    if (node.id === excludedId) return
    const label = prefix ? `${prefix} › ${node.name}` : node.name
    options.push({ id: node.id, label })
    node.children.forEach((child) => visit(child, label))
  }
  tree.forEach((node) => visit(node, ''))
  return options
}

function CategoryForm({ tree, category, onDone, onCancel }) {
  const [values, setValues] = useState({
    name: category?.name ?? '',
    slug: category?.slug ?? '',
    parentId: category?.parentId ?? '',
    sortOrder: String(category?.sortOrder ?? 0),
  })
  // Yeni kategoride slug, elle değiştirilene kadar addan üretilir.
  const [slugTouched, setSlugTouched] = useState(Boolean(category))
  const [form, setForm] = useState({ busy: false, error: null, fieldErrors: {} })

  const changeName = (name) =>
    setValues((v) => ({ ...v, name, slug: slugTouched ? v.slug : slugify(name) }))

  const submit = (e) => {
    e.preventDefault()
    setForm({ busy: true, error: null, fieldErrors: {} })
    const body = {
      name: values.name,
      slug: values.slug,
      parentId: values.parentId || null,
      sortOrder: Number(values.sortOrder) || 0,
    }
    const request = category ? api.put(`/admin/categories/${category.id}`, body) : api.post('/admin/categories', body)
    request.then(onDone).catch((err) =>
      setForm({
        busy: false,
        error: Object.keys(err.fieldErrors).length > 0 ? 'İşaretli alanları düzeltin.' : err.message,
        fieldErrors: err.fieldErrors,
      }),
    )
  }

  const fieldError = (name) =>
    form.fieldErrors[name] && <span className="field-error">{form.fieldErrors[name]}</span>

  return (
    <form onSubmit={submit} noValidate>
      {form.error && (
        <p className="form-error" role="alert">
          {form.error}
        </p>
      )}
      <div className="form-grid">
        <div className="form-field">
          <label htmlFor="category-name">Ad</label>
          <input
            id="category-name"
            value={values.name}
            onChange={(e) => changeName(e.target.value)}
            maxLength={100}
            aria-invalid={form.fieldErrors.name ? true : undefined}
          />
          {fieldError('name')}
        </div>
        <div className="form-field">
          <label htmlFor="category-slug">Adres (slug)</label>
          <input
            id="category-slug"
            value={values.slug}
            onChange={(e) => {
              setSlugTouched(true)
              setValues((v) => ({ ...v, slug: e.target.value }))
            }}
            maxLength={120}
            aria-invalid={form.fieldErrors.slug ? true : undefined}
          />
          {fieldError('slug')}
        </div>
        <div className="form-field">
          <label htmlFor="category-parent">Üst kategori</label>
          <select
            id="category-parent"
            value={values.parentId}
            onChange={(e) => setValues((v) => ({ ...v, parentId: e.target.value }))}
          >
            <option value="">Yok (ana kategori)</option>
            {parentOptions(tree, category?.id).map((option) => (
              <option key={option.id} value={option.id}>
                {option.label}
              </option>
            ))}
          </select>
        </div>
        <div className="form-field">
          <label htmlFor="category-sort">Sıra</label>
          <input
            id="category-sort"
            type="number"
            min={0}
            value={values.sortOrder}
            onChange={(e) => setValues((v) => ({ ...v, sortOrder: e.target.value }))}
            aria-invalid={form.fieldErrors.sortOrder ? true : undefined}
            className="tabular"
          />
          {fieldError('sortOrder')}
        </div>
      </div>
      <div className="form-actions">
        <button type="submit" className="button button-secondary" disabled={form.busy}>
          {form.busy ? 'Kaydediliyor…' : 'Kaydet'}
        </button>
        <button type="button" className="button-link" disabled={form.busy} onClick={onCancel}>
          Vazgeç
        </button>
      </div>
    </form>
  )
}
