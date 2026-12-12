import { useEffect, useState, type ReactNode } from 'react';
import { AlertCircle, ArrowLeft } from 'lucide-react';
import { Link } from 'react-router-dom';
import { ApiError, errorMessage, type CheatCard as Card, type Progress } from './api';

type State<T> = { data: T | null; error: string | null; expired: boolean };

export function useResource<T>(load: (signal: AbortSignal) => Promise<T>, key: string) {
  const [sequence, setSequence] = useState(0);
  const [stored, setStored] = useState<{ key: string; sequence: number; result: State<T> }>();
  useEffect(() => {
    const controller = new AbortController();
    void load(controller.signal).then(
      data => {
        if (!controller.signal.aborted) setStored({ key, sequence, result: { data, error: null, expired: false } });
      },
      error => {
        if (!controller.signal.aborted) {
          setStored({
            key, sequence,
            result: { data: null, error: errorMessage(error), expired: error instanceof ApiError && error.status === 401 },
          });
        }
      },
    );
    return () => controller.abort();
  }, [load, key, sequence]);

  const result = stored?.key === key && stored.sequence === sequence
    ? stored.result
    : { data: null, error: null, expired: false };
  return { ...result, reload: () => setSequence(value => value + 1) };
}

export function Loading() {
  return <p className="loading" role="status">Loading…</p>;
}

export function ErrorNotice({ message, retry, expired }: { message: string; retry?: () => void; expired?: boolean }) {
  return (
    <div className="notice error">
      <p role="alert"><AlertCircle size={17} />{message}</p>
      {expired
        ? <button className="button secondary" onClick={() => window.location.reload()}>Sign in again</button>
        : retry && <button className="button secondary" onClick={retry}>Try again</button>}
    </div>
  );
}

export function PageTitle({ title, description, action }: { title: string; description?: string; action?: ReactNode }) {
  return (
    <header className="page-title">
      <div><h1>{title}</h1>{description && <p>{description}</p>}</div>
      {action}
    </header>
  );
}

export function BackLink({ to, children }: { to: string; children: ReactNode }) {
  return <Link className="back-link" to={to}><ArrowLeft size={16} />{children}</Link>;
}

export const progressLabel: Record<Progress, string> = {
  NEW: 'New',
  IN_PROGRESS: 'Started',
  IN_REVIEW: 'In review',
  MASTERED: 'Mastered',
};

export function ProgressBadge({ status }: { status: Progress }) {
  return <span className={`progress-badge ${status.toLowerCase()}`}>{progressLabel[status]}</span>;
}

export function CodeBlock({ children }: { children: string }) {
  return <pre className="code-block"><code>{children}</code></pre>;
}

export function CheatCard({ card }: { card: Card }) {
  return (
    <div className="cheat-card">
      <p className="core-rule">{card.rule}</p>
      <CodeBlock>{card.syntax}</CodeBlock>
      <h3>Production traps</h3>
      <ul className="trap-list">{card.traps.map(trap => <li key={trap}>{trap}</li>)}</ul>
      <blockquote>{card.oneLiner}</blockquote>
    </div>
  );
}

export type Mode = 'guided' | 'interview' | 'review';

export function drillUrl(topicId: string, mode: Mode = 'guided') {
  return `/drill/${encodeURIComponent(topicId)}${mode === 'guided' ? '' : `?mode=${mode}`}`;
}

export function dueLabel(value: string) {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return 'Due';
  return date <= new Date()
    ? 'Due now'
    : `Due ${new Intl.DateTimeFormat(undefined, { month: 'short', day: 'numeric' }).format(date)}`;
}
