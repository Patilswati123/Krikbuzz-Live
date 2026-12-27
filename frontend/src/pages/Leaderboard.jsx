import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import apiClient, { extractErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useLiveMatch } from '../context/LiveMatchContext';

export default function Leaderboard() {
  const { matchId, match } = useLiveMatch();
  const { user } = useAuth();
  const [entries, setEntries] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadLeaderboard = useCallback(async () => {
    setError('');
    try {
      const res = await apiClient.get(`/api/matches/${encodeURIComponent(matchId)}/leaderboard`);
      setEntries(res.data?.leaderboard || []);
    } catch (err) {
      setError(extractErrorMessage(err, 'Unable to load leaderboard.'));
    } finally {
      setLoading(false);
    }
  }, [matchId]);

  useEffect(() => {
    loadLeaderboard();
  }, [loadLeaderboard, match?.currentOverNumber]);

  const rankBadge = (rank) => {
    if (rank === 1) return 'badge bg-warning text-dark';
    if (rank === 2) return 'badge bg-light text-dark';
    if (rank === 3) return 'badge bg-secondary text-light';
    return 'badge bg-dark border border-secondary';
  };

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
          <h2 className="fw-bold mb-1">Prediction Leaderboard</h2>
          <p className="kb-muted mb-0">Live rankings calculated directly from scored predictions in MySQL.</p>
        </div>
        <div className="d-flex gap-2">
          <button type="button" className="btn kb-btn-outline" onClick={loadLeaderboard}>
            Refresh
          </button>
          <Link to="/predictions" className="btn kb-btn-primary">
            Make Prediction
          </Link>
        </div>
      </div>

      {error && <div className="alert alert-danger">{error}</div>}

      <div className="kb-card p-4">
        {loading ? (
          <div className="text-center py-5 kb-muted">
            <div className="spinner-border text-success mb-2" role="status" />
            <div>Loading standings...</div>
          </div>
        ) : entries.length === 0 ? (
          <div className="text-center py-5 kb-muted">
            <h5 className="text-light mb-2">No scored predictions yet</h5>
            <p className="mb-3">Submit an over prediction and wait for the over to finish to claim the #1 spot!</p>
            <Link to="/predictions" className="btn kb-btn-primary">
              Predict an Over
            </Link>
          </div>
        ) : (
          <div className="table-responsive">
            <table className="table kb-table table-hover align-middle mb-0">
              <thead>
                <tr className="small kb-muted">
                  <th style={{ width: '90px' }}>Rank</th>
                  <th>Fan Name</th>
                  <th className="text-end">Total Points</th>
                  <th className="text-end">Correct Predictions</th>
                  <th className="text-end">Scored Overs</th>
                </tr>
              </thead>
              <tbody>
                {entries.map((row) => {
                  const isMe = user && row.userId === user.id;
                  return (
                    <tr key={row.userId} style={isMe ? { background: 'rgba(16, 185, 129, 0.08)' } : undefined}>
                      <td>
                        <span className={`${rankBadge(row.rank)} px-2 py-1 tabular-nums`}>#{row.rank}</span>
                      </td>
                      <td className="fw-semibold">
                        {row.name}
                        {isMe && <span className="badge bg-success ms-2">You</span>}
                      </td>
                      <td className="text-end fw-bold fs-5 kb-accent-text tabular-nums">{row.totalPoints}</td>
                      <td className="text-end tabular-nums">{row.correctPredictions}</td>
                      <td className="text-end kb-muted tabular-nums">{row.totalPredictions}</td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
