import { useEffect, useState } from 'react'
import { ChatPage } from './components/ChatPage'
import { ReviewPage } from './components/ReviewPage'
import { TicketPage } from './components/TicketPage'

type Page = 'chat' | 'bugs' | 'review'

const currentPage = (): Page => {
  const name = window.location.hash.slice(1)
  return name === 'bugs' || name === 'review' ? name : 'chat'
}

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
          <a href="#review" aria-current={page === 'review' ? 'page' : undefined}>Code review</a>
        </nav>
      </header>
      {/* All pages stay mounted, so switching does not lose their contents */}
      <main hidden={page !== 'chat'}><ChatPage /></main>
      <main hidden={page !== 'bugs'}><TicketPage /></main>
      <main hidden={page !== 'review'}><ReviewPage /></main>
    </>
  )
}
