import { Link } from 'react-router'
import { Breadcrumbs } from '../components/Breadcrumbs'
import { INFO_PAGES } from '../info/pages'
import { useDocumentTitle } from '../utils/useDocumentTitle'

// Hakkımızda, Yardım, KVKK gibi düz metin sayfaları; içerik info/pages.js'ten gelir.
export function InfoPage({ page }) {
  const content = INFO_PAGES[page]
  useDocumentTitle(content.title)

  return (
    <>
      <Breadcrumbs items={[{ label: 'Ana sayfa', to: '/' }, { label: content.title }]} />
      <article className="info-page">
        <header className="info-header">
          <h1 className="page-title">{content.title}</h1>
          <p className="info-intro">{content.intro}</p>
        </header>

        {content.sections.map((section) => (
          <section key={section.heading} id={section.id} className="info-section">
            <h2>{section.heading}</h2>
            {section.paragraphs?.map((text) => (
              <p key={text}>{text}</p>
            ))}
            {section.steps && (
              <ol className="info-steps">
                {section.steps.map((step) => (
                  <li key={step}>{step}</li>
                ))}
              </ol>
            )}
            {section.faq && (
              <div className="info-faq">
                {section.faq.map((item) => (
                  <details key={item.q}>
                    <summary>{item.q}</summary>
                    <p>{item.a}</p>
                  </details>
                ))}
              </div>
            )}
          </section>
        ))}

        {content.action && (
          <Link to={content.action.to} className="button">
            {content.action.label}
          </Link>
        )}
      </article>
    </>
  )
}
