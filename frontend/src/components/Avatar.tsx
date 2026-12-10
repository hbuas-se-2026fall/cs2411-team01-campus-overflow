const PALETTE = [
  ['#1f6feb', '#dbeafe'],
  ['#2da44e', '#dcfce7'],
  ['#8250df', '#f3e8ff'],
  ['#bf3989', '#fce7f3'],
  ['#bc4c00', '#ffedd5'],
  ['#0e7490', '#cffafe'],
];

export const ROLE_LABEL: Record<string, string> = {
  STUDENT: '学生',
  TA: '助教',
  TEACHER: '教师',
  ADMIN: '管理员',
};

function hash(text: string): number {
  let h = 0;
  for (let i = 0; i < text.length; i += 1) h = (h * 31 + text.charCodeAt(i)) >>> 0;
  return h;
}

type AvatarProps = {
  name: string;
  size?: number;
  role?: string;
  verified?: boolean;
  className?: string;
};

/** 首字母头像：无真实头像时按昵称首字着色，作者、用户、排行榜、通知处复用。 */
export function Avatar({ name, size = 32, role, verified, className }: AvatarProps) {
  const initial = (name || '?').trim().slice(0, 1) || '?';
  const [fg, bg] = PALETTE[hash(name) % PALETTE.length];
  return (
    <span className={`avatar ${className ?? ''}`} style={{ width: size, height: size }}>
      <span
        className="avatar-dot"
        style={{ background: bg, color: fg, fontSize: size * 0.42, lineHeight: `${size}px` }}
      >
        {initial}
      </span>
      {role && (
        <span className="avatar-role" title={ROLE_LABEL[role] ?? role}>
          {ROLE_LABEL[role] ?? role}
        </span>
      )}
      {verified && (
        <span className="avatar-verified" title="已认证">
          ✔
        </span>
      )}
    </span>
  );
}
