import { Navigate } from 'react-router'
import { useResource } from '../api/useResource'
import { useAuth } from '../auth/useAuth'
import { AddressBook } from '../components/AddressBook'
import { ErrorState } from '../components/ErrorState'
import { PanelLayout } from '../components/PanelLayout'
import { SellerApplication } from '../components/SellerApplication'
import { PanelSkeleton } from '../components/Skeletons'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const LINKS = [
  { to: '/hesabim/siparisler', label: 'Siparişlerim' },
  { to: '/hesabim/adresler', label: 'Adreslerim' },
  { to: '/hesabim/bilgiler', label: 'Kullanıcı bilgilerim' },
]
const SELLER_APPLICATION_LINK = { to: '/hesabim/satici-basvurusu', label: 'Satıcı başvurusu' }

// Hesabım iskeleti: her bölümün kendi adresi var; /hesabim doğrudan siparişlere gider.
// Yönetici satıcı olamaz; ona satıcı başvurusu bölümü gösterilmez.
export function AccountPage() {
  const { hasRole } = useAuth()
  const links = hasRole('admin') ? LINKS : [...LINKS, SELLER_APPLICATION_LINK]
  return <PanelLayout id="account-nav-title" title="Hesabım" links={links} />
}

export function AddressesPage() {
  useDocumentTitle('Adreslerim')
  return (
    <>
      <h1 className="page-title">Adreslerim</h1>
      <AddressBook />
    </>
  )
}

export function ProfilePage() {
  useDocumentTitle('Kullanıcı bilgilerim')
  const { status, data: profile, error, retry } = useResource('/me')

  if (status === 'loading') return <PanelSkeleton panels={1} lines={4} />
  if (status === 'error') return <ErrorState message={error} onRetry={retry} />

  const fullName = [profile.firstName, profile.lastName].filter(Boolean).join(' ')

  return (
    <>
      <h1 className="page-title">Kullanıcı bilgilerim</h1>
      <dl className="details">
        <dt>Ad</dt>
        <dd>{fullName || '-'}</dd>
        <dt>E-posta</dt>
        <dd>{profile.email}</dd>
      </dl>
    </>
  )
}

export function SellerApplicationPage() {
  useDocumentTitle('Satıcı başvurusu')
  const { hasRole } = useAuth()
  if (hasRole('admin')) return <Navigate to="/hesabim" replace />
  return (
    <>
      <h1 className="page-title">Satıcı başvurusu</h1>
      <SellerApplication />
    </>
  )
}
