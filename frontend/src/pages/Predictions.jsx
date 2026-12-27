import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import apiClient, { extractErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useLiveMatch } from '../context/LiveMatchContext';

const BUCKETS = [
  { value: '0-5', label: '0-5 Runs', hint: 'Tight over / wicket' },
  { value: '6-10', label: '6-10 Runs', hint: 'Balanced over' },
  { value: '11+', label: '11+ Runs', hint: 'Big hitting over' },
];

export default function Predictions() {
  const { isAuthenticated } = useAuth();
  const { matchId, match } = useLiveMatch();

  const currentInnings = match?.currentInnings || 1;
  const currentLegalBalls = match?.legalBalls || 0;
  const nextOpenOver = Math.min(match?.totalOvers || 20, Math.floor(currentLegalBalls / 6) + 2);

  const [innings, setInnings] = useState(currentInnings);
  const [over, setOver] = useState(nextOpenOver);
  const [bucket, setBucket] = useState('6-10');
  const [myPredictions, setMyPredictions] = useState([]);
  const [loading, setLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  useEffect(() => {
    setInnings(currentInnings);
    if (over < nextOpenOver) {
      setOver(nextOpenOver);
    }
  }, [currentInnings, nextOpenOver]);

  const loadMyPredictions = useCallback(async () => {
    if (!isAuthenticated) {
      setMyPredictions([]);
      return;
    }
    setLoading(true);
    try {
      const res = await apiClient.get(`/api/matches/${encodeURIComponent(matchId)}/predictions/me`);
      setMyPredictions(Array.isArray(res.data) ? res.data : []);
    } catch {
      // ignore transient error
    } finally {
      setLoading(false);
    }
  }, [isAuthenticated, matchId]);

  useEffect(() => {
    loadMyPredictions();
  }, [loadMyPredictions, match?.currentOverNumber]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    setSubmitting(true);
    try {
      await apiClient.post(`/api/matches/${encodeURIComponent(matchId)}/predictions`, {
        innings: Number(innings),
        over: Number(over),
        bucket,
      });
      setSuccess(`Prediction locked in: Innings ${innings}, Over ${over} → ${bucket} runs!`);
      loadMyPredictions();
    } catch (err) {
      setError(extractErrorMessage(err, 'Could not submit prediction.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
          <h2 className="fw-bold mb-1">Over Run Predictions</h2>
          <p className="kb-muted mb-0">
            Predict total runs before an over starts. Exact match = <strong className="kb-accent-text">10 pts</strong>,
            adjacent = <strong className="text-info">3 pts</strong>, other = 0 pts.
          </p>
        </div>
        <div className="badge bg-dark border border-secondary px-3 py-2 tabular-nums">
          Live: Innings {currentInnings} &middot; {match?.overs || '0.0'} ov &middot; Score {match?.runs ?? 0}/{match?.wickets ?? 0}
        </div>
      </div>

      <div className="row g-4">
        <div className="col-lg-5">
          <div className="kb-card p-4">
            <h5 className="fw-bold mb-3">Submit Prediction</h5>

            {!isAuthenticated ? (
              <div className="text-center py-4">
                <p className="kb-muted mb-3">Please sign in to submit predictions and earn leaderboard points.</p>
                <Link to="/login" className="btn kb-btn-primary me-2">
                  Login
                </Link>
                <Link to="/signup" className="btn kb-btn-outline">
                  Sign Up
                </Link>
              </div>
            ) : (
              <form onSubmit={handleSubmit}>
                {error && <div className="alert alert-danger py-2 small">{error}</div>}
                {success && <div className="alert alert-success py-2 small">{success}</div>}

                <div className="row g-3 mb-3">
                  <div className="col-6">
                    <label htmlFor="pred-innings" className="form-label small fw-semibold">
                      Innings
                    </label>
                    <select
                      id="pred-innings"
                      className="form-select kb-input"
                      value={innings}
                      onChange={(e) => setInnings(Number(e.target.value))}
                    >
                      <option value={1}>Innings 1</option>
                      <option value={2}>Innings 2</option>
                    </select>
                  </div>
                  <div className="col-6">
                    <label htmlFor="pred-over" className="form-label small fw-semibold">
                      Over Number
                    </label>
                    <input
                      id="pred-over"
                      type="number"
                      min={1}
                      max={match?.totalOvers || 20}
                      className="form-control kb-input tabular-nums"
                      value={over}
                      onChange={(e) => setOver(Number(e.target.value))}
                      required
                    />
                  </div>
                </div>

                <div className="form-text kb-muted mb-3">
                  Next unlocked over in Innings {currentInnings}:{' '}
                  <strong className="kb-accent-text">Over {nextOpenOver}</strong>
                </div>

                <label className="form-label small fw-semibold">Predicted Runs Bucket</label>
                <div className="d-grid gap-2 mb-4">
                  {BUCKETS.map((b) => (
                    <button
                      key={b.value}
                      type="button"
                      className={`kb-bucket-btn d-flex justify-content-between align-items-center ${
                        bucket === b.value ? 'selected' : ''
                      }`}
                      onClick={() => setBucket(b.value)}
                    >
                      <span>{b.label}</span>
                      <span className="small fw-normal kb-muted">{b.hint}</span>
                    </button>
                  ))}
                </div>

                <button type="submit" className="btn kb-btn-primary w-100 py-2" disabled={submitting}>
                  {submitting ? 'Submitting...' : 'Lock In Prediction'}
                </button>
              </form>
            )}
          </div>
        </div>

        <div className="col-lg-7">
          <div className="kb-card p-4 h-100">
            <div className="d-flex justify-content-between align-items-center mb-3">
              <h5 className="fw-bold mb-0">My Predictions</h5>
              {isAuthenticated && (
                <button type="button" className="btn btn-sm kb-btn-outline" onClick={loadMyPredictions}>
                  Refresh
                </button>
              )}
            </div>

            {!isAuthenticated ? (
              <div className="kb-muted small py-5 text-center">Sign in to view your prediction history and scores.</div>
            ) : loading && myPredictions.length === 0 ? (
              <div className="text-center py-5 kb-muted">Loading predictions...</div>
            ) : myPredictions.length === 0 ? (
              <div className="text-center py-5 kb-muted">
                No predictions submitted yet. Pick an upcoming over to start earning points!
              </div>
            ) : (
              <div className="table-responsive">
                <table className="table kb-table align-middle mb-0">
                  <thead>
                    <tr className="small kb-muted">
                      <th>Innings</th>
                      <th>Over</th>
                      <th>Pick</th>
                      <th>Actual</th>
                      <th>Status</th>
                      <th className="text-end">Points</th>
                    </tr>
                  </thead>
                  <tbody>
                    {myPredictions.map((p) => (
                      <tr key={p.id}>
                        <td className="tabular-nums">Inn {p.innings}</td>
                        <td className="fw-semibold tabular-nums">Over {p.over}</td>
                        <td>
                          <span className="badge bg-dark border border-secondary">{p.bucket}</span>
                        </td>
                        <td className="tabular-nums">
                          {p.scored ? `${p.actualRuns} (${p.actualBucket})` : 'Pending'}
                        </td>
                        <td>
                          {!p.scored ? (
                            <span className="badge bg-warning bg-opacity-25 text-warning">Pending</span>
                          ) : p.correct ? (
                            <span className="badge bg-success bg-opacity-25 text-success">Exact</span>
                          ) : p.points === 3 ? (
                            <span className="badge bg-info bg-opacity-25 text-info">Adjacent</span>
                          ) : (
                            <span className="badge bg-danger bg-opacity-25 text-danger">Missed</span>
                          )}
                        </td>
                        <td className="text-end fw-bold tabular-nums kb-accent-text">
                          {p.scored ? `+${p.points}` : '—'}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
