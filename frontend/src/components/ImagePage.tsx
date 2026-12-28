import { useEffect, useState, type FormEvent } from 'react'
import Markdown from 'react-markdown'
import { askAboutImage } from '../api/client'

const MAX_BYTES = 5 * 1024 * 1024

export function ImagePage() {
  const [image, setImage] = useState<File | null>(null)
  const [preview, setPreview] = useState('')
  const [question, setQuestion] = useState('What does this error mean, and how do I fix it?')
  const [answer, setAnswer] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (!image) return
    const url = URL.createObjectURL(image)
    setPreview(url)
    return () => {
      URL.revokeObjectURL(url)
      setPreview('')
    }
  }, [image])

  function onImageSelected(file: File | undefined) {
    const tooLarge = file !== undefined && file.size > MAX_BYTES
    setError(tooLarge ? 'The image must be smaller than 5 MB.' : '')
    setAnswer('')
    setImage(file && !tooLarge ? file : null)
  }

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    if (!image) return
    setError('')
    setAnswer('')
    setBusy(true)
    try {
      setAnswer((await askAboutImage(image, question)).content)
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Something went wrong.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="ticket">
      <form onSubmit={onSubmit}>
        <h1>Ask about an image</h1>
        <label htmlFor="image">Choose a screenshot or diagram (PNG, JPEG or WebP). Hide passwords and keys first.</label>
        <input
          id="image"
          type="file"
          accept="image/png,image/jpeg,image/webp"
          disabled={busy}
          onChange={(event) => onImageSelected(event.target.files?.[0])}
        />
        {preview && <img className="preview" src={preview} alt="Selected file" />}
        <label htmlFor="image-question">Question about the image</label>
        <textarea
          id="image-question"
          rows={3}
          maxLength={2000}
          value={question}
          onChange={(event) => setQuestion(event.target.value)}
        />
        <div className="actions">
          <button type="submit" disabled={busy || !image || !question.trim()}>{busy ? 'Looking…' : 'Ask'}</button>
        </div>
        {error && <p className="error" role="alert">{error}</p>}
      </form>

      <div className="result message" aria-live="polite">
        {busy && <p className="muted">Looking at the image. A local model can take a minute or more.</p>}
        {!busy && !answer && <p className="muted">The answer will appear here.</p>}
        {answer && (
          <>
            <Markdown
              disallowedElements={['img']}
              components={{ a: ({ node: _node, ...props }) => <a {...props} target="_blank" rel="noreferrer noopener" /> }}
            >
              {answer}
            </Markdown>
            <p className="muted">AI-generated. Check it before acting on it.</p>
          </>
        )}
      </div>
    </section>
  )
}
