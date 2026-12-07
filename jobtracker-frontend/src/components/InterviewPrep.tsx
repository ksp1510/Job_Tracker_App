/* eslint-disable @typescript-eslint/no-explicit-any */
// src/components/InterviewPrep.tsx
'use client';

import { useState } from 'react';
import Link from 'next/link';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import {
  ChatBubbleLeftRightIcon,
  ArrowPathIcon,
  ChevronDownIcon,
  ChevronUpIcon,
  ClipboardDocumentIcon,
} from '@heroicons/react/24/outline';
import { apiClient } from '@/lib/api';
import { CostTag, showAiError, useRefreshCredits } from '@/lib/credits';
import { InterviewAnswer, InterviewCategory, InterviewPrepState, InterviewQuestion } from '@/lib/types';

const CATEGORY: Record<InterviewCategory, { label: string; cls: string }> = {
  TECHNICAL: { label: 'Technical', cls: 'bg-blue-50 text-blue-800' },
  BEHAVIOURAL: { label: 'Behavioural', cls: 'bg-purple-50 text-purple-800' },
  EXPERIENCE: { label: 'Your experience', cls: 'bg-green-50 text-green-800' },
  GAP: { label: 'Gap', cls: 'bg-yellow-50 text-yellow-800' },
  MOTIVATION: { label: 'Motivation', cls: 'bg-pink-50 text-pink-800' },
};

const MIN_ANSWER = 20;
const MAX_ANSWER = 4000;

export function InterviewPrep({ applicationId }: { applicationId: string }) {
  const queryClient = useQueryClient();
  const queryKey = ['interview-prep', applicationId];
  const [focus, setFocus] = useState('');

  const profile = useQuery({ queryKey: ['candidate-profile'], queryFn: () => apiClient.getProfile() });
  const state = useQuery({
    queryKey,
    queryFn: () => apiClient.getInterviewPrep(applicationId),
    enabled: !!profile.data,
  });

  const refreshCredits = useRefreshCredits();
  const prepare = useMutation({
    mutationFn: (regenerate: boolean) =>
      apiClient.prepareInterview(applicationId, { focus: focus.trim() || undefined, regenerate }),
    onSuccess: (s: InterviewPrepState) => queryClient.setQueryData(queryKey, s),
    onError: showAiError,
    onSettled: refreshCredits,
  });

  const prep = state.data?.prep ?? null;
  const answers = state.data?.answers ?? [];

  const addAnswer = (a: InterviewAnswer) =>
    queryClient.setQueryData(queryKey, (old: InterviewPrepState | undefined) =>
      old ? { ...old, answers: [a, ...old.answers] } : old);

  return (
    <div className="mt-8 bg-white rounded-xl border border-gray-200">
      <div className="px-4 py-5 sm:p-6">
        <div className="flex items-center gap-2">
          <ChatBubbleLeftRightIcon className="h-5 w-5 text-indigo-600" />
          <h3 className="text-lg font-medium text-gray-900">Interview prep</h3>
        </div>

        {profile.isLoading || (profile.data && state.isLoading) ? (
          <div className="mt-4 h-20 animate-pulse bg-gray-100 rounded" />
        ) : !profile.data ? (
          <p className="mt-3 text-sm text-gray-600">
            Interview prep works from your profile.{' '}
            <Link href="/profile" className="text-indigo-600 font-medium">Upload your resume</Link> to build it first.
          </p>
        ) : (
          <>
            <p className="mt-1 text-sm text-gray-600">
              Questions you&apos;re likely to be asked for this job, with tips from your own experience. Practise an
              answer to get feedback.
            </p>

            {state.data?.stale && (
              <div className="mt-3 rounded-md bg-yellow-50 p-3 text-sm text-yellow-800">
                Your profile or this job&apos;s details changed since these questions were made. Regenerate for an
                up-to-date set.
              </div>
            )}

            {prepare.isPending ? (
              <div className="mt-4 text-sm text-gray-600" aria-live="polite">
                Preparing your questions… this can take up to a minute.
              </div>
            ) : prep ? (
              <>
                {prep.focus && <p className="mt-3 text-xs text-gray-500">For: {prep.focus}</p>}
                <ol className="mt-4 space-y-3">
                  {prep.questions.map((q, i) => (
                    <QuestionCard
                      key={`${prep.id}-${q.id}`}
                      index={i + 1}
                      question={q}
                      applicationId={applicationId}
                      attempts={answers.filter((a) => a.questionId === q.id)}
                      onAnswered={addAnswer}
                    />
                  ))}
                </ol>
                {prep.questionsToAsk.length > 0 && (
                  <div className="mt-5">
                    <p className="text-sm font-medium text-gray-900">Questions you could ask them</p>
                    <ul className="mt-1 list-disc pl-5 space-y-0.5 text-sm text-gray-800">
                      {prep.questionsToAsk.map((q, i) => <li key={i}>{q}</li>)}
                    </ul>
                  </div>
                )}
              </>
            ) : null}

            <div className="mt-5 space-y-3">
              <label className="block text-sm text-gray-700">
                What kind of interview is it? <span className="text-gray-500">(optional)</span>
                <input
                  value={focus}
                  maxLength={500}
                  onChange={(e) => setFocus(e.target.value)}
                  placeholder="e.g. 45-minute technical round with the team lead"
                  className="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900"
                />
              </label>
              <button
                type="button"
                disabled={prepare.isPending}
                onClick={() => prepare.mutate(!!prep)}
                className="inline-flex items-center px-4 py-2 rounded-md text-sm font-medium text-white bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50"
              >
                {prep ? <ArrowPathIcon className="-ml-1 mr-2 h-4 w-4" /> : <ChatBubbleLeftRightIcon className="-ml-1 mr-2 h-4 w-4" />}
                {prep ? 'New set of questions' : 'Prepare likely questions'}
                <CostTag action="INTERVIEW_QUESTIONS" />
              </button>
              {prep && (
                <p className="text-xs text-gray-500">A new set replaces these questions; practice answers stay with the old set.</p>
              )}
            </div>
          </>
        )}
      </div>
    </div>
  );
}

function QuestionCard({
  index,
  question,
  applicationId,
  attempts,
  onAnswered,
}: {
  index: number;
  question: InterviewQuestion;
  applicationId: string;
  attempts: InterviewAnswer[];
  onAnswered: (a: InterviewAnswer) => void;
}) {
  const [open, setOpen] = useState(false);
  const [practising, setPractising] = useState(false);
  const [answer, setAnswer] = useState('');
  const category = CATEGORY[question.category] ?? CATEGORY.EXPERIENCE;
  const latest = attempts[0];
  const best = attempts.reduce((m, a) => Math.max(m, a.score ?? 0), 0);

  const refreshCredits = useRefreshCredits();
  const practice = useMutation({
    mutationFn: () => apiClient.practiceInterviewAnswer(applicationId, question.id, answer.trim()),
    onSuccess: (a) => {
      onAnswered(a);
      setPractising(false);
      setAnswer('');
    },
    onError: showAiError,
    onSettled: refreshCredits,
  });

  const tooShort = answer.trim().length < MIN_ANSWER;

  return (
    <li className="rounded-md border border-gray-200">
      <button
        type="button"
        onClick={() => setOpen((o) => !o)}
        aria-expanded={open}
        className="w-full flex items-start justify-between gap-3 p-3 text-left"
      >
        <span className="min-w-0">
          <span className={`inline-block mb-1 px-2 py-0.5 rounded-full text-xs font-medium ${category.cls}`}>{category.label}</span>
          <span className="block text-sm text-gray-900">{index}. {question.question}</span>
          {attempts.length > 0 && (
            <span className="block mt-1 text-xs text-gray-500">
              Practised {attempts.length} {attempts.length === 1 ? 'time' : 'times'} · best {best}/5
            </span>
          )}
        </span>
        {open ? <ChevronUpIcon className="h-5 w-5 text-gray-400 shrink-0" /> : <ChevronDownIcon className="h-5 w-5 text-gray-400 shrink-0" />}
      </button>

      {open && (
        <div className="px-3 pb-3 space-y-3 text-sm text-gray-800">
          {question.why && <p><span className="font-medium text-gray-900">Why they ask: </span>{question.why}</p>}
          <SmallList title="Tips" items={question.tips} />
          <SmallList title="Draw on" items={question.drawOn} />

          {latest && !practising && <Feedback attempt={latest} />}

          {practising ? (
            <div className="space-y-2">
              <label className="block text-sm text-gray-700">
                Your answer, as you&apos;d say it
                <textarea
                  value={answer}
                  onChange={(e) => setAnswer(e.target.value)}
                  rows={6}
                  maxLength={MAX_ANSWER}
                  disabled={practice.isPending}
                  className="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900"
                />
              </label>
              <div className="flex items-center gap-3">
                <button
                  type="button"
                  disabled={tooShort || practice.isPending}
                  onClick={() => practice.mutate()}
                  className="inline-flex items-center px-3 py-1.5 rounded-md text-sm font-medium text-white bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50"
                >
                  {practice.isPending ? 'Getting feedback…' : <>Get feedback<CostTag action="ANSWER_FEEDBACK" /></>}
                </button>
                <button
                  type="button"
                  disabled={practice.isPending}
                  onClick={() => setPractising(false)}
                  className="text-sm text-gray-600 hover:text-gray-900"
                >
                  Cancel
                </button>
                <span className="text-xs text-gray-500">{answer.trim().length}/{MAX_ANSWER}</span>
              </div>
            </div>
          ) : (
            <button
              type="button"
              onClick={() => setPractising(true)}
              className="inline-flex items-center px-3 py-1.5 rounded-md text-sm font-medium text-indigo-700 bg-indigo-50 hover:bg-indigo-100"
            >
              {latest ? 'Try again' : 'Practise this question'}
            </button>
          )}
        </div>
      )}
    </li>
  );
}

function Feedback({ attempt }: { attempt: InterviewAnswer }) {
  const cls = attempt.score >= 4 ? 'bg-green-100 text-green-800' : attempt.score === 3 ? 'bg-indigo-100 text-indigo-800' : 'bg-yellow-100 text-yellow-800';
  return (
    <div className="rounded-md bg-gray-50 p-3 space-y-2">
      <div className="flex items-center gap-2">
        <span className={`px-2 py-0.5 rounded-full text-xs font-medium ${cls}`}>{attempt.score}/5</span>
        <span className="text-xs text-gray-500">Your last answer</span>
      </div>
      <p>{attempt.summary}</p>
      <SmallList title="What worked" items={attempt.strengths} />
      <SmallList title="To improve" items={attempt.improvements} />
      {attempt.improvedAnswer && (
        <div>
          <p className="font-medium text-gray-900">A stronger version</p>
          <p className="mt-1 whitespace-pre-line">{attempt.improvedAnswer}</p>
          <button
            type="button"
            onClick={async () => {
              try {
                await navigator.clipboard.writeText(attempt.improvedAnswer ?? '');
                toast.success('Copied');
              } catch {
                toast.error("Couldn't copy; select the text instead");
              }
            }}
            className="mt-2 inline-flex items-center px-3 py-1.5 rounded-md text-xs text-gray-700 border border-gray-300 hover:bg-white"
          >
            <ClipboardDocumentIcon className="h-4 w-4 mr-1" /> Copy
          </button>
        </div>
      )}
      <details className="text-xs text-gray-600">
        <summary className="cursor-pointer">What you said</summary>
        <p className="mt-1 whitespace-pre-line">{attempt.answer}</p>
      </details>
      <p className="text-xs text-gray-500">AI feedback; the stronger version only uses what you said and your profile.</p>
    </div>
  );
}

function SmallList({ title, items }: { title: string; items?: string[] }) {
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
