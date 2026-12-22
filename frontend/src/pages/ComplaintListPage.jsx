import { useEffect, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { api, formatDateTime } from '../api.js'
import { STATUSES } from '../constants.js'
import StatusBadge from '../components/StatusBadge.jsx'

const PAGE_SIZE = 20

// 페이지 번호 버튼: 현재 페이지 앞뒤로 최대 10개만 보여준다
function Pagination({ page, totalPages, onChange }) {
  if (totalPages <= 1) return null
  const start = Math.max(0, Math.min(page - 4, totalPages - 10))
  const pages = Array.from({ length: Math.min(10, totalPages) }, (_, i) => start + i)
  return (
    <div className="pagination">
      <button onClick={() => onChange(0)} disabled={page === 0}>«</button>
      <button onClick={() => onChange(page - 1)} disabled={page === 0}>‹</button>
      {pages.map((p) => (
        <button key={p} className={p === page ? 'active' : ''} onClick={() => onChange(p)}>{p + 1}</button>
      ))}
      <button onClick={() => onChange(page + 1)} disabled={page >= totalPages - 1}>›</button>
      <button onClick={() => onChange(totalPages - 1)} disabled={page >= totalPages - 1}>»</button>
      <span className="muted small">{page + 1} / {totalPages.toLocaleString()} 페이지</span>
    </div>
  )
}

export default function ComplaintListPage() {
  // 상태 필터는 주소(?status=RECEIVED)에 둔다 → 새로고침·뒤로가기해도 필터가 유지된다
  const [searchParams, setSearchParams] = useSearchParams()
  const status = searchParams.get('status') ?? ''
  const page = Number(searchParams.get('page') ?? 0)   // 페이지 번호도 주소에 둔다 (0부터)
  const navigate = useNavigate()

  // state: 값이 바뀌면 화면이 다시 그려진다
  const [complaints, setComplaints] = useState([])
  const [pageInfo, setPageInfo] = useState({ totalElements: 0, totalPages: 0, delayedCount: 0 })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  // effect: status가 바뀔 때마다 API를 다시 호출한다
  useEffect(() => {
    let ignore = false // 응답이 늦게 도착해 이전 필터 결과로 덮어쓰는 것을 막는다
    setLoading(true)
    setError(null)

    const query = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) })
    if (status) query.set('status', status)

    api(`/complaints?${query}`)
      .then((data) => {
        if (ignore) return
        setComplaints(data.content)
        setPageInfo({ totalElements: data.totalElements, totalPages: data.totalPages, delayedCount: data.delayedCount })
      })
      .catch((e) => { if (!ignore) setError(e.message) })
      .finally(() => { if (!ignore) setLoading(false) })

    return () => { ignore = true }
  }, [status, page])

  // 필터를 바꾸면 1페이지부터
  const changeFilter = (code) => setSearchParams(code ? { status: code } : {})
  const goPage = (p) => {
    const next = { page: String(p) }
    if (status) next.status = status
    setSearchParams(next)
  }

  return (
    <section>
      <div className="page-title">
        <h2>민원 목록</h2>
        <span className="summary">
          총 {pageInfo.totalElements.toLocaleString()}건 · 지연 <strong className="text-danger">{pageInfo.delayedCount.toLocaleString()}</strong>건
        </span>
        <Link to="/complaints/new" className="btn btn-primary">+ 민원 접수</Link>
      </div>

      <div className="filters">
        <button className={status === '' ? 'active' : ''} onClick={() => changeFilter('')}>전체</button>
        {STATUSES.map((s) => (
          <button key={s.code} className={status === s.code ? 'active' : ''} onClick={() => changeFilter(s.code)}>
            {s.label}
          </button>
        ))}
      </div>

      {error && <p className="message error">{error}</p>}
      {loading && <p className="message">불러오는 중...</p>}

      {!loading && !error && (
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>번호</th>
                <th>제목</th>
                <th>업무 유형</th>
                <th>신청인</th>
                <th>담당 부서</th>
                <th>담당자</th>
                <th>상태</th>
                <th>접수일시</th>
                <th>처리기한</th>
              </tr>
            </thead>
            <tbody>
              {complaints.length === 0 && (
                <tr><td colSpan={9} className="empty">조건에 맞는 민원이 없습니다.</td></tr>
              )}
              {complaints.map((c) => (
                <tr key={c.id} className="clickable" onClick={() => navigate(`/complaints/${c.id}`)}>
                  <td>{c.id}</td>
                  <td className="title-cell">
                    {c.title}
                    {c.delayed && <span className="badge badge-delayed">지연</span>}
                  </td>
                  <td>{c.serviceTypeName}</td>
                  <td>{c.applicantName}</td>
                  <td>{c.departmentName ?? <span className="muted">미배정</span>}</td>
                  <td>{c.assigneeName ?? <span className="muted">미배정</span>}</td>
                  <td><StatusBadge status={c.status} label={c.statusLabel} /></td>
                  <td>{formatDateTime(c.receivedAt)}</td>
                  <td className={c.delayed ? 'text-danger' : ''}>{formatDateTime(c.dueAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {!error && (
        <Pagination page={page} totalPages={pageInfo.totalPages} onChange={goPage} />
      )}
    </section>
  )
}
