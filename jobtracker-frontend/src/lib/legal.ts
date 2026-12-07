// src/lib/legal.ts
// Who runs CareerTrackr, for the policy pages. Personal details come from the deployment's
// settings (Vercel environment variables), not from the code.

export const LEGAL = {
  /** The person or business running the service, as on the payment provider's KYC. */
  operator: process.env.NEXT_PUBLIC_LEGAL_NAME?.trim() || 'the operator of CareerTrackr',
  /** City and state, e.g. "Ahmedabad, Gujarat": used for jurisdiction and on the contact page. */
  place: process.env.NEXT_PUBLIC_LEGAL_PLACE?.trim() || '',
  email: process.env.NEXT_PUBLIC_SUPPORT_EMAIL?.trim() || 'support@careertrackr.dev',
  /** When the current versions of the policies took effect. */
  effective: 'December 8, 2026',
};

/** "the courts at Ahmedabad, Gujarat, India", or "the courts of India" when no place is set. */
export const courts = () => (LEGAL.place ? `the courts at ${LEGAL.place}, India` : 'the courts of India');
