import { Navigate, Route, Routes } from 'react-router'
import { RequireAuth } from './auth/RequireAuth'
import { useAuth } from './auth/useAuth'
import { Layout } from './components/Layout'
import { AccountPage, AddressesPage, ProfilePage, SellerApplicationPage } from './pages/AccountPage'
import { AdminCategoriesPage } from './pages/AdminCategoriesPage'
import { AdminOrdersPage } from './pages/AdminOrdersPage'
import { AdminOverviewPage } from './pages/AdminOverviewPage'
import { AdminProductsPage } from './pages/AdminProductsPage'
import { AdminSellerApplicationPage } from './pages/AdminSellerApplicationPage'
import { AdminStoresPage } from './pages/AdminStoresPage'
import { AdminPage } from './pages/AdminPage'
import { AdminSellersPage } from './pages/AdminSellersPage'
import { CartPage } from './pages/CartPage'
import { CategoryPage } from './pages/CategoryPage'
import { CheckoutPage } from './pages/CheckoutPage'
import { HomePage } from './pages/HomePage'
import { InfoPage } from './pages/InfoPage'
import { NotFoundPage } from './pages/NotFoundPage'
import { OrderDetailPage } from './pages/OrderDetailPage'
import { OrdersPage } from './pages/OrdersPage'
import { PaymentPage } from './pages/PaymentPage'
import { PaymentResultPage } from './pages/PaymentResultPage'
import { ProductPage } from './pages/ProductPage'
import { SearchPage } from './pages/SearchPage'
import { SellerOrdersPage } from './pages/SellerOrdersPage'
import { SellerOverviewPage } from './pages/SellerOverviewPage'
import { SellerStorePage } from './pages/SellerStorePage'
import { SellerPage } from './pages/SellerPage'
import { SellerProductEditPage, SellerProductNewPage } from './pages/SellerProductFormPage'
import { SellerProductsPage } from './pages/SellerProductsPage'
import { StorePage } from './pages/StorePage'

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
        <Route path="magaza/:slug" element={<StorePage />} />
        <Route path="arama" element={<SearchPage />} />
        <Route path="sepet" element={<CartPage />} />
        <Route path="hakkimizda" element={<InfoPage page="hakkimizda" key="hakkimizda" />} />
        <Route path="iletisim" element={<InfoPage page="iletisim" key="iletisim" />} />
        <Route path="yardim" element={<InfoPage page="yardim" key="yardim" />} />
        <Route path="satici-ol" element={<InfoPage page="satici-ol" key="satici-ol" />} />
        <Route path="kvkk" element={<InfoPage page="kvkk" key="kvkk" />} />
        <Route path="mesafeli-satis" element={<InfoPage page="mesafeli-satis" key="mesafeli-satis" />} />
        <Route path="on-bilgilendirme" element={<InfoPage page="on-bilgilendirme" key="on-bilgilendirme" />} />
        <Route
          path="odeme"
          element={
            <RequireAuth>
              <CheckoutPage />
            </RequireAuth>
          }
        />
        <Route
          path="odeme/:orderId"
          element={
            <RequireAuth>
              <PaymentPage />
            </RequireAuth>
          }
        />
        <Route
          path="odeme/:orderId/sonuc"
          element={
            <RequireAuth>
              <PaymentResultPage />
            </RequireAuth>
          }
        />
        <Route
          path="hesabim"
          element={
            <RequireAuth>
              <AccountPage />
            </RequireAuth>
          }
        >
          {/* /hesabim doğrudan siparişlere gider. */}
          <Route index element={<Navigate to="siparisler" replace />} />
          <Route path="siparisler" element={<OrdersPage />} />
          <Route path="siparisler/:id" element={<OrderDetailPage />} />
          <Route path="adresler" element={<AddressesPage />} />
          <Route path="bilgiler" element={<ProfilePage />} />
          <Route path="satici-basvurusu" element={<SellerApplicationPage />} />
        </Route>
        <Route
          path="satici"
          element={
            <RequireAuth role="seller">
              <SellerPage />
            </RequireAuth>
          }
        >
          <Route index element={<SellerOverviewPage />} />
          <Route path="siparisler" element={<SellerOrdersPage />} />
          <Route path="magaza" element={<SellerStorePage />} />
          <Route path="urunler" element={<SellerProductsPage />} />
          <Route path="urunler/yeni" element={<SellerProductNewPage />} />
          <Route path="urunler/:id" element={<SellerProductEditPage />} />
        </Route>
        <Route
          path="admin"
          element={
            <RequireAuth role="admin">
              <AdminPage />
            </RequireAuth>
          }
        >
          <Route index element={<AdminOverviewPage />} />
          <Route path="magazalar" element={<AdminStoresPage />} />
          <Route path="urunler" element={<AdminProductsPage />} />
          <Route path="siparisler" element={<AdminOrdersPage />} />
          <Route path="basvurular" element={<AdminSellersPage />} />
          <Route path="basvurular/:id" element={<AdminSellerApplicationPage />} />
          <Route path="kategoriler" element={<AdminCategoriesPage />} />
        </Route>
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}
