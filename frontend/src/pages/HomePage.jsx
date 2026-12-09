import { useAuth } from '../auth/useAuth'

export function HomePage() {
  const { authenticated, user } = useAuth()

  return (
    <section>
      <h1>Diagon</h1>
      <p>{authenticated ? `Hoş geldin, ${user.name}.` : 'Çok satıcılı pazar yeri.'}</p>
    </section>
  )
}
