import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react'
import Markdown from 'react-markdown'
import { streamChat } from '../api/client'

interface Message {
  role: 'user' | 'assistant'
  text: string
}

const EXAMPLES = ['Explain dependency injection', 'What is a Java record?', 'When should I use a database index?']

export function ChatPage() {
  const [messages, setMessages] = useState<Message[]>([])
  const [input, setInput] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const abort = useRef<AbortController | null>(null)
  const list = useRef<HTMLDivElement>(null)
  const end = useRef<HTMLDivElement>(null)
  const stickToBottom = useRef(true)

  useEffect(() => {
    if (messages.length > 0 && stickToBottom.current) {
      end.current?.scrollIntoView?.({ block: 'end' })
    }
  }, [messages])

  function onScroll() {
    const el = list.current
    if (!el) return
    stickToBottom.current = el.scrollHeight - el.scrollTop - el.clientHeight < 40
  }

  async function send(text: string) {
    const question = text.trim()
    if (!question || busy) return
    const controller = new AbortController()
    abort.current = controller
    stickToBottom.current = true
    setError('')
    setInput('')
    setBusy(true)
    setMessages((all) => [...all, { role: 'user', text: question }, { role: 'assistant', text: '' }])
    try {
      await streamChat(
        question,
        (chunk) =>
          setMessages((all) => {
            const last = all[all.length - 1]
            return [...all.slice(0, -1), { ...last, text: last.text + chunk }]
          }),
        controller.signal,
      )
    } catch (cause) {
      if (!controller.signal.aborted) {
        setError(cause instanceof Error ? cause.message : 'Something went wrong.')
        setInput((current) => (current === '' ? question : current))
      }
    } finally {
      // Remove the answer bubble if nothing arrived
      setMessages((all) => (all.at(-1)?.text === '' ? all.slice(0, -1) : all))
      setBusy(false)
    }
  }

  function onSubmit(event: FormEvent) {
    event.preventDefault()
    void send(input)
  }

  function onKeyDown(event: KeyboardEvent) {
    if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) {
      event.preventDefault()
      void send(input)
    }
  }

  return (
    <section className="chat">
      <div className="messages" ref={list} onScroll={onScroll}>
        {messages.length === 0 && (
          <div className="empty">
            <h1>What are you working on?</h1>
            <p>Ask a coding question. Each question is answered on its own for now.</p>
            <div className="examples">
              {EXAMPLES.map((example) => (
                <button key={example} type="button" className="secondary" onClick={() => void send(example)}>
                  {example}
                </button>
              ))}
            </div>
          </div>
        )}
        {messages.map((message, index) => (
          <article key={index} className={`message ${message.role}`}>
            {message.role === 'user' ? (
              message.text
            ) : message.text ? (
              // Images are blocked so that an answer cannot make the browser call other sites
              <Markdown
                disallowedElements={['img']}
                components={{
                  a: ({ node: _node, ...props }) => <a {...props} target="_blank" rel="noreferrer noopener" />,
                }}
              >
                {message.text}
              </Markdown>
            ) : (
              <span className="muted">Thinking…</span>
            )}
          </article>
        ))}
        <div ref={end} />
      </div>

      {error && <p className="error" role="alert">{error}</p>}
      <form className="composer" onSubmit={onSubmit}>
        <label htmlFor="question" className="sr-only">Your question</label>
        <textarea
          id="question"
          rows={2}
          maxLength={8000}
          placeholder="Ask DevMate a question"
          value={input}
          onChange={(event) => setInput(event.target.value)}
          onKeyDown={onKeyDown}
        />
        {busy ? (
          <button type="button" onClick={() => abort.current?.abort()}>Stop</button>
        ) : (
          <button type="submit" disabled={!input.trim()}>Send</button>
        )}
      </form>
    </section>
  )
}
