// src/lib/razorpay.ts
// Razorpay Standard Checkout: loads Razorpay's script once and opens its payment popup.

import { CheckoutOrder, CreditPack, RazorpaySuccess } from '@/lib/types';

/** "₹99", or "₹99.50" when there are paise. */
export const formatPrice = (pack: Pick<CreditPack, 'price' | 'currency'>) =>
  new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: pack.currency,
    maximumFractionDigits: pack.price % 100 === 0 ? 0 : 2,
  }).format(pack.price / 100);

const SCRIPT = 'https://checkout.razorpay.com/v1/checkout.js';

interface RazorpayFailure {
  error?: { description?: string; reason?: string };
}

interface RazorpayInstance {
  open(): void;
  on(event: 'payment.failed', handler: (response: RazorpayFailure) => void): void;
}

declare global {
  interface Window {
    Razorpay?: new (options: Record<string, unknown>) => RazorpayInstance;
  }
}

let loading: Promise<boolean> | null = null;

/** Loads checkout.js once; resolves false if it can't be loaded (offline, blocked). */
export function loadRazorpay(): Promise<boolean> {
  if (typeof window === 'undefined') return Promise.resolve(false);
  if (window.Razorpay) return Promise.resolve(true);
  if (!loading) {
    loading = new Promise((resolve) => {
      const script = document.createElement('script');
      script.src = SCRIPT;
      script.async = true;
      script.onload = () => resolve(!!window.Razorpay);
      script.onerror = () => {
        loading = null;
        resolve(false);
      };
      document.body.appendChild(script);
    });
  }
  return loading;
}

export type CheckoutOutcome =
  | { kind: 'paid'; payment: RazorpaySuccess }
  | { kind: 'cancelled' }
  | { kind: 'failed'; message: string };

/**
 * Opens Razorpay's popup for an order and resolves once: paid (with the details to verify on our
 * server), cancelled (closed by the user) or failed. A failed attempt keeps the popup open so the
 * user can retry, so "failed" is only reported if they then close it.
 */
export function openCheckout(
  order: CheckoutOrder,
  details: { description: string; name?: string; email?: string }
): Promise<CheckoutOutcome> {
  return new Promise((resolve) => {
    let lastFailure: string | null = null;
    let settled = false;
    const finish = (outcome: CheckoutOutcome) => {
      if (settled) return;
      settled = true;
      resolve(outcome);
    };
    const Razorpay = window.Razorpay;
    if (!Razorpay) {
      finish({ kind: 'failed', message: "Couldn't load Razorpay. Check your connection and try again." });
      return;
    }
    const rzp = new Razorpay({
      key: order.keyId,
      amount: order.amount,
      currency: order.currency,
      order_id: order.orderId,
      name: 'CareerTrackr',
      description: details.description,
      prefill: { name: details.name, email: details.email },
      theme: { color: '#4f46e5' },
      handler: (payment: RazorpaySuccess) => finish({ kind: 'paid', payment }),
      modal: {
        ondismiss: () =>
          finish(lastFailure ? { kind: 'failed', message: lastFailure } : { kind: 'cancelled' }),
      },
    });
    rzp.on('payment.failed', (response) => {
      lastFailure = response.error?.description || 'The payment failed.';
    });
    rzp.open();
  });
}
