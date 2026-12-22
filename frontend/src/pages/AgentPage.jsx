import { useCallback, useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { api, formatDateTime } from '../api.js'

const EXAMPLES = [
  '지난달 처리 지연이 가장 많았던 부서는 어디야?',
  '지금 기한이 지났는데 처리 안 된 민원 알려줘',
  '8번 민원 처리 이력 요약해줘',
  '지난달 민원 처리 현황을 전월과 비교해서 요약해줘',
  '민원은 어떤 경우에 반려할 수 있어?',
  '도로 파손 신고는 긴급도를 어떻게 나눠?',
  '전기요금 이의신청은 언제까지 할 수 있어?',
]

// 화면에 보여줄 도구 이름
const TOOL_LABELS = {
  get_delay_statistics: '지연 통계 조회',
  get_overdue_complaints: '기한 초과 민원 조회',
  search_complaints: '민원 목록 조회',
  get_complaint_detail: '민원 상세 조회',
  search_documents: '업무 문서 검색',
  get_monthly_report_data: '월간 현황 조회',
}

// 다른 메뉴에 갔다 와도 마지막으로 보던 대화를 다시 열기 위한 값 (새로고침하면 초기화)
let lastConversationId = null

export default function AgentPage() {
  // 지금 보고 있는 대화방 번호는 주소(?c=5)에 둔다
  const [searchParams, setSearchParams] = useSearchParams()
  const conversationId = searchParams.get('c') ? Number(searchParams.get('c')) : null

  const [conversations, setConversations] = useState([])
  const [messages, setMessages] = useState([]) // { role, content, toolCalls?, error? }
  const [input, setInput] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const bottomRef = useRef(null)

  const openConversation = useCallback(
    (id) => setSearchParams(id ? { c: String(id) } : {}),
    [setSearchParams],
  )

  const loadConversations = useCallback(() => {
    api('/agent/conversations').then(setConversations).catch((e) => setError(e.message))
  }, [])

  // 처음 들어왔을 때: 대화 목록 + (주소에 대화방이 없으면) 마지막으로 보던 대화 열기
  useEffect(() => {
    loadConversations()
    if (!conversationId && lastConversationId) openConversation(lastConversationId)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  // 대화방이 바뀌면 그 대화 내용을 DB에서 불러온다
  useEffect(() => {
    lastConversationId = conversationId
    setError(null)
    if (!conversationId) {
      setMessages([])
      return
    }
    let ignore = false
    api(`/agent/conversations/${conversationId}/messages`)
      .then((list) => { if (!ignore) setMessages(list) })
      .catch((e) => { if (!ignore) setError(e.message) })
    return () => { ignore = true }
  }, [conversationId])

  // 새 메시지가 생기면 맨 아래로 스크롤
  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [messages, loading])

  const send = async (text) => {
    const question = text.trim()
    if (!question || loading) return

    setMessages((prev) => [...prev, { role: 'user', content: question }])
    setInput('')
    setLoading(true)
    try {
      // 이전 대화는 보내지 않는다. 서버가 DB에서 꺼내 AI에게 전달한다.
      const res = await api('/agent/chat', { method: 'POST', body: { conversationId, question } })
      setMessages((prev) => [
        ...prev,
        { role: 'assistant', content: res.answer, toolCalls: res.toolCalls, sources: res.sources },
      ])
      if (res.conversationId !== conversationId) {
        lastConversationId = res.conversationId
        // 새 대화방이 만들어졌으면 주소만 바꾸고, 화면의 메시지는 그대로 둔다
        setSearchParams({ c: String(res.conversationId) }, { replace: true })
      }
      loadConversations()
    } catch (e) {
      setMessages((prev) => [...prev, { role: 'assistant', content: `[${e.code}] ${e.message}`, error: true }])
    } finally {
      setLoading(false)
    }
  }

  const removeConversation = async (id) => {
    if (!window.confirm('이 대화를 삭제할까요?')) return
    try {
      await api(`/agent/conversations/${id}`, { method: 'DELETE' })
      if (id === conversationId) openConversation(null)
      loadConversations()
    } catch (e) {
      setError(e.message)
    }
  }

  const handleKeyDown = (e) => {
    // Enter = 보내기, Shift+Enter = 줄바꿈 (한글 조합 중 Enter는 무시)
    if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
      e.preventDefault()
      send(input)
    }
  }

  return (
    <section className="agent">
      <div className="page-title"><h2>AI 업무지원</h2></div>

      <div className="agent-layout">
        {/* 왼쪽: 내 대화 목록 */}
        <aside className="conversation-list card">
          <button className="btn btn-primary new-chat" onClick={() => openConversation(null)} disabled={loading}>
            + 새 대화
          </button>
          {conversations.length === 0 && <p className="muted small">아직 대화가 없습니다.</p>}
          <ul>
            {conversations.map((c) => (
              <li key={c.id} className={c.id === conversationId ? 'active' : ''}>
                <button className="conversation-item" onClick={() => openConversation(c.id)} disabled={loading}>
                  <span className="conversation-title">{c.title}</span>
                  <span className="muted small">{formatDateTime(c.updatedAt)}</span>
                </button>
                <button className="conversation-delete" title="삭제" onClick={() => removeConversation(c.id)} disabled={loading}>
                  ×
                </button>
              </li>
            ))}
          </ul>
        </aside>

        {/* 오른쪽: 대화 */}
        <div className="agent-main">
          <div className="chat card">
            {error && <p className="message error">{error}</p>}

            {messages.length === 0 && !error && (
              <div className="chat-empty">
                <p>민원 현황·처리 통계와 <strong>업무 처리 기준</strong>을 물어보세요. AI는 <strong>조회만</strong> 할 수 있습니다.</p>
                <div className="examples">
                  {EXAMPLES.map((q) => (
                    <button key={q} onClick={() => send(q)}>{q}</button>
                  ))}
                </div>
              </div>
            )}

            {messages.map((m, i) => (
              <div key={m.id ?? `new-${i}`} className={`bubble-row ${m.role}`}>
                <div className={`bubble ${m.role} ${m.error ? 'error' : ''}`}>
                  <p>{m.content}</p>
                  {m.sources?.length > 0 && (
                    <div className="sources">
                      <span className="muted">출처 문서 (눌러서 원문 보기)</span>
                      {m.sources.map((s, j) => (
                        <details key={j}>
                          <summary>
                            {s.title} &gt; {s.section}
                            <span className="muted small"> · 유사도 {s.similarity.toFixed(2)}</span>
                          </summary>
                          <p>{s.content}</p>
                        </details>
                      ))}
                    </div>
                  )}
                  {m.toolCalls?.length > 0 && (
                    <div className="tool-calls">
                      <span className="muted">사용한 데이터:</span>
                      {m.toolCalls.map((t, j) => (
                        <span key={j} className={`tool-chip ${t.success ? '' : 'failed'}`} title={t.arguments}>
                          {TOOL_LABELS[t.name] ?? t.name}
                        </span>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            ))}

            {loading && (
              <div className="bubble-row assistant">
                <div className="bubble assistant muted">데이터를 조회하고 답변을 만드는 중...</div>
              </div>
            )}
            <div ref={bottomRef} />
          </div>

          <div className="chat-input">
            <textarea
              rows={2}
              value={input}
              maxLength={1000}
              placeholder="질문을 입력하세요 (Enter: 보내기, Shift+Enter: 줄바꿈)"
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={handleKeyDown}
              disabled={loading}
            />
            <button className="btn btn-primary" onClick={() => send(input)} disabled={loading || !input.trim()}>
              보내기
            </button>
          </div>
          <p className="hint">AI 답변은 시스템 데이터를 조회해 만든 참고 자료입니다. 민원인 이름·민원 본문은 AI에게 전달되지 않습니다.</p>
        </div>
      </div>
    </section>
  )
}
