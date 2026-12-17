import { useResource } from '../api/useResource'
import { AddressBook } from '../components/AddressBook'
import { ErrorState } from '../components/ErrorState'
import { PanelLayout } from '../components/PanelLayout'
import { SellerApplication } from '../components/SellerApplication'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const ROLE_LABELS = {
  customer: 'Müşteri',
  seller: 'Satıcı',
  admin: 'Yönetici',
}

const LINKS = [
  { to: '/hesabim/siparisler', label: 'Siparişlerim' },
  { to: '/hesabim/adresler', label: 'Adreslerim' },
  { to: '/hesabim/bilgiler', label: 'Kullanıcı bilgilerim' },
  { to: '/hesabim/satici-basvurusu', label: 'Satıcı başvurusu' },
]

// Hesabım iskeleti: her bölümün kendi adresi var; /hesabim doğrudan siparişlere gider.
export function AccountPage() {
  return <PanelLayout id="account-nav-title" title="Hesabım" links={LINKS} />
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

  if (status === 'loading') return <p className="notice">Yükleniyor…</p>
  if (status === 'error') return <ErrorState message={error} onRetry={retry} />

  const fullName = [profile.firstName, profile.lastName].filter(Boolean).join(' ')
  const roles = profile.roles.map((role) => ROLE_LABELS[role] ?? role)

  return (
    <>
      <h1 className="page-title">Kullanıcı bilgilerim</h1>
      <dl className="details">
        <dt>Ad</dt>
        <dd>{fullName || '-'}</dd>
        <dt>E-posta</dt>
        <dd>{profile.email}</dd>
        <dt>Roller</dt>
        <dd>{roles.length > 0 ? roles.join(', ') : '-'}</dd>
      </dl>
    </>
  )
}

export function SellerApplicationPage() {
  useDocumentTitle('Satıcı başvurusu')
  return (
    <>
      <h1 className="page-title">Satıcı başvurusu</h1>
      <SellerApplication />
    </>
  )
}
