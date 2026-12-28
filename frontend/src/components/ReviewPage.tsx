import { useState, type FormEvent } from 'react'
import { reviewCode, type CodeReview, type Finding } from '../api/client'

const EXAMPLE = `public User findUser(Connection db, String name) throws SQLException {
    Statement statement = db.createStatement();
    ResultSet rows = statement.executeQuery(
        "SELECT * FROM users WHERE name = '" + name + "'");
    rows.next();
    return new User(rows.getString("name"));
}`

function Findings({ title, findings }: { title: string; findings: Finding[] }) {
  return (
    <>
      <h2>{title}</h2>
      {findings.length === 0 && <p className="muted">Nothing found.</p>}
      {findings.map((finding, index) => (
        <div key={index}>
          <h3>
            <span className={`tag ${finding.severity.toLowerCase()}`}>{finding.severity}</span> {finding.title}
          </h3>
          <p>{finding.problem}</p>
        </div>
      ))}
    </>
  )
}

export function ReviewPage() {
  const [code, setCode] = useState('')
  const [review, setReview] = useState<CodeReview | null>(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    setError('')
    setReview(null)
    setBusy(true)
    try {
      setReview(await reviewCode(code))
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Something went wrong.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="ticket">
      <form onSubmit={onSubmit}>
        <h1>Review code</h1>
        <label htmlFor="code">Paste a class or method. Remove passwords and keys first.</label>
        <textarea
          id="code"
          className="code"
          rows={16}
          maxLength={8000}
          spellCheck={false}
          value={code}
          onChange={(event) => setCode(event.target.value)}
        />
        <div className="actions">
          <button type="submit" disabled={busy || !code.trim()}>{busy ? 'Reviewing…' : 'Review'}</button>
          <button type="button" className="secondary" disabled={busy} onClick={() => setCode(EXAMPLE)}>
            Use sample code
          </button>
        </div>
        {error && <p className="error" role="alert">{error}</p>}
      </form>

      <div className="result" aria-live="polite">
        {busy && <p className="muted">The agents are working. With a local model this can take a few minutes.</p>}
        {!busy && !review && <p className="muted">The review will appear here.</p>}
        {review && (
          <>
            <Findings title="Bugs" findings={review.bugs} />
            <Findings title="Security" findings={review.security} />
            {review.fix && (
              <>
                <h2>Proposed fix</h2>
                <p>
                  {review.fix.approved ? 'Approved by the checker agent' : 'Not approved by the checker agent'}
                  {` (attempt ${review.fix.attempts}).`}
                </p>
                {review.fix.feedback && <p>Still to change: {review.fix.feedback}</p>}
                <p>{review.fix.explanation}</p>
                <pre className="code">{review.fix.code}</pre>
              </>
            )}
            <p className="muted">AI-generated, and the code was not run. Test it before using it.</p>
          </>
        )}
      </div>
    </section>
  )
}
