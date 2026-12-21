import { useEffect, useState } from 'react'
import { ChatPage } from './components/ChatPage'
import { TicketPage } from './components/TicketPage'

type Page = 'chat' | 'bugs'

const currentPage = (): Page => (window.location.hash === '#bugs' ? 'bugs' : 'chat')

export function App() {
  const [page, setPage] = useState<Page>(currentPage)

  useEffect(() => {
    const update = () => setPage(currentPage())
    window.addEventListener('hashchange', update)
    return () => window.removeEventListener('hashchange', update)
  }, [])

  return (
    <>
      <header>
        <strong>DevMate</strong>
        <nav aria-label="Main">
          <a href="#chat" aria-current={page === 'chat' ? 'page' : undefined}>Chat</a>
          <a href="#bugs" aria-current={page === 'bugs' ? 'page' : undefined}>Bug analyser</a>
        </nav>
      </header>
      {/* Both pages stay mounted, so switching does not lose the chat or the report */}
      <main hidden={page !== 'chat'}><ChatPage /></main>
      <main hidden={page !== 'bugs'}><TicketPage /></main>
    </>
  )
}
