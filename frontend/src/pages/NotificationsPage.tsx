import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api';
import { EmptyState } from '../components/Status';
import type { Notification } from '../types';

const TYPE_META: Record<string, { icon: string; label: string }> = {
  ANSWER_RECEIVED: { icon: '💬', label: '新回答' },
  ANSWER_ACCEPTED: { icon: '✔️', label: '被采纳' },
  ANSWER_ENDORSED: { icon: '🌟', label: '教师认证' },
  MENTIONED: { icon: '@️', label: '提到我' },
  BOUNTY_AWARDED: { icon: '🎁', label: '悬赏奖励' },
  BADGE_AWARDED: { icon: '🏅', label: '徽章' },
  CONTENT_DELETED: { icon: '🗑', label: '内容被删除' },
};

export function NotificationsPage() {
  const [items, setItems] = useState<Notification[]>([]);
  const [page, setPage] = useState(1);
  const [total, setTotal] = useState(0);
  const [size, setSize] = useState(20);

  const load = useCallback(() => {
    api
      .notifications(page)
      .then((p) => {
        setItems(p.items);
        setTotal(p.total);
        setSize(p.size);
      })
      .catch(() => undefined);
  }, [page]);

  useEffect(() => {
    let cancelled = false;
    api
      .notifications(page)
      .then((p) => {
        if (cancelled) return;
        setItems(p.items);
        setTotal(p.total);
        setSize(p.size);
      })
      .catch(() => undefined);
    return () => {
      cancelled = true;
    };
  }, [page]);

  const markRead = (n: Notification) => {
    if (n.read) return;
    api.readNotification(n.id).catch(() => undefined);
    setItems((list) => list.map((x) => (x.id === n.id ? { ...x, read: true } : x)));
  };

  const markAll = () =>
    api
      .readAll()
      .then(load)
      .catch(() => undefined);

  const maxPage = Math.max(1, Math.ceil(total / size));

  return (
    <div className="form-page narrow-wide">
      <div className="page-head">
        <h1>通知</h1>
        <button onClick={markAll}>全部标记为已读</button>
      </div>

      {items.length === 0 && (
        <EmptyState title="暂时没有通知" hint="有新回答、被采纳、徽章等动态时会出现在这里。" />
      )}

      <ul className="plain notice-list">
        {items.map((n) => {
          const meta = TYPE_META[n.type] ?? { icon: '🔔', label: '通知' };
          return (
            <li key={n.id} className={`notice ${n.read ? 'is-read' : 'is-unread'}`}>
              <span className="notice-icon">{meta.icon}</span>
              <div className="notice-main">
                <div className="notice-top">
                  <span className="notice-tag">{meta.label}</span>
                  <span className="muted">{new Date(n.createdAt).toLocaleString('zh-CN')}</span>
                </div>
                <Link to={n.link} onClick={() => markRead(n)}>
                  {n.title}
                </Link>
              </div>
            </li>
          );
        })}
      </ul>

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
    </div>
  );
}
