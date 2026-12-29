import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import { App } from './App'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  window.location.hash = ''
  localStorage.clear()
})

function stubResponse(body: BodyInit, status = 200) {
  const fetchStub = vi.fn(async () => new Response(body, { status }))
  vi.stubGlobal('fetch', fetchStub)
  return fetchStub
}

function ask(question: string) {
  fireEvent.change(screen.getByLabelText('Your question'), { target: { value: question } })
  fireEvent.click(screen.getByText('Send'))
}

test('joins streamed chunks, even when an event is split across network chunks', async () => {
  const parts = ['data:{"content":"Hello"}\n\ndata:{"con', 'tent":" world"}\n\n']
  const encoder = new TextEncoder()
  stubResponse(
    new ReadableStream({
      start(controller) {
        parts.forEach((part) => controller.enqueue(encoder.encode(part)))
        controller.close()
      },
    }),
  )
  render(<App />)
  ask('hi')
  expect(await screen.findByText('Hello world')).toBeTruthy()
})

test('shows the server error and keeps the question', async () => {
  stubResponse(JSON.stringify({ detail: 'The AI service is unavailable. Please try again.' }), 502)
  render(<App />)
  ask('my question')
  expect((await screen.findByRole('alert')).textContent).toContain('unavailable')
  expect((screen.getByLabelText('Your question') as HTMLTextAreaElement).value).toBe('my question')
})

test('shows the bug analysis', async () => {
  const fetchStub = stubResponse(
    JSON.stringify({
      title: 'Checkout fails',
      category: 'BACKEND',
      severity: 'HIGH',
      summary: 'Checkout returns 500.',
      possibleCause: 'Possibly a null cart.',
      suggestedFix: 'Check the cart lookup.',
      missingInformation: ['App version'],
    }),
  )
  window.location.hash = '#bugs'
  render(<App />)
  fireEvent.change(screen.getByLabelText(/Describe the bug/), { target: { value: 'broken' } })
  fireEvent.click(screen.getByText('Analyse'))
  expect(await screen.findByText('Checkout fails')).toBeTruthy()
  expect(screen.getByText('HIGH')).toBeTruthy()
  expect(screen.getByText('App version')).toBeTruthy()
  expect(fetchStub).toHaveBeenCalledWith('/api/tickets/analyze', expect.objectContaining({ body: '{"report":"broken"}' }))
})

test('shows the findings and the fix that was not approved', async () => {
  const fetchStub = stubResponse(
    JSON.stringify({
      bugs: [],
      security: [{ severity: 'CRITICAL', title: 'SQL injection', problem: 'The name is added to the query.' }],
      fix: { code: 'fixed code', explanation: 'Uses parameters.', approved: false, feedback: 'Close the statement', attempts: 2 },
    }),
  )
  window.location.hash = '#review'
  render(<App />)
  fireEvent.change(screen.getByLabelText(/Paste a class/), { target: { value: 'query()' } })
  fireEvent.click(screen.getByText('Review'))
  expect(await screen.findByText(/SQL injection/)).toBeTruthy()
  expect(screen.getByText('fixed code')).toBeTruthy()
  expect(screen.getByText(/Not approved by the checker agent/)).toBeTruthy()
  expect(screen.getByText(/Close the statement/)).toBeTruthy()
  expect(fetchStub).toHaveBeenCalledWith('/api/reviews', expect.objectContaining({ body: '{"code":"query()"}' }))
})

test('sends the image with the question and shows the answer', async () => {
  vi.stubGlobal('URL', Object.assign(URL, { createObjectURL: () => 'blob:preview', revokeObjectURL: () => {} }))
  const fetchStub = stubResponse(JSON.stringify({ content: 'A null pointer' }))
  window.location.hash = '#image'
  render(<App />)
  const image = new File(['png'], 'error.png', { type: 'image/png' })
  fireEvent.change(screen.getByLabelText(/Choose a screenshot/), { target: { files: [image] } })
  fireEvent.click(screen.getByText('Ask'))
  expect(await screen.findByText('A null pointer')).toBeTruthy()
  const [path, init] = fetchStub.mock.calls[0] as unknown as [string, RequestInit]
  expect(path).toBe('/api/images/ask')
  expect((init.body as FormData).get('image')).toBeTruthy()
  expect((init.body as FormData).get('question')).toContain('What does this error mean')
})

test('adds spoken words to the question', () => {
  let recognition!: { onresult: (event: unknown) => void; onend: () => void }
  vi.stubGlobal(
    'webkitSpeechRecognition',
    class {
      constructor() {
        recognition = this as unknown as typeof recognition
      }
      start() {}
      stop() {}
      abort() {}
    },
  )
  render(<App />)
  fireEvent.change(screen.getByLabelText('Your question'), { target: { value: 'Explain' } })
  fireEvent.click(screen.getByText('Speak'))
  act(() => {
    recognition.onresult({ results: [[{ transcript: 'Java records' }]] })
    recognition.onend()
  })
  expect((screen.getByLabelText('Your question') as HTMLTextAreaElement).value).toBe('Explain Java records')
  expect(screen.getByText('Speak')).toBeTruthy()
})

test('reads an answer aloud without its code', async () => {
  const speak = vi.fn()
  vi.stubGlobal('speechSynthesis', { speak, cancel: vi.fn() })
  vi.stubGlobal(
    'SpeechSynthesisUtterance',
    class {
      constructor(public text: string) {}
    },
  )
  localStorage.setItem('devmate.conversationId', 'old-id')
  stubResponse(JSON.stringify([{ role: 'assistant', text: 'Use **this**:\n```java\nint secret = 1;\n```' }]))
  render(<App />)
  fireEvent.click(await screen.findByText('Read aloud'))
  expect(speak.mock.calls[0][0].text).toContain('Use this')
  expect(speak.mock.calls[0][0].text).not.toContain('secret')
  expect(screen.getByText('Stop reading')).toBeTruthy()
})

test('keeps new typing if the in-flight request fails', async () => {
  let rejectFetch!: (reason?: unknown) => void
  vi.stubGlobal(
    'fetch',
    vi.fn(
      () =>
        new Promise<Response>((_resolve, reject) => {
          rejectFetch = reject
        }),
    ),
  )
  render(<App />)
  ask('first question')
  fireEvent.change(screen.getByLabelText('Your question'), { target: { value: 'next draft' } })
  rejectFetch(new TypeError('network error'))
  expect(await screen.findByRole('alert')).toBeTruthy()
  expect((screen.getByLabelText('Your question') as HTMLTextAreaElement).value).toBe('next draft')
})

test('opens links in AI answers in a new tab', async () => {
  const encoder = new TextEncoder()
  stubResponse(
    new ReadableStream({
      start(controller) {
        controller.enqueue(encoder.encode('data:{"content":"See [Spring AI](https://spring.io)"}\n\n'))
        controller.close()
      },
    }),
  )
  render(<App />)
  ask('link test')
  const link = await screen.findByRole('link', { name: 'Spring AI' })
  expect(link.getAttribute('target')).toBe('_blank')
  expect(link.getAttribute('rel')).toContain('noopener')
})

test('stops auto-scrolling when the user scrolls up mid-stream', async () => {
  const scrollIntoView = vi.fn()
  Element.prototype.scrollIntoView = scrollIntoView

  const encoder = new TextEncoder()
  let streamController!: ReadableStreamDefaultController<Uint8Array>
  stubResponse(
    new ReadableStream({
      start(controller) {
        streamController = controller
      },
    }),
  )

  const { container } = render(<App />)
  ask('stream test')
  const messagesEl = container.querySelector('.messages') as HTMLDivElement
  Object.defineProperty(messagesEl, 'scrollHeight', { value: 1000, configurable: true })
  Object.defineProperty(messagesEl, 'clientHeight', { value: 400, configurable: true })
  Object.defineProperty(messagesEl, 'scrollTop', { value: 100, writable: true, configurable: true })

  fireEvent.scroll(messagesEl)
  scrollIntoView.mockClear()

  streamController.enqueue(encoder.encode('data:{"content":"chunk"}\n\n'))
  expect(await screen.findByText('chunk')).toBeTruthy()
  expect(scrollIntoView).not.toHaveBeenCalled()
  streamController.close()
})

test('shows a clear message when the stream drops mid-answer', async () => {
  const encoder = new TextEncoder()
  stubResponse(
    new ReadableStream({
      start(controller) {
        controller.enqueue(encoder.encode('data:{"content":"partial"}\n\n'))
        controller.error(new TypeError('network error'))
      },
    }),
  )
  render(<App />)
  ask('drop test')
  expect((await screen.findByRole('alert')).textContent).toBe('Connection lost while receiving the answer. Please try again.')
})

test('shows the dashboard usage metrics and integrations', async () => {
  const fetchStub = stubResponse(
    JSON.stringify({
      status: 'UP',
      chatProvider: 'ollama',
      chatModel: 'qwen3:8b',
      embeddingProvider: 'ollama',
      documents: 3,
      chunks: 18,
      tokens: { input: 1200, output: 800, total: 2000 },
      chatCalls: { count: 3, avgSeconds: 11.77, maxSeconds: 37.3 },
      embeddingCalls: { count: 2, avgSeconds: 0.94, maxSeconds: 1.1 },
      agents: [
        { name: 'security reviewer', count: 2, avgSeconds: 37.3, maxSeconds: 40.1 },
        { name: 'bug reviewer', count: 2, avgSeconds: 18.8, maxSeconds: 20.0 },
      ],
      tools: [{ name: 'listIndexedDocuments', count: 3, avgSeconds: 0.12 }],
      approvals: { pending: 0, approved: 2, rejected: 1, failed: 0 },
      requestsPerMinuteLimit: 20,
      integrations: { mcpServer: true, mcpClient: false, gmail: false, telemetry: true },
    }),
  )
  window.location.hash = '#dashboard'
  render(<App />)
  expect(await screen.findByText('qwen3:8b · Embed: ollama')).toBeTruthy()
  expect(screen.getByText('$0.00 (local)')).toBeTruthy()
  expect(screen.getByText('2,000')).toBeTruthy()
  expect(screen.getByText('3 chat · 2 embed')).toBeTruthy()
  expect(screen.getByText('3 docs')).toBeTruthy()
  expect(screen.getByText('security reviewer')).toBeTruthy()
  expect(screen.getByText('listIndexedDocuments')).toBeTruthy()
  expect(screen.getByText('20 req/min')).toBeTruthy()
  expect(fetchStub).toHaveBeenCalledWith('/api/dashboard', expect.anything())
})

test('restores the previous conversation, and New chat deletes it', async () => {
  localStorage.setItem('devmate.conversationId', 'old-id')
  const fetchStub = stubResponse(JSON.stringify([{ role: 'user', text: 'earlier question' }]))
  render(<App />)
  expect(await screen.findByText('earlier question')).toBeTruthy()
  expect(fetchStub).toHaveBeenCalledWith('/api/chat/old-id', expect.anything())

  fireEvent.click(screen.getByText('New chat'))
  expect(screen.queryByText('earlier question')).toBeNull()
  expect(localStorage.getItem('devmate.conversationId')).toBeNull()
  expect(fetchStub).toHaveBeenLastCalledWith('/api/chat/old-id', { method: 'DELETE' })
})
