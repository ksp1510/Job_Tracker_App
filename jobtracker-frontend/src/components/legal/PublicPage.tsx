// src/components/legal/PublicPage.tsx
// Layout for pages anyone can read (pricing, policies, contact): logo header, content, footer links.

import Link from 'next/link';
import { ReactNode } from 'react';
import { LEGAL } from '@/lib/legal';

export const FOOTER_LINKS = [
  { href: '/pricing', label: 'Pricing' },
  { href: '/legal/terms', label: 'Terms' },
  { href: '/legal/privacy', label: 'Privacy' },
  { href: '/legal/refunds', label: 'Refunds & cancellation' },
  { href: '/contact', label: 'Contact' },
];

export function PublicPage({
  title,
  intro,
  updated = true,
  children,
}: {
  title: string;
  intro?: ReactNode;
  updated?: boolean;
  children: ReactNode;
}) {
  return (
    <div className="min-h-screen bg-white">
      <header className="border-b border-gray-200">
        <div className="mx-auto flex max-w-4xl items-center justify-between px-4 py-4 sm:px-6">
          <Link href="/" className="flex items-center gap-2.5">
            <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-indigo-600 text-sm font-bold text-white">
              C
            </span>
            <span className="text-base font-semibold tracking-tight text-gray-900">CareerTrackr</span>
          </Link>
          <Link href="/auth/login" className="text-sm font-medium text-gray-600 hover:text-gray-900">
            Sign in
          </Link>
        </div>
      </header>

      <main className="mx-auto max-w-3xl px-4 py-10 sm:px-6">
        <h1 className="text-3xl font-semibold tracking-tight text-gray-900">{title}</h1>
        {updated && <p className="mt-2 text-sm text-gray-500">Last updated {LEGAL.effective}</p>}
        {intro && <div className="mt-4 text-base leading-7 text-gray-600">{intro}</div>}
        <div className="mt-8 space-y-8">{children}</div>
      </main>

      <SiteFooter />
    </div>
  );
}

export function SiteFooter() {
  return (
    <footer className="border-t border-gray-200">
      <div className="mx-auto flex max-w-6xl flex-col items-center justify-between gap-4 px-4 py-8 text-sm text-gray-500 sm:flex-row sm:px-6 lg:px-8">
        <p>© {new Date().getFullYear()} CareerTrackr</p>
        <nav className="flex flex-wrap justify-center gap-x-6 gap-y-2">
          {FOOTER_LINKS.map((l) => (
            <Link key={l.href} href={l.href} className="hover:text-gray-900">
              {l.label}
            </Link>
          ))}
        </nav>
      </div>
    </footer>
  );
}

/** A numbered or plain section of a policy. */
export function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section>
      <h2 className="text-lg font-semibold text-gray-900">{title}</h2>
      <div className="mt-3 space-y-3 text-[15px] leading-7 text-gray-700 [&_a]:font-medium [&_a]:text-indigo-600 [&_a:hover]:underline [&_li]:ml-5 [&_li]:list-disc [&_ul]:space-y-1.5">
        {children}
      </div>
    </section>
  );
}

export function Email() {
  return <a href={`mailto:${LEGAL.email}`}>{LEGAL.email}</a>;
}
