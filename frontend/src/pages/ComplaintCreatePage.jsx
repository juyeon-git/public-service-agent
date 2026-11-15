import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api.js'

const TITLE_MAX = 200
const CONTENT_MAX = 2000

export default function ComplaintCreatePage() {
  const navigate = useNavigate()

  const [serviceTypes, setServiceTypes] = useState([])

  // 신청인 검색
  const [keyword, setKeyword] = useState('')
  const [applicants, setApplicants] = useState(null) // null = 아직 검색 안 함
  const [applicant, setApplicant] = useState(null)   // 선택한 신청인

  // 입력값
  const [serviceTypeId, setServiceTypeId] = useState('')
  const [title, setTitle] = useState('')
  const [content, setContent] = useState('')

  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState(null)

  useEffect(() => {
    api('/service-types').then(setServiceTypes).catch((e) => setError(e.message))
  }, [])

  const searchApplicants = async (e) => {
    e.preventDefault()
    setError(null)
    try {
      setApplicants(await api(`/applicants?name=${encodeURIComponent(keyword)}`))
    } catch (err) {
      setError(err.message)
    }
  }

  const selectedType = serviceTypes.find((t) => String(t.id) === serviceTypeId)
  const canSubmit = applicant && serviceTypeId && title.trim() && content.trim() && !submitting

  const submit = async (e) => {
    e.preventDefault()
    setError(null)
    setSubmitting(true)
    try {
      const created = await api('/complaints', {
        method: 'POST',
        body: {
          applicantId: applicant.id,
          serviceTypeId: Number(serviceTypeId),
          title: title.trim(),
          content: content.trim(),
        },
      })
      navigate(`/complaints/${created.id}`) // 접수 성공 → 방금 만든 민원 상세로 이동
    } catch (err) {
      setError(`[${err.code}] ${err.message}`)
      setSubmitting(false)
    }
  }

  return (
    <section>
      <Link to="/complaints" className="back">← 목록으로</Link>
      <div className="page-title"><h2>민원 접수</h2></div>

      {/* 1. 신청인 */}
      <div className="card">
        <h3>1. 신청인</h3>
        {applicant ? (
          <div className="selected-applicant">
            <strong>{applicant.name}</strong>
            <span className="muted">{applicant.maskedPhone ?? '연락처 없음'}</span>
            <button type="button" className="btn-link" onClick={() => setApplicant(null)}>다시 선택</button>
          </div>
        ) : (
          <>
            <form className="search-row" onSubmit={searchApplicants}>
              <input
                value={keyword}
                onChange={(e) => setKeyword(e.target.value)}
                placeholder="신청인 이름 (예: 홍)"
              />
              <button className="btn btn-primary" disabled={!keyword.trim()}>검색</button>
            </form>

            {applicants && applicants.length === 0 && <p className="muted">검색 결과가 없습니다.</p>}
            {applicants && applicants.length > 0 && (
              <ul className="applicant-list">
                {applicants.map((a) => (
                  <li key={a.id}>
                    <button type="button" onClick={() => setApplicant(a)}>
                      <strong>{a.name}</strong>
                      <span className="muted">{a.maskedPhone ?? '연락처 없음'}</span>
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </>
        )}
      </div>

      {/* 2. 민원 내용 */}
      <form className="card" onSubmit={submit}>
        <h3>2. 민원 내용</h3>

        <div className="form-row">
          <label>
            업무 유형
            <select value={serviceTypeId} onChange={(e) => setServiceTypeId(e.target.value)}>
              <option value="">선택하세요</option>
              {serviceTypes.map((t) => (
                <option key={t.id} value={t.id}>{t.name} (처리기한 {t.slaDays}일)</option>
              ))}
            </select>
          </label>
          {selectedType && (
            <p className="hint">접수하면 처리기한이 <strong>{selectedType.slaDays}일 뒤</strong>로 자동 설정됩니다.</p>
          )}
        </div>

        <div className="form-row">
          <label>
            제목 <span className="muted">{title.length}/{TITLE_MAX}</span>
            <input value={title} maxLength={TITLE_MAX} onChange={(e) => setTitle(e.target.value)} />
          </label>
        </div>

        <div className="form-row">
          <label>
            내용 <span className="muted">{content.length}/{CONTENT_MAX}</span>
            <textarea rows={6} value={content} maxLength={CONTENT_MAX} onChange={(e) => setContent(e.target.value)} />
          </label>
        </div>

        {error && <p className="message error">{error}</p>}

        <div className="actions">
          <button className="btn btn-primary" disabled={!canSubmit}>
            {submitting ? '접수 중...' : '접수'}
          </button>
          {!applicant && <span className="muted">먼저 신청인을 선택하세요.</span>}
        </div>
      </form>
    </section>
  )
}
