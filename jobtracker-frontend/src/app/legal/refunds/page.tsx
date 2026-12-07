import type { Metadata } from 'next';
import Link from 'next/link';
import { Email, PublicPage, Section } from '@/components/legal/PublicPage';

export const metadata: Metadata = { title: 'Refund & Cancellation Policy · CareerTrackr' };

export default function RefundsPage() {
  return (
    <PublicPage
      title="Refund & Cancellation Policy"
      intro={<p>How refunds, cancellations and delivery work for purchases on CareerTrackr.</p>}
    >
      <Section title="Credit packs">
        <ul>
          <li>
            <strong>Refund within 7 days if unused:</strong> if you haven&apos;t used any credits from a pack, you can
            ask for a full refund within 7 days of buying it.
          </li>
          <li>
            Once any credits from a pack have been used, or after 7 days, that pack can&apos;t be refunded.
          </li>
          <li>When a pack is refunded, its credits are removed from your balance.</li>
        </ul>
      </Section>

      <Section title="Charged by mistake">
        <p>
          If you were charged twice, charged for a payment that failed, or paid but didn&apos;t receive your credits,
          we&apos;ll add the credits or refund you in full, whenever you report it.
        </p>
      </Section>

      <Section title="Free credits">
        <p>
          Welcome and monthly credits are free and have no cash value, so they can&apos;t be refunded or exchanged for
          money. If an AI request fails, its credits are returned to your balance automatically.
        </p>
      </Section>

      <Section title="Cancellation">
        <ul>
          <li>Credit packs are one-time purchases: there&apos;s nothing to cancel and no automatic renewal.</li>
          <li>
            Paid plans (Pro, coming soon) can be cancelled at any time. You keep Pro until the end of the period
            you&apos;ve paid for, and it won&apos;t renew. Payments for past or current periods aren&apos;t refunded,
            except as described under &ldquo;Charged by mistake&rdquo;.
          </li>
          <li>
            You can delete your account at any time in Settings. Deleting it removes any remaining credits; request a
            refund for an eligible pack first.
          </li>
        </ul>
      </Section>

      <Section title="How to request a refund">
        <p>
          Email <Email /> from the address you sign in with. Include the date of the payment and the Razorpay payment
          ID (it starts with <code>pay_</code> and is in the receipt Razorpay emailed you).
        </p>
        <p>
          We reply within 2 working days. Approved refunds go back to the original payment method within 5–7 working
          days; your bank or UPI app may take a little longer to show it.
        </p>
      </Section>

      <Section title="Delivery">
        <p>
          CareerTrackr is an online service; nothing is shipped. Credits are added to your account as soon as your payment
          is confirmed, usually within a few seconds. If they don&apos;t appear within an hour, email us.
        </p>
      </Section>

      <Section title="Related">
        <p>
          See also the <Link href="/legal/terms">Terms of Service</Link> and <Link href="/pricing">Pricing</Link>.
        </p>
      </Section>
    </PublicPage>
  );
}
