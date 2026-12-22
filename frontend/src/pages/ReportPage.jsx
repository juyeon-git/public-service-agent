import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api, formatDateTime } from '../api.js'

function lastMonth() {
  const d = new Date()
  d.setDate(1)
  d.setMonth(d.getMonth() - 1)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

const fmtDays = (v) => (v == null ? '-' : `${v}일`)

// 전월 대비 증감 표시: +2, -1, 0
function diff(current, previous, unit = '') {
  const d = Math.round((current - previous) * 10) / 10
  if (d === 0) return '전월과 같음'
  return `전월 대비 ${d > 0 ? '+' : ''}${d}${unit}`
}

// 보고서를 마크다운 글로 만들기 (다운로드용)
function toMarkdown(report) {
  const { data, aiAnalysis } = report
  const s = data.summary
  const statTable = (items) => [
    '| 구분 | 접수 | 지연 | 지연율 | 평균 처리 |',
    '|---|---|---|---|---|',
    ...items.map((i) => `| ${i.name ?? '미배정'} | ${i.totalCount} | ${i.delayedCount} | ${i.delayRate}% | ${fmtDays(i.avgProcessingDays)} |`),
  ].join('\n')
  return [
    `# ${data.month} 민원 처리 현황 보고서`,
    '',
    `- 기간: ${data.from} ~ ${data.to} (종료일 미포함, 접수일 기준)`,
    `- 작성: ${report.generatedBy} / ${formatDateTime(report.generatedAt)}`,
    '',
    '## 1. 처리 현황',
    `- 접수 ${s.totalCount}건 / 완료 ${s.completedCount}건 / 반려 ${s.rejectedCount}건 / 미완료 ${s.openCount}건`,
    `- 지연 ${s.delayedCount}건 (지연율 ${s.delayRate}%), 평균 처리 ${fmtDays(s.avgProcessingDays)}`,
    '',
    '## 2. 부서별 지연 현황',
    statTable(data.byDepartment),
    '',
    '## 3. 업무 유형별 지연 현황',
    statTable(data.byServiceType),
    '',
    '## 4. 기한 초과 미완료 민원 (이 달 접수 민원 중, 작성 시점 기준)',
    ...(data.overdueNow.length === 0
      ? ['- 없음']
      : data.overdueNow.map((c) => `- #${c.id} ${c.title} / ${c.department} / ${c.assignee} / 기한 ${formatDateTime(c.dueAt)}`)),
    '',
    '## 5. 분석 의견 (AI 작성, 담당자 검토 필요)',
    aiAnalysis ?? '- (AI 의견 없음)',
    ...(report.aiWarnings?.length ? ['', '> 자동 검증 경고: ' + report.aiWarnings.join(', ')] : []),
    '',
  ].join('\n')
}

function StatTable({ items }) {
  if (items.length === 0) return <p className="muted">해당 기간 데이터가 없습니다.</p>
  return (
    <table className="table report-table">
      <thead>
        <tr><th>구분</th><th>접수</th><th>지연</th><th>지연율</th><th>평균 처리</th></tr>
      </thead>
      <tbody>
        {items.map((i) => (
          <tr key={i.name ?? 'none'}>
            <td>{i.name ?? '미배정'}</td>
            <td>{i.totalCount}</td>
            <td className={i.delayedCount ? 'text-danger' : ''}>{i.delayedCount}</td>
            <td>{i.delayRate}%</td>
            <td>{fmtDays(i.avgProcessingDays)}</td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}

export default function ReportPage() {
  const [month, setMonth] = useState(lastMonth())
  const [report, setReport] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)

  const generate = async () => {
    setError(null)
    setLoading(true)
    try {
      setReport(await api(`/reports/monthly?month=${month}`, { method: 'POST' }))
    } catch (e) {
      setError(`[${e.code}] ${e.message}`)
    } finally {
      setLoading(false)
    }
  }

  const download = () => {
    const blob = new Blob([toMarkdown(report)], { type: 'text/markdown;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `민원처리현황_${report.data.month}.md`
    a.click()
    URL.revokeObjectURL(url)
  }

  const s = report?.data.summary
  const p = report?.data.previousSummary

  return (
    <section>
      <div className="page-title no-print">
        <h2>월간 보고서</h2>
        <label className="month-picker">
          대상 월
          <input type="month" value={month} onChange={(e) => setMonth(e.target.value)} />
        </label>
        <button className="btn btn-primary" onClick={generate} disabled={loading || !month}>
          {loading ? '작성 중... (AI 의견 포함 최대 1분)' : '보고서 생성'}
        </button>
      </div>

      {error && <p className="message error no-print">{error}</p>}
      {!report && !loading && (
        <p className="muted no-print">대상 월을 고르고 "보고서 생성"을 누르세요. 숫자는 DB에서 계산하고, 분석 의견만 AI가 작성합니다.</p>
      )}

      {report && (
        <>
          <div className="actions no-print" style={{ marginBottom: '1rem' }}>
            <button className="btn btn-primary" onClick={() => window.print()}>인쇄 / PDF 저장</button>
            <button className="btn btn-primary" onClick={download}>마크다운 다운로드</button>
          </div>

          <article className="card report">
            <h1>{report.data.month} 민원 처리 현황 보고서</h1>
            <p className="muted">
              기간 {report.data.from} ~ {report.data.to} (종료일 미포함, 접수일 기준) · 작성 {report.generatedBy} ·{' '}
              {formatDateTime(report.generatedAt)}
            </p>

            <h2>1. 처리 현황</h2>
            <div className="stat-cards">
              <div className="stat-card">
                <span className="stat-label">접수</span>
                <span className="stat-value">{s.totalCount}<small>건</small></span>
                <span className="muted small">{diff(s.totalCount, p.totalCount, '건')}</span>
              </div>
              <div className="stat-card">
                <span className="stat-label">완료 / 반려 / 미완료</span>
                <span className="stat-value">{s.completedCount} / {s.rejectedCount} / {s.openCount}</span>
              </div>
              <div className="stat-card">
                <span className="stat-label">지연 (지연율)</span>
                <span className="stat-value text-danger">{s.delayedCount}<small>건 ({s.delayRate}%)</small></span>
                <span className="muted small">{diff(s.delayRate, p.delayRate, '%p')}</span>
              </div>
              <div className="stat-card">
                <span className="stat-label">평균 처리 일수</span>
                <span className="stat-value">{s.avgProcessingDays ?? '-'}<small>일</small></span>
              </div>
            </div>

            <h2>2. 부서별 지연 현황</h2>
            <StatTable items={report.data.byDepartment} />

            <h2>3. 업무 유형별 지연 현황</h2>
            <StatTable items={report.data.byServiceType} />

            <h2>4. 기한 초과 미완료 민원 <span className="muted small">(이 달 접수 민원 중, 작성 시점 기준)</span></h2>
            {report.data.overdueNow.length === 0 ? (
              <p className="muted">없음</p>
            ) : (
              <table className="table report-table">
                <thead>
                  <tr><th>번호</th><th>제목</th><th>부서</th><th>담당자</th><th>상태</th><th>처리기한</th></tr>
                </thead>
                <tbody>
                  {report.data.overdueNow.map((c) => (
                    <tr key={c.id}>
                      <td>{c.id}</td>
                      <td><Link to={`/complaints/${c.id}`}>{c.title}</Link></td>
                      <td>{c.department}</td>
                      <td>{c.assignee}</td>
                      <td>{c.status}</td>
                      <td className="text-danger">{formatDateTime(c.dueAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}

            <h2>5. 분석 의견 <span className="ai-badge">AI 작성 · 담당자 검토 필요</span></h2>
            {report.aiAnalysis ? (
              <>
                {report.aiWarnings.length > 0 && (
                  <div className="message error">
                    <strong>자동 검증 경고</strong> — AI 의견에 확인이 필요한 숫자가 있습니다.
                    <ul>{report.aiWarnings.map((w) => <li key={w}>{w}</li>)}</ul>
                  </div>
                )}
                <div className="ai-analysis">{report.aiAnalysis}</div>
              </>
            ) : (
              <p className="muted">{report.aiError}</p>
            )}
            <details className="key-facts no-print">
              <summary>AI에게 전달한 핵심 사실 보기 (서버가 DB 숫자로 작성)</summary>
              <ul>{report.keyFacts.map((f) => <li key={f}>{f}</li>)}</ul>
            </details>
          </article>
        </>
      )}
    </section>
  )
}
