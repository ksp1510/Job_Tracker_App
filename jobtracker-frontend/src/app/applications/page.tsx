/* eslint-disable @typescript-eslint/no-explicit-any */
/* src/app/applications/page.tsx */
'use client';

import { useState } from 'react';
import Link from 'next/link';
import { useQuery } from '@tanstack/react-query';
import { apiClient } from '@/lib/api';
import { ApplicationStatus } from '@/lib/types';
import { getStatusColor, formatDate, statusLabel, classNames } from '@/lib/utils';
import { PlusIcon, DocumentDuplicateIcon, ChevronRightIcon } from '@heroicons/react/24/outline';
import { useRouter } from 'next/navigation';

export default function ApplicationsListPage() {
  const router = useRouter();
  // Fetch all applications via the API
  const { data: applications = [], isLoading } = useQuery({
    queryKey: ['applications'],
    queryFn: () => apiClient.getApplications(),
  });

  // Local state for a status filter (All, Applied, Interview, etc.)
  const [statusFilter, setStatusFilter] = useState<'ALL' | ApplicationStatus>('ALL');
  const filteredApps =
    statusFilter === 'ALL'
      ? applications
      : applications.filter((app) => app.status === statusFilter);

  const countOf = (status: 'ALL' | ApplicationStatus) =>
    status === 'ALL' ? applications.length : applications.filter((a) => a.status === status).length;
  const filters: ('ALL' | ApplicationStatus)[] = ['ALL', ...Object.values(ApplicationStatus)];

  return (
    <div className="max-w-6xl mx-auto px-4 py-8 sm:px-6 lg:px-8">
      {/* Page header */}
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-gray-900">Applications</h1>
          <p className="mt-1 text-sm text-gray-500">Every job you&apos;ve applied to, and where it stands.</p>
        </div>
        <button
          onClick={() => router.push('/applications/new')}
          className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-medium text-white shadow-sm hover:bg-indigo-700 focus:outline-none focus:ring-2 focus:ring-indigo-500 focus:ring-offset-2"
        >
          <PlusIcon className="h-5 w-5" />
          Add application
        </button>
      </div>

      {/* Status filter */}
      <div className="mt-6 flex flex-wrap gap-2" role="group" aria-label="Filter by status">
        {filters.map((status) => {
          const active = statusFilter === status;
          return (
            <button
              key={status}
              type="button"
              onClick={() => setStatusFilter(status)}
              aria-pressed={active}
              className={classNames(
                active
                  ? 'border-indigo-600 bg-indigo-600 text-white'
                  : 'border-gray-200 bg-white text-gray-600 hover:border-gray-300 hover:text-gray-900',
                'inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-sm font-medium transition-colors'
              )}
            >
              {status === 'ALL' ? 'All' : statusLabel(status)}
              <span className={active ? 'text-indigo-100' : 'text-gray-400'}>{countOf(status)}</span>
            </button>
          );
        })}
      </div>

      <div className="mt-4 overflow-hidden rounded-xl border border-gray-200 bg-white">
        {isLoading ? (
          <div className="space-y-3 p-6">
            {[0, 1, 2].map((i) => <div key={i} className="h-10 animate-pulse rounded-lg bg-gray-100" />)}
          </div>
        ) : filteredApps.length === 0 ? (
          <div className="px-6 py-16 text-center">
            <DocumentDuplicateIcon className="mx-auto h-10 w-10 text-gray-300" />
            <p className="mt-3 text-sm font-medium text-gray-900">
              {applications.length === 0 ? 'No applications yet' : `No ${statusLabel(statusFilter)} applications`}
            </p>
            <p className="mt-1 text-sm text-gray-500">
              {applications.length === 0
                ? 'Add one by hand, or mark a job as applied from Job search.'
                : 'Try another status.'}
            </p>
            {applications.length === 0 && (
              <div className="mt-5 flex justify-center gap-3">
                <Link href="/applications/new" className="btn-primary">Add application</Link>
                <Link href="/jobs" className="btn-secondary">Search jobs</Link>
              </div>
            )}
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-gray-50 text-left text-xs font-medium uppercase tracking-wide text-gray-500">
                <tr>
                  <th className="px-5 py-3">Company</th>
                  <th className="px-5 py-3">Role</th>
                  <th className="px-5 py-3">Applied</th>
                  <th className="px-5 py-3">Status</th>
                  <th className="px-5 py-3"><span className="sr-only">Open</span></th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100 text-gray-700">
                {filteredApps.map((app) => (
                  <tr
                    key={app.id}
                    onClick={() => router.push(`/applications/${app.id}`)}
                    className="cursor-pointer hover:bg-gray-50"
                  >
                    <td className="px-5 py-3.5 font-medium text-gray-900">{app.companyName}</td>
                    <td className="px-5 py-3.5">{app.jobTitle}</td>
                    <td className="px-5 py-3.5 whitespace-nowrap text-gray-500">
                      {app.appliedDate ? formatDate(app.appliedDate) : '–'}
                    </td>
                    <td className="px-5 py-3.5">
                      <span className={`inline-flex rounded-full px-2 py-0.5 text-xs font-medium ${getStatusColor(app.status)}`}>
                        {statusLabel(app.status)}
                      </span>
                    </td>
                    <td className="px-5 py-3.5 text-right">
                      <Link
                        href={`/applications/${app.id}`}
                        onClick={(e) => e.stopPropagation()}
                        aria-label={`Open ${app.jobTitle} at ${app.companyName}`}
                        className="inline-flex text-gray-400 hover:text-indigo-600"
                      >
                        <ChevronRightIcon className="h-5 w-5" />
                      </Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
