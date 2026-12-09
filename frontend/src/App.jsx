import { Route, Routes } from 'react-router'
import { RequireAuth } from './auth/RequireAuth'
import { useAuth } from './auth/useAuth'
import { Layout } from './components/Layout'
import { AccountPage } from './pages/AccountPage'
import { CartPage } from './pages/CartPage'
import { CategoryPage } from './pages/CategoryPage'
import { HomePage } from './pages/HomePage'
import { NotFoundPage } from './pages/NotFoundPage'
import { ProductPage } from './pages/ProductPage'
import { SellerPage } from './pages/SellerPage'

export default function App() {
  const { ready, error } = useAuth()

  if (!ready) return <p className="notice">Yükleniyor…</p>
  if (error) return <p className="notice notice-error">{error}</p>

  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<HomePage />} />
        <Route path="kategori/:slug" element={<CategoryPage />} />
        <Route path="urun/:id" element={<ProductPage />} />
        <Route path="sepet" element={<CartPage />} />
        <Route
          path="hesabim"
          element={
            <RequireAuth>
              <AccountPage />
            </RequireAuth>
          }
        />
        <Route
          path="satici"
          element={
            <RequireAuth role="seller">
              <SellerPage />
            </RequireAuth>
          }
        />
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}
