/* eslint-disable @typescript-eslint/no-explicit-any */
// src/app/profile/page.tsx
'use client';

import { useEffect, useRef, useState } from 'react';
import Link from 'next/link';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { ArrowUpTrayIcon, SparklesIcon, CheckCircleIcon } from '@heroicons/react/24/outline';
import { useAuth } from '@/context/AuthContext';
import { apiClient } from '@/lib/api';
import { CostTag, showAiError, useRefreshCredits } from '@/lib/credits';
import { CandidateProfile, CandidateProfileUpdate } from '@/lib/types';

type Step = 'upload' | 'parse' | 'profile';

const STEPS: { key: Step; label: string }[] = [
  { key: 'upload', label: 'Uploading your resume' },
  { key: 'parse', label: 'Reading it with AI (up to a minute)' },
  { key: 'profile', label: 'Building your profile' },
];

const toList = (text: string) =>
  text.split(/[,\n]/).map((s) => s.trim()).filter(Boolean);

const errorMessage = (error: any) =>
  error?.response?.data?.message || error?.message || 'Something went wrong';

export default function ProfilePage() {
  const { isAuthenticated } = useAuth();
  const queryClient = useQueryClient();

  const { data: profile, isLoading } = useQuery({
    queryKey: ['candidate-profile'],
    queryFn: () => apiClient.getProfile(),
    enabled: isAuthenticated,
  });

  if (!isAuthenticated) return <div className="flex justify-center py-24"><div className="spinner h-8 w-8" /></div>;

  return (
    <div className="min-h-screen bg-gray-50">
      <div className="max-w-4xl mx-auto px-4 py-8 sm:px-6 lg:px-8 space-y-6">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-gray-900">Your profile</h1>
          <p className="mt-1 text-gray-600">
            Built from your resume by AI. Correct anything it got wrong: your matches use this profile.
          </p>
        </div>

        {isLoading ? (
          <div className="bg-white rounded-xl border border-gray-200 p-6 animate-pulse h-48" />
        ) : (
          <>
            {profile && <ProfileEditor profile={profile} />}
            <ResumeUpload
              hasProfile={!!profile}
              onBuilt={(p) => {
                queryClient.setQueryData(['candidate-profile'], p);
                queryClient.invalidateQueries({ queryKey: ['matches'] });
              }}
            />
          </>
        )}
      </div>
    </div>
  );
}

function ResumeUpload({ hasProfile, onBuilt }: { hasProfile: boolean; onBuilt: (p: CandidateProfile) => void }) {
  const inputRef = useRef<HTMLInputElement>(null);
  const [step, setStep] = useState<Step | null>(null);

  const refreshCredits = useRefreshCredits();
  const build = useMutation({
    mutationFn: (file: File) => apiClient.buildProfileFromResume(file, setStep),
    onSuccess: (p) => {
      setStep(null);
      onBuilt(p);
      toast.success('Profile ready');
    },
    onError: (error: any) => {
      setStep(null);
      showAiError(error);
    },
    onSettled: refreshCredits,
  });

  const onFile = (file?: File) => {
    if (!file) return;
    if (file.type !== 'application/pdf') {
      toast.error('Please choose a PDF');
      return;
    }
    build.mutate(file);
  };

  return (
    <div className="bg-white rounded-xl border border-gray-200 p-6">
      <h2 className="text-lg font-medium text-gray-900">
        {hasProfile ? 'Replace with a newer resume' : 'Start with your resume'}
      </h2>
      <p className="mt-1 text-sm text-gray-600">
        Upload a PDF. AI reads it and builds the profile used for job matching.
        {hasProfile && ' This replaces the profile above, including your edits.'}
      </p>

      {build.isPending && step ? (
        <ol className="mt-4 space-y-2" aria-live="polite">
          {STEPS.map((s, i) => {
            const current = STEPS.findIndex((x) => x.key === step);
            const done = i < current;
            const active = i === current;
            return (
              <li key={s.key} className={`flex items-center text-sm ${done ? 'text-green-700' : active ? 'text-indigo-700 font-medium' : 'text-gray-400'}`}>
                {done ? (
                  <CheckCircleIcon className="h-5 w-5 mr-2" />
                ) : (
                  <span className={`h-5 w-5 mr-2 rounded-full border-2 ${active ? 'border-indigo-600 border-t-transparent animate-spin' : 'border-gray-300'}`} />
                )}
                {s.label}
              </li>
            );
          })}
        </ol>
      ) : (
        <>
          <input
            ref={inputRef}
            type="file"
            accept="application/pdf"
            className="hidden"
            onChange={(e) => {
              onFile(e.target.files?.[0]);
              e.target.value = '';
            }}
          />
          <button
            type="button"
            onClick={() => inputRef.current?.click()}
            className="mt-4 inline-flex items-center px-4 py-2 rounded-md text-sm font-medium text-white bg-indigo-600 hover:bg-indigo-700"
          >
            <ArrowUpTrayIcon className="-ml-1 mr-2 h-5 w-5" />
            Upload resume (PDF)
            <CostTag action="RESUME_PROFILE" />
          </button>
        </>
      )}
    </div>
  );
}

function ProfileEditor({ profile }: { profile: CandidateProfile }) {
  const queryClient = useQueryClient();
  const initial = () => ({
    titles: (profile.titles ?? []).join(', '),
    skills: (profile.skills ?? []).join(', '),
    technologies: (profile.technologies ?? []).join(', '),
    summary: profile.summary ?? '',
    years: profile.totalExperienceMonths != null ? String(Math.round((profile.totalExperienceMonths / 12) * 10) / 10) : '',
    city: profile.city ?? '',
    region: profile.region ?? '',
    country: profile.country ?? '',
  });
  const [form, setForm] = useState(initial);
  const [dirty, setDirty] = useState(false);

  // eslint-disable-next-line react-hooks/exhaustive-deps
  useEffect(() => { setForm(initial()); setDirty(false); }, [profile.id, profile.editedAt, profile.generatedAt]);

  const set = (key: keyof ReturnType<typeof initial>) => (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => {
    setForm((f) => ({ ...f, [key]: e.target.value }));
    setDirty(true);
  };

  const save = useMutation({
    mutationFn: () => {
      const years = form.years.trim() === '' ? undefined : Number(form.years);
      if (years !== undefined && (Number.isNaN(years) || years < 0 || years > 60)) {
        return Promise.reject(new Error('Years of experience should be a number from 0 to 60'));
      }
      const update: CandidateProfileUpdate = {
        titles: toList(form.titles),
        skills: toList(form.skills),
        technologies: toList(form.technologies),
        summary: form.summary,
        totalExperienceMonths: years === undefined ? undefined : Math.round(years * 12),
        city: form.city,
        region: form.region,
        country: form.country,
      };
      return apiClient.updateProfile(update);
    },
    onSuccess: (p) => {
      queryClient.setQueryData(['candidate-profile'], p);
      queryClient.invalidateQueries({ queryKey: ['matches'] });
      setDirty(false);
      toast.success('Profile saved');
    },
    onError: (error: any) => toast.error(errorMessage(error)),
  });

  const field = 'mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900 shadow-sm focus:border-indigo-500 focus:ring-indigo-500';

  return (
    <form
      className="bg-white rounded-xl border border-gray-200 p-6 space-y-5"
      onSubmit={(e) => { e.preventDefault(); save.mutate(); }}
    >
      <div className="flex items-start justify-between">
        <div>
          <h2 className="text-lg font-medium text-gray-900">{profile.fullName || 'Profile'}</h2>
          <p className="text-xs text-gray-500">
            {profile.editedAt ? `Edited ${new Date(profile.editedAt).toLocaleString()}` :
              profile.generatedAt ? `Built ${new Date(profile.generatedAt).toLocaleString()}` : ''}
          </p>
        </div>
        <Link href="/matches" className="inline-flex items-center text-sm font-medium text-indigo-600 hover:text-indigo-800">
          <SparklesIcon className="h-5 w-5 mr-1" /> See your matches
        </Link>
      </div>

      <label className="block text-sm font-medium text-gray-700">
        Job titles <span className="font-normal text-gray-500">(comma-separated)</span>
        <input className={field} value={form.titles} onChange={set('titles')} />
      </label>
      <label className="block text-sm font-medium text-gray-700">
        Skills
        <textarea className={field} rows={3} value={form.skills} onChange={set('skills')} />
      </label>
      <label className="block text-sm font-medium text-gray-700">
        Technologies and tools
        <textarea className={field} rows={3} value={form.technologies} onChange={set('technologies')} />
      </label>
      <label className="block text-sm font-medium text-gray-700">
        Summary
        <textarea className={field} rows={4} maxLength={3000} value={form.summary} onChange={set('summary')} />
      </label>
      <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
        <label className="block text-sm font-medium text-gray-700">
          Years of experience
          <input className={field} inputMode="decimal" value={form.years} onChange={set('years')} />
        </label>
        <label className="block text-sm font-medium text-gray-700">
          City
          <input className={field} value={form.city} onChange={set('city')} />
        </label>
        <label className="block text-sm font-medium text-gray-700">
          Region
          <input className={field} value={form.region} onChange={set('region')} />
        </label>
        <label className="block text-sm font-medium text-gray-700">
          Country
          <input className={field} value={form.country} onChange={set('country')} />
        </label>
      </div>

      <div className="flex justify-end">
        <button
          type="submit"
          disabled={!dirty || save.isPending}
          className="px-4 py-2 rounded-md text-sm font-medium text-white bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50"
        >
          {save.isPending ? 'Saving…' : 'Save changes'}
        </button>
      </div>
    </form>
  );
}
