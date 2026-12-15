import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { CAMPAIGNS } from '../catalog/campaigns'
import { useCategories } from '../catalog/useCategories'
import { ChevronLeft, ChevronRight, PauseIcon, PlayIcon } from './Icons'

const INTERVAL_MS = 6000

// Hareketi azaltmayı seçen kullanıcıda tabelalar kendiliğinden kaymaz.
const prefersReducedMotion = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches

// Ana sayfanın üstündeki kampanya tabelaları: 6 saniyede bir kendiliğinden kayar.
// Fare üstündeyken ya da klavyeyle içine girilince bekler; durdur düğmesiyle tamamen durur.
// Görünmeyen tabelalar "inert": bağlantılarına Tab ile gidilmez, ekran okuyucu okumaz.
export function CampaignCarousel() {
  const { status, bySlug } = useCategories()
  const slides = status === 'ready' ? CAMPAIGNS.filter((c) => bySlug.has(c.category)) : []

  const [current, setCurrent] = useState(0)
  const [playing, setPlaying] = useState(() => !prefersReducedMotion())
  const [holding, setHolding] = useState(false)

  const count = slides.length
  const index = count > 0 ? current % count : 0
  const running = playing && !holding && count > 1

  useEffect(() => {
    if (!running) return
    const timer = setInterval(() => setCurrent((i) => (i + 1) % count), INTERVAL_MS)
    return () => clearInterval(timer)
  }, [running, count])

  if (status === 'loading') return <div className="campaigns-skeleton" aria-hidden="true" />
  if (count === 0) return null

  const go = (next) => setCurrent((next + count) % count)

  return (
    <section
      className="campaigns"
      aria-roledescription="carousel"
      aria-label="Kampanyalar"
      onMouseEnter={() => setHolding(true)}
      onMouseLeave={() => setHolding(false)}
      onFocus={() => setHolding(true)}
      onBlur={(e) => {
        if (!e.currentTarget.contains(e.relatedTarget)) setHolding(false)
      }}
    >
      <div className="campaigns-viewport">
        <div className="campaigns-track" style={{ transform: `translateX(-${index * 100}%)` }}>
          {slides.map((slide, i) => (
            <div
              key={slide.category}
              className="campaign"
              role="group"
              aria-roledescription="tabela"
              aria-label={`${i + 1} / ${count}: ${slide.title}`}
              inert={i !== index}
            >
              <div className="campaign-text">
                <p className="campaign-eyebrow">{slide.eyebrow}</p>
                <h2 className="campaign-title">{slide.title}</h2>
                <p className="campaign-body">{slide.text}</p>
                <Link to={`/kategori/${slide.category}`} className="campaign-cta">
                  {slide.cta}
                  <ChevronRight />
                </Link>
              </div>
              <div className="campaign-window">
                <img src={slide.image} alt="" loading={i === 0 ? 'eager' : 'lazy'} width="480" height="640" />
              </div>
            </div>
          ))}
        </div>
      </div>

      {count > 1 && (
        <div className="campaigns-controls">
          <button
            type="button"
            className="campaigns-button"
            onClick={() => setPlaying((p) => !p)}
            aria-label={playing ? 'Tabelaları durdur' : 'Tabelaları oynat'}
          >
            {playing ? <PauseIcon /> : <PlayIcon />}
          </button>
          <button type="button" className="campaigns-button" onClick={() => go(index - 1)} aria-label="Önceki tabela">
            <ChevronLeft />
          </button>
          <ol className="campaigns-dots">
            {slides.map((slide, i) => (
              <li key={slide.category}>
                <button
                  type="button"
                  className="campaigns-dot"
                  onClick={() => go(i)}
                  aria-label={`${i + 1}. tabela: ${slide.eyebrow}`}
                  aria-current={i === index ? 'true' : undefined}
                />
              </li>
            ))}
          </ol>
          <button type="button" className="campaigns-button" onClick={() => go(index + 1)} aria-label="Sonraki tabela">
            <ChevronRight />
          </button>
        </div>
      )}
    </section>
  )
}
