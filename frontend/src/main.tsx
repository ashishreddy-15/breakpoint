import { StrictMode, useState, type FormEvent } from 'react';
import { createRoot } from 'react-dom/client';
import { ArrowRight, BookOpen, LayoutGrid, LogOut, RotateCcw } from 'lucide-react';
import { BrowserRouter, Link, NavLink, Route, Routes } from 'react-router-dom';
import { api, errorMessage, type Session } from './api';
import { Home, Review, Skim, TrackPage } from './Pages';
import Drill from './Drill';
import { ErrorNotice, Loading, useResource } from './shared';
import '@fontsource-variable/inter/index.css';
import './style.css';

function App() {
  const session = useResource(api.session, 'session');
  const [updated, setUpdated] = useState<Session>();
  const [actionError, setActionError] = useState('');
  const [signingOut, setSigningOut] = useState(false);
  if (session.error) return <main className="auth-shell"><ErrorNotice message={session.error} retry={session.reload} /></main>;
  const active = updated ?? session.data;
  if (!active) return <main className="auth-shell"><Loading /></main>;
  if (!active.username) return <Auth onSuccess={setUpdated} />;

  async function signOut() {
    setSigningOut(true);
    setActionError('');
    try {
      await api.logout();
      setUpdated(await api.session());
    } catch (error) {
      setActionError(errorMessage(error));
    } finally {
      setSigningOut(false);
    }
  }

  return (
    <div className="app-shell">
      <a className="skip-link" href="#main">Skip to content</a>
      <aside className="sidebar">
        <Link className="brand" to="/"><Brand /></Link>
        <nav aria-label="Main navigation" className="main-nav">
          <NavLink to="/" end><LayoutGrid size={19} />Practice</NavLink>
          <NavLink to="/review"><RotateCcw size={19} />Review queue</NavLink>
          <NavLink to="/skim"><BookOpen size={19} />Skim sheet</NavLink>
        </nav>
        <div className="account">
          <div className="avatar" aria-hidden>{active.username.slice(0, 1).toUpperCase()}</div>
          <span title={active.username}>{active.username}</span>
          <button className="icon-button" type="button" title="Sign out" aria-label="Sign out" disabled={signingOut} onClick={() => void signOut()}><LogOut size={18} /></button>
        </div>
      </aside>
      <main id="main" className="main" tabIndex={-1}>
        {actionError && <ErrorNotice message={actionError} />}
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/tracks/:trackId" element={<TrackPage />} />
          <Route path="/drill/:topicId" element={<Drill />} />
          <Route path="/review" element={<Review />} />
          <Route path="/skim" element={<Skim />} />
          <Route path="*" element={<div className="panel empty"><h1>Page unavailable</h1><Link to="/" className="button secondary">Back to practice</Link></div>} />
        </Routes>
      </main>
    </div>
  );
}

const brandIcon = new URL('./breakpoint.svg', import.meta.url).href;

function Brand() {
  return (
    <>
      <img src={brandIcon} width="24" height="24" alt="" />
      <span>breakpoint</span>
    </>
  );
}

function Auth({ onSuccess }: { onSuccess: (session: Session) => void }) {
  const [register, setRegister] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [created, setCreated] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const username = String(data.get('username')).trim();
    const password = String(data.get('password'));
    setBusy(true);
    setError('');
    setCreated(false);
    try {
      if (register) {
        await api.register({ username, password, inviteCode: String(data.get('inviteCode')).trim() });
      } else {
        await api.login({ username, password });
      }
      const session = await api.session();
      if (session.username) onSuccess(session);
      else if (register) {
        setRegister(false);
        setCreated(true);
      } else {
        setError('Could not start a session. Try signing in again.');
      }
    } catch (failure) {
      setError(errorMessage(failure));
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="auth-shell">
      <div className="auth-form-wrap">
        <div className="brand"><Brand /></div>
        <section className="auth-form" aria-labelledby="auth-title">
          <h1 id="auth-title">{register ? 'Create your account' : 'Sign in'}</h1>
          <p className="quiet">{register ? 'Use your invite code to get started.' : 'Practice Java and Spring Boot in short, hands-on drills.'}</p>
          {created && <p className="feedback positive" role="status">Account created. Sign in to start practicing.</p>}
          <form onSubmit={event => void submit(event)}>
            <label className="field">Username<input name="username" autoComplete="username" maxLength={64} required /></label>
            <label className="field">Password<input name="password" type="password" autoComplete={register ? 'new-password' : 'current-password'} required /></label>
            {register && <label className="field">Invite code<input name="inviteCode" autoComplete="off" required /></label>}
            {error && <ErrorNotice message={error} />}
            <button className="button primary fill" disabled={busy}>
              {busy ? 'Please wait…' : register ? 'Create account' : 'Sign in'} <ArrowRight size={17} />
            </button>
          </form>
          <button className="button text-button" type="button" disabled={busy} onClick={() => {
            setRegister(!register);
            setError('');
            setCreated(false);
          }}>{register ? 'Back to sign in' : 'I have an invite code'}</button>
        </section>
      </div>
    </main>
  );
}

createRoot(document.getElementById('root')!).render(<StrictMode><BrowserRouter><App /></BrowserRouter></StrictMode>);
