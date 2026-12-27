import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { extractErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';

export default function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      await login(email.trim(), password);
      navigate('/match/demo');
    } catch (err) {
      setError(extractErrorMessage(err, 'Invalid email or password.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="container py-5">
      <div className="row justify-content-center">
        <div className="col-md-6 col-lg-5">
          <div className="kb-card p-4 p-md-5">
            <h2 className="fw-bold mb-1">Welcome back</h2>
            <p className="kb-muted mb-4">Sign in to predict overs, join fan chat, and track your leaderboard rank.</p>

            {error && (
              <div className="alert alert-danger py-2 small" role="alert">
                {error}
              </div>
            )}

            <form onSubmit={handleSubmit}>
              <div className="mb-3">
                <label htmlFor="login-email" className="form-label small fw-semibold">
                  Email address
                </label>
                <input
                  id="login-email"
                  type="email"
                  className="form-control kb-input"
                  placeholder="user@example.com"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  required
                />
              </div>

              <div className="mb-4">
                <label htmlFor="login-password" className="form-label small fw-semibold">
                  Password
                </label>
                <input
                  id="login-password"
                  type="password"
                  className="form-control kb-input"
                  placeholder="Enter password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                />
              </div>

              <button type="submit" className="btn kb-btn-primary w-100 py-2" disabled={submitting}>
                {submitting ? 'Signing in...' : 'Sign In'}
              </button>
            </form>

            <div className="text-center mt-4 small kb-muted">
              New to Krikbuzz Live?{' '}
              <Link to="/signup" className="kb-accent-text text-decoration-none fw-semibold">
                Create a fan account
              </Link>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
