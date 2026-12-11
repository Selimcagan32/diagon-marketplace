import { useCallback, useEffect, useState } from 'react'
import { api } from './client'

// Tek bir GET isteğinin sonucunu getirir; adres değişince ya da retry çağrılınca yeniden yükler.
// Cevap, hangi isteğe ait olduğunu gösteren anahtarla saklanır; anahtar güncel değilse
// sonuç "yükleniyor" sayılır.
export function useResource(path) {
  const [attempt, setAttempt] = useState(0)
  const [result, setResult] = useState({ key: null, data: null, error: null, errorStatus: null })
  const key = `${path}|${attempt}`

  useEffect(() => {
    let active = true
    api
      .get(path)
      .then((data) => active && setResult({ key, data, error: null, errorStatus: null }))
      .catch((err) => active && setResult({ key, data: null, error: err.message, errorStatus: err.status ?? null }))
    return () => {
      active = false
    }
  }, [key, path])

  const retry = useCallback(() => setAttempt((n) => n + 1), [])

  if (result.key !== key) return { status: 'loading', data: null, error: null, errorStatus: null, retry }
  // errorStatus hatanın HTTP kodudur (ör. 404); sayfa "bulunamadı" ile diğer hataları ayırır.
  const { data, error, errorStatus } = result
  return { status: error ? 'error' : 'ready', data, error, errorStatus, retry }
}
