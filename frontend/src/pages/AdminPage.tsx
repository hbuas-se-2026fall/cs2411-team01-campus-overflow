import { useCallback, useEffect, useState } from 'react';
import { api } from '../api';
import { Avatar } from '../components/Avatar';
import { EmptyState } from '../components/Status';
import type { AdminUser } from '../types';

export function AdminPage() {
  const [verified, setVerified] = useState(false);
  const [rows, setRows] = useState<AdminUser[]>([]);
  const [error, setError] = useState('');

  const load = useCallback(() => {
    api
      .adminUsers(verified)
      .then((p) => setRows(p.items))
      .catch((e) => setError(e.message));
  }, [verified]);

  useEffect(() => {
    let cancelled = false;
    api
      .adminUsers(verified)
      .then((p) => {
        if (!cancelled) setRows(p.items);
      })
      .catch((e) => {
        if (!cancelled) setError(e.message);
      });
    return () => {
      cancelled = true;
    };
  }, [verified]);

  const verify = (u: AdminUser) => {
    api
      .verifyUser(u.id)
      .then(load)
      .catch((e) => setError(e.message));
  };

  return (
    <div className="form-page narrow-wide">
      <h1>用户管理 · 身份认证</h1>
      <div className="tabs">
        <button className={!verified ? 'active' : ''} onClick={() => setVerified(false)}>
          待认证
        </button>
        <button className={verified ? 'active' : ''} onClick={() => setVerified(true)}>
          已认证
        </button>
      </div>

      {error && <p className="error">{error}</p>}

      {rows.length === 0 && (
        <EmptyState
          title={verified ? '没有已认证用户' : '没有待认证用户'}
          hint={
            verified ? '已认证用户会显示在这里。' : '新注册学生提交身份后，可在这里一键认证通过。'
          }
        />
      )}

      <ul className="plain admin-list">
        {rows.map((u) => (
          <li key={u.id} className="admin-row">
            <span className="leaderboard-user">
              <Avatar name={u.displayName} size={32} verified={u.verified} />
              <span>
                <span className="admin-name">{u.displayName}</span>
                <span className="muted"> {u.maskedUsername}</span>
              </span>
            </span>
            <span className="muted">
              {u.role} · {u.college ?? '未填'} · {u.className ?? '未填'}
            </span>
            {u.verified ? (
              <span className="verified">✔ 已认证</span>
            ) : (
              <button onClick={() => verify(u)}>认证通过</button>
            )}
          </li>
        ))}
      </ul>
    </div>
  );
}
