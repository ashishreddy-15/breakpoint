import { lazy, Suspense, useCallback, useEffect, useState, type FormEvent } from 'react';
import { ArrowRight, Check, ChevronRight, CircleHelp, Clock3, Play } from 'lucide-react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { api, errorMessage, type Attempt, type Progress, type Topic, type Variant } from './api';
import { BackLink, CheatCard, CodeBlock, ErrorNotice, Loading, PageTitle, useResource, type Mode } from './shared';

const JavaEditor = lazy(() => import('./JavaEditor'));
type Step = 'intro' | 'warmup' | 'solve' | 'defend' | 'done';
type Choice = { prompt: string; snippet: string | null; options: string[] | null };
const steps = { intro: 'Cheat card', warmup: 'Warm-up', solve: 'Drill', defend: 'Defend' } as const;
const statuses: Record<Attempt['status'], string> = {
  PASS: 'Passed',
  FAIL: 'Try again',
  COMPILE_ERROR: 'Compilation error',
  TIMEOUT: 'Time limit reached',
  BUSY: 'Runner busy',
  UNAVAILABLE: 'Runner unavailable',
};

export default function Drill() {
  const { topicId = '' } = useParams();
  const [query] = useSearchParams();
  const queryMode = query.get('mode');
  const mode: Mode = queryMode === 'review' || queryMode === 'interview' ? queryMode : 'guided';
  const load = useCallback((signal: AbortSignal) => api.topic(topicId, signal), [topicId]);
  const topic = useResource(load, topicId);
  if (topic.error) return <ErrorNotice message={topic.error} retry={topic.reload} expired={topic.expired} />;
  if (!topic.data) return <Loading />;
  return <Workspace key={`${topicId}-${mode}`} topic={topic.data} mode={mode} />;
}

function Workspace({ topic, mode }: { topic: Topic; mode: Mode }) {
  const [step, setStep] = useState<Step>(mode === 'guided' ? 'intro' : 'solve');
  const [variant, setVariant] = useState<Variant>(
    topic.kind === 'SPRING' ? 'SPRING' : mode === 'guided' ? 'GUIDED' : mode === 'review' ? 'CURVEBALL' : 'BLANK',
  );
  const starter = starterCode(topic, variant);
  const [source, setSource] = useState(starter);
  const [choice, setChoice] = useState<number | null>(null);
  const [warmup, setWarmup] = useState<{ correct: boolean; feedback: string }>();
  const [hints, setHints] = useState<string[]>([]);
  const [result, setResult] = useState<Attempt>();
  const [explanation, setExplanation] = useState('');
  const [rubric, setRubric] = useState<string[]>([]);
  const [matched, setMatched] = useState<number[]>([]);
  const [done, setDone] = useState<Progress>();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [startedAt] = useState(() => Date.now());
  const [noteOverride, setNoteOverride] = useState<string>();
  const [savedNote, setSavedNote] = useState<string>();
  const noteData = useResource(api.skim, 'drill-note');
  const existingNote = noteData.data?.find(item => item.topicId === topic.id)?.note ?? '';
  const note = noteOverride ?? existingNote;
  const persistedNote = savedNote ?? existingNote;

  async function act(operation: () => Promise<void>) {
    setBusy(true);
    setError('');
    try { await operation(); }
    catch (failure) { setError(errorMessage(failure)); }
    finally { setBusy(false); }
  }

  function nextStep(next: Step) {
    setError('');
    setChoice(null);
    setStep(next);
  }

  function advanceSolve() {
    if (variant === 'GUIDED') {
      setVariant('BLANK');
      setSource(starterCode(topic, 'BLANK'));
      setResult(undefined);
      return;
    }
    nextStep('defend');
  }

  function submitAttempt(event: FormEvent) {
    event.preventDefault();
    const payload = variant === 'SPRING' ? { choice: choice ?? undefined } : { source };
    void act(async () => setResult(await api.attempt(topic.id, { variant, ...payload, hinted: hints.length > 0 })));
  }

  const order = mode === 'guided' ? Object.entries(steps) : Object.entries(steps).slice(2);
  const navigation = (
    <ol className="drill-steps" aria-label="Drill progress">
      {order.map(([id, label], index) => {
        const activeIndex = step === 'done' ? order.length : order.findIndex(([key]) => key === step);
        return <li key={id} aria-current={id === step ? 'step' : undefined} className={index < activeIndex ? 'step-complete' : ''}>
          <span>{index < activeIndex ? <Check size={13} /> : index + 1}</span>{label}
        </li>;
      })}
    </ol>
  );

  return (
    <>
      <BackLink to={mode === 'review' ? '/review' : `/tracks/${encodeURIComponent(topic.trackId)}`}>
        {mode === 'review' ? 'Review queue' : topic.trackTitle}
      </BackLink>
      <PageTitle title={topic.title} description={topic.summary} action={
        mode === 'interview' && <Timer startedAt={startedAt} running={step !== 'done'} />
      } />
      {navigation}
      <section className="panel workspace">
        {step === 'intro' && <>
          <h2>60-second cheat card</h2>
          <CheatCard card={topic.cheatCard} />
          <div className="actions"><button className="button primary" onClick={() => nextStep('warmup')}>Start warm-up <ArrowRight size={17} /></button>
            <button className="button secondary" onClick={() => nextStep('warmup')}>Skip cheat card</button>
          </div>
        </>}
        {step === 'warmup' && <>
          <h2>Warm-up</h2>
          <form onSubmit={event => {
            event.preventDefault();
            if (choice !== null) void act(async () => setWarmup(await api.warmup(topic.id, choice)));
          }}>
            <Choices group="warmup" question={topic.warmup} active={choice} setActive={value => { setChoice(value); setWarmup(undefined); }} disabled={warmup?.correct || busy} />
            {warmup && <p className={`feedback ${warmup.correct ? 'positive' : ''}`} role="status">{warmup.feedback}</p>}
            <div className="actions">
              {warmup?.correct
                ? <button type="button" className="button primary" onClick={() => nextStep('solve')}>Start drill <ArrowRight size={17} /></button>
                : <button className="button primary" disabled={choice === null || busy || !!warmup}>Check answer</button>}
              {warmup && !warmup.correct && <button type="button" className="button secondary" onClick={() => nextStep('solve')}>Continue to drill</button>}
            </div>
          </form>
        </>}
        {step === 'solve' && <>
          <h2>{variant === 'SPRING' ? 'Spot the production bug' : variant === 'GUIDED' ? 'Guided fix' : variant === 'CURVEBALL' ? 'Review curveball' : 'Write from scratch'}</h2>
          <form onSubmit={submitAttempt}>
            {variant === 'SPRING'
              ? <Choices group="drill" question={topic.drill} active={choice} setActive={value => { setChoice(value); setResult(undefined); }} disabled={busy || result?.status === 'PASS'} />
              : <>
                <p>{variant === 'CURVEBALL' ? topic.drill.curveballPrompt : topic.drill.prompt}</p>
                <Suspense fallback={<Loading />}>
                  <JavaEditor key={variant} initialCode={starter} onChange={setSource} readOnly={busy || result?.status === 'PASS'} />
                </Suspense>
              </>}
            {mode === 'guided' && (variant === 'GUIDED' || variant === 'SPRING') && topic.drill.hintCount > 0 && <>
              {hints.map(hint => <p className="feedback" key={hint}>{hint}</p>)}
              {hints.length < topic.drill.hintCount && result?.status !== 'PASS' &&
                <button type="button" className="button text-button" disabled={busy} onClick={() => void act(async () => {
                  const { hint } = await api.hint(topic.id, hints.length);
                  setHints([...hints, hint]);
                })}><CircleHelp size={17} />{hints.length ? 'Reveal next hint' : 'Reveal a hint'}</button>}
            </>}
            {result && <div className={`feedback ${result.status === 'PASS' ? 'positive' : 'warning'}`} role="status">
              <strong>{statuses[result.status]}</strong>
              {result.output && <pre className="runner-output">{result.output}</pre>}
            </div>}
            <div className="actions">
              {result?.status === 'PASS'
                ? <button type="button" className="button primary" disabled={variant !== 'GUIDED' && result.attemptId === null} onClick={advanceSolve}>
                  {variant === 'GUIDED' ? 'Write from scratch' : 'Defend your answer'} <ArrowRight size={17} />
                </button>
                : <button className="button primary" disabled={busy || (variant === 'SPRING' ? choice === null : !source.trim())}>
                  {variant !== 'SPRING' && <Play size={16} />}{busy ? 'Checking…' : variant === 'SPRING' ? 'Check answer' : 'Run checks'}
                </button>}
            </div>
          </form>
        </>}
        {step === 'defend' && <>
          <h2>Defend the why</h2>
          <p>{topic.defense.prompt}</p>
          <form onSubmit={event => {
            event.preventDefault();
            const attemptId = result?.attemptId;
            if (attemptId == null || !explanation.trim()) return;
            void act(async () => {
              if (!rubric.length) {
                const revealed = await api.reveal(attemptId, explanation.trim());
                setRubric(revealed.rubric);
              } else {
                const defense = await api.defend(attemptId, matched);
                setDone(defense.status);
                nextStep('done');
              }
            });
          }}>
            <label className="field">Your explanation
              <textarea rows={4} readOnly={rubric.length > 0} value={explanation} required maxLength={2000} onChange={event => setExplanation(event.target.value)} />
            </label>
            {!!rubric.length && <fieldset className="choices">
              <legend>Which points did your explanation cover?</legend>
              {rubric.map((text, index) => <label key={text} className="choice">
                <input type="checkbox" checked={matched.includes(index)} onChange={event => setMatched(
                  event.target.checked ? [...matched, index] : matched.filter(point => point !== index),
                )} />{text}
              </label>)}
            </fieldset>}
            <div className="actions">
              <button className="button primary" disabled={busy || !explanation.trim()}>{rubric.length ? 'Save self-check' : 'Reveal rubric'} <ChevronRight size={17} /></button>
            </div>
          </form>
        </>}
        {step === 'done' && <>
          <span className="completion-icon"><Check size={23} /></span>
          <h2>{done === 'MASTERED' ? 'Topic mastered' : 'Self-check saved'}</h2>
          {done === 'IN_REVIEW' && <p>This topic is queued for another practice session.</p>}
          <form onSubmit={event => {
            event.preventDefault();
            void act(async () => {
              await api.saveNote(topic.id, note.trim());
              setSavedNote(note.trim());
            });
          }}>
            <label className="field">Personal gotcha note
              <input value={note} maxLength={280} onChange={event => {
                setNoteOverride(event.target.value);
              }} />
            </label>
            <div className="actions">
              <button className="button primary" disabled={busy || noteOverride === undefined || note.trim() === persistedNote}>Save note</button>
              <Link className="button secondary" to="/">Back to practice</Link>
              {savedNote !== undefined && note.trim() === savedNote && <span className="quiet" role="status">Note saved</span>}
            </div>
          </form>
        </>}
        {error && <ErrorNotice message={error} />}
      </section>
    </>
  );
}

function starterCode(topic: Topic, variant: Variant) {
  if (variant === 'GUIDED') return topic.drill.guidedCode ?? '';
  if (variant === 'CURVEBALL') return topic.drill.curveballCode ?? '';
  return topic.drill.blankCode ?? '';
}

function Choices({ group, question, active, setActive, disabled }: {
  group: string;
  question: Choice;
  active: number | null;
  setActive: (index: number) => void;
  disabled: boolean;
}) {
  return (
    <fieldset className="choices" disabled={disabled}>
      <legend>{question.prompt}</legend>
      {question.snippet && <CodeBlock>{question.snippet}</CodeBlock>}
      {question.options?.map((option, index) => (
        <label className="choice" key={option}>
          <input type="radio" name={group} checked={active === index} onChange={() => setActive(index)} />{option}
        </label>
      ))}
    </fieldset>
  );
}

function Timer({ startedAt, running }: { startedAt: number; running: boolean }) {
  const [seconds, setSeconds] = useState(0);
  useEffect(() => {
    if (!running) return;
    const timer = window.setInterval(() => setSeconds(Math.floor((Date.now() - startedAt) / 1000)), 1000);
    return () => window.clearInterval(timer);
  }, [startedAt, running]);

  const minutes = String(Math.floor(seconds / 60)).padStart(2, '0');
  const remainder = String(seconds % 60).padStart(2, '0');
  return <span className="timer" role="timer" aria-label="Interview elapsed time"><Clock3 size={17} />{minutes}:{remainder}</span>;
}
