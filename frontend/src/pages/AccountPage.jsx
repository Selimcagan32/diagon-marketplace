import { useAuth } from '../auth/useAuth'

const ROLE_LABELS = {
  customer: 'Müşteri',
  seller: 'Satıcı',
  admin: 'Admin',
}

export function AccountPage() {
  const { user } = useAuth()
  const roles = user.roles.filter((role) => role in ROLE_LABELS).map((role) => ROLE_LABELS[role])

  return (
    <section>
      <h1>Hesabım</h1>
      <dl className="details">
        <dt>Ad</dt>
        <dd>{user.name}</dd>
        <dt>E-posta</dt>
        <dd>{user.email}</dd>
        <dt>Roller</dt>
        <dd>{roles.length > 0 ? roles.join(', ') : '-'}</dd>
      </dl>
    </section>
  )
}
