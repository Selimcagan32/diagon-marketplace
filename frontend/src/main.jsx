import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router'
import { AuthProvider } from './auth/AuthContext'
import { CartProvider } from './cart/CartContext'
import { CategoriesProvider } from './catalog/CategoriesContext'
import { ErrorBoundary } from './components/ErrorBoundary'
import App from './App'
import './styles/fonts.css'
import './index.css'

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <ErrorBoundary>
      <AuthProvider>
        <CartProvider>
          <CategoriesProvider>
            <BrowserRouter>
              <App />
            </BrowserRouter>
          </CategoriesProvider>
        </CartProvider>
      </AuthProvider>
    </ErrorBoundary>
  </StrictMode>,
)
