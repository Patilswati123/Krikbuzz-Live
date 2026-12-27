import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import apiClient, { extractErrorMessage, getWebSocketUrl } from '../api/client';

const LiveMatchContext = createContext(null);

export function LiveMatchProvider({ children }) {
  const [matchId, setMatchId] = useState('demo');
  const [match, setMatch] = useState(null);
  const [balls, setBalls] = useState([]);
  const [chatMessages, setChatMessages] = useState([]);
  const [wsStatus, setWsStatus] = useState('disconnected'); // connected | reconnecting | disconnected
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const lastSeqRef = useRef(0);
  const seenSeqRef = useRef(new Set());
  const wsRef = useRef(null);
  const reconnectTimerRef = useRef(null);
  const mountedRef = useRef(true);

  const loadSnapshot = useCallback(async (id) => {
    setLoading(true);
    setError('');
    try {
      const [matchRes, ballsRes, chatRes] = await Promise.all([
        apiClient.get(`/api/matches/${encodeURIComponent(id)}`),
        apiClient.get(`/api/matches/${encodeURIComponent(id)}/balls?since=0`),
        apiClient.get(`/api/matches/${encodeURIComponent(id)}/chat?limit=50`),
      ]);

      if (!mountedRef.current) return;
      setMatch(matchRes.data);

      const loadedBalls = ballsRes.data?.balls || [];
      const seen = new Set();
      let maxSeq = 0;
      const ordered = [];
      for (const b of loadedBalls) {
        if (!seen.has(b.seq)) {
          seen.add(b.seq);
          ordered.push(b);
          if (b.seq > maxSeq) maxSeq = b.seq;
        }
      }
      seenSeqRef.current = seen;
      lastSeqRef.current = Math.max(maxSeq, matchRes.data?.lastSeq || 0);
      setBalls(ordered);
      setChatMessages(Array.isArray(chatRes.data) ? chatRes.data : []);
    } catch (err) {
      if (mountedRef.current) {
        setError(extractErrorMessage(err, 'Unable to load match data from backend.'));
      }
    } finally {
      if (mountedRef.current) {
        setLoading(false);
      }
    }
  }, []);

  const refreshMatch = useCallback(async () => {
    try {
      const res = await apiClient.get(`/api/matches/${encodeURIComponent(matchId)}`);
      if (mountedRef.current) {
        setMatch(res.data);
      }
    } catch {
      // Keep current snapshot on transient refresh failure
    }
  }, [matchId]);

  const applyBallEvent = useCallback((payload) => {
    const incomingBall = payload.ball;
    if (!incomingBall) return;

    if (!seenSeqRef.current.has(incomingBall.seq)) {
      seenSeqRef.current.add(incomingBall.seq);
      lastSeqRef.current = Math.max(lastSeqRef.current, incomingBall.seq);
      setBalls((prev) => {
        const next = [...prev, incomingBall];
        next.sort((a, b) => a.seq - b.seq);
        return next.slice(-150);
      });
    }

    if (payload.scoreboard) {
      setMatch(payload.scoreboard);
    } else {
      setMatch((prev) => {
        if (!prev) return prev;
        const recent = [...(prev.recentBalls || [])];
        if (!recent.some((b) => b.seq === incomingBall.seq)) {
          recent.push(incomingBall);
        }
        return {
          ...prev,
          runs: incomingBall.scoreRuns,
          wickets: incomingBall.scoreWickets,
          overs: incomingBall.scoreOvers,
          lastSeq: Math.max(prev.lastSeq || 0, incomingBall.seq),
          recentBalls: recent.slice(-6),
        };
      });
    }
  }, []);

  const applyCommentaryEvent = useCallback((payload) => {
    const { seq, commentary } = payload;
    if (!commentary) return;
    setBalls((prev) => prev.map((b) => (b.seq === seq ? { ...b, commentary } : b)));
    setMatch((prev) => {
      if (!prev) return prev;
      return {
        ...prev,
        recentBalls: (prev.recentBalls || []).map((b) => (b.seq === seq ? { ...b, commentary } : b)),
        commentary: (prev.commentary || []).map((b) => (b.seq === seq ? { ...b, commentary } : b)),
      };
    });
  }, []);

  const applyChatEvent = useCallback((payload) => {
    const msg = payload.message;
    if (!msg) return;
    setChatMessages((prev) => {
      if (prev.some((m) => m.id === msg.id)) return prev;
      return [...prev, msg].slice(-100);
    });
  }, []);

  const applyResetEvent = useCallback((payload) => {
    seenSeqRef.current = new Set();
    lastSeqRef.current = 0;
    setBalls([]);
    if (payload.scoreboard) {
      setMatch(payload.scoreboard);
    }
  }, []);

  useEffect(() => {
    mountedRef.current = true;
    let isCancelled = false;
    let attempt = 0;

    const connectWs = () => {
      if (isCancelled || !mountedRef.current) return;
      if (wsRef.current) {
        try {
          wsRef.current.close();
        } catch {
          // ignore
        }
      }

      setWsStatus(attempt === 0 ? 'reconnecting' : 'reconnecting');
      const socket = new WebSocket(getWebSocketUrl(matchId, lastSeqRef.current));
      wsRef.current = socket;

      socket.onopen = () => {
        attempt = 0;
        if (mountedRef.current && !isCancelled) {
          setWsStatus('connected');
        }
      };

      socket.onmessage = (event) => {
        try {
          const payload = JSON.parse(event.data);
          if (payload.type === 'ball') {
            applyBallEvent(payload);
          } else if (payload.type === 'commentary') {
            applyCommentaryEvent(payload);
          } else if (payload.type === 'chat') {
            applyChatEvent(payload);
          } else if (payload.type === 'reset') {
            applyResetEvent(payload);
          }
        } catch {
          // Ignore malformed frame
        }
      };

      socket.onclose = () => {
        if (isCancelled || !mountedRef.current) return;
        setWsStatus('reconnecting');
        attempt += 1;
        const delay = Math.min(1000 * Math.pow(1.6, Math.min(attempt, 5)), 8000);
        reconnectTimerRef.current = setTimeout(connectWs, delay);
      };

      socket.onerror = () => {
        try {
          socket.close();
        } catch {
          // ignore
        }
      };
    };

    loadSnapshot(matchId).then(() => {
      if (!isCancelled) {
        connectWs();
      }
    });

    const pingInterval = setInterval(() => {
      if (wsRef.current && wsRef.current.readyState === WebSocket.OPEN) {
        wsRef.current.send(JSON.stringify({ type: 'ping' }));
      }
    }, 25000);

    return () => {
      isCancelled = true;
      mountedRef.current = false;
      clearInterval(pingInterval);
      if (reconnectTimerRef.current) {
        clearTimeout(reconnectTimerRef.current);
      }
      if (wsRef.current) {
        wsRef.current.onclose = null;
        wsRef.current.close();
      }
    };
  }, [matchId, loadSnapshot, applyBallEvent, applyCommentaryEvent, applyChatEvent, applyResetEvent]);

  const appendChatMessage = useCallback((msg) => {
    setChatMessages((prev) => {
      if (prev.some((m) => m.id === msg.id)) return prev;
      return [...prev, msg].slice(-100);
    });
  }, []);

  return (
    <LiveMatchContext.Provider
      value={{
        matchId,
        setMatchId,
        match,
        balls,
        chatMessages,
        wsStatus,
        loading,
        error,
        lastSeq: lastSeqRef.current,
        refreshMatch,
        reloadAll: () => loadSnapshot(matchId),
        appendChatMessage,
      }}
    >
      {children}
    </LiveMatchContext.Provider>
  );
}

export function useLiveMatch() {
  const ctx = useContext(LiveMatchContext);
  if (!ctx) {
    throw new Error('useLiveMatch must be used inside LiveMatchProvider');
  }
  return ctx;
}
