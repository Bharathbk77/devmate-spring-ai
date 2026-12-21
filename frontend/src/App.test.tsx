import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import { App } from './App'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  window.location.hash = ''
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
