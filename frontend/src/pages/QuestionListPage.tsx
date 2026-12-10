import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth';
import { Avatar } from '../components/Avatar';
import { EmptyState, Spinner } from '../components/Status';
import type { Page, QuestionSummary, SearchResult } from '../types';

type Row = QuestionSummary | SearchResult;

export function QuestionListPage() {
  const { me } = useAuth();
  const [data, setData] = useState<Page<Row> | null>(null);
  const [tags, setTags] = useState<{ name: string; questionCount: number }[]>([]);
  const [keyword, setKeyword] = useState('');
  const [activeTag, setActiveTag] = useState<string | undefined>();
  const [sort, setSort] = useState('newest');
  const [unanswered, setUnanswered] = useState(false);
  const [page, setPage] = useState(1);
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelled = false;
    api
      .popularTags()
      .then((t) => {
        if (!cancelled) setTags(t);
      })
      .catch(() => undefined);
    return () => {
      cancelled = true;
    };
  }, []);

  const searching = keyword.trim() !== '' || !!activeTag || unanswered || sort !== 'newest';

  useEffect(() => {
    let cancelled = false;
    const promise = searching
      ? api.search(keyword.trim(), { tag: activeTag, sort, unanswered, page })
      : api.questions(page);
    promise
      .then((r) => {
        if (!cancelled) {
          setData(r);
          setError('');
        }
      })
      .catch((e) => {
        if (!cancelled) setError(e.message);
      });
    return () => {
      cancelled = true;
    };
  }, [searching, keyword, activeTag, sort, unanswered, page]);

  const resetPage = () => setPage(1);

  return (
    <div className="layout">
      <section>
        <div className="toolbar">
          <input
            placeholder="搜索问题（支持中文全文检索）"
            value={keyword}
            onChange={(e) => {
              setKeyword(e.target.value);
              resetPage();
            }}
          />
          <select
            value={sort}
            onChange={(e) => {
              setSort(e.target.value);
              resetPage();
            }}
          >
            <option value="newest">最新</option>
            <option value="active">最近活跃</option>
            <option value="hot">得分最高</option>
            <option value="relevance">相关度</option>
          </select>
          <label className="check">
            <input
              type="checkbox"
              checked={unanswered}
              onChange={(e) => {
                setUnanswered(e.target.checked);
                resetPage();
              }}
            />
            仅看未回答
          </label>
          {me && (
            <Link className="primary" to="/ask">
              我要提问
            </Link>
          )}
        </div>

        {activeTag && (
          <p className="muted">
            标签筛选：<b>{activeTag}</b>{' '}
            <button
              className="link"
              onClick={() => {
                setActiveTag(undefined);
                resetPage();
              }}
            >
              清除
            </button>
          </p>
        )}
        {error && <p className="error">{error}</p>}

        {data === null && <Spinner />}

        {data && data.items.length === 0 && (
          <EmptyState
            title="没有匹配的问题"
            hint="换个关键词、标签，或勾选“仅看未回答”再试试。"
            action={
              me ? (
                <Link className="primary" to="/ask">
                  发布第一个问题
                </Link>
              ) : undefined
            }
          />
        )}

        <ul className="qlist">
          {data?.items.map((q) => (
            <li key={q.id}>
              <div className="stats">
                <span>
                  <b>{q.score}</b> 票
                </span>
                <span className={q.accepted ? 'accepted' : ''}>
                  <b>{q.answerCount}</b> 回答
                </span>
                <span>{q.viewCount} 浏览</span>
              </div>
              <div className="qmain">
                <div className="qtitle-row">
                  <Link className="qtitle" to={`/questions/${q.id}`}>
                    {q.title}
                  </Link>
                  {q.accepted && <span className="pill pill-ok">已采纳</span>}
                </div>
                <p className="excerpt">{q.excerpt}</p>
                <div className="tagrow">
                  {q.tags.map((t) => (
                    <button
                      key={t}
                      className="tag"
                      onClick={() => {
                        setActiveTag(t);
                        resetPage();
                      }}
                    >
                      {t}
                    </button>
                  ))}
                </div>
                <div className="meta-row">
                  <Avatar
                    name={q.author.displayName}
                    size={22}
                    role={q.author.role}
                    verified={q.author.verified}
                  />
                  <span className="muted">
                    {q.author.displayName} · {new Date(q.createdAt).toLocaleString('zh-CN')}
                  </span>
                </div>
              </div>
            </li>
          ))}
        </ul>

        {data && data.items.length > 0 && (
          <div className="pager">
            <button disabled={page <= 1} onClick={() => setPage((p) => Math.max(1, p - 1))}>
              ← 上一页
            </button>
            <span className="muted">
              第 {data.page} / {Math.max(1, Math.ceil(data.total / data.size))} 页 · 共 {data.total}{' '}
              条
            </span>
            <button
              disabled={page >= Math.ceil(data.total / data.size)}
              onClick={() => setPage((p) => p + 1)}
            >
              下一页 →
            </button>
          </div>
        )}
      </section>

      <aside>
        <h3>热门标签</h3>
        <div className="tagrow">
          {tags.map((t) => (
            <button
              key={t.name}
              className="tag"
              onClick={() => {
                setActiveTag(t.name);
                resetPage();
              }}
            >
              {t.name}
              <span className="count">{t.questionCount}</span>
            </button>
          ))}
        </div>
      </aside>
    </div>
  );
}
