import { BrowserRouter, Link, Navigate, Route, Routes, useNavigate } from 'react-router-dom';
import { AuthProvider, useAuth } from './auth';
import { Toasts } from './components/Toasts';
import { useNotificationStream } from './useNotificationStream';
import { Avatar } from './components/Avatar';
import { QuestionListPage } from './pages/QuestionListPage';
import { QuestionDetailPage } from './pages/QuestionDetailPage';
import { AskPage } from './pages/AskPage';
import { LoginPage } from './pages/LoginPage';
import { LeaderboardPage } from './pages/LeaderboardPage';
import { NotificationsPage } from './pages/NotificationsPage';
import { ProfilePage } from './pages/ProfilePage';
import { AdminPage } from './pages/AdminPage';

function Header() {
  const { me, logout } = useAuth();
  const navigate = useNavigate();
  const { unread, toasts, dismiss } = useNotificationStream(me);

  return (
    <>
      <header className="topbar">
        <Link className="brand" to="/">
          <span className="brand-mark" aria-hidden>
            ◆
          </span>{' '}
          CampusOverflow
        </Link>
        <nav>
          <Link to="/">问题</Link>
          <Link to="/leaderboard">排行榜</Link>
          {me && (
            <Link to="/notifications">
              通知{unread > 0 && <span className="badge">{unread}</span>}
            </Link>
          )}
          {me?.role === 'ADMIN' && <Link to="/admin">用户管理</Link>}
        </nav>
        <div className="spacer" />
        {me ? (
          <div className="user">
            <Link className="primary ask-btn" to="/ask">
              我要提问
            </Link>
            <Link className="user-chip" to={`/users/${me.id}`}>
              <Avatar name={me.displayName} size={26} role={me.role} verified={me.verified} />
              <span className="username">{me.displayName}</span>
            </Link>
            <button onClick={() => logout().then(() => navigate('/'))}>退出</button>
          </div>
        ) : (
          <Link className="primary" to="/login">
            登录 / 注册
          </Link>
        )}
      </header>
      <Toasts items={toasts} onDismiss={dismiss} />
    </>
  );
}

function RequireAuth({ children }: { children: JSX.Element }) {
  const { me, loading } = useAuth();
  if (loading) return <p className="muted">加载中…</p>;
  return me ? children : <Navigate to="/login" replace />;
}

function RequireAdmin({ children }: { children: JSX.Element }) {
  const { me, loading } = useAuth();
  if (loading) return <p className="muted">加载中…</p>;
  if (!me) return <Navigate to="/login" replace />;
  return me.role === 'ADMIN' ? children : <Navigate to="/" replace />;
}

export function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Header />
        <main>
          <Routes>
            <Route path="/" element={<QuestionListPage />} />
            <Route path="/questions/:id" element={<QuestionDetailPage />} />
            <Route
              path="/ask"
              element={
                <RequireAuth>
                  <AskPage />
                </RequireAuth>
              }
            />
            <Route path="/login" element={<LoginPage />} />
            <Route path="/leaderboard" element={<LeaderboardPage />} />
            <Route path="/users/:id" element={<ProfilePage />} />
            <Route path="/users/:id/reputation" element={<ProfilePage />} />
            <Route
              path="/notifications"
              element={
                <RequireAuth>
                  <NotificationsPage />
                </RequireAuth>
              }
            />
            <Route
              path="/admin"
              element={
                <RequireAdmin>
                  <AdminPage />
                </RequireAdmin>
              }
            />
          </Routes>
        </main>
      </AuthProvider>
    </BrowserRouter>
  );
}
