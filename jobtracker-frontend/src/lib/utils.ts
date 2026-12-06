/* eslint-disable @typescript-eslint/no-explicit-any */
// src/lib/utils.ts
import { type ClassValue, clsx } from 'clsx';
import { format } from 'date-fns';

export function classNames(...classes: (string | undefined | null | false)[]): string {
  return classes.filter(Boolean).join(' ');
}

export function cn(...inputs: ClassValue[]) {
  return clsx(inputs);
}

export function formatDate(date: string | Date): string {
  const d = new Date(date);
  return format(d, 'yyyy-MM-dd');
}

export function formatDateTime(date: string | Date): string {
  try {
    
    const d = typeof date === 'string' ? new Date(date) : new Date(date);
    
    // Validate date
    if (isNaN(d.getTime())) {
      console.error('Invalid date:', date);
      return 'Invalid Date';
    }
    
    // Format with proper timezone
    return d.toLocaleString('en-US', {
      weekday: 'long',
      year: 'numeric',
      month: 'long',
      day: 'numeric',
      hour: 'numeric',
      minute: '2-digit',
      hour12: true,
      timeZone: 'America/Toronto'
    });
  } catch (error) {
    console.error('Error formatting date:', error);
    return 'Invalid Date';
  }
}

export function formatSalary(salary: number): string {
  return new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'USD',
    minimumFractionDigits: 0,
    maximumFractionDigits: 0,
  }).format(salary);
}

export function timeAgo(date: string | Date): string {
  const now = new Date();
  const past = new Date(date);
  const diffInSeconds = Math.floor((now.getTime() - past.getTime()) / 1000);

  if (diffInSeconds < 60) {
    return 'Just now';
  } else if (diffInSeconds < 3600) {
    const minutes = Math.floor(diffInSeconds / 60);
    return `${minutes} minute${minutes > 1 ? 's' : ''} ago`;
  } else if (diffInSeconds < 86400) {
    const hours = Math.floor(diffInSeconds / 3600);
    return `${hours} hour${hours > 1 ? 's' : ''} ago`;
  } else if (diffInSeconds < 2592000) {
    const days = Math.floor(diffInSeconds / 86400);
    return `${days} day${days > 1 ? 's' : ''} ago`;
  } else {
    return formatDate(date);
  }
}

export function getStatusColor(status: string): string {
  switch ((status ?? '').toUpperCase()) {
    case 'APPLIED':
      return 'bg-blue-50 text-blue-700 ring-1 ring-inset ring-blue-600/20';
    case 'ASSESSMENT':
      return 'bg-violet-50 text-violet-700 ring-1 ring-inset ring-violet-600/20';
    case 'INTERVIEW':
      return 'bg-amber-50 text-amber-800 ring-1 ring-inset ring-amber-600/20';
    case 'OFFER':
      return 'bg-emerald-50 text-emerald-700 ring-1 ring-inset ring-emerald-600/20';
    case 'REJECTED':
      return 'bg-rose-50 text-rose-700 ring-1 ring-inset ring-rose-600/20';
    default:
      return 'bg-gray-50 text-gray-600 ring-1 ring-inset ring-gray-500/20';
  }
}

/** "INTERVIEW" to "Interview". */
export function statusLabel(status: string): string {
  const s = (status ?? '').toLowerCase();
  return s.charAt(0).toUpperCase() + s.slice(1);
}

export function truncate(text: string, length: number): string {
  if (text.length <= length) return text;
  return text.substring(0, length) + '...';
}

export function debounce<T extends (...args: any[]) => any>(
  func: T,
  delay: number
): (...args: Parameters<T>) => void {
  let timeoutId: NodeJS.Timeout;
  return (...args: Parameters<T>) => {
    clearTimeout(timeoutId);
    timeoutId = setTimeout(() => func(...args), delay);
  };
}
/**
 * The API stores appliedDate as an instant, but date inputs give "yyyy-MM-dd".
 * Send midday UTC on that day, so the date reads the same in any timezone from UTC-11 to UTC+11.
 */
export function dateToInstant(date?: string): string | undefined {
  if (!date) return undefined;
  return /^\d{4}-\d{2}-\d{2}$/.test(date) ? `${date}T12:00:00Z` : date;
}
