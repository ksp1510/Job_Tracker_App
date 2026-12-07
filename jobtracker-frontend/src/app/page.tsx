// src/app/page.tsx
'use client';

import { useEffect } from 'react';
import Link from 'next/link';
import { FOOTER_LINKS } from '@/components/legal/PublicPage';
import { useRouter } from 'next/navigation';
import {
  ArrowRightIcon,
  BellAlertIcon,
  BookmarkIcon,
  BriefcaseIcon,
  CheckIcon,
  ChatBubbleBottomCenterTextIcon,
  DocumentArrowUpIcon,
  DocumentTextIcon,
  EnvelopeIcon,
  GlobeAltIcon,
  LockClosedIcon,
  MagnifyingGlassIcon,
  MapPinIcon,
  SparklesIcon,
  ViewColumnsIcon,
} from '@heroicons/react/24/outline';
import { useAuth } from '@/context/AuthContext';

/** Boards the job search draws from (through Google Jobs, Himalayas and We Work Remotely). */
const BOARDS = ['LinkedIn', 'Indeed', 'Glassdoor', 'ZipRecruiter', 'Himalayas', 'We Work Remotely', 'Company career sites'];

const STEPS = [
  {
    icon: DocumentArrowUpIcon,
    title: 'Upload your resume',
    text: 'AI reads it once and builds your profile: skills, experience and the roles you want. Fix anything it got wrong.',
  },
  {
    icon: SparklesIcon,
    title: 'See your best matches',
    text: 'Fresh jobs from the big boards and remote job sites, ranked by how well they fit you, with the skills you share.',
  },
  {
    icon: ViewColumnsIcon,
    title: 'Apply and stay on top',
    text: 'Track every application from applied to offer, with reminders, interview prep and follow-up emails ready when you need them.',
  },
];

const FEATURES = [
  {
    icon: MagnifyingGlassIcon,
    title: 'One search, many boards',
    text: 'LinkedIn, Indeed, Glassdoor, remote job boards and company sites in one list, with duplicates removed and each job labelled with where it came from.',
    tint: 'bg-indigo-50 text-indigo-600',
    wide: true,
  },
  {
    icon: SparklesIcon,
    title: 'Matches that explain themselves',
    text: 'A score for every job, and the skills behind it.',
    tint: 'bg-violet-50 text-violet-600',
  },
  {
    icon: DocumentTextIcon,
    title: 'Tailored applications',
    text: 'Fit analysis, resume bullets rewritten for the job, and a first-draft cover letter.',
    tint: 'bg-sky-50 text-sky-600',
  },
  {
    icon: ChatBubbleBottomCenterTextIcon,
    title: 'Interview prep',
    text: 'Likely questions for the job, tips drawn from your experience, and feedback on your practice answers.',
    tint: 'bg-amber-50 text-amber-600',
  },
  {
    icon: EnvelopeIcon,
    title: 'Follow-up emails',
    text: 'Thank-you notes and check-ins drafted for you to edit and send yourself.',
    tint: 'bg-emerald-50 text-emerald-600',
  },
  {
    icon: BookmarkIcon,
    title: 'Save for later',
    text: 'Keep promising jobs in one list and come back when you are ready to apply.',
    tint: 'bg-gray-100 text-gray-600',
  },
  {
    icon: BellAlertIcon,
    title: 'Reminders by email',
    text: 'Interviews, assessments and follow-up dates arrive in your inbox in time, so nothing slips. Each one links straight to the application, ready for you to draft a follow-up.',
    tint: 'bg-rose-50 text-rose-600',
    wide: true,
  },
];

const PIPELINE = [
  { stage: 'Applied', dot: 'bg-blue-500', jobs: ['Backend Developer', 'Java Engineer', 'API Developer'] },
  { stage: 'Assessment', dot: 'bg-violet-500', jobs: ['Platform Engineer'] },
  { stage: 'Interview', dot: 'bg-amber-500', jobs: ['Full Stack Developer', 'Software Engineer II'] },
  { stage: 'Offer', dot: 'bg-emerald-500', jobs: ['Senior Developer'] },
];

function Logo({ light = false }: { light?: boolean }) {
  return (
    <span className="flex items-center gap-2.5">
      <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-indigo-600 text-sm font-bold text-white shadow-sm shadow-indigo-600/30">
        C
      </span>
      <span className={`text-base font-semibold tracking-tight ${light ? 'text-white' : 'text-gray-900'}`}>
        CareerTrackr
      </span>
    </span>
  );
}

/** A match score ring, like the one on the Matches page. */
function ScoreRing({ value }: { value: number }) {
  const r = 16;
  const c = 2 * Math.PI * r;
  const color = value >= 80 ? 'text-emerald-500' : value >= 65 ? 'text-indigo-500' : 'text-amber-500';
  return (
    <span className="relative inline-flex h-11 w-11 shrink-0 items-center justify-center">
      <svg viewBox="0 0 40 40" className="absolute inset-0 -rotate-90">
        <circle cx="20" cy="20" r={r} fill="none" strokeWidth="4" className="stroke-gray-100" />
        <circle
          cx="20" cy="20" r={r} fill="none" strokeWidth="4" strokeLinecap="round"
          className={`stroke-current ${color}`}
          strokeDasharray={`${(value / 100) * c} ${c}`}
        />
      </svg>
      <span className="text-[11px] font-semibold text-gray-900">{value}</span>
    </span>
  );
}

/** The hero's picture: an illustrative Matches card with a reminder and a draft floating beside it. */
function HeroPreview() {
  const jobs = [
    { title: 'Senior Java Developer', company: 'Northwind Labs', place: 'Toronto · Hybrid', via: 'LinkedIn', score: 86, skills: ['Java', 'Spring Boot', 'AWS'] },
    { title: 'Full Stack Engineer', company: 'Maple Fintech', place: 'Remote, Canada', via: 'Himalayas', score: 78, skills: ['React', 'TypeScript', 'Node.js'] },
    { title: 'Backend Developer', company: 'Harbor Health', place: 'Vancouver · On-site', via: 'Indeed', score: 69, skills: ['Kafka', 'PostgreSQL'] },
  ];
  return (
    <div className="relative mx-auto w-full max-w-lg lg:mx-0" aria-hidden="true">
      <div className="absolute -inset-6 -z-10 rounded-[2rem] bg-gradient-to-tr from-indigo-200/60 via-violet-200/40 to-sky-200/60 blur-2xl" />

      <div className="rounded-2xl border border-gray-200/80 bg-white/90 p-5 shadow-2xl shadow-indigo-900/10 backdrop-blur">
        <div className="flex items-center justify-between">
          <div>
            <p className="text-sm font-semibold text-gray-900">Your matches</p>
            <p className="text-xs text-gray-500">Ranked against your profile</p>
          </div>
          <span className="inline-flex items-center gap-1 rounded-full bg-indigo-50 px-2.5 py-1 text-xs font-medium text-indigo-700">
            <SparklesIcon className="h-3.5 w-3.5" /> 24 new today
          </span>
        </div>

        <ul className="mt-4 space-y-3">
          {jobs.map((j) => (
            <li key={j.title} className="flex items-start gap-3 rounded-xl border border-gray-100 bg-white p-3">
              <ScoreRing value={j.score} />
              <div className="min-w-0 flex-1">
                <p className="truncate text-sm font-semibold text-gray-900">{j.title}</p>
                <p className="mt-0.5 flex items-center gap-1 truncate text-xs text-gray-500">
                  <BriefcaseIcon className="h-3.5 w-3.5 shrink-0" /> {j.company}
                  <span className="text-gray-300">·</span>
                  <MapPinIcon className="h-3.5 w-3.5 shrink-0" /> {j.place}
                </p>
                <div className="mt-2 flex flex-wrap items-center gap-1.5">
                  {j.skills.map((s) => (
                    <span key={s} className="rounded-md bg-emerald-50 px-1.5 py-0.5 text-[11px] font-medium text-emerald-700">
                      {s}
                    </span>
                  ))}
                  <span className="ml-auto text-[11px] text-gray-400">via {j.via}</span>
                </div>
              </div>
            </li>
          ))}
        </ul>
      </div>

      {/* Floating reminder */}
      <div className="animate-float absolute -left-6 -top-20 hidden w-56 rounded-xl border border-gray-200 bg-white p-3 shadow-xl shadow-gray-900/10 sm:block lg:-left-12">
        <div className="flex items-start gap-2.5">
          <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-amber-50 text-amber-600">
            <BellAlertIcon className="h-4 w-4" />
          </span>
          <div>
            <p className="text-xs font-semibold text-gray-900">Interview tomorrow, 10:00</p>
            <p className="mt-0.5 text-[11px] text-gray-500">Northwind Labs · prep questions ready</p>
          </div>
        </div>
      </div>

      {/* Floating draft */}
      <div className="animate-float-delayed absolute -bottom-8 -right-4 hidden w-60 rounded-xl border border-gray-200 bg-white p-3 shadow-xl shadow-gray-900/10 sm:block lg:-right-10">
        <div className="flex items-start gap-2.5">
          <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-emerald-50 text-emerald-600">
            <EnvelopeIcon className="h-4 w-4" />
          </span>
          <div className="min-w-0">
            <p className="text-xs font-semibold text-gray-900">Thank-you email drafted</p>
            <p className="mt-0.5 truncate text-[11px] text-gray-500">&ldquo;Thanks for your time today…&rdquo;</p>
          </div>
        </div>
      </div>
    </div>
  );
}

export default function HomePage() {
  const { isAuthenticated, isLoading } = useAuth();
  const router = useRouter();

  // Signed-in visitors go straight to their dashboard.
  useEffect(() => {
    if (!isLoading && isAuthenticated) router.replace('/dashboard');
  }, [isAuthenticated, isLoading, router]);

  if (isLoading || isAuthenticated) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-white">
        <div className="spinner h-10 w-10" />
      </div>
    );
  }

  return (
    <div className="min-h-screen overflow-x-hidden bg-white text-gray-900">
      {/* Header */}
      <header className="sticky top-0 z-40 border-b border-gray-200/60 bg-white/75 backdrop-blur-lg">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-4 sm:px-6 lg:px-8">
          <Link href="/"><Logo /></Link>
          <nav className="hidden items-center gap-8 text-sm font-medium text-gray-600 md:flex">
            <a href="#how" className="hover:text-gray-900">How it works</a>
            <a href="#features" className="hover:text-gray-900">Features</a>
            <a href="#tracking" className="hover:text-gray-900">Tracking</a>
            <Link href="/pricing" className="hover:text-gray-900">Pricing</Link>
          </nav>
          <div className="flex items-center gap-2">
            <Link href="/auth/login" className="rounded-lg px-3 py-2 text-sm font-medium text-gray-700 hover:text-gray-900">
              Sign in
            </Link>
            <Link
              href="/auth/register"
              className="rounded-lg bg-gray-900 px-4 py-2 text-sm font-medium text-white shadow-sm hover:bg-gray-800"
            >
              Get started
            </Link>
          </div>
        </div>
      </header>

      {/* Hero */}
      <section className="relative isolate">
        <div className="hero-grid absolute inset-0 -z-20" aria-hidden="true" />
        <div className="absolute left-1/2 top-[-10rem] -z-10 h-[36rem] w-[64rem] -translate-x-1/2 rounded-full bg-gradient-to-r from-indigo-300/40 via-violet-300/30 to-sky-300/40 blur-3xl" aria-hidden="true" />

        <div className="mx-auto grid max-w-6xl items-center gap-16 px-4 pb-24 pt-16 sm:px-6 sm:pt-24 lg:grid-cols-2 lg:px-8 lg:pb-32">
          <div className="text-center lg:text-left">
            <span className="inline-flex items-center gap-2 rounded-full border border-indigo-200 bg-white/80 px-3 py-1 text-xs font-medium text-indigo-700 shadow-sm">
              <SparklesIcon className="h-4 w-4" />
              Job search, matching and tracking in one place
            </span>
            <h1 className="mt-6 text-4xl font-semibold tracking-tight text-gray-900 sm:text-5xl lg:text-6xl">
              Find the right jobs.{' '}
              <span className="bg-gradient-to-r from-indigo-600 via-violet-600 to-sky-500 bg-clip-text text-transparent">
                Land the offer.
              </span>
            </h1>
            <p className="mx-auto mt-6 max-w-xl text-lg leading-8 text-gray-600 lg:mx-0">
              CareerTrackr reads your resume, finds jobs that fit you across the big job boards, and keeps every
              application, interview and follow-up on track until you get the offer.
            </p>
            <div className="mt-10 flex flex-col items-center gap-3 sm:flex-row sm:justify-center lg:justify-start">
              <Link
                href="/auth/register"
                className="group inline-flex w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 px-6 py-3 text-base font-semibold text-white shadow-lg shadow-indigo-600/25 transition hover:bg-indigo-500 sm:w-auto"
              >
                Start for free
                <ArrowRightIcon className="h-4 w-4 transition-transform group-hover:translate-x-0.5" />
              </Link>
              <Link
                href="/auth/login"
                className="inline-flex w-full items-center justify-center rounded-xl border border-gray-300 bg-white px-6 py-3 text-base font-semibold text-gray-800 transition hover:border-gray-400 sm:w-auto"
              >
                I have an account
              </Link>
            </div>
            <ul className="mt-8 flex flex-wrap justify-center gap-x-6 gap-y-2 text-sm text-gray-500 lg:justify-start">
              {['Free to use', 'No credit card', 'Nothing sent without you'].map((t) => (
                <li key={t} className="flex items-center gap-1.5">
                  <CheckIcon className="h-4 w-4 text-emerald-500" /> {t}
                </li>
              ))}
            </ul>
          </div>

          <HeroPreview />
        </div>
      </section>

      {/* Boards */}
      <section className="border-y border-gray-100 bg-gray-50/60">
        <div className="mx-auto max-w-6xl px-4 py-10 sm:px-6 lg:px-8">
          <p className="text-center text-xs font-semibold uppercase tracking-widest text-gray-400">
            One search across
          </p>
          <ul className="mt-5 flex flex-wrap items-center justify-center gap-x-10 gap-y-4">
            {BOARDS.map((b) => (
              <li key={b} className="text-lg font-semibold tracking-tight text-gray-400">{b}</li>
            ))}
          </ul>
        </div>
      </section>

      {/* How it works */}
      <section id="how" className="scroll-mt-20 py-24 sm:py-32">
        <div className="mx-auto max-w-6xl px-4 sm:px-6 lg:px-8">
          <div className="mx-auto max-w-2xl text-center">
            <p className="text-sm font-semibold text-indigo-600">How it works</p>
            <h2 className="mt-2 text-3xl font-semibold tracking-tight sm:text-4xl">From resume to offer in three steps</h2>
          </div>
          <ol className="relative mt-16 grid gap-8 md:grid-cols-3">
            <div className="absolute left-0 right-0 top-7 hidden h-px bg-gradient-to-r from-transparent via-indigo-200 to-transparent md:block" aria-hidden="true" />
            {STEPS.map((s, i) => (
              <li key={s.title} className="relative text-center">
                <span className="relative mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-white text-indigo-600 shadow-lg shadow-indigo-900/5 ring-1 ring-gray-200">
                  <s.icon className="h-6 w-6" />
                  <span className="absolute -right-2 -top-2 flex h-6 w-6 items-center justify-center rounded-full bg-indigo-600 text-xs font-semibold text-white">
                    {i + 1}
                  </span>
                </span>
                <h3 className="mt-6 text-lg font-semibold">{s.title}</h3>
                <p className="mx-auto mt-2 max-w-xs text-sm leading-6 text-gray-600">{s.text}</p>
              </li>
            ))}
          </ol>
        </div>
      </section>

      {/* Features */}
      <section id="features" className="scroll-mt-20 bg-gray-50 py-24 sm:py-32">
        <div className="mx-auto max-w-6xl px-4 sm:px-6 lg:px-8">
          <div className="mx-auto max-w-2xl text-center">
            <p className="text-sm font-semibold text-indigo-600">Features</p>
            <h2 className="mt-2 text-3xl font-semibold tracking-tight sm:text-4xl">Everything a job search needs</h2>
            <p className="mt-4 text-lg text-gray-600">
              AI does the busywork from your own profile. You stay in charge of every application and every email.
            </p>
          </div>
          <div className="mt-16 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {FEATURES.map((f) => (
              <div
                key={f.title}
                className={`group rounded-2xl border border-gray-200 bg-white p-6 transition hover:-translate-y-0.5 hover:border-indigo-200 hover:shadow-lg hover:shadow-indigo-900/5 ${f.wide ? 'lg:col-span-2' : ''}`}
              >
                <span className={`inline-flex h-10 w-10 items-center justify-center rounded-xl ${f.tint}`}>
                  <f.icon className="h-5 w-5" />
                </span>
                <h3 className="mt-5 text-base font-semibold">{f.title}</h3>
                <p className="mt-2 text-sm leading-6 text-gray-600">{f.text}</p>
                {f.wide && f.icon === MagnifyingGlassIcon && (
                  <div className="mt-5 flex flex-wrap gap-2" aria-hidden="true">
                    {['via LinkedIn', 'via Indeed', 'via Glassdoor', 'via Himalayas', 'via We Work Remotely'].map((v) => (
                      <span key={v} className="rounded-full border border-gray-200 bg-gray-50 px-2.5 py-1 text-xs text-gray-600">{v}</span>
                    ))}
                    <span className="inline-flex items-center gap-1 rounded-full border border-indigo-200 bg-indigo-50 px-2.5 py-1 text-xs text-indigo-700">
                      <GlobeAltIcon className="h-3.5 w-3.5" /> Remote jobs open to your country
                    </span>
                  </div>
                )}
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* Tracking */}
      <section id="tracking" className="scroll-mt-20 py-24 sm:py-32">
        <div className="mx-auto grid max-w-6xl items-center gap-16 px-4 sm:px-6 lg:grid-cols-5 lg:px-8">
          <div className="lg:col-span-2">
            <p className="text-sm font-semibold text-indigo-600">Tracking</p>
            <h2 className="mt-2 text-3xl font-semibold tracking-tight sm:text-4xl">Know where every application stands</h2>
            <p className="mt-4 text-lg leading-8 text-gray-600">
              Mark a job as applied in one click. Move it along as you hear back, keep notes and contacts with it,
              and get a reminder before every interview and follow-up.
            </p>
            <ul className="mt-8 space-y-3 text-sm text-gray-700">
              {[
                'Statuses from applied to offer, at a glance',
                'Reminders by email for interviews and deadlines',
                'Prep and follow-up drafts right inside each application',
              ].map((t) => (
                <li key={t} className="flex items-start gap-3">
                  <span className="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-indigo-600">
                    <CheckIcon className="h-3 w-3 text-white" />
                  </span>
                  {t}
                </li>
              ))}
            </ul>
          </div>

          <div className="lg:col-span-3" aria-hidden="true">
            <div className="rounded-2xl border border-gray-200 bg-gray-50 p-4 shadow-xl shadow-gray-900/5">
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
                {PIPELINE.map((col) => (
                  <div key={col.stage} className="rounded-xl bg-white p-3 ring-1 ring-gray-200">
                    <p className="flex items-center gap-2 text-xs font-semibold text-gray-700">
                      <span className={`h-2 w-2 rounded-full ${col.dot}`} />
                      {col.stage}
                      <span className="ml-auto font-normal text-gray-400">{col.jobs.length}</span>
                    </p>
                    <ul className="mt-3 space-y-2">
                      {col.jobs.map((j) => (
                        <li key={j} className="rounded-lg border border-gray-100 bg-gray-50 p-2">
                          <p className="text-[11px] font-medium leading-4 text-gray-800">{j}</p>
                          <div className="mt-1.5 h-1.5 w-2/3 rounded-full bg-gray-200" />
                        </li>
                      ))}
                    </ul>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Privacy */}
      <section className="pb-24">
        <div className="mx-auto max-w-6xl px-4 sm:px-6 lg:px-8">
          <div className="flex flex-col items-start gap-5 rounded-2xl border border-gray-200 p-8 sm:flex-row sm:items-center">
            <span className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl bg-gray-900 text-white">
              <LockClosedIcon className="h-6 w-6" />
            </span>
            <div>
              <h3 className="text-lg font-semibold">You stay in control</h3>
              <p className="mt-1 text-sm leading-6 text-gray-600">
                CareerTrackr never applies or emails anyone for you. Drafts are yours to edit and send, and AI
                suggestions are a starting point to check, not the final word.
              </p>
            </div>
          </div>
        </div>
      </section>

      {/* Call to action */}
      <section className="px-4 pb-24 sm:px-6 lg:px-8">
        <div className="relative isolate mx-auto max-w-6xl overflow-hidden rounded-3xl bg-gray-900 px-6 py-16 text-center shadow-2xl sm:px-16 sm:py-20">
          <div className="absolute -top-24 left-1/2 -z-10 h-[30rem] w-[50rem] -translate-x-1/2 rounded-full bg-gradient-to-r from-indigo-600/50 via-violet-600/40 to-sky-500/40 blur-3xl" aria-hidden="true" />
          <h2 className="mx-auto max-w-2xl text-3xl font-semibold tracking-tight text-white sm:text-4xl">
            Your next job is out there. Let&apos;s go find it.
          </h2>
          <p className="mx-auto mt-4 max-w-xl text-lg text-gray-300">
            Upload your resume and see your first matches in a few minutes.
          </p>
          <div className="mt-10 flex flex-col justify-center gap-3 sm:flex-row">
            <Link
              href="/auth/register"
              className="inline-flex items-center justify-center gap-2 rounded-xl bg-white px-6 py-3 text-base font-semibold text-gray-900 shadow-sm transition hover:bg-gray-100"
            >
              Create your free account <ArrowRightIcon className="h-4 w-4" />
            </Link>
            <Link
              href="/auth/login"
              className="inline-flex items-center justify-center rounded-xl px-6 py-3 text-base font-semibold text-white ring-1 ring-white/20 transition hover:bg-white/10"
            >
              Sign in
            </Link>
          </div>
        </div>
      </section>

      {/* Footer */}
      <footer className="border-t border-gray-200">
        <div className="mx-auto flex max-w-6xl flex-col items-center justify-between gap-4 px-4 py-8 text-sm text-gray-500 sm:flex-row sm:px-6 lg:px-8">
          <Logo />
          <p>© {new Date().getFullYear()} CareerTrackr</p>
          <nav className="flex flex-wrap justify-center gap-x-6 gap-y-2">
            {FOOTER_LINKS.map((l) => (
              <Link key={l.href} href={l.href} className="hover:text-gray-900">{l.label}</Link>
            ))}
          </nav>
        </div>
      </footer>
    </div>
  );
}
