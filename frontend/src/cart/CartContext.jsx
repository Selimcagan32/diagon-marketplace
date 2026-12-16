import { useCallback, useEffect, useMemo, useState } from 'react'
import { api } from '../api/client'
import { useAuth } from '../auth/useAuth'
import { CartContext } from './useCart'

// Misafir sepetinin kimliği tarayıcıda saklanır; sepetin kendisi sunucuda (Redis) durur.
const CART_ID_KEY = 'diagon.cartId'
const CART_ID_HEADER = 'X-Cart-Id'

const readCartId = () => localStorage.getItem(CART_ID_KEY)

// Misafirken her sepet isteği sepet kimliğini başlıkta taşır; giriş yapınca token yeter.
function cartConfig(authenticated) {
  const cartId = readCartId()
  return !authenticated && cartId ? { headers: { [CART_ID_HEADER]: cartId } } : {}
}

export function CartProvider({ children }) {
  const { ready, authenticated } = useAuth()
  const [state, setState] = useState({ status: 'loading', cart: null, error: null })

  const apply = useCallback(
    (cart) => {
      // Sunucu misafirin ilk eklemesinde yeni bir sepet kimliği üretir.
      if (!authenticated && cart.cartId) localStorage.setItem(CART_ID_KEY, cart.cartId)
      setState({ status: 'ready', cart, error: null })
      return cart
    },
    [authenticated],
  )

  // Girişten sonra misafir sepeti hesap sepetine katılır. Kimlik istekten önce silinir ki
  // aynı anda gelen ikinci bir yükleme sepeti iki kez katmasın; istek başarısız olursa geri yazılır.
  const load = useCallback(() => {
    const guestCartId = readCartId()
    let request
    if (authenticated && guestCartId) {
      localStorage.removeItem(CART_ID_KEY)
      request = api
        .post('/cart/merge', null, { headers: { [CART_ID_HEADER]: guestCartId } })
        .catch((err) => {
          localStorage.setItem(CART_ID_KEY, guestCartId)
          throw err
        })
    } else {
      request = api.get('/cart', cartConfig(authenticated))
    }
    return request
      .then(apply)
      .catch((err) => setState({ status: 'error', cart: null, error: err.message }))
  }, [authenticated, apply])

  useEffect(() => {
    if (ready) load()
  }, [ready, load])

  const addItem = useCallback(
    (variantId, quantity = 1) =>
      api.post('/cart/items', { variantId, quantity }, cartConfig(authenticated)).then(apply),
    [authenticated, apply],
  )

  const updateQuantity = useCallback(
    (variantId, quantity) =>
      api.put(`/cart/items/${variantId}`, { quantity }, cartConfig(authenticated)).then(apply),
    [authenticated, apply],
  )

  const removeItem = useCallback(
    (variantId) => api.delete(`/cart/items/${variantId}`, cartConfig(authenticated)).then(apply),
    [authenticated, apply],
  )

  // Sunucu boş cevap (204) döner; boş sepet yeniden okunur.
  const clear = useCallback(
    () => api.delete('/cart', cartConfig(authenticated)).then(load),
    [authenticated, load],
  )

  const value = useMemo(
    () => ({
      ...state,
      itemCount: state.cart?.totalQuantity ?? 0,
      reload: load,
      addItem,
      updateQuantity,
      removeItem,
      clear,
    }),
    [state, load, addItem, updateQuantity, removeItem, clear],
  )

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>
}
