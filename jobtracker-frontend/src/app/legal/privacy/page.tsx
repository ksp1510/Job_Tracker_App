import type { Metadata } from 'next';
import { Email, PublicPage, Section } from '@/components/legal/PublicPage';
import { LEGAL } from '@/lib/legal';

export const metadata: Metadata = { title: 'Privacy Policy · CareerTrackr' };

const PROVIDERS: [string, string][] = [
  ['Auth0 (Okta)', 'sign-in, including Sign in with Google'],
  ['OpenAI', 'AI features: the text needed for the feature you use, such as your resume, a job description or your interview answer'],
  ['MongoDB Atlas', 'our database'],
  ['Amazon Web Services (S3)', 'storing files you upload, such as resumes, and encrypted backups'],
  ['RapidAPI (JSearch)', 'job search: the job titles and locations you search for'],
  ['SMTP2GO', 'sending emails such as reminders and sign-up confirmations'],
  ['Razorpay', 'payments: they handle your card, UPI or bank details, which we never see'],
  ['Vercel and Cloudflare', 'hosting the website and securely connecting it to our servers'],
];

export default function PrivacyPage() {
  return (
    <PublicPage
      title="Privacy Policy"
      intro={
        <p>
          This policy explains what personal data CareerTrackr collects, why, and the choices you have. CareerTrackr is
          run by {LEGAL.operator}, who is responsible for your data. We follow India&apos;s Digital Personal Data
          Protection Act, 2023.
        </p>
      }
    >
      <Section title="What we collect">
        <ul>
          <li><strong>Account:</strong> your name and email address, and your sign-in ID if you use Google.</li>
          <li>
            <strong>What you add:</strong> resumes and other files, your profile (skills, experience, job preferences),
            job applications, notes, reminders, saved jobs and your searches.
          </li>
          <li>
            <strong>AI use:</strong> what you ask the AI features to do, the results, and how many credits and AI
            resources each request used.
          </li>
          <li>
            <strong>Payments:</strong> the pack you bought, the amount, and Razorpay&apos;s order and payment IDs. We
            don&apos;t receive or store card numbers, UPI IDs or bank details.
          </li>
          <li>
            <strong>Technical:</strong> server logs (such as IP address, browser and error details) used to keep the
            service secure and working.
          </li>
          <li><strong>Feedback</strong> you send us.</li>
        </ul>
      </Section>

      <Section title="Why we use it">
        <ul>
          <li>to provide CareerTrackr: tracking, reminders, job matches and the AI features you ask for;</li>
          <li>to run your credit balance and process payments and refunds;</li>
          <li>to send emails you&apos;ve asked for, such as reminders, and important notices about your account;</li>
          <li>to keep the service secure, prevent abuse and fix problems;</li>
          <li>to meet legal obligations, such as keeping payment records.</li>
        </ul>
        <p>
          We use your data only with your consent, which you give by signing up and using these features, or where the
          law allows. <strong>We don&apos;t sell your data, show ads, or use advertising or analytics trackers.</strong>
        </p>
      </Section>

      <Section title="Who processes it for us">
        <p>We use these service providers, who may process data outside India, only to run CareerTrackr:</p>
        <ul>
          {PROVIDERS.map(([name, what]) => (
            <li key={name}>
              <strong>{name}:</strong> {what}.
            </li>
          ))}
        </ul>
        <p>
          OpenAI receives only what&apos;s needed for the AI feature you use. Under its API terms, it doesn&apos;t use
          that data to train its models. Employers never receive your data from us; you decide what to send them.
        </p>
      </Section>

      <Section title="Cookies">
        <p>
          We use only the cookies and browser storage needed to keep you signed in and remember your settings. There are
          no advertising or tracking cookies.
        </p>
      </Section>

      <Section title="How long we keep it">
        <p>
          We keep your data while your account exists. When you delete your account in Settings, we delete your profile,
          uploaded files, applications, AI results, credits and sign-in. Feedback you sent is kept without your name or
          email. Encrypted backups are overwritten within about 30 days. We keep payment
          records for as long as tax and accounting law requires (usually up to 8 years).
        </p>
      </Section>

      <Section title="Your rights">
        <p>You can:</p>
        <ul>
          <li>see and correct your data in the app, or ask us for a summary of it;</li>
          <li>delete your account and data from Settings, or ask us to;</li>
          <li>withdraw consent, for example by turning off emails in Settings or deleting your account;</li>
          <li>nominate someone to exercise these rights if you die or can&apos;t act yourself;</li>
          <li>complain to us, and if you&apos;re not satisfied, to the Data Protection Board of India.</li>
        </ul>
        <p>
          Email <Email /> for any of these. We reply within 7 days and resolve requests within 30 days.
        </p>
      </Section>

      <Section title="Security">
        <p>
          Connections are encrypted (HTTPS). If you sign in with Google, we never see your Google password; if you use
          an email and password, we store the password only as a one-way hash, never in readable form. Backups are
          encrypted. No system is perfectly secure; if a breach affects your data, we&apos;ll tell you and
          the authorities as the law requires.
        </p>
      </Section>

      <Section title="Children">
        <p>CareerTrackr is for people aged 18 and over. We don&apos;t knowingly collect data from children.</p>
      </Section>

      <Section title="Grievance officer and contact">
        <p>
          {LEGAL.operator}
          {LEGAL.place && <>, {LEGAL.place}, India</>}
          <br />
          Email: <Email />
        </p>
      </Section>

      <Section title="Changes">
        <p>
          We&apos;ll update the date at the top when this policy changes, and tell you by email or in the app about
          significant changes.
        </p>
      </Section>
    </PublicPage>
  );
}
