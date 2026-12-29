import { useEffect, useState } from 'react'
import { ChatPage } from './components/ChatPage'
import { DashboardPage } from './components/DashboardPage'
import { ImagePage } from './components/ImagePage'
import { ReviewPage } from './components/ReviewPage'
import { TicketPage } from './components/TicketPage'

type Page = 'chat' | 'bugs' | 'review' | 'image' | 'dashboard'

const currentPage = (): Page => {
  const name = window.location.hash.slice(1)
  return name === 'bugs' || name === 'review' || name === 'image' || name === 'dashboard' ? name : 'chat'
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
          <a href="#image" aria-current={page === 'image' ? 'page' : undefined}>Image</a>
          <a href="#dashboard" aria-current={page === 'dashboard' ? 'page' : undefined}>Dashboard</a>
        </nav>
      </header>
      {/* All pages stay mounted, so switching does not lose their contents */}
      <main hidden={page !== 'chat'}><ChatPage /></main>
      <main hidden={page !== 'bugs'}><TicketPage /></main>
      <main hidden={page !== 'review'}><ReviewPage /></main>
      <main hidden={page !== 'image'}><ImagePage /></main>
      <main hidden={page !== 'dashboard'}><DashboardPage active={page === 'dashboard'} /></main>
    </>
  )
}
