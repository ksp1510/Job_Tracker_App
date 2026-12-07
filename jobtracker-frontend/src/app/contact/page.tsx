import type { Metadata } from 'next';
import Link from 'next/link';
import { Email, PublicPage, Section } from '@/components/legal/PublicPage';
import { LEGAL } from '@/lib/legal';

export const metadata: Metadata = { title: 'Contact · CareerTrackr' };

export default function ContactPage() {
  return (
    <PublicPage
      title="Contact us"
      updated={false}
      intro={<p>Questions about your account, payments, refunds or your data? We&apos;re happy to help.</p>}
    >
      <Section title="Email">
        <p>
          <Email />
          <br />
          We reply within 2 working days. For payment questions, include your Razorpay payment ID (it starts with{' '}
          <code>pay_</code>).
        </p>
      </Section>

      <Section title="Who runs CareerTrackr">
        <p>
          {LEGAL.operator}
          {LEGAL.place && (
            <>
              <br />
              {LEGAL.place}, India
            </>
          )}
        </p>
      </Section>

      <Section title="Feedback and bug reports">
        <p>
          Use the <Link href="/feedback">feedback form</Link>, no account needed.
        </p>
      </Section>
    </PublicPage>
  );
}
