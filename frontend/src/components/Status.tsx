/** 加载中：居中 spinner，避免页面只显示一行干巴巴的“加载中…”。 */
export function Spinner({ label = '加载中…' }: { label?: string }) {
  return (
    <div className="status">
      <span className="spinner" aria-label={label} />
      <span className="muted">{label}</span>
    </div>
  );
}

/** 空状态：图标 + 标题 + 可选提示与操作按钮。 */
export function EmptyState({
  title,
  hint,
  action,
}: {
  title: string;
  hint?: string;
  action?: React.ReactNode;
}) {
  return (
    <div className="empty-state">
      <div className="empty-icon" aria-hidden>
        💬
      </div>
      <h3>{title}</h3>
      {hint && <p className="muted">{hint}</p>}
      {action}
    </div>
  );
}
