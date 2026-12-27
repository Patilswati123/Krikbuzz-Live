import { useState } from 'react';
import apiClient, { extractErrorMessage } from '../api/client';
import { useLiveMatch } from '../context/LiveMatchContext';

const SUGGESTED_QUESTIONS = [
  'Who is the top scorer?',
  'What is the current score and run rate?',
  'How many wickets have fallen?',
  'What happened in the recent six balls?',
  'Who is the leading wicket taker?',
];

export default function AskMatch() {
  const { matchId, match } = useLiveMatch();
  const [question, setQuestion] = useState('');
  const [history, setHistory] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const askQuestion = async (rawQuestion) => {
    const q = rawQuestion.trim();
    if (!q) return;
    setError('');
    setLoading(true);
    try {
      const res = await apiClient.post(`/api/matches/${encodeURIComponent(matchId)}/ask`, { question: q });
      setHistory((prev) => [
        {
          id: Date.now(),
          question: q,
          answer: res.data?.answer || 'No answer returned.',
          source: res.data?.source || 'mysql',
        },
        ...prev,
      ]);
      setQuestion('');
    } catch (err) {
      setError(extractErrorMessage(err, 'Unable to query match AI right now.'));
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    askQuestion(question);
  };

  return (
    <div className="container py-4">
      <div className="row justify-content-center">
        <div className="col-lg-9">
          <div className="mb-4">
            <span className="badge rounded-pill bg-success bg-opacity-25 text-success mb-2 px-3 py-1">
              Grounded in MySQL &middot; Zero Hallucination
            </span>
            <h2 className="fw-bold mb-1">Ask the Match AI</h2>
            <p className="kb-muted mb-0">
              Ask about {match?.title || 'the live match'} — total runs, wickets, overs, top scorer, and recent balls.
              If data is unavailable, the assistant refuses to guess.
            </p>
          </div>

          <div className="kb-card p-4 mb-4">
            <form onSubmit={handleSubmit}>
              <label htmlFor="ask-input" className="form-label small fw-semibold">
                Your Question
              </label>
              <div className="d-flex flex-column flex-sm-row gap-2 mb-3">
                <input
                  id="ask-input"
                  type="text"
                  className="form-control kb-input"
                  placeholder="Ask e.g. Who is the top scorer?"
                  maxLength={500}
                  value={question}
                  onChange={(e) => setQuestion(e.target.value)}
                  disabled={loading}
                />
                <button type="submit" className="btn kb-btn-primary px-4" disabled={loading || !question.trim()}>
                  {loading ? 'Analyzing...' : 'Ask AI'}
                </button>
              </div>
            </form>

            <div className="d-flex flex-wrap gap-2">
              {SUGGESTED_QUESTIONS.map((q) => (
                <button
                  key={q}
                  type="button"
                  className="kb-chip"
                  disabled={loading}
                  onClick={() => askQuestion(q)}
                >
                  {q}
                </button>
              ))}
            </div>

            {error && <div className="alert alert-danger py-2 small mt-3 mb-0">{error}</div>}
          </div>

          {history.length === 0 ? (
            <div className="kb-card p-5 text-center kb-muted">
              Click any suggested question above or type your own to get verified match answers from MySQL + Gemini AI.
            </div>
          ) : (
            <div className="d-flex flex-column gap-3">
              {history.map((item) => (
                <div key={item.id} className="kb-card p-4">
                  <div className="d-flex justify-content-between align-items-start gap-2 mb-2">
                    <div className="fw-bold text-light">{item.question}</div>
                    <span className="badge bg-dark border border-secondary small">{item.source}</span>
                  </div>
                  <div className="kb-accent-text">{item.answer}</div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
