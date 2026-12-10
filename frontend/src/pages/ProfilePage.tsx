import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth';
import { Avatar } from '../components/Avatar';
import { EmptyState, Spinner } from '../components/Status';
import type { LedgerEntry, ReputationProfile } from '../types';

export function ProfilePage() {
  const { id } = useParams();
  const userId = Number(id);
  const { me } = useAuth();
  const [profile, setProfile] = useState<ReputationProfile | null>(null);
  const [ledger, setLedger] = useState<LedgerEntry[]>([]);
  const [page, setPage] = useState(1);
  const [total, setTotal] = useState(0);
  const [size, setSize] = useState(20);
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelled = false;
    api
      .reputation(userId)
      .then((p) => {
        if (!cancelled) setProfile(p);
      })
      .catch((e) => {
        if (!cancelled) setError(e.message);
      });
    api
      .reputationLedger(userId, page)
      .then((p) => {
        if (cancelled) return;
        setLedger(p.items);
        setTotal(p.total);
        setSize(p.size);
      })
      .catch(() => undefined);
    return () => {
      cancelled = true;
    };
  }, [userId, page]);

  if (error) return <p className="error">{error}</p>;
  if (!profile) return <Spinner />;

  const isMe = me?.id === userId;
  const maxPage = Math.max(1, Math.ceil(total / size));

  return (
    <div className="form-page narrow-wide">
      <div className="profile-head">
        <Avatar name={profile.displayName} size={64} />
        <div>
          <h1>{profile.displayName}</h1>
          <div className="meta-row">
            <span className="rep-score">{profile.reputation} 声誉</span>
            {isMe && profile.availablePoints !== undefined && (
              <span className="muted">
                · 可用 {profile.availablePoints} · 冻结 {profile.frozenPoints ?? 0}
              </span>
            )}
          </div>
        </div>
      </div>

      <h3>徽章</h3>
      {profile.badges.length === 0 ? (
        <p className="muted">还没有获得徽章。</p>
      ) : (
        <div className="badge-grid">
          {profile.badges.map((b) => (
            <div key={b.code} className="badge-card" title={b.description}>
              <span className="badge-icon">🏅</span>
              <div>
                <div className="badge-name">{b.name}</div>
                <div className="muted">{b.description}</div>
              </div>
            </div>
          ))}
        </div>
      )}

      <h3>积分流水</h3>
      {ledger.length === 0 ? (
        <EmptyState title="暂无积分流水" hint="你的回答被采纳、投票、赢得悬赏等都会记在这里。" />
      ) : (
        <table className="board">
          <thead>
            <tr>
              <th>事项</th>
              <th>变动</th>
              <th>时间</th>
            </tr>
          </thead>
          <tbody>
            {ledger.map((entry) => (
              <tr key={entry.id}>
                <td>{entry.reasonLabel}</td>
                <td className={entry.delta >= 0 ? 'delta-up' : 'delta-down'}>
                  {entry.delta >= 0 ? `+${entry.delta}` : entry.delta}
                </td>
                <td className="muted">{new Date(entry.createdAt).toLocaleString('zh-CN')}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {maxPage > 1 && (
        <div className="pager">
          <button disabled={page <= 1} onClick={() => setPage((p) => Math.max(1, p - 1))}>
            ← 上一页
          </button>
          <span className="muted">
            第 {page} / {maxPage} 页
          </span>
          <button disabled={page >= maxPage} onClick={() => setPage((p) => p + 1)}>
            下一页 →
          </button>
        </div>
      )}

      <p>
        <Link to="/">返回问题列表</Link>
      </p>
    </div>
  );
}
