import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import apiClient, { extractErrorMessage } from '../api/client';
import BallBadge from '../components/BallBadge';
import { useAuth } from '../context/AuthContext';
import { useLiveMatch } from '../context/LiveMatchContext';

export default function MatchDashboard() {
  const { id } = useParams();
  const targetMatchId = id || 'demo';
  const { matchId, setMatchId, match, balls, wsStatus, loading, error, reloadAll } = useLiveMatch();
  const { isAdmin } = useAuth();

  const [adminMsg, setAdminMsg] = useState('');
  const [adminErr, setAdminErr] = useState('');
  const [adminBusy, setAdminBusy] = useState(false);

  useEffect(() => {
    if (targetMatchId !== matchId) {
      setMatchId(targetMatchId);
    }
  }, [targetMatchId, matchId, setMatchId]);

  const handleAdminAction = async (action) => {
    setAdminMsg('');
    setAdminErr('');
    setAdminBusy(true);
    try {
      const res = await apiClient.post(`/api/matches/${encodeURIComponent(targetMatchId)}/simulate`, { action });
      setAdminMsg(res.data?.message || `Action "${action}" executed.`);
      reloadAll();
    } catch (err) {
      setAdminErr(extractErrorMessage(err, 'Admin simulator request failed.'));
    } finally {
      setAdminBusy(false);
    }
  };

  if (loading && !match) {
    return (
      <div className="container py-5 text-center kb-muted">
        <div className="spinner-border text-success mb-3" role="status" />
        <div>Loading live match scoreboard...</div>
      </div>
    );
  }

  if (error && !match) {
    return (
      <div className="container py-5">
        <div className="alert alert-danger">{error}</div>
        <button type="button" className="btn kb-btn-primary" onClick={reloadAll}>
          Retry
        </button>
      </div>
    );
  }

  const recentBalls = balls.length > 0 ? balls.slice(-6) : match?.recentBalls || [];
  const commentaryFeed = [...balls].reverse().slice(0, 30);

  return (
    <div className="container py-4">
      {/* Live Scoreboard Hero */}
      <div className="kb-hero-score p-4 p-md-5 mb-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <span className="kb-live-pill me-2">
              <span className="kb-live-dot" /> {match?.status || 'LIVE'}
            </span>
            <span className="small kb-muted">
              Innings {match?.currentInnings || 1} &middot; {match?.venue}
            </span>
          </div>
          <span className="badge rounded-pill text-bg-dark border border-secondary px-3 py-2 tabular-nums">
            Seq #{match?.lastSeq || 0} &middot; WS: {wsStatus}
          </span>
        </div>

        <div className="row align-items-center g-4">
          <div className="col-lg-7">
            <h2 className="h4 fw-bold mb-1">{match?.title}</h2>
            <p className="kb-muted mb-3">
              {match?.teamA} vs {match?.teamB} &middot;{' '}
              <strong className="text-light">{match?.battingTeam}</strong> batting
            </p>
            <div className="d-flex align-items-baseline flex-wrap gap-3">
              <div className="kb-score-big tabular-nums">
                {match?.runs ?? 0}/{match?.wickets ?? 0}
              </div>
              <div className="fs-4 kb-muted tabular-nums">({match?.overs || '0.0'} ov)</div>
              <div className="badge bg-success bg-opacity-25 text-success fs-6 px-3 py-2 tabular-nums">
                CRR {Number(match?.runRate || 0).toFixed(2)}
              </div>
              <div className="small kb-muted tabular-nums">Extras: {match?.extras ?? 0}</div>
            </div>
          </div>

          <div className="col-lg-5">
            <div className="p-3 rounded-4" style={{ background: 'rgba(0,0,0,0.32)', border: '1px solid var(--kb-border)' }}>
              <div className="small kb-muted fw-semibold mb-2">Recent Six Balls</div>
              <div className="d-flex align-items-center gap-2 flex-wrap">
                {recentBalls.length > 0 ? (
                  recentBalls.map((ball) => <BallBadge key={ball.seq} ball={ball} />)
                ) : (
                  <span className="small kb-muted">Waiting for first delivery...</span>
                )}
              </div>
            </div>

            <div className="d-flex gap-2 flex-wrap mt-3">
              <Link to="/predictions" className="btn btn-sm kb-btn-primary">
                Predict Next Over
              </Link>
              <Link to="/chat" className="btn btn-sm kb-btn-outline">
                Fan Chat
              </Link>
              <Link to="/ask" className="btn btn-sm btn-outline-light rounded-3">
                Ask Match AI
              </Link>
            </div>
          </div>
        </div>
      </div>

      {/* Admin Simulator Controls */}
      {isAdmin && (
        <div className="kb-card p-3 mb-4 border-warning border-opacity-50">
          <div className="d-flex flex-wrap justify-content-between align-items-center gap-3">
            <div>
              <span className="badge bg-warning text-dark me-2">ADMIN</span>
              <strong>Simulator Control</strong>
              <span className="small kb-muted ms-2">
                Status: {match?.simulatorRunning ? 'Running (3s loop)' : 'Paused'}
              </span>
            </div>
            <div className="d-flex gap-2 flex-wrap">
              <button
                type="button"
                className="btn btn-sm btn-success"
                disabled={adminBusy}
                onClick={() => handleAdminAction('start')}
              >
                Start Loop
              </button>
              <button
                type="button"
                className="btn btn-sm btn-outline-warning"
                disabled={adminBusy}
                onClick={() => handleAdminAction('stop')}
              >
                Pause
              </button>
              <button
                type="button"
                className="btn btn-sm btn-outline-info"
                disabled={adminBusy}
                onClick={() => handleAdminAction('step')}
              >
                Next Ball
              </button>
              <button
                type="button"
                className="btn btn-sm btn-outline-danger"
                disabled={adminBusy}
                onClick={() => handleAdminAction('reset')}
              >
                Reset Match
              </button>
            </div>
          </div>
          {adminMsg && <div className="small text-success mt-2">{adminMsg}</div>}
          {adminErr && <div className="small text-danger mt-2">{adminErr}</div>}
        </div>
      )}

      <div className="row g-4">
        {/* Current Batsmen & Bowler */}
        <div className="col-lg-5">
          <div className="kb-card p-4 mb-4">
            <h5 className="fw-bold mb-3">Current Batsmen</h5>
            {(match?.currentBatsmen || []).length === 0 ? (
              <p className="kb-muted small mb-0">Openers are walking out to the crease...</p>
            ) : (
              <div className="table-responsive">
                <table className="table table-sm kb-table mb-0 align-middle">
                  <thead>
                    <tr className="small kb-muted">
                      <th>Batter</th>
                      <th className="text-end">R</th>
                      <th className="text-end">B</th>
                      <th className="text-end">4s</th>
                      <th className="text-end">6s</th>
                      <th className="text-end">SR</th>
                    </tr>
                  </thead>
                  <tbody>
                    {match.currentBatsmen.map((b) => (
                      <tr key={b.name}>
                        <td className="fw-semibold">
                          {b.name} {b.onStrike && <span className="kb-accent-text">*</span>}
                        </td>
                        <td className="text-end fw-bold tabular-nums">{b.runs}</td>
                        <td className="text-end tabular-nums">{b.balls}</td>
                        <td className="text-end tabular-nums">{b.fours}</td>
                        <td className="text-end tabular-nums">{b.sixes}</td>
                        <td className="text-end tabular-nums kb-muted">{Number(b.strikeRate).toFixed(1)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="kb-card p-4">
            <h5 className="fw-bold mb-3">Current Bowler</h5>
            {!match?.currentBowler ? (
              <p className="kb-muted small mb-0">No bowler figures yet.</p>
            ) : (
              <div className="table-responsive">
                <table className="table table-sm kb-table mb-0 align-middle">
                  <thead>
                    <tr className="small kb-muted">
                      <th>Bowler</th>
                      <th className="text-end">O</th>
                      <th className="text-end">R</th>
                      <th className="text-end">W</th>
                      <th className="text-end">Econ</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr>
                      <td className="fw-semibold">{match.currentBowler.name}</td>
                      <td className="text-end tabular-nums">{match.currentBowler.overs}</td>
                      <td className="text-end tabular-nums">{match.currentBowler.runsConceded}</td>
                      <td className="text-end fw-bold kb-accent-text tabular-nums">{match.currentBowler.wickets}</td>
                      <td className="text-end tabular-nums kb-muted">
                        {Number(match.currentBowler.economy).toFixed(2)}
                      </td>
                    </tr>
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>

        {/* Ball-by-Ball Commentary Feed */}
        <div className="col-lg-7">
          <div className="kb-card p-4 h-100">
            <div className="d-flex justify-content-between align-items-center mb-3">
              <h5 className="fw-bold mb-0">Ball-by-Ball Commentary</h5>
              <span className="badge rounded-pill bg-success bg-opacity-25 text-success">
                Gemini AI Powered
              </span>
            </div>

            <div className="kb-commentary-scroll pe-2">
              {commentaryFeed.length === 0 ? (
                <div className="text-center py-5 kb-muted">
                  Waiting for the simulator to bowl the first ball...
                </div>
              ) : (
                commentaryFeed.map((ball) => (
                  <div key={ball.seq} className="kb-commentary-row d-flex align-items-start gap-3">
                    <div className="text-center" style={{ minWidth: '50px' }}>
                      <div className="fw-bold small tabular-nums">{ball.overLabel}</div>
                      <div className="small kb-muted" style={{ fontSize: '0.7rem' }}>
                        #{ball.seq}
                      </div>
                    </div>
                    <BallBadge ball={ball} size="sm" />
                    <div className="flex-grow-1">
                      <div className="small fw-semibold mb-1">
                        {ball.bowler} to {ball.batsman}
                        <span className="kb-muted ms-2 tabular-nums">
                          ({ball.scoreRuns}/{ball.scoreWickets} &middot; {ball.scoreOvers} ov)
                        </span>
                      </div>
                      <div className="small kb-muted">
                        {ball.commentary || (
                          <span className="fst-italic">Generating AI commentary...</span>
                        )}
                      </div>
                    </div>
                  </div>
                ))
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
