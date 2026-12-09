import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth';
import type { LedgerEntry, ReputationProfile } from '../types';

export function ProfilePage() {
  const { id } = useParams();
  const userId = Number(id);
  const { me } = useAuth();
  const [profile, setProfile] = useState<ReputationProfile | null>(null);
  const [ledger, setLedger] = useState<LedgerEntry[]>([]);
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
      .reputationLedger(userId)
      .then((p) => {
        if (!cancelled) setLedger(p.items);
      })
      .catch(() => undefined);
    return () => {
      cancelled = true;
    };
  }, [userId]);

  if (error) return <p className="muted">{error}</p>;
  if (!profile) return <p className="muted">加载中…</p>;

  const isMe = me?.id === userId;

  return (
    <div className="form-page">
      <h1>
        {profile.displayName}
        {profile.badges.length > 0 && <span className="muted"> · 声誉 {profile.reputation}</span>}
      </h1>

      <div className="board">
        {isMe && profile.availablePoints !== undefined && (
          <p className="muted">
            可用积分 {profile.availablePoints} · 冻结积分 {profile.frozenPoints ?? 0}
          </p>
        )}
      </div>

      <h3>徽章</h3>
      {profile.badges.length === 0 ? (
        <p className="muted">还没有获得徽章。</p>
      ) : (
        <div className="tagrow">
          {profile.badges.map((b) => (
            <span key={b.code} className="tag" title={b.description}>
              {b.name}
            </span>
          ))}
        </div>
      )}

      <h3>积分流水</h3>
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
              <td className={entry.delta >= 0 ? 'muted' : 'muted'}>
                {entry.delta >= 0 ? `+${entry.delta}` : entry.delta}
              </td>
              <td className="muted">{new Date(entry.createdAt).toLocaleString('zh-CN')}</td>
            </tr>
          ))}
          {ledger.length === 0 && (
            <tr>
              <td colSpan={3} className="muted">
                暂无积分流水。
              </td>
            </tr>
          )}
        </tbody>
      </table>

      <p>
        <Link to="/">返回问题列表</Link>
      </p>
    </div>
  );
}
