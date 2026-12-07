/* eslint-disable @typescript-eslint/no-explicit-any */
// src/components/FollowUpEmails.tsx
'use client';

import { useEffect, useRef, useState } from 'react';
import Link from 'next/link';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { EnvelopeIcon, ClipboardDocumentIcon, PaperAirplaneIcon } from '@heroicons/react/24/outline';
import { apiClient } from '@/lib/api';
import { CostTag, showAiError, useRefreshCredits } from '@/lib/credits';
import { EmailPurpose, FollowUpEmail } from '@/lib/types';

const PURPOSES: { value: EmailPurpose; label: string; hint: string }[] = [
  { value: 'FOLLOW_UP', label: 'Follow up on my application', hint: 'No reply yet after applying.' },
  { value: 'THANK_YOU', label: 'Thank you after an interview', hint: 'Best sent within a day of the interview.' },
  { value: 'CHECK_IN', label: 'Check in on a decision', hint: 'Interviewed, and still waiting to hear.' },
  { value: 'KEEP_IN_TOUCH', label: 'Reply to a rejection', hint: 'Thank them, ask for feedback, stay in touch.' },
];

const isPurpose = (s: string | null): s is EmailPurpose => PURPOSES.some((p) => p.value === s);

/** A sensible starting choice for the application's stage. */
function defaultPurpose(status?: string): EmailPurpose {
  switch (status) {
    case 'INTERVIEW': return 'THANK_YOU';
    case 'REJECTED': return 'KEEP_IN_TOUCH';
    case 'APPLIED':
    case 'ASSESSMENT': return 'FOLLOW_UP';
    default: return 'CHECK_IN';
  }
}

/** The first email address in the contact field, if any. */
const emailIn = (contact?: string) => contact?.match(/[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/)?.[0];

async function copy(text: string) {
  try {
    await navigator.clipboard.writeText(text);
    toast.success('Copied');
  } catch {
    toast.error("Couldn't copy; select the text instead");
  }
}

export function FollowUpEmails({
  applicationId,
  status,
  recruiterContact,
}: {
  applicationId: string;
  status?: string;
  recruiterContact?: string;
}) {
  const queryClient = useQueryClient();
  const queryKey = ['follow-up-emails', applicationId];
  const panel = useRef<HTMLDivElement>(null);
  const [purpose, setPurpose] = useState<EmailPurpose>(defaultPurpose(status));
  const [recipientName, setRecipientName] = useState('');
  const [notes, setNotes] = useState('');
  const [selectedId, setSelectedId] = useState<string | null>(null);

  const profile = useQuery({ queryKey: ['candidate-profile'], queryFn: () => apiClient.getProfile() });
  const drafts = useQuery({
    queryKey,
    queryFn: () => apiClient.getFollowUpEmails(applicationId),
    enabled: !!profile.data,
  });

  // Links from reminders (…?email=FOLLOW_UP#follow-up) pick the email type and scroll here.
  useEffect(() => {
    const wanted = new URLSearchParams(window.location.search).get('email');
    if (isPurpose(wanted)) setPurpose(wanted);
  }, []);
  // The panels above load at their own pace and push this one down, so keep it in view while
  // the page settles (up to 3 s), and stop as soon as the user scrolls themselves.
  useEffect(() => {
    if (window.location.hash !== '#follow-up' || profile.isLoading) return;
    const toPanel = () => panel.current?.scrollIntoView({ block: 'start' });
    const observer = new ResizeObserver(toPanel);
    const stop = () => {
      observer.disconnect();
      ['wheel', 'touchstart', 'keydown'].forEach((e) => window.removeEventListener(e, stop));
    };
    toPanel();
    observer.observe(document.body);
    ['wheel', 'touchstart', 'keydown'].forEach((e) => window.addEventListener(e, stop, { passive: true }));
    const timer = window.setTimeout(stop, 3000);
    return () => { window.clearTimeout(timer); stop(); };
  }, [profile.isLoading]);

  const refreshCredits = useRefreshCredits();
  const draft = useMutation({
    mutationFn: () =>
      apiClient.draftFollowUpEmail(applicationId, {
        purpose,
        recipientName: recipientName.trim() || undefined,
        notes: notes.trim() || undefined,
      }),
    onSuccess: (email: FollowUpEmail) => {
      queryClient.setQueryData(queryKey, (old: FollowUpEmail[] | undefined) => [email, ...(old ?? [])]);
      setSelectedId(email.id);
    },
    onError: showAiError,
    onSettled: refreshCredits,
  });

  const list = drafts.data ?? [];
  const selected = list.find((d) => d.id === selectedId) ?? list[0];
  const hint = PURPOSES.find((p) => p.value === purpose)?.hint;

  return (
    <div id="follow-up" ref={panel} className="mt-8 bg-white rounded-xl border border-gray-200 scroll-mt-20">
      <div className="px-4 py-5 sm:p-6">
        <div className="flex items-center gap-2">
          <EnvelopeIcon className="h-5 w-5 text-indigo-600" />
          <h3 className="text-lg font-medium text-gray-900">Follow-up emails</h3>
        </div>

        {profile.isLoading || (profile.data && drafts.isLoading) ? (
          <div className="mt-4 h-20 animate-pulse bg-gray-100 rounded" />
        ) : !profile.data ? (
          <p className="mt-3 text-sm text-gray-600">
            Email drafts work from your profile.{' '}
            <Link href="/profile" className="text-indigo-600 font-medium">Upload your resume</Link> to build it first.
          </p>
        ) : (
          <>
            <p className="mt-1 text-sm text-gray-600">
              A short draft for this job, to edit and send from your own email. Nothing is sent from here.
            </p>

            <div className="mt-4 grid grid-cols-1 sm:grid-cols-2 gap-4">
              <label className="block text-sm text-gray-700">
                What&apos;s it for?
                <select
                  value={purpose}
                  onChange={(e) => setPurpose(e.target.value as EmailPurpose)}
                  className="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900 bg-white"
                >
                  {PURPOSES.map((p) => <option key={p.value} value={p.value}>{p.label}</option>)}
                </select>
                {hint && <span className="mt-1 block text-xs text-gray-500">{hint}</span>}
              </label>
              <label className="block text-sm text-gray-700">
                Who&apos;s it to? <span className="text-gray-500">(optional)</span>
                <input
                  value={recipientName}
                  maxLength={100}
                  onChange={(e) => setRecipientName(e.target.value)}
                  placeholder="e.g. Priya, or the hiring team"
                  className="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900"
                />
              </label>
            </div>
            <label className="mt-4 block text-sm text-gray-700">
              Anything to mention? <span className="text-gray-500">(optional)</span>
              <textarea
                value={notes}
                maxLength={1000}
                rows={2}
                onChange={(e) => setNotes(e.target.value)}
                placeholder="e.g. we talked about their move to Kafka; I finished the AWS certification since applying"
                className="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900"
              />
            </label>
            <button
              type="button"
              disabled={draft.isPending}
              onClick={() => draft.mutate()}
              className="mt-3 inline-flex items-center px-4 py-2 rounded-md text-sm font-medium text-white bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50"
            >
              <EnvelopeIcon className="-ml-1 mr-2 h-4 w-4" />
              {draft.isPending ? 'Drafting…' : <>{selected ? 'Draft another' : 'Draft email'}<CostTag action="FOLLOW_UP_EMAIL" /></>}
            </button>

            {selected && (
              <EmailEditor
                key={selected.id}
                email={selected}
                to={emailIn(recruiterContact)}
              />
            )}

            {list.length > 1 && (
              <div className="mt-5">
                <p className="text-sm font-medium text-gray-900">Earlier drafts</p>
                <ul className="mt-1 space-y-1">
                  {list.map((d) => (
                    <li key={d.id}>
                      <button
                        type="button"
                        onClick={() => setSelectedId(d.id)}
                        className={`text-left text-sm ${d.id === selected?.id ? 'text-gray-900 font-medium' : 'text-indigo-600 hover:text-indigo-800'}`}
                      >
                        {d.subject}
                        <span className="ml-2 text-xs font-normal text-gray-500">
                          {PURPOSES.find((p) => p.value === d.purpose)?.label} · {new Date(d.createdAt).toLocaleString()}
                        </span>
                      </button>
                    </li>
                  ))}
                </ul>
              </div>
            )}
          </>
        )}
      </div>
    </div>
  );
}

/** Editable locally so the user can polish it; edits aren't saved. */
function EmailEditor({ email, to }: { email: FollowUpEmail; to?: string }) {
  const [subject, setSubject] = useState(email.subject);
  const [body, setBody] = useState(email.body);
  const mailto = to
    ? `mailto:${to}?subject=${encodeURIComponent(subject)}&body=${encodeURIComponent(body)}`
    : undefined;

  return (
    <div className="mt-5 space-y-2">
      <label className="block text-sm text-gray-700">
        Subject
        <input
          value={subject}
          onChange={(e) => setSubject(e.target.value)}
          className="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900"
        />
      </label>
      <label className="block text-sm text-gray-700">
        Email
        <textarea
          value={body}
          onChange={(e) => setBody(e.target.value)}
          rows={12}
          className="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900 leading-relaxed"
        />
      </label>
      <div className="flex flex-wrap items-center gap-3">
        <button
          type="button"
          onClick={() => copy(`Subject: ${subject}\n\n${body}`)}
          className="inline-flex items-center px-3 py-1.5 rounded-md text-sm text-gray-700 border border-gray-300 hover:bg-gray-50"
        >
          <ClipboardDocumentIcon className="h-4 w-4 mr-1" /> Copy email
        </button>
        {mailto && (
          <a
            href={mailto}
            className="inline-flex items-center px-3 py-1.5 rounded-md text-sm text-gray-700 border border-gray-300 hover:bg-gray-50"
          >
            <PaperAirplaneIcon className="h-4 w-4 mr-1" /> Open in my email app ({to})
          </a>
        )}
      </div>
      <p className="text-xs text-gray-500">
        AI draft: check every detail before you send it. Edits here aren&apos;t saved.
      </p>
    </div>
  );
}
