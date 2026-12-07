// src/app/billing/page.tsx
'use client';

import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { format } from 'date-fns';
import { CheckIcon, SparklesIcon } from '@heroicons/react/24/outline';
import { useAuth } from '@/context/AuthContext';
import { apiClient } from '@/lib/api';
import { creditsText, useCredits, useRefreshCredits } from '@/lib/credits';
import { formatPrice, loadRazorpay, openCheckout } from '@/lib/razorpay';
import Link from 'next/link';
import { CreditPack, CreditSummary, CreditTransaction } from '@/lib/types';
import { classNames } from '@/lib/utils';

const TYPE_LABEL: Record<CreditTransaction['type'], string> = {
  TRIAL: 'Welcome credits',
  MONTHLY: 'Monthly credits',
  CHARGE: 'Used',
  REFUND: 'Refunded (the AI request failed)',
  PURCHASE: 'Bought credits',
};

const priceOf = formatPrice;

const dateOf = (iso: string) => format(new Date(iso), 'MMM d, yyyy');

export default function BillingPage() {
  const { isAuthenticated } = useAuth();
  const { data, isLoading, isError } = useCredits(isAuthenticated);

  return (
    <div className="max-w-5xl mx-auto px-4 py-8 sm:px-6 lg:px-8">
      <h1 className="text-2xl font-semibold tracking-tight text-gray-900">Plans &amp; credits</h1>
      <p className="mt-1 text-sm text-gray-500">
        AI features use credits. Tracking, job search and matches are always free.
      </p>

      {isLoading || !isAuthenticated ? (
        <div className="mt-6 h-40 animate-pulse rounded-xl bg-gray-100" />
      ) : isError || !data ? (
        <p className="mt-6 text-sm text-gray-600">Couldn&apos;t load your credits. Please refresh the page.</p>
      ) : data.unlimited ? (
        <>
          <div className="mt-6 flex items-start gap-4 rounded-xl border border-indigo-200 bg-indigo-50/50 p-6">
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-indigo-600 text-white">
              <SparklesIcon className="h-5 w-5" />
            </span>
            <div>
              <h2 className="text-base font-semibold text-gray-900">Unlimited account</h2>
              <p className="mt-1 text-sm text-gray-600">
                AI features never use credits on this account. The daily limits per feature still apply.
              </p>
            </div>
          </div>
          <div className="mt-6 grid gap-6 lg:grid-cols-2">
            <Costs data={data} />
            <History data={data} />
          </div>
        </>
      ) : !data.enabled ? (
        <div className="mt-6 rounded-xl border border-gray-200 bg-white p-6 text-sm text-gray-600">
          Credits are turned off on this server: AI features are free to use.
        </div>
      ) : (
        <>
          <Balance data={data} />
          <BuyCredits />
          <Plans data={data} />
          <div className="mt-6 grid gap-6 lg:grid-cols-2">
            <Costs data={data} />
            <History data={data} />
          </div>
        </>
      )}
    </div>
  );
}

function Balance({ data }: { data: CreditSummary }) {
  const monthlyShare = data.monthlyAllowance > 0 ? Math.min(1, data.monthlyCredits / data.monthlyAllowance) : 0;
  return (
    <div className="mt-6 grid gap-4 sm:grid-cols-3">
      <div className="rounded-xl border border-gray-200 bg-white p-5 sm:col-span-1">
        <p className="flex items-center gap-1.5 text-sm text-gray-500">
          <SparklesIcon className="h-4 w-4 text-indigo-500" /> Credits left
        </p>
        <p className="mt-2 text-4xl font-semibold tracking-tight text-gray-900">{data.total}</p>
        <p className="mt-1 text-xs text-gray-500">
          {data.plan === 'PRO' ? 'Pro plan' : 'Free plan'}
        </p>
      </div>
      <div className="rounded-xl border border-gray-200 bg-white p-5">
        <p className="text-sm text-gray-500">Monthly credits</p>
        <p className="mt-2 text-2xl font-semibold text-gray-900">
          {data.monthlyCredits} <span className="text-base font-normal text-gray-400">of {data.monthlyAllowance}</span>
        </p>
        <div className="mt-3 h-1.5 overflow-hidden rounded-full bg-gray-100" aria-hidden="true">
          <div className="h-full rounded-full bg-indigo-500" style={{ width: `${monthlyShare * 100}%` }} />
        </div>
        <p className="mt-2 text-xs text-gray-500">
          Refills to {data.monthlyAllowance} on {dateOf(data.periodEnd)}. Unused ones don&apos;t carry over, and
          they&apos;re used first.
        </p>
      </div>
      <div className="rounded-xl border border-gray-200 bg-white p-5">
        <p className="text-sm text-gray-500">Extra credits</p>
        <p className="mt-2 text-2xl font-semibold text-gray-900">{data.bonusCredits}</p>
        <p className="mt-2 text-xs text-gray-500">
          Your welcome credits. These never expire, and are used once the monthly ones run out.
        </p>
      </div>
    </div>
  );
}

function Plans({ data }: { data: CreditSummary }) {
  const plans = [
    {
      id: 'FREE',
      name: 'Free',
      price: '₹0',
      credits: data.plan === 'FREE' ? data.monthlyAllowance : null,
      points: ['Application tracking, job search and matches', 'Reminders by email', 'A few AI credits every month'],
    },
    {
      id: 'PRO',
      name: 'Pro',
      price: 'Coming soon',
      credits: data.plan === 'PRO' ? data.monthlyAllowance : null,
      points: ['Everything in Free', 'Plenty of AI credits every month', 'Cover letters, interview prep and more, as often as you need'],
    },
  ] as const;
  return (
    <div className="mt-6 grid gap-4 sm:grid-cols-2">
      {plans.map((p) => {
        const current = data.plan === p.id;
        return (
          <div
            key={p.id}
            className={classNames(
              current ? 'border-indigo-300 ring-1 ring-indigo-300' : 'border-gray-200',
              'rounded-xl border bg-white p-5'
            )}
          >
            <div className="flex items-center justify-between">
              <h2 className="text-base font-semibold text-gray-900">{p.name}</h2>
              {current && (
                <span className="rounded-full bg-indigo-50 px-2.5 py-0.5 text-xs font-medium text-indigo-700">
                  Your plan
                </span>
              )}
            </div>
            <p className="mt-1 text-sm text-gray-500">
              {p.price}
              {p.credits != null && <> · {creditsText(p.credits)} a month</>}
            </p>
            <ul className="mt-4 space-y-2 text-sm text-gray-700">
              {p.points.map((x) => (
                <li key={x} className="flex gap-2">
                  <CheckIcon className="mt-0.5 h-4 w-4 shrink-0 text-indigo-500" /> {x}
                </li>
              ))}
            </ul>
            {p.id === 'PRO' && !current && (
              <button
                type="button"
                disabled
                className="mt-5 w-full cursor-not-allowed rounded-lg bg-gray-100 px-4 py-2 text-sm font-medium text-gray-500"
              >
                Upgrades are coming soon
              </button>
            )}
          </div>
        );
      })}
    </div>
  );
}

function Costs({ data }: { data: CreditSummary }) {
  return (
    <div className="rounded-xl border border-gray-200 bg-white">
      <div className="border-b border-gray-100 px-5 py-4">
        <h2 className="text-sm font-semibold text-gray-900">What costs credits</h2>
        <p className="mt-0.5 text-xs text-gray-500">
          {data.unlimited
            ? 'What other accounts pay. Yours are free.'
            : 'Only when the AI runs. Opening a saved result is free, and failed requests are refunded.'}
        </p>
      </div>
      <ul className="divide-y divide-gray-100">
        {data.costs.map((c) => (
          <li key={c.action} className="flex items-center justify-between px-5 py-2.5 text-sm">
            <span className="text-gray-700">{c.label}</span>
            <span className="font-medium text-gray-900">{c.credits === 0 ? 'Free' : creditsText(c.credits)}</span>
          </li>
        ))}
      </ul>
    </div>
  );
}

function History({ data }: { data: CreditSummary }) {
  const label = (t: CreditTransaction) => {
    const action = t.action && data.costs.find((c) => c.action === t.action)?.label;
    return action ? `${TYPE_LABEL[t.type]}: ${action}` : TYPE_LABEL[t.type];
  };
  return (
    <div className="rounded-xl border border-gray-200 bg-white">
      <div className="border-b border-gray-100 px-5 py-4">
        <h2 className="text-sm font-semibold text-gray-900">Recent activity</h2>
      </div>
      {data.recent.length === 0 ? (
        <p className="px-5 py-6 text-sm text-gray-500">Nothing yet.</p>
      ) : (
        <ul className="divide-y divide-gray-100">
          {data.recent.map((t) => (
            <li key={t.id} className="flex items-center justify-between gap-4 px-5 py-2.5 text-sm">
              <div className="min-w-0">
                <p className="truncate text-gray-700">{label(t)}</p>
                <p className="text-xs text-gray-400">{dateOf(t.createdAt)}</p>
              </div>
              <span className={classNames(t.credits < 0 ? 'text-gray-900' : 'text-emerald-600', 'shrink-0 font-medium')}>
                {t.credits === 0 ? 'Free' : <>{t.credits > 0 ? '+' : ''}{t.credits}</>}
              </span>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

function BuyCredits() {
  const { user } = useAuth();
  const refreshCredits = useRefreshCredits();
  const [buying, setBuying] = useState<string | null>(null);
  const { data: packs } = useQuery({
    queryKey: ['credit-packs'],
    queryFn: () => apiClient.getCreditPacks(),
    staleTime: 10 * 60 * 1000,
  });
  if (!packs || packs.length === 0) return null;      // payments not set up on this server

  const errorOf = (e: any) => e?.response?.data?.message || e?.message || 'Something went wrong.';

  const buy = async (pack: CreditPack) => {
    setBuying(pack.id);
    try {
      if (!(await loadRazorpay())) {
        toast.error("Couldn't load Razorpay. Check your connection and try again.");
        return;
      }
      const order = await apiClient.createRazorpayOrder(pack.id);
      const outcome = await openCheckout(order, {
        description: `${pack.credits} AI credits`,
        name: user ? `${user.firstName ?? ''} ${user.lastName ?? ''}`.trim() || undefined : undefined,
        email: user?.email,
      });
      if (outcome.kind === 'cancelled') {
        toast('Payment cancelled. You were not charged.');
        return;
      }
      if (outcome.kind === 'failed') {
        toast.error(`Payment failed: ${outcome.message}`);
        return;
      }
      const result = await apiClient.verifyRazorpayPayment(outcome.payment);
      toast.success(`${result.creditsAdded || pack.credits} credits added. You now have ${result.total}.`);
    } catch (e) {
      toast.error(errorOf(e));
    } finally {
      setBuying(null);
      refreshCredits();
    }
  };

  return (
    <div className="mt-6 rounded-xl border border-gray-200 bg-white p-6">
      <h2 className="text-base font-semibold text-gray-900">Buy credits</h2>
      <p className="mt-1 text-sm text-gray-500">
        One-time purchase. Bought credits never expire and are used after your monthly credits.
      </p>
      <div className="mt-4 grid gap-3 sm:grid-cols-2">
        {packs.map((pack) => (
          <div key={pack.id} className="flex items-center justify-between gap-4 rounded-lg border border-gray-200 px-4 py-3">
            <div>
              <p className="text-sm font-semibold text-gray-900">{pack.credits} credits</p>
              <p className="text-xs text-gray-500">{priceOf(pack)}</p>
            </div>
            <button
              type="button"
              onClick={() => buy(pack)}
              disabled={buying !== null}
              className="rounded-lg bg-indigo-600 px-3.5 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:opacity-50"
            >
              {buying === pack.id ? 'Opening…' : `Buy for ${priceOf(pack)}`}
            </button>
          </div>
        ))}
      </div>
      <p className="mt-3 text-xs text-gray-500">
        Payments by Razorpay: UPI, cards, net banking and wallets. By buying, you agree to the{' '}
        <Link href="/legal/terms" className="text-indigo-600 hover:underline">Terms</Link> and the{' '}
        <Link href="/legal/refunds" className="text-indigo-600 hover:underline">Refund Policy</Link> (unused packs can be
        refunded within 7 days).
      </p>
    </div>
  );
}
