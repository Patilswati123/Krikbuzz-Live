import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { extractErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';

export default function Signup() {
  const { signup } = useAuth();
  const navigate = useNavigate();

  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      await signup(name.trim(), email.trim(), password);
      navigate('/match/demo');
    } catch (err) {
      setError(extractErrorMessage(err, 'Unable to create account.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="container py-5">
      <div className="row justify-content-center">
        <div className="col-md-6 col-lg-5">
          <div className="kb-card p-4 p-md-5">
            <h2 className="fw-bold mb-1">Create Fan Account</h2>
            <p className="kb-muted mb-4">Join Krikbuzz Live to make predictions and chat with cricket fans live.</p>

            {error && (
              <div className="alert alert-danger py-2 small" role="alert">
                {error}
              </div>
            )}

            <form onSubmit={handleSubmit}>
              <div className="mb-3">
                <label htmlFor="signup-name" className="form-label small fw-semibold">
                  Full name
                </label>
                <input
                  id="signup-name"
                  type="text"
                  className="form-control kb-input"
                  placeholder="Aarav Sharma"
                  minLength={2}
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  required
                />
              </div>

              <div className="mb-3">
                <label htmlFor="signup-email" className="form-label small fw-semibold">
                  Email address
                </label>
                <input
                  id="signup-email"
                  type="email"
                  className="form-control kb-input"
                  placeholder="user@example.com"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  required
                />
              </div>

              <div className="mb-4">
                <label htmlFor="signup-password" className="form-label small fw-semibold">
                  Password
                </label>
                <input
                  id="signup-password"
                  type="password"
                  className="form-control kb-input"
                  placeholder="Minimum 6 characters"
                  minLength={6}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                />
              </div>

              <button type="submit" className="btn kb-btn-primary w-100 py-2" disabled={submitting}>
                {submitting ? 'Creating account...' : 'Sign Up'}
              </button>
            </form>

            <div className="text-center mt-4 small kb-muted">
              Already have an account?{' '}
              <Link to="/login" className="kb-accent-text text-decoration-none fw-semibold">
                Sign in
              </Link>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
