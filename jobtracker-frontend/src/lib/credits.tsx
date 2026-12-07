// src/lib/credits.tsx
'use client';

import Link from 'next/link';
import toast from 'react-hot-toast';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { apiClient } from '@/lib/api';
import { AiActionName } from '@/lib/types';

export const CREDITS_KEY = ['credits'];

/** The user's plan, balance and the price of each AI action. */
export function useCredits(enabled = true) {
  return useQuery({
    queryKey: CREDITS_KEY,
    queryFn: () => apiClient.getCredits(),
    enabled,
    staleTime: 30_000,
  });
}

/** Call after an AI action finishes, whether it worked (charged) or not (refunded). */
export function useRefreshCredits() {
  const queryClient = useQueryClient();
  return () => queryClient.invalidateQueries({ queryKey: CREDITS_KEY });
}

export const creditsText = (n: number) => `${n} ${n === 1 ? 'credit' : 'credits'}`;

/** "· 2 credits" after an AI button's label; nothing when credits are off or the action is free. */
export function CostTag({ action }: { action: AiActionName }) {
  const { data } = useCredits();
  const cost = data?.costs.find((c) => c.action === action)?.credits;
  if (!data?.enabled || data.unlimited || !cost) return null;
  return <span className="ml-1.5 font-normal opacity-75">· {creditsText(cost)}</span>;
}

/* eslint-disable @typescript-eslint/no-explicit-any */
const messageOf = (error: any) =>
  error?.response?.data?.message || error?.message || 'Something went wrong';

/** Shows an AI action's error; running out of credits gets a link to the plans page. */
export function showAiError(error: any) {
  if (error?.response?.status === 402) {
    toast.error(
      (t) => (
        <span className="text-sm">
          {messageOf(error)}{' '}
          <Link href="/billing" onClick={() => toast.dismiss(t.id)} className="font-semibold underline">
            See plans & credits
          </Link>
        </span>
      ),
      { id: 'out-of-credits', duration: 8000 }
    );
    return;
  }
  toast.error(messageOf(error));
}
