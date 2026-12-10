import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth';
import { Avatar } from '../components/Avatar';
import { BountyDialog, type BountyValue } from '../components/BountyDialog';
import { MarkdownEditor } from '../components/MarkdownEditor';
import { EmptyState, Spinner } from '../components/Status';
import type { Bounty, Comment, QuestionDetail } from '../types';

const BOUNTY_STATUS_LABEL: Record<string, string> = {
  OPEN: '悬赏中',
  AWARDED: '已颁发',
  EXPIRED: '已过期',
};

export function QuestionDetailPage() {
  const { id } = useParams();
  const questionId = Number(id);
  const navigate = useNavigate();
  const { me } = useAuth();
  const [q, setQ] = useState<QuestionDetail | null>(null);
  const [bounty, setBounty] = useState<Bounty | undefined>(undefined);
  const [related, setRelated] = useState<{ id: number; title: string }[]>([]);
  const [draft, setDraft] = useState('');
  const [bountyOpen, setBountyOpen] = useState(false);
  const [editQuestionOpen, setEditQuestionOpen] = useState(false);
  const [editAnswerId, setEditAnswerId] = useState<number | null>(null);
  const [error, setError] = useState('');

  const load = useCallback(() => {
    api
      .question(questionId)
      .then(setQ)
      .catch((e) => setError(e.message));
    api
      .bountyLatest(questionId)
      .then((b) => setBounty(b ?? undefined))
      .catch(() => undefined);
  }, [questionId]);

  useEffect(() => {
    load();
    api
      .related(questionId)
      .then(setRelated)
      .catch(() => undefined);
  }, [load, questionId]);

  const act = (fn: () => Promise<unknown>) =>
    fn()
      .then(load)
      .catch((e) => setError(e.message));

  if (error && !q) return <p className="error">{error}</p>;
  if (!q) return <Spinner />;

  const canManage = q.permissions.canManage;

  const removeQuestion = () => {
    if (!window.confirm('确定删除这个问题吗？删除后不可恢复。')) return;
    api
      .deleteQuestion(q.id)
      .then(() => navigate('/'))
      .catch((e) => setError(e.message));
  };

  return (
    <div className="layout">
      <article>
        <div className="detail-head">
          <h1>{q.title}</h1>
          <div className="meta-row">
            <Avatar
              name={q.author.displayName}
              size={28}
              role={q.author.role}
              verified={q.author.verified}
            />
            <Link to={`/users/${q.author.id}`}>{q.author.displayName}</Link>
            <span className="muted">
              · {new Date(q.createdAt).toLocaleString('zh-CN')} · {q.viewCount} 次浏览
              {q.course && <> · 课程 {q.course.name}</>}
            </span>
          </div>
        </div>

        <BountyBadge bounty={bounty} />

        <div className="post">
          <div className="votebox">
            <button
              aria-label="赞同"
              disabled={!me}
              className={q.myVote === 1 ? 'voted' : ''}
              onClick={() => act(() => api.vote('QUESTION', q.id, q.myVote === 1 ? 0 : 1))}
            >
              ▲
            </button>
            <b>{q.score}</b>
            <button
              aria-label="反对"
              disabled={!me}
              className={q.myVote === -1 ? 'voted-down' : ''}
              onClick={() => act(() => api.vote('QUESTION', q.id, q.myVote === -1 ? 0 : -1))}
            >
              ▼
            </button>
          </div>
          <div className="body">
            <div dangerouslySetInnerHTML={{ __html: q.bodyHtml }} />
            <div className="tagrow">
              {q.tags.map((t) => (
                <span key={t} className="tag">
                  {t}
                </span>
              ))}
            </div>
            <DetailActions
              canEdit={q.permissions.canEdit}
              canDelete={q.permissions.canDelete}
              onEdit={() => setEditQuestionOpen(true)}
              onDelete={removeQuestion}
            />
            <CommentList
              comments={q.comments}
              targetType="QUESTION"
              targetId={q.id}
              onDone={load}
              canComment={!!me}
            />
            {canManage && (!bounty || bounty.status === 'EXPIRED') && (
              <button className="link" onClick={() => setBountyOpen(true)}>
                发起悬赏
              </button>
            )}
          </div>
        </div>

        <h2>{q.answerCount} 个回答</h2>
        {q.answers.map((a) => (
          <div
            className={`post ${q.acceptedAnswerId === a.id ? 'is-accepted' : ''}`}
            key={a.id}
            id={`answer-${a.id}`}
          >
            <div className="votebox">
              <button
                aria-label="赞同"
                disabled={!me}
                className={a.myVote === 1 ? 'voted' : ''}
                onClick={() => act(() => api.vote('ANSWER', a.id, a.myVote === 1 ? 0 : 1))}
              >
                ▲
              </button>
              <b>{a.score}</b>
              <button
                aria-label="反对"
                disabled={!me}
                className={a.myVote === -1 ? 'voted-down' : ''}
                onClick={() => act(() => api.vote('ANSWER', a.id, a.myVote === -1 ? 0 : -1))}
              >
                ▼
              </button>
              {q.acceptedAnswerId === a.id && (
                <span className="check-mark" title="已采纳">
                  ✔
                </span>
              )}
            </div>
            <div className="body">
              <div dangerouslySetInnerHTML={{ __html: a.bodyHtml }} />
              <p className="meta-row">
                <Avatar
                  name={a.author.displayName}
                  size={22}
                  role={a.author.role}
                  verified={a.author.verified}
                />
                <Link to={`/users/${a.author.id}`}>{a.author.displayName}</Link>
                {a.endorsedBy && (
                  <span className="endorsed">教师认证 · {a.endorsedBy.displayName}</span>
                )}
                <span className="muted"> · {new Date(a.createdAt).toLocaleString('zh-CN')}</span>
              </p>
              <div className="actions">
                {q.permissions.canAccept && !q.acceptedAnswerId && (
                  <button onClick={() => act(() => api.accept(q.id, a.id))}>采纳此回答</button>
                )}
                {canManage && !a.endorsedBy && (
                  <button onClick={() => act(() => api.endorse(a.id))}>教师认证</button>
                )}
                {a.canEdit && (
                  <button className="link" onClick={() => setEditAnswerId(a.id)}>
                    编辑
                  </button>
                )}
                {a.canEdit && (
                  <button
                    className="link danger"
                    onClick={() => {
                      if (!window.confirm('确定删除这条回答吗？')) return;
                      act(() => api.deleteAnswer(a.id));
                    }}
                  >
                    删除
                  </button>
                )}
              </div>
              <CommentList
                comments={a.comments}
                targetType="ANSWER"
                targetId={a.id}
                onDone={load}
                canComment={!!me}
              />
            </div>
          </div>
        ))}

        {q.answers.length === 0 && (
          <EmptyState title="还没有回答" hint="登录后写下你的答案，帮助提问者解决问题。" />
        )}

        {me ? (
          <section className="answer-form">
            <h3>写回答</h3>
            <MarkdownEditor
              value={draft}
              onChange={setDraft}
              rows={8}
              mentionable
              placeholder={
                '支持 Markdown，代码请使用 ``` 包裹；输入 @ 可提醒同学，右侧（手机上切到「预览」）可实时看效果'
              }
            />
            <button
              className="primary"
              onClick={() =>
                act(async () => {
                  await api.answer(q.id, draft);
                  setDraft('');
                })
              }
            >
              提交回答
            </button>
          </section>
        ) : (
          <p className="muted">
            <Link to="/login">登录</Link>后可以回答与投票。
          </p>
        )}
        {error && <p className="error">{error}</p>}
        {bountyOpen && (
          <BountyDialog
            onCancel={() => setBountyOpen(false)}
            onConfirm={(value: BountyValue) => {
              setBountyOpen(false);
              act(() => api.bounty(q.id, value.points, value.days));
            }}
          />
        )}
        {editQuestionOpen && (
          <EditQuestionDialog
            question={q}
            onClose={() => setEditQuestionOpen(false)}
            onSaved={() => {
              setEditQuestionOpen(false);
              load();
            }}
          />
        )}
        {editAnswerId && (
          <EditAnswerDialog
            questionId={q.id}
            answerId={editAnswerId}
            initialBody={q.answers.find((a) => a.id === editAnswerId)?.body ?? ''}
            onClose={() => setEditAnswerId(null)}
            onSaved={() => {
              setEditAnswerId(null);
              load();
            }}
          />
        )}
      </article>

      <aside>
        <h3>相关问题</h3>
        <ul className="plain">
          {related.map((r) => (
            <li key={r.id}>
              <Link to={`/questions/${r.id}`}>{r.title}</Link>
            </li>
          ))}
          {related.length === 0 && <li className="muted">暂无</li>}
        </ul>
      </aside>
    </div>
  );
}

function BountyBadge({ bounty }: { bounty?: Bounty }) {
  if (!bounty) return null;
  return (
    <div className={`bounty-badge bounty-${bounty.status.toLowerCase()}`}>
      <span className="bounty-points">🎁 {bounty.points} 分</span>
      <span className="muted">{BOUNTY_STATUS_LABEL[bounty.status]}</span>
      {bounty.status === 'OPEN' && (
        <span className="muted">
          · 截止 {new Date(bounty.expiresAt).toLocaleDateString('zh-CN')}
        </span>
      )}
    </div>
  );
}

function DetailActions({
  canEdit,
  canDelete,
  onEdit,
  onDelete,
}: {
  canEdit: boolean;
  canDelete: boolean;
  onEdit: () => void;
  onDelete: () => void;
}) {
  if (!canEdit && !canDelete) return null;
  return (
    <div className="actions">
      {canEdit && (
        <button className="link" onClick={onEdit}>
          编辑问题
        </button>
      )}
      {canDelete && (
        <button className="link danger" onClick={onDelete}>
          删除问题
        </button>
      )}
    </div>
  );
}

/* ---------------- 评论（支持二级回复） ---------------- */

function CommentList({
  comments,
  targetType,
  targetId,
  onDone,
  canComment,
}: {
  comments: Comment[];
  targetType: 'QUESTION' | 'ANSWER';
  targetId: number;
  onDone: () => void;
  canComment: boolean;
}) {
  const roots = comments.filter((c) => !c.parentId);
  const repliesOf = (parentId: number) => comments.filter((c) => c.parentId === parentId);

  return (
    <div className="comments">
      {roots.map((c) => (
        <CommentNode
          key={c.id}
          comment={c}
          replies={repliesOf(c.id)}
          targetType={targetType}
          targetId={targetId}
          onDone={onDone}
          canComment={canComment}
          depth={0}
        />
      ))}
      {canComment && (
        <ReplyForm
          targetType={targetType}
          targetId={targetId}
          parentId={undefined}
          onDone={onDone}
        />
      )}
    </div>
  );
}

function CommentNode({
  comment,
  replies,
  targetType,
  targetId,
  onDone,
  canComment,
  depth,
}: {
  comment: Comment;
  replies: Comment[];
  targetType: 'QUESTION' | 'ANSWER';
  targetId: number;
  onDone: () => void;
  canComment: boolean;
  depth: number;
}) {
  return (
    <div className="comment-node" style={{ marginLeft: depth * 20 }}>
      <div className="comment">
        <span className="meta-row">
          <Avatar
            name={comment.author.displayName}
            size={20}
            role={comment.author.role}
            verified={comment.author.verified}
          />
          <Link to={`/users/${comment.author.id}`}>{comment.author.displayName}</Link>
          <span className="muted"> · {new Date(comment.createdAt).toLocaleString('zh-CN')}</span>
        </span>
        <span className="comment-body">{comment.body}</span>
      </div>
      {replies.map((r) => (
        <CommentNode
          key={r.id}
          comment={r}
          replies={[]}
          targetType={targetType}
          targetId={targetId}
          onDone={onDone}
          canComment={canComment}
          depth={depth + 1}
        />
      ))}
      {canComment && (
        <ReplyForm
          targetType={targetType}
          targetId={targetId}
          parentId={comment.id}
          onDone={onDone}
          compact
        />
      )}
    </div>
  );
}

function ReplyForm({
  targetType,
  targetId,
  parentId,
  onDone,
  compact,
}: {
  targetType: 'QUESTION' | 'ANSWER';
  targetId: number;
  parentId?: number;
  onDone: () => void;
  compact?: boolean;
}) {
  const [text, setText] = useState('');
  const [open, setOpen] = useState(false);
  if (!open) {
    return (
      <button className="link comment-reply" onClick={() => setOpen(true)}>
        {compact ? '回复' : '添加评论'}
      </button>
    );
  }
  return (
    <div className="comment-form">
      <input
        value={text}
        onChange={(e) => setText(e.target.value)}
        placeholder="评论，可用 @昵称 提醒他人"
        autoFocus
      />
      <button
        onClick={() =>
          api
            .comment(targetType, targetId, text, parentId)
            .then(() => {
              setText('');
              setOpen(false);
              onDone();
            })
            .catch(() => undefined)
        }
      >
        发表
      </button>
    </div>
  );
}

/* ---------------- 编辑弹窗 ---------------- */

function EditQuestionDialog({
  question,
  onClose,
  onSaved,
}: {
  question: QuestionDetail;
  onClose: () => void;
  onSaved: () => void;
}) {
  const [title, setTitle] = useState(question.title);
  const [body, setBody] = useState(question.body);
  const [tags, setTags] = useState(question.tags.join(' '));
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const submit = () => {
    if (saving) return;
    const tagList = tags.split(/[,，\s]+/).filter(Boolean);
    if (tagList.length === 0) {
      setError('至少保留一个标签。');
      return;
    }
    setSaving(true);
    setError('');
    api
      .editQuestion(question.id, {
        courseId: question.course?.id,
        title,
        body,
        tags: tagList,
      })
      .then(onSaved)
      .catch((e) => setError(e.message))
      .finally(() => setSaving(false));
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div
        className="modal modal-wide"
        onClick={(e) => e.stopPropagation()}
        role="dialog"
        aria-modal="true"
      >
        <h3>编辑问题</h3>
        <label>
          标题
          <input value={title} onChange={(e) => setTitle(e.target.value)} />
        </label>
        <label>
          正文（Markdown）
          <MarkdownEditor value={body} onChange={setBody} rows={10} mentionable />
        </label>
        <label>
          标签（空格或逗号分隔，1–5 个）
          <input value={tags} onChange={(e) => setTags(e.target.value)} />
        </label>
        {error && <p className="error">{error}</p>}
        <div className="modal-actions">
          <button onClick={onClose}>取消</button>
          <button className="primary" disabled={saving} onClick={submit}>
            {saving ? '保存中…' : '保存修改'}
          </button>
        </div>
      </div>
    </div>
  );
}

function EditAnswerDialog({
  answerId,
  initialBody,
  onClose,
  onSaved,
}: {
  questionId: number;
  answerId: number;
  initialBody: string;
  onClose: () => void;
  onSaved: () => void;
}) {
  const [body, setBody] = useState(initialBody);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const submit = () => {
    if (saving) return;
    setSaving(true);
    setError('');
    api
      .editAnswer(answerId, body)
      .then(onSaved)
      .catch((e) => setError(e.message))
      .finally(() => setSaving(false));
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div
        className="modal modal-wide"
        onClick={(e) => e.stopPropagation()}
        role="dialog"
        aria-modal="true"
      >
        <h3>编辑回答</h3>
        <MarkdownEditor value={body} onChange={setBody} rows={10} mentionable />
        {error && <p className="error">{error}</p>}
        <div className="modal-actions">
          <button onClick={onClose}>取消</button>
          <button className="primary" disabled={saving} onClick={submit}>
            {saving ? '保存中…' : '保存修改'}
          </button>
        </div>
      </div>
    </div>
  );
}
