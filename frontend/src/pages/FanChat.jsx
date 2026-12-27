import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import apiClient, { extractErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useLiveMatch } from '../context/LiveMatchContext';

export default function FanChat() {
  const { user, isAuthenticated } = useAuth();
  const { matchId, match, chatMessages, wsStatus, appendChatMessage } = useLiveMatch();

  const [text, setText] = useState('');
  const [sending, setSending] = useState(false);
  const [error, setError] = useState('');
  const bottomRef = useRef(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [chatMessages.length]);

  const handleSend = async (e) => {
    e.preventDefault();
    if (!text.trim()) return;
    setError('');
    setSending(true);
    try {
      const res = await apiClient.post(`/api/matches/${encodeURIComponent(matchId)}/chat`, {
        text: text.trim(),
      });
      if (res.data) {
        appendChatMessage(res.data);
      }
      setText('');
    } catch (err) {
      const status = err?.response?.status;
      if (status === 422) {
        setError(`Blocked by moderation (HTTP 422): ${extractErrorMessage(err, 'Message violates community guidelines.')}`);
      } else if (status === 429) {
        setError(`Rate limit reached (HTTP 429): ${extractErrorMessage(err, 'Max 5 messages per 10 seconds.')}`);
      } else {
        setError(extractErrorMessage(err, 'Failed to send message.'));
      }
    } finally {
      setSending(false);
    }
  };

  return (
    <div className="container py-4">
      <div className="row justify-content-center">
        <div className="col-lg-9">
          <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
            <div>
              <h2 className="fw-bold mb-1">Live Fan Chat</h2>
              <p className="kb-muted small mb-0">
                {match?.title || 'Live Match'} &middot; Gemini AI Moderation &middot; Limit: 5 msgs / 10 sec
              </p>
            </div>
            <span className={`kb-ws-pill kb-ws-${wsStatus}`}>
              <span className="kb-ws-dot" />
              {wsStatus === 'connected' ? 'Realtime Connected' : 'Syncing...'}
            </span>
          </div>

          <div className="kb-card p-3 p-md-4">
            <div className="kb-chat-scroll pe-2 mb-3">
              {chatMessages.length === 0 ? (
                <div className="m-auto text-center kb-muted">
                  No messages yet. Kick off the match conversation!
                </div>
              ) : (
                chatMessages.map((msg) => {
                  const mine = user && msg.userId === user.id;
                  const timeLabel = msg.createdAt
                    ? new Date(msg.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
                    : '';
                  return (
                    <div key={msg.id} className={`kb-chat-bubble ${mine ? 'mine' : 'other'}`}>
                      <div className="d-flex justify-content-between align-items-center gap-3 mb-1">
                        <span className={`small fw-bold ${mine ? 'kb-accent-text' : 'text-info'}`}>
                          {mine ? 'You' : msg.senderName}
                        </span>
                        <span className="kb-muted" style={{ fontSize: '0.72rem' }}>
                          {timeLabel}
                        </span>
                      </div>
                      <div className="small text-light" style={{ wordBreak: 'break-word' }}>
                        {msg.text}
                      </div>
                    </div>
                  );
                })
              )}
              <div ref={bottomRef} />
            </div>

            {error && (
              <div className="alert alert-danger py-2 small mb-3" role="alert">
                {error}
              </div>
            )}

            {!isAuthenticated ? (
              <div className="text-center py-3 border-top border-secondary border-opacity-25">
                <span className="kb-muted small me-3">Sign in to post in the live fan chat.</span>
                <Link to="/login" className="btn btn-sm kb-btn-primary me-2">
                  Login
                </Link>
                <Link to="/signup" className="btn btn-sm kb-btn-outline">
                  Sign Up
                </Link>
              </div>
            ) : (
              <form onSubmit={handleSend} className="d-flex gap-2">
                <input
                  type="text"
                  className="form-control kb-input"
                  placeholder="Share your reaction (e.g., What a shot!)..."
                  maxLength={500}
                  value={text}
                  onChange={(e) => setText(e.target.value)}
                  disabled={sending}
                />
                <button type="submit" className="btn kb-btn-primary px-4" disabled={sending || !text.trim()}>
                  {sending ? 'Sending...' : 'Send'}
                </button>
              </form>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
