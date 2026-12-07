// src/components/layout/AppShell.tsx
'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { useEffect, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  Bars3Icon,
  BellIcon,
  BookmarkIcon,
  ChatBubbleLeftRightIcon,
  CreditCardIcon,
  Cog6ToothIcon,
  DocumentDuplicateIcon,
  HomeIcon,
  IdentificationIcon,
  MagnifyingGlassIcon,
  ArrowRightOnRectangleIcon,
  SparklesIcon,
  XMarkIcon,
} from '@heroicons/react/24/outline';
import { useAuth } from '@/context/AuthContext';
import { apiClient } from '@/lib/api';
import { classNames } from '@/lib/utils';
import { creditsText, useCredits } from '@/lib/credits';

type NavItem = { name: string; href: string; icon: typeof HomeIcon; badge?: 'reminders' };

const SECTIONS: { title?: string; items: NavItem[] }[] = [
  { items: [{ name: 'Dashboard', href: '/dashboard', icon: HomeIcon }] },
  {
    title: 'Find jobs',
    items: [
      { name: 'Job search', href: '/jobs', icon: MagnifyingGlassIcon },
      { name: 'Matches', href: '/matches', icon: SparklesIcon },
      { name: 'Saved jobs', href: '/jobs/saved', icon: BookmarkIcon },
    ],
  },
  {
    title: 'Track',
    items: [
      { name: 'Applications', href: '/applications', icon: DocumentDuplicateIcon },
      { name: 'Reminders', href: '/notifications', icon: BellIcon, badge: 'reminders' },
    ],
  },
  {
    title: 'You',
    items: [
      { name: 'Profile', href: '/profile', icon: IdentificationIcon },
      { name: 'Plans & credits', href: '/billing', icon: CreditCardIcon },
      { name: 'Settings', href: '/settings', icon: Cog6ToothIcon },
      { name: 'Feedback', href: '/feedback', icon: ChatBubbleLeftRightIcon },
    ],
  },
];

const ALL_HREFS = SECTIONS.flatMap((s) => s.items.map((i) => i.href));

/** The nav item for a path: the longest href it starts with, so /jobs/saved isn't also "Job search". */
function activeHref(pathname: string): string | undefined {
  return ALL_HREFS.filter((h) => pathname === h || pathname.startsWith(h + '/'))
    .sort((a, b) => b.length - a.length)[0];
}

/** Pages without the app's navigation: the landing page and sign-in pages. */
const isPublicPath = (pathname: string) =>
  pathname === '/' || ['/auth', '/legal', '/contact', '/pricing'].some((p) => pathname === p || pathname.startsWith(p + '/'));

function Logo() {
  return (
    <Link href="/dashboard" className="flex items-center gap-2.5">
      <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-indigo-600 text-sm font-bold text-white">
        C
      </span>
      <span className="text-[15px] font-semibold tracking-tight text-gray-900">CareerTrackr</span>
    </Link>
  );
}

function Navigation({ reminders, onNavigate }: { reminders: number; onNavigate?: () => void }) {
  const pathname = usePathname();
  const active = activeHref(pathname);
  return (
    <nav className="flex-1 space-y-6 overflow-y-auto px-3 py-4">
      {SECTIONS.map((section, i) => (
        <div key={section.title ?? i}>
          {section.title && (
            <p className="px-3 pb-1.5 text-[11px] font-semibold uppercase tracking-wider text-gray-400">
              {section.title}
            </p>
          )}
          <ul className="space-y-0.5">
            {section.items.map((item) => {
              const isActive = item.href === active;
              const count = item.badge === 'reminders' ? reminders : 0;
              return (
                <li key={item.href}>
                  <Link
                    href={item.href}
                    onClick={onNavigate}
                    aria-current={isActive ? 'page' : undefined}
                    className={classNames(
                      isActive
                        ? 'bg-indigo-50 text-indigo-700'
                        : 'text-gray-600 hover:bg-gray-100 hover:text-gray-900',
                      'group flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition-colors'
                    )}
                  >
                    <item.icon
                      className={classNames(
                        isActive ? 'text-indigo-600' : 'text-gray-400 group-hover:text-gray-500',
                        'h-5 w-5 shrink-0'
                      )}
                    />
                    <span className="flex-1">{item.name}</span>
                    {count > 0 && (
                      <span className="rounded-full bg-indigo-600 px-2 py-0.5 text-[11px] font-semibold text-white">
                        {count > 9 ? '9+' : count}
                      </span>
                    )}
                  </Link>
                </li>
              );
            })}
          </ul>
        </div>
      ))}
    </nav>
  );
}

/** Credits left, linking to the plans page. Hidden when credits are turned off. */
function CreditsMeter({ onNavigate }: { onNavigate?: () => void }) {
  const { data } = useCredits();
  if (!data?.enabled) return null;
  if (data.unlimited) {
    return (
      <Link
        href="/billing"
        onClick={onNavigate}
        className="mx-3 mb-3 flex items-center justify-between rounded-lg border border-gray-200 px-3 py-2.5 hover:border-indigo-200 hover:bg-indigo-50/40"
      >
        <span className="flex items-center gap-1.5 text-xs font-medium text-gray-500">
          <SparklesIcon className="h-3.5 w-3.5 text-indigo-500" /> AI credits
        </span>
        <span className="text-sm font-semibold text-indigo-700">Unlimited</span>
      </Link>
    );
  }
  const monthlyShare = data.monthlyAllowance > 0 ? Math.min(1, data.monthlyCredits / data.monthlyAllowance) : 0;
  const low = data.total <= 5;
  return (
    <Link
      href="/billing"
      onClick={onNavigate}
      className="mx-3 mb-3 block rounded-lg border border-gray-200 px-3 py-2.5 hover:border-indigo-200 hover:bg-indigo-50/40"
    >
      <div className="flex items-baseline justify-between">
        <span className="flex items-center gap-1.5 text-xs font-medium text-gray-500">
          <SparklesIcon className="h-3.5 w-3.5 text-indigo-500" /> AI credits
        </span>
        <span className={classNames(low ? 'text-rose-600' : 'text-gray-900', 'text-sm font-semibold')}>
          {data.total}
        </span>
      </div>
      <div className="mt-2 h-1.5 overflow-hidden rounded-full bg-gray-100" aria-hidden="true">
        <div className="h-full rounded-full bg-indigo-500" style={{ width: `${monthlyShare * 100}%` }} />
      </div>
      <p className="mt-1.5 text-[11px] text-gray-500">
        {data.monthlyCredits} of {data.monthlyAllowance} monthly
        {data.bonusCredits > 0 && <> · {creditsText(data.bonusCredits)} extra</>}
      </p>
    </Link>
  );
}

function Account({ onNavigate }: { onNavigate?: () => void }) {
  const { user, logout } = useAuth();
  const name = [user?.firstName, user?.lastName].filter(Boolean).join(' ') || 'Your account';
  const initials =
    ((user?.firstName?.[0] ?? '') + (user?.lastName?.[0] ?? '')).toUpperCase() ||
    user?.email?.[0]?.toUpperCase() ||
    '?';
  return (
    <div className="border-t border-gray-200 p-3">
      <div className="flex items-center gap-3 rounded-lg px-2 py-2">
        <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-indigo-100 text-sm font-semibold text-indigo-700">
          {initials}
        </span>
        <div className="min-w-0 flex-1">
          <p className="truncate text-sm font-medium text-gray-900">{name}</p>
          {user?.email && <p className="truncate text-xs text-gray-500">{user.email}</p>}
        </div>
        <button
          type="button"
          onClick={() => {
            onNavigate?.();
            logout();
          }}
          title="Sign out"
          aria-label="Sign out"
          className="rounded-md p-1.5 text-gray-400 hover:bg-gray-100 hover:text-gray-600"
        >
          <ArrowRightOnRectangleIcon className="h-5 w-5" />
        </button>
      </div>
    </div>
  );
}

/**
 * The signed-in app frame: a sidebar on large screens, and a top bar with a slide-out menu on
 * small ones. Public pages (landing, sign-in) and signed-out visitors get the page alone.
 */
export function AppShell({ children }: { children: React.ReactNode }) {
  const { isAuthenticated } = useAuth();
  const pathname = usePathname();
  const [menuOpen, setMenuOpen] = useState(false);
  const showShell = isAuthenticated && !isPublicPath(pathname);

  // Reminders that are due now, refreshed every 30 s.
  const { data: dueReminders = 0 } = useQuery({
    queryKey: ['unread-notifications'],
    queryFn: () => apiClient.getUnreadNotifications(),
    enabled: showShell,
    refetchInterval: 30000,
    select: (data) => {
      const now = Date.now();
      return data.filter((n) => {
        const at = new Date(n.notifyAt).getTime();
        return !isNaN(at) && at <= now;
      }).length;
    },
  });

  // Close the mobile menu on navigation and with Escape.
  useEffect(() => setMenuOpen(false), [pathname]);
  useEffect(() => {
    if (!menuOpen) return;
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && setMenuOpen(false);
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [menuOpen]);

  if (!showShell) return <>{children}</>;

  return (
    <>
      {/* Sidebar, large screens */}
      <aside className="fixed inset-y-0 left-0 z-30 hidden w-64 flex-col border-r border-gray-200 bg-white lg:flex">
        <div className="flex h-16 items-center px-6">
          <Logo />
        </div>
        <Navigation reminders={dueReminders} />
        <CreditsMeter />
        <Account />
      </aside>

      {/* Top bar, small screens */}
      <header className="sticky top-0 z-30 flex h-14 items-center justify-between border-b border-gray-200 bg-white/90 px-4 backdrop-blur lg:hidden">
        <Logo />
        <button
          type="button"
          onClick={() => setMenuOpen(true)}
          aria-label="Open menu"
          className="relative rounded-md p-2 text-gray-500 hover:bg-gray-100"
        >
          <Bars3Icon className="h-6 w-6" />
          {dueReminders > 0 && <span className="absolute right-1.5 top-1.5 h-2 w-2 rounded-full bg-indigo-600" />}
        </button>
      </header>

      {/* Slide-out menu, small screens */}
      {menuOpen && (
        <div className="fixed inset-0 z-40 lg:hidden" role="dialog" aria-modal="true">
          <div className="absolute inset-0 bg-gray-900/30" onClick={() => setMenuOpen(false)} />
          <div className="animate-slide-in-left absolute inset-y-0 left-0 flex w-72 max-w-[85%] flex-col bg-white shadow-xl">
            <div className="flex h-14 items-center justify-between px-4">
              <Logo />
              <button
                type="button"
                onClick={() => setMenuOpen(false)}
                aria-label="Close menu"
                className="rounded-md p-2 text-gray-500 hover:bg-gray-100"
              >
                <XMarkIcon className="h-6 w-6" />
              </button>
            </div>
            <Navigation reminders={dueReminders} onNavigate={() => setMenuOpen(false)} />
            <CreditsMeter onNavigate={() => setMenuOpen(false)} />
            <Account onNavigate={() => setMenuOpen(false)} />
          </div>
        </div>
      )}

      <div className="lg:pl-64">{children}</div>
    </>
  );
}
