export type Severity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL'

/** Matches the Java record TicketAnalysis. */
export interface TicketAnalysis {
  title: string
  category: string
  severity: Severity
  summary: string
  possibleCause: string
  suggestedFix: string
  missingInformation: string[]
}

/** Matches the Java record Finding. */
export interface Finding {
  severity: Severity
  title: string
  problem: string
}

/** Matches the Java record CodeReview. */
export interface CodeReview {
  bugs: Finding[]
  security: Finding[]
  fix: { code: string; explanation: string; approved: boolean; feedback: string; attempts: number } | null
}

/** Matches the Java record PendingApproval. */
export interface PendingApproval {
  id: string
  toolName: string
  description: string
}

/** Matches the Java record ApprovalResult. */
export interface ApprovalResult {
  status: 'APPROVED' | 'REJECTED' | 'FAILED'
  message: string
}

/** Matches the Java record ChatMessage. */
export interface ChatMessage {
  role: 'user' | 'assistant'
  text: string
  citations?: string[]
  pendingApproval?: PendingApproval
  approvalStatus?: string
}

/** Matches the Java record DocumentInfo. */
export interface DocumentInfo {
  title: string
  chunks: number
}

/** Matches the Java record DashboardSummary. */
export interface DashboardSummary {
  status: string
  chatProvider: string
  chatModel: string
  embeddingProvider: string
  documents: number
  chunks: number
  tokens: { input: number; output: number; total: number }
  chatCalls: { count: number; avgSeconds: number; maxSeconds: number }
  embeddingCalls: { count: number; avgSeconds: number; maxSeconds: number }
  agents: { name: string; count: number; avgSeconds: number; maxSeconds: number }[]
  tools: { name: string; count: number; avgSeconds: number }[]
  approvals: { pending: number; approved: number; rejected: number; failed: number }
  requestsPerMinuteLimit: number
  integrations: { mcpServer: boolean; mcpClient: boolean; gmail: boolean; telemetry: boolean }
}

/** The parts of Spring's ProblemDetail that the UI shows. */
interface ProblemDetail {
  detail?: string
  errors?: Record<string, string>
}

async function request(path: string, init: RequestInit): Promise<Response> {
  let response: Response
  try {
    response = await fetch(path, init)
  } catch (error) {
    if (init.signal?.aborted) throw error
    throw new Error('Cannot reach DevMate. Check that the server is running.')
  }
  if (!response.ok) {
    const problem: ProblemDetail = await response.json().catch(() => ({}))
    const fieldErrors = Object.values(problem.errors ?? {}).join('. ')
    throw new Error(fieldErrors || problem.detail || `Request failed (${response.status})`)
  }
  return response
}

function post(path: string, body: unknown, accept: string, signal?: AbortSignal): Promise<Response> {
  return request(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: accept },
    body: JSON.stringify(body),
    signal,
  })
}

export async function loadHistory(conversationId: string): Promise<ChatMessage[]> {
  const response = await request(`/api/chat/${conversationId}`, { headers: { Accept: 'application/json' } })
  return response.json()
}

export async function deleteConversation(conversationId: string): Promise<void> {
  await request(`/api/chat/${conversationId}`, { method: 'DELETE' })
}

export async function uploadDocument(title: string, content: string): Promise<DocumentInfo> {
  const response = await post('/api/docs', { title, content }, 'application/json')
  return response.json()
}

export async function uploadDocumentFile(file: File): Promise<DocumentInfo> {
  const formData = new FormData()
  formData.append('file', file)
  const response = await request('/api/docs/upload', { method: 'POST', body: formData })
  return response.json()
}

export async function listDocuments(): Promise<DocumentInfo[]> {
  const response = await request('/api/docs', { headers: { Accept: 'application/json' } })
  return response.json()
}

export async function deleteDocument(title: string): Promise<void> {
  await request(`/api/docs/${encodeURIComponent(title)}`, { method: 'DELETE' })
}

export async function approveTool(id: string): Promise<ApprovalResult> {
  const response = await request(`/api/tools/approvals/${id}/approve`, { method: 'POST' })
  return response.json()
}

export async function rejectTool(id: string): Promise<ApprovalResult> {
  const response = await request(`/api/tools/approvals/${id}/reject`, { method: 'POST' })
  return response.json()
}

export async function analyzeTicket(report: string): Promise<TicketAnalysis> {
  const response = await post('/api/tickets/analyze', { report }, 'application/json')
  return response.json()
}

export async function reviewCode(code: string): Promise<CodeReview> {
  const response = await post('/api/reviews', { code }, 'application/json')
  return response.json()
}

export async function askAboutImage(image: File, question: string): Promise<{ content: string }> {
  const formData = new FormData()
  formData.append('image', image)
  formData.append('question', question)
  const response = await request('/api/images/ask', { method: 'POST', body: formData })
  return response.json()
}

export async function loadDashboard(): Promise<DashboardSummary> {
  const response = await request('/api/dashboard', { headers: { Accept: 'application/json' } })
  return response.json()
}

/**
 * Calls onChunk for each piece of the answer. The browser's EventSource only supports GET,
 * so the server-sent events are read from the response body instead.
 */
export async function streamChat(
  conversationId: string,
  message: string,
  onChunk: (text: string, citations?: string[], pendingApproval?: PendingApproval) => void,
  signal: AbortSignal,
) {
  const response = await post(
    '/api/chat/stream',
    { conversationId, message },
    'text/event-stream, application/problem+json',
    signal,
  )
  if (!response.body) throw new Error('The server sent an empty response.')

  const reader = response.body.pipeThrough(new TextDecoderStream()).getReader()
  let buffer = ''
  while (true) {
    let readResult: ReadableStreamReadResult<string>
    try {
      readResult = await reader.read()
    } catch (error) {
      if (signal.aborted) throw error
      throw new Error('Connection lost while receiving the answer. Please try again.')
    }
    const { done, value } = readResult
    if (done) return
    buffer += value
    // A network chunk can end in the middle of an event, so keep the last part for later
    const events = buffer.split('\n\n')
    buffer = events.pop() ?? ''
    for (const event of events) {
      const data = event
        .split('\n')
        .filter((line) => line.startsWith('data:'))
        .map((line) => line.slice(5))
        .join('\n')
      if (data) {
        const parsed = JSON.parse(data) as { content: string; citations?: string[]; pendingApproval?: PendingApproval }
        onChunk(parsed.content, parsed.citations, parsed.pendingApproval)
      }
    }
  }
}
