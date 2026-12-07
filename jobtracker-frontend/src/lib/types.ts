// src/lib/types.ts

export interface User {
    userId: string;
    firstName: string;
    lastName: string;
    email: string;
    role: string;
    notificationEnabled: boolean;
    emailNotificationsEnabled: boolean;
    inAppNotificationsEnabled: boolean;
}

// FIXED: Added missing fields
export interface Application {
    id: string;
    userId: string;
    externalJobId: string;
    companyName: string;
    jobTitle: string;
    jobLocation?: string;
    jobDescription?: string;
    jobLink?: string;
    recruiterContact?: string;
    status: ApplicationStatus;
    salary?: number;
    salaryText?: string;
    notes?: string;
    resumeId?: string;
    coverLetterId?: string;
    appliedDate?: string;
    lastStatusChangeDate?: string;  // ADDED
    createdAt?: string;              // ADDED
    updatedAt?: string;              // ADDED
    referral?: string;
    interviewDate?: string;
    assessmentDeadline?: string;
}

export enum ApplicationStatus {
    APPLIED = 'APPLIED',
    INTERVIEW = 'INTERVIEW',
    ASSESSMENT = 'ASSESSMENT',
    OFFER = 'OFFER',
    REJECTED = 'REJECTED',
    WITHDRAWN = 'WITHDRAWN',
}

export interface JobListing {
    id: string;
    userId: string | undefined;
    externalId: string;
    title: string;
    company: string;
    location: string;
    description: string;
    jobType?: string;
    experienceLevel?: string;
    salary?: number;
    salaryRange?: string;
    skills?: string[];
    applyUrl?: string;
    source: string;              // where we got it: JSEARCH, HIMALAYAS, WEWORKREMOTELY
    via?: string;                // the board it was posted on: "LinkedIn", "Himalayas"…
    sourceUrl?: string;          // the listing on that board
    remote?: boolean;
    remoteCountries?: string[];  // remote jobs: where candidates may be; empty means anywhere
    expiresAt?: string;
    postedDate: string;
    active: boolean;
    saved?: boolean;
}

export interface SavedJob {
    id: string;
    userId: string;
    jobListingId: string;
    applyUrl?: string;
    savedAt: string;
    notes?: string;
    applied?: boolean;           // ADDED
    applicationId?: string;      // ADDED
}

export interface Notification {
    id: string;
    userId: string;
    applicationId?: string;
    message: string;
    eventDate: string;
    notifyAt: string;
    type: NotificationType;
    channel: NotificationChannel;
    read: boolean;
    sent: boolean;
    createdAt: string;
}

// FIXED: Match backend enum exactly
export enum NotificationType {
    FOLLOW_UP = 'FOLLOW_UP',
    INTERVIEW = 'INTERVIEW',
    DEADLINE = 'DEADLINE',
    CUSTOM = 'CUSTOM',              // ADDED
    STATUS_CHANGE = 'STATUS_CHANGE' // ADDED
}

export enum NotificationChannel {
    EMAIL = 'EMAIL',
    IN_APP = 'IN_APP'
}

export interface AuthResponse {
    email: string;
    token: string;
    firstName: string;
    lastName: string;
    role: string;
}

export interface RegisterRequest {
    firstName: string;
    lastName: string;
    email: string;
    password: string;
}

export interface LoginRequest {
    email: string;
    password: string;
}

export interface ApiResponse<T> {
    data: T;
    status: string;
    message?: string;
}

// FIXED: Added 'page' as alias for 'number' to handle Spring Page response
export interface PaginatedResponse<T> {
    content: T[];
    totalElements: number;
    totalPages: number;
    page: number;      // Current page
    number?: number;   // Spring Page uses 'number' 
    size: number;
}

export interface JobSearchParams {
    query?: string;
    location?: string;
    jobType?: string;
    minSalary?: number;
    maxSalary?: number;
    skills?: string[];
    page?: number;
    size?: number;
}

export interface FileUpload {
    id: string;
    applicationId: string;
    userId: string;
    fileName: string;
    type: string;
    filePath: string;
    uploadedAt: string;
    notes?: string;
}

export interface Feedback {
    id?: string;
    userId?: string;
    name: string;
    email: string;
    type: FeedbackType;
    rating: number;
    message: string;
    status?: string;
    response?: string;
    createdAt?: string;
    updatedAt?: string;
}

export enum FeedbackType {
    BUG = 'BUG',
    FEATURE_REQUEST = 'FEATURE_REQUEST',
    GENERAL = 'GENERAL',
    IMPROVEMENT = 'IMPROVEMENT'
}
// ===== AI: profile and matches =====

export interface CandidateProfile {
    id: string;
    resumeFileId?: string;
    generatedAt?: string;
    editedAt?: string;
    fullName?: string;
    email?: string;
    city?: string;
    region?: string;
    country?: string;
    summary?: string;
    titles?: string[];
    skills?: string[];
    technologies?: string[];
    totalExperienceMonths?: number;
}

export interface CandidateProfileUpdate {
    titles?: string[];
    skills?: string[];
    technologies?: string[];
    summary?: string;
    totalExperienceMonths?: number;
    city?: string;
    region?: string;
    country?: string;
}

export interface JobMatch {
    jobId: string;
    title: string;
    company: string;
    location: string;
    remote: boolean;
    score: number;                 // 0..1, combined
    keywordScore: number;          // 0..1, shared skills and title (word overlap when the job names no known skills)
    semanticScore: number | null;  // 0..1, null when meaning-based matching was unavailable
    matchedSkills: string[];
    missingSkills: string[];
    matchedKeywords: string[];
    applyUrl?: string;
    salaryRange?: string;
    postedDate?: string;
}

export interface MatchExplanation {
    jobId: string;
    fitSummary: string;
    strengths: string[];
    gaps: string[];
    suggestions: string[];
    createdAt: string;
}

export interface ResumeParseResult {
    fileId: string;
    status: 'SUCCESS' | 'FAILED' | string;
    error?: string | null;
}

// ===== AI: application assistant =====

export type AssistKind = 'FIT' | 'BULLETS' | 'COVER_LETTER';

export interface AssistBullet {
    role?: string;
    text: string;
    basedOn?: string;
}

export interface ApplicationAssist {
    id: string;
    kind: AssistKind;
    instructions?: string;
    fitRating?: 'STRONG' | 'GOOD' | 'PARTIAL' | 'WEAK';
    fitSummary?: string;
    strengths?: string[];
    gaps?: string[];
    suggestions?: string[];
    bullets?: AssistBullet[];
    coverLetter?: string;
    createdAt: string;
}

export interface ApplicationAssistView {
    result: ApplicationAssist;
    stale: boolean;   // the profile or the job details changed since it was made
}

// ===== AI: interview prep =====

export type InterviewCategory = 'TECHNICAL' | 'BEHAVIOURAL' | 'EXPERIENCE' | 'GAP' | 'MOTIVATION';

export interface InterviewQuestion {
    id: string;
    category: InterviewCategory;
    question: string;
    why?: string;
    tips: string[];
    drawOn: string[];
}

export interface InterviewPrep {
    id: string;
    focus?: string;
    questions: InterviewQuestion[];
    questionsToAsk: string[];
    createdAt: string;
}

export interface InterviewAnswer {
    id: string;
    questionId: string;
    question: string;
    answer: string;
    score: number;          // 1-5
    summary: string;
    strengths: string[];
    improvements: string[];
    improvedAnswer?: string;
    createdAt: string;
}

export interface InterviewPrepState {
    prep: InterviewPrep | null;
    stale: boolean;              // the profile or the job details changed since it was made
    answers: InterviewAnswer[];  // newest first
}

// ===== AI: follow-up emails =====

export type EmailPurpose = 'FOLLOW_UP' | 'THANK_YOU' | 'CHECK_IN' | 'KEEP_IN_TOUCH';

export interface FollowUpEmail {
    id: string;
    applicationId: string;
    purpose: EmailPurpose;
    recipientName?: string;
    notes?: string;
    subject: string;
    body: string;
    createdAt: string;
}

// ===== AI credits =====
export type AiActionName =
  | 'RESUME_PROFILE' | 'COVER_LETTER' | 'INTERVIEW_QUESTIONS' | 'FIT_ANALYSIS'
  | 'RESUME_BULLETS' | 'ANSWER_FEEDBACK' | 'FOLLOW_UP_EMAIL' | 'MATCH_EXPLANATION';

export interface CreditCost {
  action: AiActionName;
  key: string;
  label: string;
  credits: number;
}

export interface CreditTransaction {
  id: string;
  type: 'TRIAL' | 'MONTHLY' | 'CHARGE' | 'REFUND' | 'PURCHASE';
  action?: AiActionName;
  credits: number;
  createdAt: string;
}

export interface CreditSummary {
  enabled: boolean;
  /** An account that never pays for AI (e.g. the owner's). */
  unlimited: boolean;
  plan: 'FREE' | 'PRO';
  total: number;
  monthlyCredits: number;
  monthlyAllowance: number;
  bonusCredits: number;
  periodEnd: string;
  costs: CreditCost[];
  recent: CreditTransaction[];
}

// ===== Payments (Razorpay) =====
export interface CreditPack {
  id: string;
  credits: number;
  /** In the currency's smallest unit (paise). */
  price: number;
  currency: string;
}

export interface CheckoutOrder {
  keyId: string;
  orderId: string;
  amount: number;
  currency: string;
  packId: string;
  credits: number;
}

export interface RazorpaySuccess {
  razorpay_order_id: string;
  razorpay_payment_id: string;
  razorpay_signature: string;
}

export interface PaymentResult {
  status: 'PAID';
  creditsAdded: number;
  total: number;
}

export interface PublicPricing {
  credits: { enabled: boolean; welcomeCredits: number; freeMonthly: number; costs: CreditCost[] };
  packs: CreditPack[];
}
