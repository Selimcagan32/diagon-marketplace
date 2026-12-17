import { useState } from 'react'
import { api } from '../api/client'
import { useResource } from '../api/useResource'
import { useCategories } from '../catalog/useCategories'
import { ConfirmDialog } from '../components/ConfirmDialog'
import { ErrorState } from '../components/ErrorState'
import { ChevronDown } from '../components/Icons'
import { TableSkeleton } from '../components/Skeletons'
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
  useDocumentTitle('Kategoriler · Yönetim')
  const { status, tree, error, reload } = useCategories()
  // Kategori kimliği → ürün sayısı; gelmezse sayılar görünmez, sayfa yine çalışır.
  const counts = useResource('/admin/categories/product-counts')
  const productCounts = counts.status === 'ready' ? counts.data : null
  // Açık form: { mode: 'new' } ya da { mode: 'edit', category }
  const [editing, setEditing] = useState(null)

  const done = () => {
    setEditing(null)
    reload()
    counts.retry()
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

      {status === 'loading' && <TableSkeleton rows={6} columns={3} />}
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
              <CategoryNode
                key={node.id}
                node={node}
                parentId={null}
                tree={tree}
                counts={productCounts}
                editing={editing}
                onEdit={setEditing}
                onDone={done}
              />
            ))}
          </ul>
        </>
      )}
    </section>
  )
}

// Kategorinin ve bütün alt kategorilerinin ürün sayısı toplamı.
function subtreeCount(node, counts) {
  return (counts[node.id] ?? 0) + node.children.reduce((sum, child) => sum + subtreeCount(child, counts), 0)
}

// Ağaçtaki bir kategori; alt kategorisi olanlar katlanabilir, başta kapalı gelir.
function CategoryNode({ node, parentId, tree, counts, editing, onEdit, onDone }) {
  const isEditing = editing?.mode === 'edit' && editing.category.id === node.id
  const [open, setOpen] = useState(false)
  const childListId = `category-children-${node.id}`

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
        <CategoryRow
          node={node}
          parentId={parentId}
          counts={counts}
          open={open}
          onToggle={node.children.length > 0 ? () => setOpen((o) => !o) : null}
          childListId={childListId}
          onEdit={onEdit}
          onDone={onDone}
        />
      )}
      {node.children.length > 0 && open && (
        <ul id={childListId}>
          {node.children.map((child) => (
            <CategoryNode
              key={child.id}
              node={child}
              parentId={node.id}
              tree={tree}
              counts={counts}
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

// Kategori satırı: aç/kapat, ad, ürün sayısı, düzenle ve sil. Silme her zaman pencereyle sorulur;
// alt kategorisi ya da ürünü olan kategori silinemez, pencere bunun nedenini söyler.
function CategoryRow({ node, parentId, counts, open, onToggle, childListId, onEdit, onDone }) {
  const [confirming, setConfirming] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const ownCount = counts?.[node.id] ?? 0
  const totalCount = counts ? subtreeCount(node, counts) : null

  const remove = () => {
    setConfirming(false)
    setBusy(true)
    setError(null)
    api
      .delete(`/admin/categories/${node.id}`)
      .then(onDone)
      .catch((err) => {
        setError(err.message)
        setBusy(false)
      })
  }

  let dialog
  if (node.children.length > 0) {
    dialog = {
      title: 'Bu kategori silinemez',
      body: (
        <p>
          <strong>{node.name}</strong> kategorisinin {node.children.length} alt kategorisi var. Önce alt kategorileri
          silin ya da başka bir kategoriye taşıyın.
        </p>
      ),
    }
  } else if (ownCount > 0) {
    dialog = {
      title: 'Bu kategori silinemez',
      body: (
        <p>
          <strong>{node.name}</strong> kategorisinde {ownCount} ürün var. Ürünü olan kategori silinemez; önce
          ürünleri başka bir kategoriye taşıyın.
        </p>
      ),
    }
  } else {
    dialog = {
      title: 'Kategori silinsin mi?',
      body: (
        <p>
          <strong>{node.name}</strong> kalıcı olarak silinir. Bu işlem geri alınamaz.
        </p>
      ),
      onConfirm: remove,
    }
  }

  return (
    <div className="category-row" aria-busy={busy}>
      <span className="category-row-name">
        {onToggle ? (
          <button
            type="button"
            className="category-toggle"
            aria-expanded={open}
            aria-controls={open ? childListId : undefined}
            onClick={onToggle}
          >
            <ChevronDown className={open ? 'is-open' : undefined} aria-hidden="true" />
            {node.name}
          </button>
        ) : (
          node.name
        )}
      </span>
      <span className="category-row-meta">
        {totalCount !== null && (
          <>
            {totalCount} ürün
            {node.children.length > 0 && ` · ${node.children.length} alt kategori`}
            {' · '}
          </>
        )}
        /{node.slug} · sıra {node.sortOrder}
      </span>
      <span className="category-row-actions">
        <button type="button" className="button-link" onClick={() => onEdit({ mode: 'edit', category: { ...node, parentId } })}>
          Düzenle
        </button>
        <button type="button" className="button-link is-danger" disabled={busy} onClick={() => setConfirming(true)}>
          Sil
        </button>
      </span>
      {error && (
        <p className="text-error category-row-error" role="alert">
          {error}
        </p>
      )}
      <ConfirmDialog
        open={confirming}
        title={dialog.title}
        confirmLabel="Sil"
        danger
        onConfirm={dialog.onConfirm}
        onCancel={() => setConfirming(false)}
      >
        {dialog.body}
      </ConfirmDialog>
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
