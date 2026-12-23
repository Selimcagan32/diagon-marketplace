import { Component } from 'react'
import { PageState } from './PageState'

// Sayfa çizilirken beklenmeyen bir hata olursa boş beyaz ekran yerine bu ekran çıkar. React'te bunu
// sadece sınıf bileşeni yapabilir. Yönlendirici de çökmüş olabileceği için düğmeler sayfayı baştan yükler.
export class ErrorBoundary extends Component {
  state = { failed: false }

  static getDerivedStateFromError() {
    return { failed: true }
  }

  render() {
    if (!this.state.failed) return this.props.children
    return (
      <main className="site-main">
        <PageState title="Bir şeyler ters gitti" message="Sayfa açılamadı. Yeniden deneyin ya da ana sayfaya dönün.">
          <button type="button" className="button button-primary" onClick={() => window.location.reload()}>
            Yeniden dene
          </button>
          <a href="/" className="button button-secondary">
            Ana sayfaya dön
          </a>
        </PageState>
      </main>
    )
  }
}
