import type { Metadata } from 'next';
import Link from 'next/link';
import { Email, PublicPage, Section } from '@/components/legal/PublicPage';
import { LEGAL, courts } from '@/lib/legal';

export const metadata: Metadata = { title: 'Terms of Service · CareerTrackr' };

export default function TermsPage() {
  return (
    <PublicPage
      title="Terms of Service"
      intro={
        <p>
          These terms apply when you use CareerTrackr (the website and app at careertrackr.dev), which is run by{' '}
          {LEGAL.operator} (&ldquo;we&rdquo;, &ldquo;us&rdquo;). By creating an account or using the service, you agree
          to them. If you don&apos;t agree, please don&apos;t use CareerTrackr.
        </p>
      }
    >
      <Section title="1. The service">
        <p>
          CareerTrackr helps you search for jobs, track your applications and reminders, and use AI features such as
          building a profile from your resume, match explanations, cover letters, interview practice and follow-up
          emails. Job listings come from third-party sources; we don&apos;t employ, recruit for or represent the
          employers listed, and we can&apos;t promise that a listing is accurate, still open or genuine.
        </p>
      </Section>

      <Section title="2. Your account">
        <ul>
          <li>You must be at least 18 years old to use CareerTrackr.</li>
          <li>Give accurate information and keep your sign-in secure. You&apos;re responsible for what happens in your account.</li>
          <li>One person per account. Accounts can&apos;t be sold or transferred.</li>
          <li>You can delete your account at any time from Settings.</li>
        </ul>
      </Section>

      <Section title="3. Your content">
        <p>
          You keep ownership of what you upload or write, such as your resume, notes and answers. You allow us to store
          and process it only to provide the service to you, including sending it to the AI provider when you use an AI
          feature. See the <Link href="/legal/privacy">Privacy Policy</Link> for details.
        </p>
      </Section>

      <Section title="4. AI features">
        <p>
          AI output can be wrong, incomplete or unsuitable. Review everything before you use it: you&apos;re responsible
          for what you send to employers. AI output isn&apos;t career, legal or financial advice, and we don&apos;t
          guarantee interviews, offers or any other result.
        </p>
      </Section>

      <Section title="5. Credits, plans and payments">
        <ul>
          <li>
            AI features use credits. The current costs and plans are on the <Link href="/pricing">Pricing</Link> page.
            Tracking, job search and matches don&apos;t use credits.
          </li>
          <li>
            Welcome and monthly credits are free. Monthly credits refill each month and unused ones don&apos;t carry over.
          </li>
          <li>
            Credit packs are a one-time purchase. Prices are in Indian rupees (INR). Bought credits don&apos;t expire
            while your account exists.
          </li>
          <li>
            Credits have no cash value, can&apos;t be transferred to another account and can&apos;t be exchanged for
            money, except as described in the <Link href="/legal/refunds">Refund &amp; Cancellation Policy</Link>.
          </li>
          <li>
            Payments are processed by Razorpay. We never see or store your card, UPI or bank details.
          </li>
          <li>
            We may change prices or credit costs. Changes apply from the time they&apos;re shown on the Pricing page and
            don&apos;t affect credits you already have.
          </li>
          <li>Daily limits per AI feature may apply to keep the service reliable for everyone.</li>
        </ul>
      </Section>

      <Section title="6. Acceptable use">
        <p>Don&apos;t:</p>
        <ul>
          <li>break the law, or upload content you don&apos;t have the right to use;</li>
          <li>use the service to spam, harass or mislead employers or anyone else;</li>
          <li>try to get around credits, limits or security, or access other people&apos;s data;</li>
          <li>scrape, overload or reverse-engineer the service, or resell it.</li>
        </ul>
        <p>We may suspend or close accounts that break these terms.</p>
      </Section>

      <Section title="7. Availability and changes">
        <p>
          We work to keep CareerTrackr running, but it&apos;s provided &ldquo;as is&rdquo; and may sometimes be
          unavailable. We may change or stop features. If we stop offering the service, we&apos;ll give reasonable
          notice by email and refund unused bought credits.
        </p>
      </Section>

      <Section title="8. Limitation of liability">
        <p>
          To the extent the law allows, we aren&apos;t liable for indirect or consequential losses, such as a missed job
          opportunity or lost data, and our total liability to you is limited to the amount you paid us in the 12 months
          before the claim. Nothing in these terms limits rights you have under Indian consumer protection law that
          can&apos;t be limited.
        </p>
      </Section>

      <Section title="9. Changes to these terms">
        <p>
          We may update these terms. We&apos;ll change the date at the top and, for significant changes, tell you by
          email or in the app. Continuing to use CareerTrackr after a change means you accept the new terms.
        </p>
      </Section>

      <Section title="10. Law and disputes">
        <p>
          These terms are governed by the laws of India. Disputes are subject to the exclusive jurisdiction of{' '}
          {courts()}. Please contact us first; most problems can be sorted out quickly.
        </p>
      </Section>

      <Section title="11. Contact">
        <p>
          Questions about these terms: <Email />. More ways to reach us are on the <Link href="/contact">Contact</Link>{' '}
          page.
        </p>
      </Section>
    </PublicPage>
  );
}
