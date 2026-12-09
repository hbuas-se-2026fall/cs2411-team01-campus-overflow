import { useEffect, useMemo, useRef, useState } from 'react';
import { api } from '../api';
import { renderMarkdown } from '../markdown';
import type { UserHandle } from '../types';

type Props = {
  value: string;
  onChange: (value: string) => void;
  rows?: number;
  placeholder?: string;
  /** 开启后在编辑器内输入 @ 弹出昵称补全下拉。 */
  mentionable?: boolean;
};

type MentionToken = { start: number; query: string };

/**
 * Markdown 编辑器：桌面端左右分栏实时预览；窄屏（≤720px）切换「编辑 / 预览」两个页签，
 * 避免手机上左右两栏把内容压成一条。开启 mentionable 后支持 @ 昵称补全。
 */
export function MarkdownEditor({
  value,
  onChange,
  rows = 12,
  placeholder,
  mentionable = false,
}: Props) {
  const [pane, setPane] = useState<'write' | 'preview'>('write');
  const html = useMemo(() => renderMarkdown(value), [value]);
  const taRef = useRef<HTMLTextAreaElement>(null);
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<UserHandle[]>([]);
  const [active, setActive] = useState(0);

  useEffect(() => {
    if (!mentionable || !query) return;
    let cancelled = false;
    const timer = window.setTimeout(() => {
      api
        .autocompleteUsers(query)
        .then((r) => {
          if (cancelled) return;
          setResults(r);
          setActive(0);
        })
        .catch(() => {
          if (!cancelled) setResults([]);
        });
    }, 150);
    return () => {
      cancelled = true;
      window.clearTimeout(timer);
    };
  }, [query, mentionable]);

  const detectMention = (text: string, caret: number): MentionToken | null => {
    const before = text.slice(0, caret);
    const m = before.match(/@([^\s@]*)$/);
    if (!m) return null;
    return { start: before.length - m[0].length, query: m[1] };
  };

  const updateFromInput = (e: React.ChangeEvent<HTMLTextAreaElement>) => {
    onChange(e.target.value);
    const caret = e.target.selectionStart;
    const token = detectMention(e.target.value, caret);
    setQuery(token?.query ?? '');
    setResults([]);
  };

  const applyMention = (user: UserHandle) => {
    const ta = taRef.current;
    const caret = ta?.selectionStart ?? value.length;
    const token = detectMention(value, caret);
    if (!token) return;
    const next = value.slice(0, token.start) + `@${user.displayName} ` + value.slice(caret);
    onChange(next);
    setResults([]);
    setQuery('');
    requestAnimationFrame(() => {
      const el = taRef.current;
      if (el) {
        const pos = token.start + user.displayName.length + 2;
        el.focus();
        el.setSelectionRange(pos, pos);
      }
    });
  };

  const onKeyDown = (e: React.KeyboardEvent<HTMLTextAreaElement>) => {
    if (results.length === 0) return;
    if (e.key === 'ArrowDown') {
      e.preventDefault();
      setActive((i) => (i + 1) % results.length);
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      setActive((i) => (i - 1 + results.length) % results.length);
    } else if (e.key === 'Enter') {
      e.preventDefault();
      applyMention(results[active]);
    } else if (e.key === 'Escape') {
      setResults([]);
      setQuery('');
    }
  };

  return (
    <div className="md-editor">
      <div className="md-tabs" role="tablist">
        <button
          type="button"
          className={pane === 'write' ? 'active' : ''}
          onClick={() => setPane('write')}
        >
          编辑
        </button>
        <button
          type="button"
          className={pane === 'preview' ? 'active' : ''}
          onClick={() => setPane('preview')}
        >
          预览
        </button>
      </div>
      <div className="md-panes">
        <div className="md-input-wrap">
          <textarea
            ref={taRef}
            className={pane === 'write' ? 'pane' : 'pane md-hidden'}
            rows={rows}
            value={value}
            placeholder={placeholder}
            onChange={updateFromInput}
            onKeyDown={onKeyDown}
          />
          {mentionable && results.length > 0 && (
            <ul className="mention-pop">
              {results.map((u, i) => (
                <li
                  key={u.id}
                  className={i === active ? 'active' : ''}
                  onMouseDown={(ev) => {
                    ev.preventDefault();
                    applyMention(u);
                  }}
                >
                  {u.displayName}
                  {u.verified && <span className="verified"> ✔</span>}
                  <span className="muted"> @{u.username}</span>
                </li>
              ))}
            </ul>
          )}
        </div>
        <div
          className={pane === 'preview' ? 'pane preview' : 'pane preview md-hidden'}
          // 渲染前已整体转义 HTML，这里放入的是本模块受控生成的标签
          dangerouslySetInnerHTML={{
            __html: html || '<p class="muted">（这里实时显示预览）</p>',
          }}
        />
      </div>
    </div>
  );
}
