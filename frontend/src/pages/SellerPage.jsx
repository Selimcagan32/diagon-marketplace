import { PanelLayout } from '../components/PanelLayout'

const LINKS = [
  { to: '/satici', label: 'Genel bakış', end: true },
  { to: '/satici/siparisler', label: 'Siparişler' },
  { to: '/satici/urunler', label: 'Ürünler' },
]

// Satıcı panelinin iskeleti.
export function SellerPage() {
  return <PanelLayout id="seller-nav-title" title="Satıcı paneli" links={LINKS} />
}
