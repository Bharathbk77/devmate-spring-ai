import { useCallback, useEffect, useState } from 'react'
import { loadDashboard, type DashboardSummary } from '../api/client'

function formatNumber(value: number) {
  return value.toLocaleString()
}

function StatusBadge({ on, onLabel = 'ON', offLabel = 'OFF' }: { on: boolean; onLabel?: string; offLabel?: string }) {
  return <span className={`pill ${on ? 'ok' : 'off'}`}>{on ? onLabel : offLabel}</span>
}

function estimateCost(provider: string, input: number, output: number): { label: string; isFree: boolean } {
  if (provider === 'ollama' || provider === 'none') {
    return { label: '$0.00 (local)', isFree: true }
  }
  const rates: Record<string, [number, number]> = {
    'google-genai': [0.1, 0.4],
    anthropic: [3.0, 15.0],
    openai: [0.15, 0.6],
  }
  const [inRate, outRate] = rates[provider] ?? [0, 0]
  if (inRate === 0 && outRate === 0) {
    return { label: 'N/A', isFree: false }
  }
  const cost = (input * inRate + output * outRate) / 1_000_000
  return { label: `~$${cost < 0.01 && cost > 0 ? cost.toFixed(4) : cost.toFixed(2)} est.`, isFree: false }
}

export function DashboardPage({ active }: { active: boolean }) {
  const [data, setData] = useState<DashboardSummary | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const [autoRefresh, setAutoRefresh] = useState(false)
  const [updatedAt, setUpdatedAt] = useState('')

  const refresh = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      setData(await loadDashboard())
      setUpdatedAt(new Date().toLocaleTimeString())
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Could not load dashboard.')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    if (active) void refresh()
  }, [active, refresh])

  useEffect(() => {
    if (!active || !autoRefresh) return
    const timer = window.setInterval(() => {
      void refresh()
    }, 5000)
    return () => window.clearInterval(timer)
  }, [active, autoRefresh, refresh])

  const maxAgentSeconds = data ? Math.max(...data.agents.map((agent) => agent.avgSeconds), 0.01) : 1
  const inputPercent = data && data.tokens.total > 0 ? Math.round((data.tokens.input / data.tokens.total) * 100) : 0
  const outputPercent = data && data.tokens.total > 0 ? 100 - inputPercent : 0
  const cost = data ? estimateCost(data.chatProvider, data.tokens.input, data.tokens.output) : null

  return (
    <section className="dashboard">
      <div className="dash-header">
        <div>
          <h1>Dashboard</h1>
          <p className="muted">
            Live AI usage, agent timings, guardrails, and integrations since last restart.
            {updatedAt && ` Updated ${updatedAt}.`}
          </p>
        </div>
        <div className="dash-controls">
          {data && <StatusBadge on={data.status === 'UP'} onLabel={data.status} offLabel={data.status} />}
          <label className="auto-toggle">
            <input type="checkbox" checked={autoRefresh} onChange={(event) => setAutoRefresh(event.target.checked)} />
            Auto-refresh (5s)
          </label>
          <button type="button" className="secondary" onClick={() => void refresh()} disabled={loading}>
            {loading ? 'Refreshing…' : 'Refresh'}
          </button>
        </div>
      </div>

      {error && <p className="error" role="alert">{error}</p>}

      {!data && !error && <p className="muted">Loading dashboard…</p>}

      {data && (
        <>
          <div className="kpi-grid">
            <div className="kpi-card">
              <div className="kpi-top">
                <span className="muted kpi-label">Active AI</span>
                <span className={`pill ${cost?.isFree ? 'ok' : 'off'}`}>{cost?.label}</span>
              </div>
              <strong className="kpi-value">{data.chatProvider}</strong>
              <span className="muted kpi-sub">{data.chatModel} · Embed: {data.embeddingProvider}</span>
            </div>

            <div className="kpi-card">
              <span className="muted kpi-label">Tokens used</span>
              <strong className="kpi-value">{formatNumber(data.tokens.total)}</strong>
              {data.tokens.total > 0 && (
                <div className="split-bar" title={`Input ${inputPercent}% · Output ${outputPercent}%`}>
                  <div className="split-in" style={{ width: `${inputPercent}%` }} />
                  <div className="split-out" style={{ width: `${outputPercent}%` }} />
                </div>
              )}
              <span className="muted kpi-sub">
                In: {formatNumber(data.tokens.input)} ({inputPercent}%) · Out: {formatNumber(data.tokens.output)} ({outputPercent}%)
              </span>
            </div>

            <div className="kpi-card">
              <span className="muted kpi-label">Chat vs embed calls</span>
              <strong className="kpi-value">
                {formatNumber(data.chatCalls.count)} chat · {formatNumber(data.embeddingCalls.count)} embed
              </strong>
              <span className="muted kpi-sub">
                Chat avg: {data.chatCalls.avgSeconds}s (max {data.chatCalls.maxSeconds}s)
              </span>
              <span className="muted kpi-sub">
                Embed avg: {data.embeddingCalls.avgSeconds}s
              </span>
            </div>

            <div className="kpi-card">
              <span className="muted kpi-label">RAG knowledge base</span>
              <strong className="kpi-value">{formatNumber(data.documents)} {data.documents === 1 ? 'doc' : 'docs'}</strong>
              <span className="muted kpi-sub">{formatNumber(data.chunks)} indexed chunks</span>
            </div>
          </div>

          <p className="muted dash-note">
            Note: One chat question makes 1 embedding call (RAG search) + 1 chat call. Input tokens include the system prompt and tool definitions; output tokens include model thinking tokens when enabled.
          </p>

          <div className="dash-card">
            <h2>Code review agents</h2>
            {data.agents.length === 0 ? (
              <p className="muted">No code review runs yet. Run a review to see parallel agent timings here.</p>
            ) : (
              <div className="bar-list">
                {data.agents.map((agent) => (
                  <div className="bar-row" key={agent.name}>
                    <span className="bar-label">{agent.name}</span>
                    <div className="bar-track" aria-hidden="true">
                      <div
                        className="bar-fill"
                        style={{ width: `${Math.max(4, (agent.avgSeconds / maxAgentSeconds) * 100)}%` }}
                      />
                    </div>
                    <span className="bar-meta">
                      avg {agent.avgSeconds}s · max {agent.maxSeconds}s ({agent.count} {agent.count === 1 ? 'run' : 'runs'})
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="dash-two-col">
            <div className="dash-card">
              <h2>Guardrails &amp; approvals</h2>
              <div className="status-row">
                <span>AI rate limit</span>
                <strong>{data.requestsPerMinuteLimit} req/min</strong>
              </div>
              <div className="status-row">
                <span>Pending approvals</span>
                <strong>{data.approvals.pending}</strong>
              </div>
              <div className="status-row">
                <span>Recent outcomes</span>
                <span>
                  {data.approvals.approved} approved · {data.approvals.rejected} rejected · {data.approvals.failed} failed
                </span>
              </div>
              {data.tools.length > 0 && (
                <>
                  <h3>Tools used</h3>
                  {data.tools.map((tool) => (
                    <div className="status-row" key={tool.name}>
                      <code>{tool.name}</code>
                      <span className="muted">
                        {tool.count}× · avg {tool.avgSeconds}s
                      </span>
                    </div>
                  ))}
                </>
              )}
            </div>

            <div className="dash-card">
              <h2>Integrations</h2>
              <div className="status-row">
                <span>MCP server (/mcp)</span>
                <StatusBadge on={data.integrations.mcpServer} />
              </div>
              <div className="status-row">
                <span>MCP client</span>
                <StatusBadge on={data.integrations.mcpClient} />
              </div>
              <div className="status-row">
                <span>Gmail</span>
                <StatusBadge on={data.integrations.gmail} onLabel="Connected" offLabel="Off" />
              </div>
              <div className="status-row">
                <span>Grafana OTLP telemetry</span>
                <StatusBadge on={data.integrations.telemetry} />
              </div>
            </div>
          </div>
        </>
      )}
    </section>
  )
}
