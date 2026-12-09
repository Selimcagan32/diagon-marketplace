import { useCallback, useEffect, useState } from 'react'
import { api } from '../api/client'

// Ürün listesini sayfa sayfa getirir; parametre değişince yeniden yükler.
// Cevap, hangi isteğe ait olduğunu gösteren anahtarla saklanır; anahtar
// güncel değilse liste "yükleniyor" sayılır.
export function useProducts({ categoryId, sort, page, size }) {
  const [attempt, setAttempt] = useState(0)
  const [result, setResult] = useState({ key: null, data: null, error: null })
  const key = [categoryId, sort, page, size, attempt].join('|')

  useEffect(() => {
    let active = true
    api
      .get('/products', { params: { categoryId, sort, page, size } })
      .then((data) => active && setResult({ key, data, error: null }))
      .catch((err) => active && setResult({ key, data: null, error: err.message }))
    return () => {
      active = false
    }
  }, [key, categoryId, sort, page, size])

  const retry = useCallback(() => setAttempt((n) => n + 1), [])

  if (result.key !== key) return { status: 'loading', data: null, error: null, retry }
  return { status: result.error ? 'error' : 'ready', data: result.data, error: result.error, retry }
}
