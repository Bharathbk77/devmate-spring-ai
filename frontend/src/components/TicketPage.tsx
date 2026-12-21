import { useState, type FormEvent } from 'react'
import { analyzeTicket, type TicketAnalysis } from '../api/client'

const EXAMPLE = `After yesterday's release, checkout returns a 500 error for every customer.
java.lang.NullPointerException: Cannot invoke "Cart.getItems()" because "cart" is null
    at CheckoutService.pay(CheckoutService.java:42)`

export function TicketPage() {
  const [report, setReport] = useState('')
  const [analysis, setAnalysis] = useState<TicketAnalysis | null>(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    setError('')
    setAnalysis(null)
    setBusy(true)
    try {
      setAnalysis(await analyzeTicket(report))
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Something went wrong.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="ticket">
      <form onSubmit={onSubmit}>
        <h1>Analyse a bug report</h1>
        <label htmlFor="report">Describe the bug. You can include code or a stack trace.</label>
        <textarea
          id="report"
          rows={12}
          maxLength={20000}
          value={report}
          onChange={(event) => setReport(event.target.value)}
        />
        <div className="actions">
          <button type="submit" disabled={busy || !report.trim()}>{busy ? 'Analysing…' : 'Analyse'}</button>
          <button type="button" className="secondary" disabled={busy} onClick={() => setReport(EXAMPLE)}>
            Use an example
          </button>
        </div>
        {error && <p className="error" role="alert">{error}</p>}
      </form>

      <div className="result" aria-live="polite">
        {busy && <p className="muted">Reading the report. A local model can take about 30 seconds.</p>}
        {!busy && !analysis && <p className="muted">The analysis will appear here.</p>}
        {analysis && (
          <>
            <p className="tags">
              <span className={`tag ${analysis.severity.toLowerCase()}`}>{analysis.severity}</span>
              <span className="tag">{analysis.category}</span>
            </p>
            <h2>{analysis.title}</h2>
            <p>{analysis.summary}</p>
            <h3>Possible cause</h3>
            <p>{analysis.possibleCause}</p>
            <h3>Suggested fix</h3>
            <p>{analysis.suggestedFix}</p>
            {analysis.missingInformation.length > 0 && (
              <>
                <h3>Still needed from the reporter</h3>
                <ul>{analysis.missingInformation.map((item) => <li key={item}>{item}</li>)}</ul>
              </>
            )}
            <p className="muted">AI-generated. Check it before acting on it.</p>
          </>
        )}
      </div>
    </section>
  )
}
