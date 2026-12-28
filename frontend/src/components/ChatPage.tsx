import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react'
import Markdown from 'react-markdown'
import {
  approveTool,
  deleteConversation,
  deleteDocument,
  listDocuments,
  loadHistory,
  rejectTool,
  streamChat,
  uploadDocument,
  uploadDocumentFile,
  type ChatMessage,
  type DocumentInfo,
} from '../api/client'
import { MicButton, ReadAloudButton } from './VoiceButtons'

const STORAGE_KEY = 'devmate.conversationId'

const EXAMPLES = ['Explain dependency injection', 'What is a Java record?', 'When should I use a database index?']

export function ChatPage() {
  const [messages, setMessages] = useState<ChatMessage[]>([])
  const [input, setInput] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [showDocs, setShowDocs] = useState(false)
  const [docTitle, setDocTitle] = useState('')
  const [docContent, setDocContent] = useState('')
  const [docStatus, setDocStatus] = useState('')
  const [docs, setDocs] = useState<DocumentInfo[]>([])
  // Kept in the browser, so a page refresh continues the same conversation
  const conversationId = useRef(localStorage.getItem(STORAGE_KEY))
  const abort = useRef<AbortController | null>(null)
  const list = useRef<HTMLDivElement>(null)
  const end = useRef<HTMLDivElement>(null)
  const stickToBottom = useRef(true)

  useEffect(() => {
    if (messages.length > 0 && stickToBottom.current) {
      end.current?.scrollIntoView?.({ block: 'end' })
    }
  }, [messages])

  useEffect(() => {
    if (!conversationId.current) return
    loadHistory(conversationId.current)
      // Do not overwrite a question that was sent while the history was loading
      .then((history) => setMessages((all) => (all.length === 0 ? history : all)))
      .catch(() => setError('Could not load your previous conversation.'))
  }, [])

  function newChat() {
    // There is no conversation list yet, so the old chat could not be opened again. Delete it.
    if (conversationId.current) void deleteConversation(conversationId.current).catch(() => {})
    localStorage.removeItem(STORAGE_KEY)
    conversationId.current = null
    setMessages([])
    setError('')
  }

  function onScroll() {
    const el = list.current
    if (!el) return
    stickToBottom.current = el.scrollHeight - el.scrollTop - el.clientHeight < 40
  }

  async function send(text: string) {
    const question = text.trim()
    if (!question || busy) return
    if (!conversationId.current) {
      conversationId.current = crypto.randomUUID()
      localStorage.setItem(STORAGE_KEY, conversationId.current)
    }
    const controller = new AbortController()
    abort.current = controller
    stickToBottom.current = true
    setError('')
    setInput('')
    setBusy(true)
    setMessages((all) => [...all, { role: 'user', text: question }, { role: 'assistant', text: '' }])
    try {
      await streamChat(
        conversationId.current,
        question,
        (chunk, citations, pendingApproval) =>
          setMessages((all) => {
            const last = all[all.length - 1]
            return [
              ...all.slice(0, -1),
              {
                ...last,
                text: last.text + chunk,
                citations: citations?.length ? citations : last.citations,
                pendingApproval: pendingApproval ?? last.pendingApproval,
              },
            ]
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

  async function refreshDocs() {
    try {
      setDocs(await listDocuments())
    } catch {
      // Ignore if backend is unavailable
    }
  }

  async function onUploadDoc(event: FormEvent) {
    event.preventDefault()
    if (!docTitle.trim() || !docContent.trim()) return
    setDocStatus('Indexing…')
    try {
      const info = await uploadDocument(docTitle.trim(), docContent.trim())
      setDocStatus(`Indexed "${info.title}" (${info.chunks} chunks).`)
      setDocTitle('')
      setDocContent('')
      void refreshDocs()
    } catch (cause) {
      setDocStatus(cause instanceof Error ? cause.message : 'Failed to index document.')
    }
  }

  async function onFileSelected(file: File | undefined) {
    if (!file) return
    setDocStatus(`Indexing ${file.name}…`)
    try {
      const info = await uploadDocumentFile(file)
      setDocStatus(`Indexed "${info.title}" (${info.chunks} chunks).`)
      void refreshDocs()
    } catch (cause) {
      setDocStatus(cause instanceof Error ? cause.message : 'Failed to index file.')
    }
  }

  async function onDeleteDoc(title: string) {
    try {
      await deleteDocument(title)
      setDocs((all) => all.filter((d) => d.title !== title))
      setDocStatus(`Deleted "${title}".`)
    } catch (cause) {
      setDocStatus(cause instanceof Error ? cause.message : 'Failed to delete document.')
    }
  }

  async function onApprovalDecision(index: number, id: string, approve: boolean) {
    try {
      const result = approve ? await approveTool(id) : await rejectTool(id)
      setMessages((all) =>
        all.map((msg, i) => (i === index ? { ...msg, pendingApproval: undefined, approvalStatus: result.message } : msg)),
      )
      if (approve && showDocs) void refreshDocs()
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Failed to process approval.')
    }
  }

  return (
    <section className="chat">
      <div className="chat-actions">
        <button
          type="button"
          className="secondary"
          onClick={() => {
            const next = !showDocs
            setShowDocs(next)
            if (next) void refreshDocs()
          }}
        >
          {showDocs ? 'Hide docs' : 'Add doc'}
        </button>
        {messages.length > 0 && (
          <button type="button" className="secondary" disabled={busy} onClick={newChat}>New chat</button>
        )}
      </div>
      {showDocs && (
        <form className="doc-form" onSubmit={(e) => void onUploadDoc(e)}>
          <input
            type="file"
            onChange={(e) => void onFileSelected(e.target.files?.[0])}
          />
          <input
            type="text"
            placeholder="Or paste title (e.g. deploy.md)"
            value={docTitle}
            onChange={(e) => setDocTitle(e.target.value)}
          />
          <textarea
            rows={3}
            placeholder="Paste documentation text or markdown..."
            value={docContent}
            onChange={(e) => setDocContent(e.target.value)}
          />
          <button type="submit" disabled={!docTitle.trim() || !docContent.trim()}>Index document</button>
          {docStatus && <p className="muted">{docStatus}</p>}
          {docs.length > 0 && (
            <ul className="doc-list">
              {docs.map((doc) => (
                <li key={doc.title}>
                  <span>{doc.title} ({doc.chunks} chunks)</span>
                  <button type="button" className="secondary" onClick={() => void onDeleteDoc(doc.title)}>Delete</button>
                </li>
              ))}
            </ul>
          )}
        </form>
      )}
      <div className="messages" ref={list} onScroll={onScroll}>
        {messages.length === 0 && (
          <div className="empty">
            <h1>What are you working on?</h1>
            <p>Ask a coding question. DevMate remembers what you said earlier in the chat.</p>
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
              <>
                <Markdown
                  disallowedElements={['img']}
                  components={{
                    a: ({ node: _node, ...props }) => <a {...props} target="_blank" rel="noreferrer noopener" />,
                  }}
                >
                  {message.text}
                </Markdown>
                {!(busy && index === messages.length - 1) && <ReadAloudButton text={message.text} />}
                {message.citations && message.citations.length > 0 && (
                  <p className="citations">Sources: {message.citations.join(', ')}</p>
                )}
                {message.pendingApproval && (
                  <div className="approval-box">
                    <p>{message.pendingApproval.description}</p>
                    <button
                      type="button"
                      onClick={() => void onApprovalDecision(index, message.pendingApproval!.id, true)}
                    >
                      Approve
                    </button>
                    <button
                      type="button"
                      className="secondary"
                      onClick={() => void onApprovalDecision(index, message.pendingApproval!.id, false)}
                    >
                      Reject
                    </button>
                  </div>
                )}
                {message.approvalStatus && <p className="muted">{message.approvalStatus}</p>}
              </>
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
        <MicButton
          onText={(text) => setInput((current) => (current.trim() ? `${current.trim()} ${text}` : text))}
          onError={setError}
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
