'use client';

import Link from 'next/link';
import { useQuery } from '@tanstack/react-query';
import { CheckIcon } from '@heroicons/react/24/outline';
import { PublicPage, Section } from '@/components/legal/PublicPage';
import { apiClient } from '@/lib/api';
import { creditsText } from '@/lib/credits';
import { formatPrice } from '@/lib/razorpay';

const FREE_FEATURES = [
  'Application tracking and reminders by email',
  'Job search across job boards',
  'Job matches ranked against your profile',
];

export default function PricingPage() {
  const { data, isLoading, isError } = useQuery({
    queryKey: ['public-pricing'],
    queryFn: () => apiClient.getPricing(),
    staleTime: 10 * 60 * 1000,
  });

  return (
    <PublicPage
      title="Pricing"
      updated={false}
      intro={
        <p>
          CareerTrackr is free to use. AI features use credits: every account gets free credits, and you can buy more
          when you need them. Prices are in Indian rupees.
        </p>
      }
    >
      {isLoading ? (
        <div className="h-48 animate-pulse rounded-xl bg-gray-100" />
      ) : isError || !data ? (
        <p className="text-sm text-gray-600">Couldn&apos;t load prices. Please refresh the page.</p>
      ) : (
        <>
          <div className="grid gap-4 sm:grid-cols-2">
            <div className="rounded-xl border border-indigo-200 bg-indigo-50/40 p-6">
              <h2 className="text-base font-semibold text-gray-900">Free</h2>
              <p className="mt-1 text-3xl font-semibold text-gray-900">₹0</p>
              <ul className="mt-4 space-y-2 text-sm text-gray-700">
                {FREE_FEATURES.map((f) => (
                  <li key={f} className="flex gap-2">
                    <CheckIcon className="h-5 w-5 shrink-0 text-indigo-600" /> {f}
                  </li>
                ))}
                {data.credits.enabled && (
                  <>
                    <li className="flex gap-2">
                      <CheckIcon className="h-5 w-5 shrink-0 text-indigo-600" />
                      {creditsText(data.credits.welcomeCredits)} when you sign up (they never expire)
                    </li>
                    <li className="flex gap-2">
                      <CheckIcon className="h-5 w-5 shrink-0 text-indigo-600" />
                      {creditsText(data.credits.freeMonthly)} every month
                    </li>
                  </>
                )}
              </ul>
              <Link
                href="/auth/register"
                className="mt-6 inline-block rounded-lg bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700"
              >
                Create a free account
              </Link>
            </div>

            <div className="rounded-xl border border-gray-200 p-6">
              <h2 className="text-base font-semibold text-gray-900">Credit packs</h2>
              <p className="mt-1 text-sm text-gray-500">One-time purchase. Bought credits never expire.</p>
              {data.packs.length === 0 ? (
                <p className="mt-4 text-sm text-gray-600">Credit packs are coming soon.</p>
              ) : (
                <ul className="mt-4 divide-y divide-gray-100">
                  {data.packs.map((p) => (
                    <li key={p.id} className="flex items-center justify-between py-3 text-sm">
                      <span className="font-medium text-gray-900">{creditsText(p.credits)}</span>
                      <span className="font-semibold text-gray-900">{formatPrice(p)}</span>
                    </li>
                  ))}
                </ul>
              )}
              <p className="mt-4 text-xs text-gray-500">
                Pay with UPI, cards, net banking or wallets through Razorpay, after signing in (Plans &amp; credits).
                A Pro plan with monthly credits is coming soon.
              </p>
            </div>
          </div>

          {data.credits.enabled && (
            <Section title="What each AI feature costs">
              <div className="overflow-hidden rounded-xl border border-gray-200">
                <table className="w-full text-sm">
                  <tbody className="divide-y divide-gray-100">
                    {data.credits.costs.map((c) => (
                      <tr key={c.action}>
                        <td className="px-4 py-2.5 text-gray-700">{c.label}</td>
                        <td className="px-4 py-2.5 text-right font-medium text-gray-900">{creditsText(c.credits)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <p>
                Credits are used only when the AI runs. Opening a saved result is free, and failed requests are refunded
                automatically. See the <Link href="/legal/refunds">Refund &amp; Cancellation Policy</Link>.
              </p>
            </Section>
          )}
        </>
      )}
    </PublicPage>
  );
}
