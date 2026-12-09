export function ErrorState({ title = 'Bir şeyler ters gitti', message, onRetry }) {
  return (
    <div className="state-box" role="alert">
      <h2>{title}</h2>
      {message && <p>{message}</p>}
      {onRetry && (
        <button type="button" className="button button-secondary" onClick={onRetry}>
          Tekrar dene
        </button>
      )}
    </div>
  )
}
