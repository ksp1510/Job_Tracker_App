/* eslint-disable @typescript-eslint/no-explicit-any */
// src/app/matches/page.tsx
'use client';

import { useState } from 'react';
import Link from 'next/link';
import { useMutation, useQuery } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import {
  SparklesIcon,
  MapPinIcon,
  BookmarkIcon,
  ArrowTopRightOnSquareIcon,
  ArrowPathIcon,
} from '@heroicons/react/24/outline';
import { useAuth } from '@/context/AuthContext';
import { apiClient } from '@/lib/api';
import { CostTag, showAiError, useRefreshCredits } from '@/lib/credits';
import { JobMatch, MatchExplanation } from '@/lib/types';

const pct = (x: number | null | undefined) => (x == null ? '—' : `${Math.round(x * 100)}%`);

/** Job-board links are untrusted: only allow http(s). */
const safeUrl = (url?: string) => (url && /^https?:\/\//i.test(url) ? url : undefined);

const errorMessage = (error: any) =>
  error?.response?.data?.message || error?.message || 'Something went wrong';

export default function MatchesPage() {
  const { isAuthenticated } = useAuth();

  const profileQuery = useQuery({
    queryKey: ['candidate-profile'],
    queryFn: () => apiClient.getProfile(),
    enabled: isAuthenticated,
  });
  const hasProfile = !!profileQuery.data;

  const matchesQuery = useQuery({
    queryKey: ['matches'],
    queryFn: () => apiClient.getMatches(20),
    enabled: isAuthenticated && hasProfile,
    staleTime: 5 * 60 * 1000,
  });

  if (!isAuthenticated) return <div className="flex justify-center py-24"><div className="spinner h-8 w-8" /></div>;

  const matches = matchesQuery.data ?? [];
  const semanticOff = matches.length > 0 && matches.every((m) => m.semanticScore == null);

  return (
    <div className="min-h-screen bg-gray-50">
      <div className="max-w-5xl mx-auto px-4 py-8 sm:px-6 lg:px-8 space-y-6">
        <div className="flex items-start justify-between">
          <div>
            <h1 className="text-2xl font-semibold tracking-tight text-gray-900">Your matches</h1>
            <p className="mt-1 text-gray-600">
              Jobs ranked against your profile, by meaning and by the skills you share.
            </p>
          </div>
          {hasProfile && (
            <button
              type="button"
              onClick={() => matchesQuery.refetch()}
              disabled={matchesQuery.isFetching}
              className="inline-flex items-center px-3 py-2 border border-gray-300 rounded-md text-sm text-gray-700 bg-white hover:bg-gray-50 disabled:opacity-50"
            >
              <ArrowPathIcon className={`h-4 w-4 mr-1 ${matchesQuery.isFetching ? 'animate-spin' : ''}`} />
              Refresh
            </button>
          )}
        </div>

        {profileQuery.isLoading ? (
          <div className="bg-white rounded-xl border border-gray-200 p-6 animate-pulse h-32" />
        ) : !hasProfile ? (
          <div className="bg-white rounded-xl border border-gray-200 p-8 text-center">
            <SparklesIcon className="h-10 w-10 mx-auto text-indigo-500" />
            <p className="mt-3 text-gray-900 font-medium">Matching needs your profile first</p>
            <p className="mt-1 text-sm text-gray-600">Upload your resume and AI builds it in about a minute.</p>
            <Link href="/profile" className="mt-4 inline-block px-4 py-2 rounded-md text-sm font-medium text-white bg-indigo-600 hover:bg-indigo-700">
              Build my profile
            </Link>
          </div>
        ) : matchesQuery.isLoading ? (
          <div className="bg-white rounded-xl border border-gray-200 p-6 text-sm text-gray-600" aria-live="polite">
            Finding your matches… The first time can take up to a minute while new jobs are analysed.
          </div>
        ) : matchesQuery.error ? (
          <div className="bg-white rounded-xl border border-gray-200 p-6 text-sm text-red-600">
            Couldn&apos;t load matches: {errorMessage(matchesQuery.error)}
          </div>
        ) : matches.length === 0 ? (
          <div className="bg-white rounded-xl border border-gray-200 p-6 text-sm text-gray-600">
            No jobs to match yet. <Link href="/jobs" className="text-indigo-600">Search for jobs</Link> first.
          </div>
        ) : (
          <>
            {semanticOff && (
              <div className="rounded-md bg-yellow-50 p-3 text-sm text-yellow-800">
                Meaning-based matching is unavailable right now, so these are ranked by shared skills only.
              </div>
            )}
            <ul className="space-y-4">
              {matches.map((m) => <MatchCard key={m.jobId} match={m} />)}
            </ul>
          </>
        )}
      </div>
    </div>
  );
}

function MatchCard({ match }: { match: JobMatch }) {
  const [explanation, setExplanation] = useState<MatchExplanation | null>(null);

  const refreshCredits = useRefreshCredits();
  const explain = useMutation({
    mutationFn: () => apiClient.explainMatch(match.jobId),
    onSuccess: setExplanation,
    onError: showAiError,
    onSettled: refreshCredits,
  });

  const save = useMutation({
    mutationFn: () => apiClient.saveJob(match.jobId),
    onSuccess: () => toast.success('Saved'),
    onError: (error: any) => toast.error(errorMessage(error)),
  });

  const score = Math.round(match.score * 100);
  const color = score >= 70 ? 'bg-green-500' : score >= 45 ? 'bg-indigo-500' : 'bg-gray-400';

  return (
    <li className="bg-white rounded-xl border border-gray-200 p-5">
      <div className="flex items-start justify-between gap-4">
        <div className="min-w-0">
          <Link href={`/jobs/${match.jobId}`} className="text-lg font-medium text-gray-900 hover:text-indigo-700">
            {match.title}
          </Link>
          <p className="text-sm text-gray-600">{match.company}</p>
          <p className="mt-1 flex items-center text-xs text-gray-500">
            <MapPinIcon className="h-4 w-4 mr-1" />
            {match.location || 'Location not given'}{match.remote ? ' · Remote' : ''}
            {match.salaryRange ? ` · ${match.salaryRange}` : ''}
          </p>
        </div>
        <div className="text-right shrink-0" title={`Meaning ${pct(match.semanticScore)} · Skills and title ${pct(match.keywordScore)}`}>
          <div className="text-2xl font-semibold text-gray-900">{score}%</div>
          <div className="mt-1 h-1.5 w-24 rounded bg-gray-200">
            <div className={`h-1.5 rounded ${color}`} style={{ width: `${score}%` }} />
          </div>
          <div className="mt-1 text-xs text-gray-500">
            meaning {pct(match.semanticScore)} · skills {pct(match.keywordScore)}
          </div>
        </div>
      </div>

      {(match.matchedSkills.length > 0 || match.missingSkills.length > 0) && (
        <div className="mt-3 flex flex-wrap gap-1.5">
          {match.matchedSkills.map((s) => (
            <span key={`m-${s}`} title="In your profile" className="px-2 py-0.5 rounded-full text-xs bg-green-50 text-green-800">✓ {s}</span>
          ))}
          {match.missingSkills.map((s) => (
            <span key={`x-${s}`} title="The job asks for this; it isn't in your profile" className="px-2 py-0.5 rounded-full text-xs bg-gray-100 text-gray-600">{s}</span>
          ))}
        </div>
      )}

      {explanation && (
        <div className="mt-4 rounded-md bg-indigo-50 p-4 text-sm text-gray-800 space-y-3">
          <p>{explanation.fitSummary}</p>
          <ExplanationList title="Where you fit" items={explanation.strengths} />
          <ExplanationList title="Gaps" items={explanation.gaps} />
          <ExplanationList title="When you apply" items={explanation.suggestions} />
          <p className="text-xs text-gray-500">AI-generated; check it against the job posting.</p>
        </div>
      )}

      <div className="mt-4 flex flex-wrap gap-2">
        {!explanation && (
          <button
            type="button"
            onClick={() => explain.mutate()}
            disabled={explain.isPending}
            className="inline-flex items-center px-3 py-1.5 rounded-md text-sm font-medium text-indigo-700 bg-indigo-50 hover:bg-indigo-100 disabled:opacity-50"
          >
            <SparklesIcon className="h-4 w-4 mr-1" />
            {explain.isPending ? 'Thinking…' : <>Why this match?<CostTag action="MATCH_EXPLANATION" /></>}
          </button>
        )}
        <button
          type="button"
          onClick={() => save.mutate()}
          disabled={save.isPending || save.isSuccess}
          className="inline-flex items-center px-3 py-1.5 rounded-md text-sm text-gray-700 border border-gray-300 hover:bg-gray-50 disabled:opacity-50"
        >
          <BookmarkIcon className="h-4 w-4 mr-1" />
          {save.isSuccess ? 'Saved' : 'Save'}
        </button>
        {safeUrl(match.applyUrl) && (
          <a
            href={safeUrl(match.applyUrl)}
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex items-center px-3 py-1.5 rounded-md text-sm text-gray-700 border border-gray-300 hover:bg-gray-50"
          >
            <ArrowTopRightOnSquareIcon className="h-4 w-4 mr-1" />
            Apply
          </a>
        )}
      </div>
    </li>
  );
}

function ExplanationList({ title, items }: { title: string; items: string[] }) {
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
