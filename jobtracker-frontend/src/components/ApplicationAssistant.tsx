/* eslint-disable @typescript-eslint/no-explicit-any */
// src/components/ApplicationAssistant.tsx
'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { SparklesIcon, ClipboardDocumentIcon, ArrowPathIcon } from '@heroicons/react/24/outline';
import { apiClient } from '@/lib/api';
import { CostTag, showAiError, useRefreshCredits } from '@/lib/credits';
import { AiActionName, ApplicationAssist, ApplicationAssistView, AssistKind } from '@/lib/types';

const TABS: { kind: AssistKind; label: string; blurb: string; action: string }[] = [
  { kind: 'FIT', label: 'Fit analysis', blurb: 'How well you match this job, and what to emphasise.', action: 'Analyse my fit' },
  { kind: 'BULLETS', label: 'Resume bullets', blurb: 'Your real resume bullets, rewritten for this job.', action: 'Tailor my bullets' },
  { kind: 'COVER_LETTER', label: 'Cover letter', blurb: 'A first draft to edit, based on your profile.', action: 'Draft a cover letter' },
];

const RATING: Record<string, { label: string; cls: string }> = {
  STRONG: { label: 'Strong fit', cls: 'bg-green-100 text-green-800' },
  GOOD: { label: 'Good fit', cls: 'bg-indigo-100 text-indigo-800' },
  PARTIAL: { label: 'Partial fit', cls: 'bg-yellow-100 text-yellow-800' },
  WEAK: { label: 'Weak fit', cls: 'bg-gray-100 text-gray-700' },
};

const ACTION: Record<AssistKind, AiActionName> = {
  FIT: 'FIT_ANALYSIS',
  BULLETS: 'RESUME_BULLETS',
  COVER_LETTER: 'COVER_LETTER',
};

async function copy(text: string) {
  try {
    await navigator.clipboard.writeText(text);
    toast.success('Copied');
  } catch {
    toast.error("Couldn't copy; select the text instead");
  }
}

export function ApplicationAssistant({ applicationId }: { applicationId: string }) {
  const queryClient = useQueryClient();
  const [tab, setTab] = useState<AssistKind>('FIT');
  const [instructions, setInstructions] = useState('');

  const profile = useQuery({ queryKey: ['candidate-profile'], queryFn: () => apiClient.getProfile() });
  const assists = useQuery({
    queryKey: ['application-assist', applicationId],
    queryFn: () => apiClient.getApplicationAssist(applicationId),
    enabled: !!profile.data,
  });

  const refreshCredits = useRefreshCredits();
  const generate = useMutation({
    mutationFn: (regenerate: boolean) =>
      apiClient.generateApplicationAssist(applicationId, tab, { instructions: instructions.trim() || undefined, regenerate }),
    onSuccess: (view: ApplicationAssistView) => {
      queryClient.setQueryData(['application-assist', applicationId], (old: any) => ({ ...(old ?? {}), [view.result.kind]: view }));
    },
    onError: showAiError,
    onSettled: refreshCredits,
  });

  const current = assists.data?.[tab];
  const meta = TABS.find((t) => t.kind === tab)!;

  // Show the instructions used for the current result when switching tabs.
  useEffect(() => { setInstructions(current?.result.instructions ?? ''); }, [tab, current?.result.id]); // eslint-disable-line react-hooks/exhaustive-deps

  return (
    <div className="mt-8 bg-white rounded-xl border border-gray-200">
      <div className="px-4 py-5 sm:p-6">
        <div className="flex items-center gap-2">
          <SparklesIcon className="h-5 w-5 text-indigo-600" />
          <h3 className="text-lg font-medium text-gray-900">AI assistant</h3>
        </div>

        {profile.isLoading ? (
          <div className="mt-4 h-20 animate-pulse bg-gray-100 rounded" />
        ) : !profile.data ? (
          <p className="mt-3 text-sm text-gray-600">
            The assistant works from your profile.{' '}
            <Link href="/profile" className="text-indigo-600 font-medium">Upload your resume</Link> to build it first.
          </p>
        ) : (
          <>
            <div className="mt-4 border-b border-gray-200" role="tablist">
              {TABS.map((t) => (
                <button
                  key={t.kind}
                  role="tab"
                  aria-selected={tab === t.kind}
                  onClick={() => setTab(t.kind)}
                  className={`mr-6 pb-2 text-sm font-medium border-b-2 -mb-px ${tab === t.kind ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-gray-500 hover:text-gray-700'}`}
                >
                  {t.label}
                </button>
              ))}
            </div>

            <p className="mt-3 text-sm text-gray-600">{meta.blurb}</p>

            {current?.stale && (
              <div className="mt-3 rounded-md bg-yellow-50 p-3 text-sm text-yellow-800">
                Your profile or this job&apos;s details changed since this was made. Regenerate for an up-to-date version.
              </div>
            )}

            {generate.isPending ? (
              <div className="mt-4 text-sm text-gray-600" aria-live="polite">Working on it… this can take up to a minute.</div>
            ) : current ? (
              <div className="mt-4"><AssistResult result={current.result} /></div>
            ) : null}

            <div className="mt-4 space-y-3">
              {tab !== 'FIT' && (
                <label className="block text-sm text-gray-700">
                  Anything to focus on? <span className="text-gray-500">(optional)</span>
                  <input
                    value={instructions}
                    maxLength={500}
                    onChange={(e) => setInstructions(e.target.value)}
                    placeholder={tab === 'COVER_LETTER' ? 'e.g. keep it short, mention my open-source work' : 'e.g. emphasise leadership'}
                    className="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900"
                  />
                </label>
              )}
              <button
                type="button"
                disabled={generate.isPending}
                onClick={() => generate.mutate(!!current)}
                className="inline-flex items-center px-4 py-2 rounded-md text-sm font-medium text-white bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50"
              >
                {current ? <ArrowPathIcon className="-ml-1 mr-2 h-4 w-4" /> : <SparklesIcon className="-ml-1 mr-2 h-4 w-4" />}
                {current ? 'Regenerate' : meta.action}
                <CostTag action={ACTION[tab]} />
              </button>
              <p className="text-xs text-gray-500">AI drafts can be wrong. Check every claim before you send anything.</p>
            </div>
          </>
        )}
      </div>
    </div>
  );
}

function AssistResult({ result }: { result: ApplicationAssist }) {
  if (result.kind === 'FIT') {
    const rating = result.fitRating ? RATING[result.fitRating] : undefined;
    return (
      <div className="space-y-3 text-sm text-gray-800">
        {rating && <span className={`inline-block px-2 py-0.5 rounded-full text-xs font-medium ${rating.cls}`}>{rating.label}</span>}
        <p>{result.fitSummary}</p>
        <List title="Where you fit" items={result.strengths} />
        <List title="Gaps" items={result.gaps} />
        <List title="What to emphasise" items={result.suggestions} />
      </div>
    );
  }

  if (result.kind === 'BULLETS') {
    const bullets = result.bullets ?? [];
    return (
      <div className="space-y-3">
        <ul className="space-y-3">
          {bullets.map((b, i) => (
            <li key={i} className="rounded-md border border-gray-200 p-3">
              <p className="text-sm text-gray-900">• {b.text}</p>
              {(b.role || b.basedOn) && (
                <p className="mt-1 text-xs text-gray-500">
                  {b.role}{b.role && b.basedOn ? ' · ' : ''}{b.basedOn && <>from: “{b.basedOn}”</>}
                </p>
              )}
            </li>
          ))}
        </ul>
        <CopyButton text={bullets.map((b) => `• ${b.text}`).join('\n')} label="Copy all bullets" />
      </div>
    );
  }

  return <CoverLetter key={result.id} initial={result.coverLetter ?? ''} />;
}

/** Editable locally so the writer can polish it before copying; edits aren't saved. */
function CoverLetter({ initial }: { initial: string }) {
  const [text, setText] = useState(initial);
  return (
    <div className="space-y-2">
      <textarea
        value={text}
        onChange={(e) => setText(e.target.value)}
        rows={14}
        className="block w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900 leading-relaxed"
        aria-label="Cover letter draft"
      />
      <div className="flex items-center gap-3">
        <CopyButton text={text} label="Copy letter" />
        <span className="text-xs text-gray-500">Edits here aren&apos;t saved; copy the letter when it&apos;s ready.</span>
      </div>
    </div>
  );
}

function CopyButton({ text, label }: { text: string; label: string }) {
  return (
    <button
      type="button"
      onClick={() => copy(text)}
      className="inline-flex items-center px-3 py-1.5 rounded-md text-sm text-gray-700 border border-gray-300 hover:bg-gray-50"
    >
      <ClipboardDocumentIcon className="h-4 w-4 mr-1" />
      {label}
    </button>
  );
}

function List({ title, items }: { title: string; items?: string[] }) {
  if (!items?.length) return null;
  return (
    <div>
      <p className="font-medium text-gray-900">{title}</p>
      <ul className="mt-1 list-disc pl-5 space-y-0.5">
        {items.map((item, i) => <li key={i}>{item}</li>)}
      </ul>
    </div>
  );
}
