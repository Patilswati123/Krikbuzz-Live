import { Route, Routes } from 'react-router-dom';
import Navbar from './components/Navbar';
import Home from './pages/Home';
import Login from './pages/Login';
import Signup from './pages/Signup';
import MatchDashboard from './pages/MatchDashboard';
import Predictions from './pages/Predictions';
import Leaderboard from './pages/Leaderboard';
import FanChat from './pages/FanChat';
import AskMatch from './pages/AskMatch';

export default function App() {
  return (
    <div className="d-flex flex-column min-vh-100">
      <Navbar />
      <main className="flex-grow-1">
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/login" element={<Login />} />
          <Route path="/signup" element={<Signup />} />
          <Route path="/match/:id" element={<MatchDashboard />} />
          <Route path="/predictions" element={<Predictions />} />
          <Route path="/leaderboard" element={<Leaderboard />} />
          <Route path="/chat" element={<FanChat />} />
          <Route path="/ask" element={<AskMatch />} />
          <Route path="*" element={<Home />} />
        </Routes>
      </main>
      <footer className="kb-footer py-3 mt-5">
        <div className="container d-flex flex-wrap justify-content-between align-items-center gap-2">
          <span>Krikbuzz Live &middot; Real-Time Cricket Match Centre with AI</span>
          <span>Spring Boot &middot; WebSocket &middot; MySQL &middot; Google Gemini AI &middot; React</span>
        </div>
      </footer>
    </div>
  );
}
