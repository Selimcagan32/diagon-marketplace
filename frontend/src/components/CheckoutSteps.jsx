import { ChevronRight } from './Icons'
import { Plate } from './Plate'

const STEPS = [
  { key: 'adres', label: 'Adres' },
  { key: 'ozet', label: 'Özet' },
  { key: 'odeme', label: 'Ödeme' },
  { key: 'sonuc', label: 'Sonuç' },
]

// Ödeme akışının adımları; bulunulan adım altın levhayla işaretlenir.
export function CheckoutSteps({ current }) {
  return (
    <nav aria-label="Ödeme adımları" className="breadcrumbs checkout-steps">
      <ol>
        {STEPS.map((step, i) => (
          <li key={step.key}>
            <Plate size="sm" current={step.key === current}>
              <span className="visually-hidden">Adım {i + 1}: </span>
              {step.label}
            </Plate>
            {i < STEPS.length - 1 && <ChevronRight className="breadcrumbs-sep" />}
          </li>
        ))}
      </ol>
    </nav>
  )
}
