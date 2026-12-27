import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import apiClient, { extractErrorMessage } from '../api/client';
import BallBadge from '../components/BallBadge';
import { useLiveMatch } from '../context/LiveMatchContext';

export default function Home() {
  const { match: liveDemo } = useLiveMatch();
  const [matches, setMatches] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    setLoading(true);
    apiClient
      .get('/api/matches')
      .then((res) => {
        if (active) {
          setMatches(Array.isArray(res.data) ? res.data : []);
        }
      })
      .catch((err) => {
        if (active) {
          setError(extractErrorMessage(err, 'Could not fetch live matches.'));
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const displayMatches = matches.length > 0
    ? matches.map((m) => (liveDemo && m.id === liveDemo.id ? liveDemo : m))
    : liveDemo
      ? [liveDemo]
      : [];

  return (
    <div className="container py-4 py-lg-5">
      <div className="row align-items-center g-4 mb-5">
        <div className="col-lg-7">
          <div className="d-inline-flex align-items-center gap-2 mb-3">
            <span className="kb-live-pill">
              <span className="kb-live-dot" /> Live Match Centre
            </span>
            <span className="badge rounded-pill text-bg-dark border border-success-subtle text-success px-3 py-2">
              India AI Open Round 2
            </span>
          </div>
          <h1 className="display-5 fw-bold mb-3" style={{ letterSpacing: '-0.03em' }}>
            Real-Time Cricket Intelligence Powered by <span className="kb-accent-text">Gemini AI</span>
          </h1>
          <p className="lead kb-muted mb-4">
            Ball-by-ball WebSocket updates with zero-loss reconnect replay, over predictions, live fan chat moderation,
            and strictly grounded AI match Q&amp;A backed by MySQL.
          </p>
          <div className="d-flex flex-wrap gap-3">
            <Link to="/match/demo" className="btn kb-btn-primary btn-lg">
              Watch Live Match
            </Link>
            <Link to="/predictions" className="btn kb-btn-outline btn-lg">
              Make Predictions
            </Link>
            <Link to="/ask" className="btn btn-outline-light btn-lg rounded-3">
              Ask the Match
            </Link>
          </div>
        </div>

        <div className="col-lg-5">
          {liveDemo ? (
            <div className="kb-hero-score p-4">
              <div className="d-flex justify-content-between align-items-center mb-2">
                <span className="kb-muted small fw-semibold">{liveDemo.venue}</span>
                <span className="kb-live-pill">
                  <span className="kb-live-dot" /> {liveDemo.status}
                </span>
              </div>
              <h5 className="fw-bold mb-3">{liveDemo.title}</h5>
              <div className="d-flex align-items-baseline gap-3 mb-2">
                <div className="kb-score-big tabular-nums">
                  {liveDemo.runs}/{liveDemo.wickets}
                </div>
                <div className="fs-5 kb-muted tabular-nums">({liveDemo.overs} ov)</div>
              </div>
              <div className="d-flex flex-wrap gap-3 small kb-muted mb-3">
                <span>
                  Batting: <strong className="text-light">{liveDemo.battingTeam}</strong>
                </span>
                <span>
                  CRR: <strong className="kb-accent-text tabular-nums">{Number(liveDemo.runRate || 0).toFixed(2)}</strong>
                </span>
              </div>
              <div className="d-flex align-items-center gap-2 flex-wrap mb-3">
                {(liveDemo.recentBalls || []).length > 0 ? (
                  liveDemo.recentBalls.map((ball) => <BallBadge key={ball.seq} ball={ball} size="sm" />)
                ) : (
                  <span className="small kb-muted">Waiting for next delivery...</span>
                )}
              </div>
              <Link to="/match/demo" className="btn kb-btn-primary w-100">
                Open Live Dashboard
              </Link>
            </div>
          ) : (
            <div className="kb-card p-4 text-center kb-muted">
              <div className="spinner-border text-success mb-2" role="status" />
              <div>Connecting to live match centre...</div>
            </div>
          )}
        </div>
      </div>

      <div className="d-flex justify-content-between align-items-center mb-3">
        <h3 className="h4 fw-bold mb-0">Live Matches</h3>
        <span className="small kb-muted">{displayMatches.length} active</span>
      </div>

      {error && (
        <div className="alert alert-danger border-danger-subtle bg-danger bg-opacity-10 text-danger-emphasis">
          {error}
        </div>
      )}

      {loading && displayMatches.length === 0 ? (
        <div className="kb-card p-5 text-center kb-muted">
          <div className="spinner-border text-success mb-3" role="status" />
          <div>Loading matches...</div>
        </div>
      ) : (
        <div className="row g-4">
          {displayMatches.map((m) => (
            <div key={m.id} className="col-md-6 col-xl-4">
              <div className="kb-card kb-card-hover p-4 h-100 d-flex flex-column">
                <div className="d-flex justify-content-between align-items-center mb-2">
                  <span className="badge rounded-pill bg-success bg-opacity-25 text-success px-3 py-1">
                    ID: {m.id}
                  </span>
                  <span className="kb-live-pill">
                    <span className="kb-live-dot" /> {m.status}
                  </span>
                </div>
                <h5 className="fw-bold mb-1">{m.title}</h5>
                <p className="small kb-muted mb-3">{m.venue}</p>

                <div className="p-3 rounded-3 mb-3" style={{ background: 'rgba(0,0,0,0.28)' }}>
                  <div className="d-flex justify-content-between align-items-center">
                    <span className="fw-semibold">{m.battingTeam}</span>
                    <span className="fs-4 fw-bold tabular-nums kb-accent-text">
                      {m.runs}/{m.wickets}
                    </span>
                  </div>
                  <div className="d-flex justify-content-between align-items-center small kb-muted mt-1">
                    <span>vs {m.bowlingTeam}</span>
                    <span className="tabular-nums">
                      {m.overs} ov &middot; CRR {Number(m.runRate || 0).toFixed(2)}
                    </span>
                  </div>
                </div>

                <div className="mt-auto">
                  <Link to={`/match/${m.id}`} className="btn kb-btn-outline w-100">
                    Enter Match Centre
                  </Link>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      <div className="row g-3 mt-4">
        {[
          { title: 'Zero-Loss WebSocket Sync', desc: 'Missed deliveries replay in strict sequence order before live updates resume.' },
          { title: 'Gemini AI Commentary', desc: 'Async short-line commentary generated from actual ball facts without blocking live feeds.' },
          { title: 'Over Predictions & Leaderboard', desc: 'Predict 0-5, 6-10, or 11+ runs before the over starts. Exact 10 pts, adjacent 3 pts.' },
          { title: 'AI-Moderated Fan Chat', desc: 'Real-time fan discussion with 5 msgs/10s rate limits and Gemini safety moderation.' },
        ].map((item) => (
          <div key={item.title} className="col-md-6 col-lg-3">
            <div className="kb-card p-3 h-100">
              <div className="fw-bold kb-accent-text mb-1 small">{item.title}</div>
              <div className="small kb-muted">{item.desc}</div>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
