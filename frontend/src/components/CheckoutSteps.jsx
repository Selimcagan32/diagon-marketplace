import { CheckIcon } from './Icons'

const STEPS = [
  { key: 'adres', label: 'Adres' },
  { key: 'ozet', label: 'Özet' },
  { key: 'odeme', label: 'Ödeme' },
  { key: 'sonuc', label: 'Sonuç' },
]

// Ödeme akışının numaralı adım çubuğu: geçilen adımlar onay işaretiyle, bulunulan adım koyu daireyle gösterilir.
export function CheckoutSteps({ current }) {
  const currentIndex = STEPS.findIndex((step) => step.key === current)

  return (
    <nav aria-label="Ödeme adımları" className="checkout-steps">
      <ol>
        {STEPS.map((step, i) => {
          const state = i < currentIndex ? 'done' : i === currentIndex ? 'current' : 'todo'
          return (
            <li key={step.key} className={`checkout-step is-${state}`} aria-current={state === 'current' ? 'step' : undefined}>
              <span className="checkout-step-number" aria-hidden="true">
                {state === 'done' ? <CheckIcon /> : i + 1}
              </span>
              <span className="checkout-step-label">
                <span className="visually-hidden">
                  Adım {i + 1}{state === 'done' ? ', tamamlandı' : ''}:{' '}
                </span>
                {step.label}
              </span>
            </li>
          )
        })}
      </ol>
    </nav>
  )
}
