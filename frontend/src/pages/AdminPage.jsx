import { PanelLayout } from '../components/PanelLayout'

const LINKS = [
  { to: '/admin', label: 'Genel bakış', end: true },
  { to: '/admin/magazalar', label: 'Mağazalar' },
  { to: '/admin/urunler', label: 'Ürünler' },
  { to: '/admin/siparisler', label: 'Siparişler' },
  { to: '/admin/basvurular', label: 'Satıcı başvuruları' },
  { to: '/admin/kategoriler', label: 'Kategoriler' },
]

// Yönetim panelinin iskeleti.
export function AdminPage() {
  return <PanelLayout id="admin-nav-title" title="Yönetim paneli" links={LINKS} />
}
