import { PanelLayout } from '../components/PanelLayout'

const LINKS = [
  { to: '/satici', label: 'Siparişler', end: true },
  { to: '/satici/urunler', label: 'Ürünler' },
]

// Satıcı panelinin iskeleti.
export function SellerPage() {
  return <PanelLayout id="seller-nav-title" title="Satıcı paneli" links={LINKS} />
}
