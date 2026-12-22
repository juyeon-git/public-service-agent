import { useEffect, useState } from 'react'
import { api, formatDateTime } from '../api.js'
import { useAuth } from '../auth/AuthContext.jsx'

export default function DocumentsPage() {
  const { user } = useAuth()
  const isAdmin = user.role === 'ADMIN'

  const [documents, setDocuments] = useState([])
  const [error, setError] = useState(null)
  const [message, setMessage] = useState(null)
  const [indexing, setIndexing] = useState(false)

  // 검색 테스트
  const [query, setQuery] = useState('')
  const [results, setResults] = useState(null)
  const [searching, setSearching] = useState(false)

  const load = () => api('/documents').then(setDocuments).catch((e) => setError(e.message))
  useEffect(() => { load() }, [])

  const reindex = async () => {
    setError(null)
    setMessage(null)
    setIndexing(true)
    try {
      const r = await api('/documents/reindex', { method: 'POST' })
      setMessage(`색인 완료: 새로 색인 ${r.indexed}개(조각 ${r.chunks}개), 변경 없음 ${r.skipped}개, 삭제 ${r.removed}개`)
      load()
    } catch (e) {
      setError(`[${e.code}] ${e.message}`)
    } finally {
      setIndexing(false)
    }
  }

  const search = async (e) => {
    e.preventDefault()
    setError(null)
    setSearching(true)
    try {
      setResults(await api(`/documents/search?q=${encodeURIComponent(query)}&size=5`))
    } catch (err) {
      setError(`[${err.code}] ${err.message}`)
    } finally {
      setSearching(false)
    }
  }

  return (
    <section>
      <div className="page-title">
        <h2>업무 문서</h2>
        {isAdmin && (
          <button className="btn btn-primary" style={{ marginLeft: 'auto' }} onClick={reindex} disabled={indexing}>
            {indexing ? '색인 중...' : '문서 다시 색인'}
          </button>
        )}
      </div>

      {error && <p className="message error">{error}</p>}
      {message && <p className="message success">{message}</p>}

      <div className="card">
        <h3>색인된 문서 <span className="muted">(AI 업무지원이 검색하는 문서)</span></h3>
        {documents.length === 0 ? (
          <p className="muted">색인된 문서가 없습니다. 관리자가 "문서 다시 색인"을 눌러 주세요.</p>
        ) : (
          <table className="table">
            <thead>
              <tr><th>제목</th><th>파일</th><th>조각 수</th><th>색인 일시</th></tr>
            </thead>
            <tbody>
              {documents.map((d) => (
                <tr key={d.id}>
                  <td>{d.title}</td>
                  <td className="muted">{d.fileName}</td>
                  <td>{d.chunkCount}</td>
                  <td>{formatDateTime(d.updatedAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      <div className="card">
        <h3>검색 테스트 <span className="muted">(AI 없이 문서 검색 결과만 확인)</span></h3>
        <form className="search-row" style={{ maxWidth: 600 }} onSubmit={search}>
          <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="예: 반려할 수 있는 경우" />
          <button className="btn btn-primary" disabled={!query.trim() || searching}>
            {searching ? '검색 중...' : '검색'}
          </button>
        </form>
        {results && results.length === 0 && <p className="muted">관련 있는 문서 조각이 없습니다.</p>}
        {results?.map((r) => (
          <div key={r.chunkId} className="search-result">
            <div>
              <strong>{r.title} &gt; {r.section}</strong>
              <span className="muted small">
                {' '}· 최종 점수 {r.score.toFixed(3)} (의미 유사도 {r.similarity.toFixed(3)} + 단어 일치 {(r.score - r.similarity).toFixed(2)})
              </span>
            </div>
            <p>{r.content}</p>
          </div>
        ))}
      </div>
    </section>
  )
}
