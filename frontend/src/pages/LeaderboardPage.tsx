import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api';
import { Avatar } from '../components/Avatar';
import { EmptyState } from '../components/Status';
import type { LeaderboardEntry } from '../types';

const PERIODS = [
  ['week', '本周'],
  ['month', '本月'],
  ['term', '本学期'],
  ['all', '总榜'],
] as const;

const MEDALS = ['🥇', '🥈', '🥉'];

export function LeaderboardPage() {
  const [period, setPeriod] = useState<string>('week');
  const [rows, setRows] = useState<LeaderboardEntry[]>([]);

  useEffect(() => {
    let cancelled = false;
    api
      .leaderboard(period)
      .then((data) => {
        if (!cancelled) setRows(data);
      })
      .catch(() => {
        if (!cancelled) setRows([]);
      });
    return () => {
      cancelled = true;
    };
  }, [period]);

  return (
    <div className="form-page narrow-wide">
      <h1>声誉排行榜</h1>
      <div className="tabs">
        {PERIODS.map(([value, label]) => (
          <button
            key={value}
            className={period === value ? 'active' : ''}
            onClick={() => setPeriod(value)}
          >
            {label}
          </button>
        ))}
      </div>

      {rows.length === 0 && (
        <EmptyState title="这个周期还没有数据" hint="多提问、回答并被采纳后，声誉会进入排行榜。" />
      )}

      <table className="board leaderboard">
        <thead>
          <tr>
            <th>名次</th>
            <th>用户</th>
            <th>声誉</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((r, i) => (
            <tr key={r.userId}>
              <td>
                <span className={`rank rank-${r.rank}`}>{MEDALS[i] ?? r.rank}</span>
              </td>
              <td>
                <span className="leaderboard-user">
                  <Avatar name={r.displayName} size={28} verified={r.verified} />
                  <Link to={`/users/${r.userId}`}>{r.displayName}</Link>
                  {r.verified && (
                    <span className="verified" title="已认证">
                      ✔
                    </span>
                  )}
                </span>
              </td>
              <td className="score-num">{r.score}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
