export type Session = { username: string | null; csrfToken: string };
export type Progress = 'NEW' | 'IN_PROGRESS' | 'IN_REVIEW' | 'MASTERED';
export type TopicKind = 'SPRING' | 'JAVA';
export type TopicSummary = {
  id: string;
  title: string;
  summary: string;
  kind: TopicKind;
  status: Progress;
};
export type Track = { id: string; title: string; topics: TopicSummary[] };
export type CheatCard = { rule: string; syntax: string; traps: string[]; oneLiner: string };
export type Topic = Omit<TopicSummary, 'status'> & {
  trackId: string;
  trackTitle: string;
  cheatCard: CheatCard;
  warmup: { prompt: string; snippet: string; options: string[] };
  drill: {
    prompt: string;
    snippet: string | null;
    options: string[] | null;
    guidedCode: string | null;
    blankCode: string | null;
    curveballPrompt: string | null;
    curveballCode: string | null;
    hintCount: number;
  };
  defense: { prompt: string };
};
export type ReviewItem = { topicId: string; title: string; dueAt: string };
export type SkimItem = { topicId: string; title: string; cheatCard: CheatCard; note: string | null; weak: boolean };
export type Variant = 'GUIDED' | 'BLANK' | 'CURVEBALL' | 'SPRING';
export type Attempt = {
  attemptId: number | null;
  status: 'PASS' | 'FAIL' | 'COMPILE_ERROR' | 'TIMEOUT' | 'BUSY' | 'UNAVAILABLE';
  output: string;
};

export class ApiError extends Error {
  constructor(readonly status: number, message: string) {
    super(message);
  }
}

let csrfToken: string | undefined;

async function request<T>(path: string, method = 'GET', body?: unknown, signal?: AbortSignal): Promise<T> {
  const headers = new Headers({ Accept: 'application/json' });
  if (body !== undefined) headers.set('Content-Type', 'application/json');
  if (method !== 'GET' && csrfToken) headers.set('X-CSRF-TOKEN', csrfToken);
  const response = await fetch('/api' + path, {
    method,
    headers,
    signal,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  if (!response.ok) {
    const fallback = response.status === 401
      ? path === '/auth/login' ? 'Invalid username or password.' : 'Sign in to continue.'
      : `The request failed (${response.status}). Try again.`;
    const details = await response.json().catch(() => null);
    const message = details?.detail ?? details?.message;
    throw new ApiError(response.status, typeof message === 'string' && message ? message : fallback);
  }
  return response.status === 204 ? undefined as T : response.json() as Promise<T>;
}

export const api = {
  async session(signal?: AbortSignal) {
    const session = await request<Session>('/session', 'GET', undefined, signal);
    csrfToken = session.csrfToken;
    return session;
  },
  login: (data: { username: string; password: string }) => request<void>('/auth/login', 'POST', data),
  register: (data: { username: string; password: string; inviteCode: string }) => request<void>('/auth/register', 'POST', data),
  logout: () => request<void>('/auth/logout', 'POST'),
  tracks: (signal?: AbortSignal) => request<Track[]>('/tracks', 'GET', undefined, signal),
  topic: (id: string, signal?: AbortSignal) => request<Topic>('/topics/' + encodeURIComponent(id), 'GET', undefined, signal),
  review: (signal?: AbortSignal) => request<ReviewItem[]>('/review', 'GET', undefined, signal),
  skim: (signal?: AbortSignal) => request<SkimItem[]>('/skim', 'GET', undefined, signal),
  warmup: (id: string, choice: number) =>
    request<{ correct: boolean; feedback: string }>(`/topics/${encodeURIComponent(id)}/warmup`, 'POST', { choice }),
  attempt: (id: string, data: { variant: Variant; source?: string; choice?: number; hinted?: boolean }) =>
    request<Attempt>(`/topics/${encodeURIComponent(id)}/attempts`, 'POST', data),
  hint: (id: string, index: number) =>
    request<{ hint: string }>(`/topics/${encodeURIComponent(id)}/hint`, 'POST', { index }),
  reveal: (id: number, explanation: string) =>
    request<{ rubric: string[] }>(`/attempts/${id}/reveal`, 'POST', { explanation }),
  defend: (id: number, matched: number[]) =>
    request<{ status: Progress }>(`/attempts/${id}/defend`, 'POST', { matched }),
  saveNote: (id: string, note: string) =>
    request<void>(`/topics/${encodeURIComponent(id)}/note`, 'PUT', { note }),
};

export function errorMessage(error: unknown) {
  return error instanceof Error ? error.message : 'Something went wrong. Try again.';
}
