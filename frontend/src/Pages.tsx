import { useState } from 'react';
import { ArrowRight, BookOpen, ChevronRight, CodeXml, Leaf, Printer, RotateCcw } from 'lucide-react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { api, type Track } from './api';
import { BackLink, CheatCard, dueLabel, drillUrl, ErrorNotice, Loading, PageTitle, ProgressBadge, useResource, type Mode } from './shared';

export function Home() {
  const tracks = useResource(api.tracks, 'tracks');
  const review = useResource(api.review, 'review');
  const [mode, setMode] = useState<Mode>('guided');

  if (tracks.error) return <ErrorNotice message={tracks.error} retry={tracks.reload} expired={tracks.expired} />;
  if (!tracks.data) return <Loading />;

  const topics = tracks.data.flatMap(track => track.topics);
  const mastered = topics.filter(topic => topic.status === 'MASTERED').length;
  const resume = topics.find(topic => topic.status === 'IN_PROGRESS')
    ?? topics.find(topic => topic.status === 'NEW' && topic.kind === 'SPRING')
    ?? topics.find(topic => topic.status === 'NEW')
    ?? topics[0];
  const due = review.data?.filter(item => new Date(item.dueAt).getTime() <= Date.now()) ?? [];
  const lead = due[0];

  return (
    <>
      <PageTitle title="Practice" action={
        <div className="segmented" role="group" aria-label="Practice mode">
          <button type="button" aria-pressed={mode === 'guided'} onClick={() => setMode('guided')}>Guided</button>
          <button type="button" aria-pressed={mode === 'interview'} onClick={() => setMode('interview')}>Interview</button>
        </div>
      } />
      {resume && (
        <section className="next-drill" aria-label="Next drill">
          <div className="next-drill-label">
            {resume.status === 'IN_PROGRESS' ? 'Continue practice' : 'Next drill'}
            <ChevronRight size={13} />
            {tracks.data.find(track => track.topics.includes(resume))?.title}
          </div>
          <h2>{resume.title}</h2>
          <p>{resume.summary}</p>
          <Link className="button primary" to={drillUrl(resume.id, mode)}>
            {resume.status === 'IN_PROGRESS' ? 'Resume drill' : 'Start drill'} <ArrowRight size={15} />
          </Link>
        </section>
      )}

      {review.error && <ErrorNotice message={review.error} retry={review.reload} expired={review.expired} />}
      {lead && <section className="panel due-banner">
        <span className="track-icon"><RotateCcw size={19} /></span>
        <div><h2>{due.length} due for review</h2><p>{lead.title}</p></div>
        <Link className="button secondary" to={drillUrl(lead.topicId, 'review')}>Start review <ArrowRight size={16} /></Link>
      </section>}

      <div className="section-heading">
        <h2>Learning tracks</h2>
        <span>{mastered} of {topics.length} topics mastered</span>
      </div>
      {tracks.data.length === 0
        ? <p className="panel empty">No learning tracks are available yet.</p>
        : <div className="row-list">{tracks.data.map(track => <TrackRow key={track.id} track={track} mode={mode} />)}</div>}
    </>
  );
}

function TrackRow({ track, mode }: { track: Track; mode: Mode }) {
  const spring = track.topics[0]?.kind === 'SPRING';
  const count = track.topics.filter(topic => topic.status === 'MASTERED').length;
  return (
    <Link className="list-row track-row" to={`/tracks/${encodeURIComponent(track.id)}${mode === 'interview' ? '?mode=interview' : ''}`}>
      <span className={`track-icon ${spring ? 'spring' : 'java'}`}>{spring ? <Leaf size={17} /> : <CodeXml size={17} />}</span>
      <h3>{track.title}</h3>
      <p>{count} of {track.topics.length} mastered</p>
      <ChevronRight className="quiet" size={17} />
    </Link>
  );
}

export function TrackPage() {
  const { trackId } = useParams();
  const [query] = useSearchParams();
  const mode = query.get('mode') === 'interview' ? 'interview' : 'guided';
  const tracks = useResource(api.tracks, 'tracks');
  if (tracks.error) return <ErrorNotice message={tracks.error} retry={tracks.reload} expired={tracks.expired} />;
  if (!tracks.data) return <Loading />;
  const track = tracks.data.find(item => item.id === trackId);
  if (!track) return <><BackLink to="/">Practice</BackLink><PageTitle title="Track unavailable" /></>;
  return (
    <>
      <BackLink to="/">Practice</BackLink>
      <PageTitle title={track.title} description={mode === 'interview' ? 'Interview mode starts at the drill and tracks elapsed time.' : undefined} />
      {!track.topics.length ? <p className="panel empty">No topics in this track yet.</p> : (
        <div className="row-list">{track.topics.map(topic => (
        <Link className="list-row topic-row" key={topic.id} to={drillUrl(topic.id, mode)}>
          <span className="track-icon">{topic.kind === 'SPRING' ? <Leaf size={21} /> : <CodeXml size={21} />}</span>
          <div><h2>{topic.title}</h2><p>{topic.summary}</p></div>
          <ProgressBadge status={topic.status} />
          <ChevronRight size={19} className="quiet" />
        </Link>
      ))}</div>)}
    </>
  );
}

export function Review() {
  const review = useResource(api.review, 'review');
  return (
    <>
      <PageTitle title="Review queue" description="Revisit missed concepts and apply what you learned to a new constraint." />
      {review.error ? <ErrorNotice message={review.error} retry={review.reload} expired={review.expired} /> : !review.data ? <Loading /> : !review.data.length ? (
        <div className="panel empty"><RotateCcw size={27} /><h2>Your queue is clear</h2><p>Review topics appear here as you practice.</p><Link className="button secondary" to="/">Pick a drill</Link></div>
      ) : (
        <div className="row-list">{review.data.map(item => <Link className="list-row topic-row" key={item.topicId} to={drillUrl(item.topicId, 'review')}>
          <span className="track-icon"><RotateCcw size={20} /></span>
          <div><h2>{item.title}</h2><p>{dueLabel(item.dueAt)}</p></div>
          <ChevronRight size={19} className="quiet" />
        </Link>)}</div>
      )}
    </>
  );
}

export function Skim() {
  const skim = useResource(api.skim, 'skim');
  const [weakOnly, setWeakOnly] = useState(false);
  const cards = skim.data?.filter(item => !weakOnly || item.weak) ?? [];

  return (
    <>
      <PageTitle title="Skim sheet" description="Quick-reference rules, production traps and your personal notes." action={
        cards.length > 0 && <button className="button secondary print-control" onClick={() => window.print()}><Printer size={17} />Print</button>
      } />
      {skim.error ? <ErrorNotice message={skim.error} retry={skim.reload} expired={skim.expired} /> : !skim.data ? <Loading /> : <>
        <div className="segmented skim-filter" role="group" aria-label="Filter cheat cards">
          <button type="button" aria-pressed={!weakOnly} onClick={() => setWeakOnly(false)}>All topics</button>
          <button type="button" aria-pressed={weakOnly} onClick={() => setWeakOnly(true)}>Weak spots</button>
        </div>
        {!cards.length && <p className="panel empty">{weakOnly ? 'No weak spots are marked for review.' : 'No cheat cards are available yet.'}</p>}
        <div className="item-list">
          {cards.map(item => <article className="panel skim-card" key={item.topicId}>
            <h2><BookOpen size={20} />{item.title}</h2>
            <CheatCard card={item.cheatCard} />
            {item.note && <p className="skim-note"><strong>My gotcha</strong> {item.note}</p>}
          </article>)}
        </div>
      </>}
    </>
  );
}
