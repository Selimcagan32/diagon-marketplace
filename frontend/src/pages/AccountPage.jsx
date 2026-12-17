import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api/client'
import { AddressBook } from '../components/AddressBook'
import { SellerApplication } from '../components/SellerApplication'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const ROLE_LABELS = {
  customer: 'Müşteri',
  seller: 'Satıcı',
  admin: 'Yönetici',
}

export function AccountPage() {
  useDocumentTitle('Hesabım')
  const [profile, setProfile] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    let active = true
    api
      .get('/me')
      .then((data) => active && setProfile(data))
      .catch((err) => active && setError(err.message))
    return () => {
      active = false
    }
  }, [])

  if (error) return <p className="notice notice-error">{error}</p>
  if (!profile) return <p className="notice">Yükleniyor…</p>

  const fullName = [profile.firstName, profile.lastName].filter(Boolean).join(' ')
  const roles = profile.roles.map((role) => ROLE_LABELS[role] ?? role)

  return (
    <section>
      <h1 className="page-title">Hesabım</h1>
      <dl className="details">
        <dt>Ad</dt>
        <dd>{fullName || '-'}</dd>
        <dt>E-posta</dt>
        <dd>{profile.email}</dd>
        <dt>Roller</dt>
        <dd>{roles.length > 0 ? roles.join(', ') : '-'}</dd>
      </dl>
      <Link to="/hesabim/siparisler" className="button button-secondary account-orders">
        Siparişlerim
      </Link>
      <AddressBook />
      <SellerApplication />
    </section>
  )
}
