import { useCallback, useEffect, useState } from 'react'
import { api } from '../api/client'

// Ürün listesini sayfa sayfa getirir; parametre değişince yeniden yükler.
// Kategori, marka, yazar, yayınevi, fiyat ve satıcı süzgeçleri isteğe bağlıdır. Cevap, hangi isteğe ait olduğunu gösteren
// anahtarla saklanır; anahtar güncel değilse liste "yükleniyor" sayılır.
export function useProducts({
  categoryId,
  sellerId,
  brands = [],
  authors = [],
  publishers = [],
  minPrice,
  maxPrice,
  sort,
  page,
  size,
}) {
  const [attempt, setAttempt] = useState(0)
  const [result, setResult] = useState({ key: null, data: null, error: null })
  // Diziler her çizimde yeni nesne olur; etkiye metin olarak verilir ki boşuna yeniden yüklenmesin.
  const listKey = JSON.stringify({ brand: brands, author: authors, publisher: publishers })
  const key = [categoryId, sellerId, listKey, minPrice, maxPrice, sort, page, size, attempt].join('|')

  useEffect(() => {
    let active = true
    const params = { categoryId, sellerId, ...JSON.parse(listKey), minPrice, maxPrice, sort, page, size }
    api
      // Listeler brand=a&brand=b biçiminde gider (köşeli parantezsiz), backend böyle okur.
      .get('/products', { params, paramsSerializer: { indexes: null } })
      .then((data) => active && setResult({ key, data, error: null }))
      .catch((err) => active && setResult({ key, data: null, error: err.message }))
    return () => {
      active = false
    }
  }, [key, categoryId, sellerId, listKey, minPrice, maxPrice, sort, page, size])

  const retry = useCallback(() => setAttempt((n) => n + 1), [])

  if (result.key !== key) return { status: 'loading', data: null, error: null, retry }
  return { status: result.error ? 'error' : 'ready', data: result.data, error: result.error, retry }
}
