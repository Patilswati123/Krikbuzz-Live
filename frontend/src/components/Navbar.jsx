import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useLiveMatch } from '../context/LiveMatchContext';

export default function Navbar() {
  const { user, isAuthenticated, isAdmin, logout } = useAuth();
  const { wsStatus } = useLiveMatch();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/');
  };

  const wsLabel =
    wsStatus === 'connected' ? 'Live Sync' : wsStatus === 'reconnecting' ? 'Reconnecting' : 'Offline';

  return (
    <nav className="navbar navbar-expand-lg kb-navbar py-2">
      <div className="container">
        <Link to="/" className="kb-brand">
          <span className="kb-brand-badge">K</span>
          <span>
            Krikbuzz <span className="kb-accent-text">Live</span>
          </span>
        </Link>

        <button
          className="navbar-toggler border-secondary"
          type="button"
          data-bs-toggle="collapse"
          data-bs-target="#kbNavbarNav"
          aria-controls="kbNavbarNav"
          aria-expanded="false"
          aria-label="Toggle navigation"
        >
          <span className="navbar-toggler-icon" />
        </button>

        <div className="collapse navbar-collapse" id="kbNavbarNav">
          <ul className="navbar-nav me-auto ms-lg-3 gap-lg-1 my-2 my-lg-0">
            <li className="nav-item">
              <NavLink to="/" end className="nav-link kb-nav-link">
                Home
              </NavLink>
            </li>
            <li className="nav-item">
              <NavLink to="/match/demo" className="nav-link kb-nav-link">
                Live Match
              </NavLink>
            </li>
            <li className="nav-item">
              <NavLink to="/predictions" className="nav-link kb-nav-link">
                Predictions
              </NavLink>
            </li>
            <li className="nav-item">
              <NavLink to="/leaderboard" className="nav-link kb-nav-link">
                Leaderboard
              </NavLink>
            </li>
            <li className="nav-item">
              <NavLink to="/chat" className="nav-link kb-nav-link">
                Fan Chat
              </NavLink>
            </li>
            <li className="nav-item">
              <NavLink to="/ask" className="nav-link kb-nav-link">
                Ask Match AI
              </NavLink>
            </li>
          </ul>

          <div className="d-flex align-items-center gap-2 flex-wrap">
            <span className={`kb-ws-pill kb-ws-${wsStatus}`}>
              <span className="kb-ws-dot" />
              {wsLabel}
            </span>

            {isAuthenticated ? (
              <>
                <span className="badge rounded-pill text-bg-dark border border-secondary px-3 py-2">
                  {user.name} {isAdmin && <span className="ms-1 text-warning">ADMIN</span>}
                </span>
                <button type="button" className="btn btn-sm kb-btn-outline" onClick={handleLogout}>
                  Logout
                </button>
              </>
            ) : (
              <>
                <Link to="/login" className="btn btn-sm kb-btn-outline">
                  Login
                </Link>
                <Link to="/signup" className="btn btn-sm kb-btn-primary">
                  Sign Up
                </Link>
              </>
            )}
          </div>
        </div>
      </div>
    </nav>
  );
}
