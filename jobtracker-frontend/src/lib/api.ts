/* eslint-disable @typescript-eslint/no-explicit-any */
// src/lib/api.ts
import axios, { AxiosInstance } from 'axios';
import Cookies from 'js-cookie';
import {
  AuthResponse,
  EmailPurpose,
  FollowUpEmail,
  LoginRequest,
  RegisterRequest,
  Application,
  JobListing,
  SavedJob,
  Notification,
  JobSearchParams,
  PaginatedResponse,
  User,
  Feedback,
  CandidateProfile,
  CandidateProfileUpdate,
  JobMatch,
  MatchExplanation,
  ResumeParseResult,
  AssistKind,
  ApplicationAssistView,
  InterviewAnswer,
  InterviewPrepState,
  CreditSummary,
  CreditPack,
  CheckoutOrder,
  RazorpaySuccess,
  PaymentResult,
  PublicPricing,
} from './types';

class ApiClient {
  private client: AxiosInstance;

  constructor() {
    this.client = axios.create({
      baseURL: process.env.NEXT_PUBLIC_API_URL,
      timeout: 10000,
    });

    console.log('API URL:', process.env.NEXT_PUBLIC_API_URL);

    // Request interceptor
    this.client.interceptors.request.use(
      (config) => {
        const token = Cookies.get('token');
        if (token) {
          config.headers.Authorization = `Bearer ${token}`;
        }
        return config;
      },
      (error) => Promise.reject(error)
    );

    // Response interceptor
    this.client.interceptors.response.use(
      (response) => response,
      (error) => {
        if (error.response?.status === 401) {
          Cookies.remove('token');
          window.location.href = '/auth/login';
        }
        return Promise.reject(error);
      }
    );
  }

  

  // Auth endpoints
  async register(data: RegisterRequest): Promise<AuthResponse> {
    const response = await this.client.post('/auth/register', data);
    return response.data;
  }

  async login(data: LoginRequest): Promise<AuthResponse> {
    const response = await this.client.post('/auth/login', data);
    return response.data;
  }

  async getCurrentUser(): Promise<User> {
    const response = await this.client.get('/users/me');
    return response.data;
  }

  // User settings endpoints
  async getNotificationPreferences() {
    const res = await this.client.get('/notifications/preferences');
    return res.data;
  }
  
  async updateNotificationPreferences(data: { emailEnabled: boolean }) {
    const res = await this.client.put('/notifications/preferences', data);
    return res.data;
  }
  

  async changePassword(currentPassword: string, newPassword: string): Promise<void> {
    await this.client.post('/users/change-password', {
      currentPassword,
      newPassword,
    });
  }

  async changeEmail(newEmail: string, password: string): Promise<void> {
    await this.client.post('/users/change-email', {
      newEmail,
      password,
    });
  }

  async deleteAccount(): Promise<void> {
    await this.client.delete('/users/delete-account');
  }

  // Application endpoints
  async getApplications(): Promise<Application[]> {
    const response = await this.client.get('/applications');
    return response.data;
  }

  async getApplicationsByStatus(status: string): Promise<Application[]> {
    const response = await this.client.get(`/applications/by-status?status=${status}`);
    return response.data;
  }

  async getApplication(id: string): Promise<Application> {
    const response = await this.client.get(`/applications/${id}`);
    return response.data;
  }

  async createApplication(data: Omit<Application, 'id' | 'userId'>): Promise<Application> {
    const response = await this.client.post('/applications', data);
    return response.data;
  }

  async updateApplication(id: string, data: Partial<Application>): Promise<Application> {
    const response = await this.client.put(`/applications/${id}`, data);
    return response.data;
  }

  async deleteApplication(id: string): Promise<void> {
    await this.client.delete(`/applications/${id}`);
  }

  // ============================================
  // JOB SEARCH ENDPOINTS - FIXED
  // ============================================

  /**
   * Check cache status
   */
  async checkCacheStatus(): Promise<boolean> {
    try {
      const response = await this.client.get('/jobs/cache/status');
      return response.data.hasCachedResults;
    } catch (error) {
      console.error('Failed to check cache status:', error);
      return false;
    }
  }

  /**
   * Get cached results - FIXED: Handle 204 No Content response
   */
  async getCachedResults(page = 0, size = 10, query?: string, location?: string, jobType?: string, minSalary?: number, maxSalary?: number, skills?: string[]): Promise<PaginatedResponse<JobListing> | null> {
    try {
      const response = await this.client.get('/jobs/cache', { params: { page, size, query, location, jobType, minSalary, maxSalary, skills } });
      return this.normalizePaginationResponse(response.data);
    } catch (error) {
      if (axios.isAxiosError(error) && error.response?.status === 204) {
        return null;
      }
      throw error;
    }
  }

  /**
   * Search jobs - FIXED: Normalize pagination response
   */
  async searchJobs(params: JobSearchParams){
    console.log("🔹 Fetching jobs:", params);
    const response = await this.client.get('/jobs/search', { params });
    return response.data;
  }

  /**
   * FIXED: Helper to normalize Spring Page response to our interface
   */
  private normalizePaginationResponse(data: any): PaginatedResponse<JobListing> {
    return {
      content: data.content || [],
      totalElements: data.totalElements || 0,
      totalPages: data.totalPages || 0,
      page: data.page !== undefined ? data.page : (data.number || 0),
      size: data.size || 10,
    };
  }

  /**
   * Clear cache
   */
  async clearCache(): Promise<void> {
    await this.client.delete('/jobs/cache');
  }

  /**
   * Get job by ID
   */
  async getJob(id: string): Promise<JobListing> {
    const response = await this.client.get(`/jobs/${id}`);
    return response.data;
  }

  /**
   * Save job - FIXED: Removed userId from request body
   */
  async saveJob(id: string, notes?: string): Promise<SavedJob> {
    const response = await this.client.post(`/jobs/${id}/save`, { notes });
    return response.data;
  }

  /**
   * Get saved jobs
   */
  async getSavedJobs(): Promise<SavedJob[]> {
    const response = await this.client.get('/jobs/saved');
    return response.data;
  }

  /**
   * Unsave job
   */
  async unsaveJob(id: string): Promise<void> {
    await this.client.delete(`/jobs/saved/${id}`);
  }

  /**
   * Get search history
   */
  async getSearchHistory(): Promise<any[]> {
    const response = await this.client.get('/jobs/search-history');
    return response.data;
  }

  // Notification endpoints
  async getNotifications(): Promise<Notification[]> {
    const response = await this.client.get('/notifications');
    return response.data;
  }

  async getUnreadNotifications(): Promise<Notification[]> {
    const response = await this.client.get('/notifications/unread');
    return response.data;
  }

  async markNotificationAsRead(id: string): Promise<Notification> {
    const response = await this.client.patch(`/notifications/${id}/read`);
    return response.data;
  }

  async deleteNotification(id: string): Promise<void> {
    await this.client.delete(`/notifications/${id}`);
  }

  /**
   * Create interview reminder - FIXED
   */
  async createInterviewReminder(data: {
    applicationId: string;
    interviewDate: string;
    customMessage?: string;
  }): Promise<Notification> {
    const response = await this.client.post('/notifications/interview-reminder', data);
    return response.data;
  }

  /**
   * Create deadline reminder - FIXED
   */
  async createDeadlineReminder(data: {
    applicationId: string;
    assessmentDeadline: string;
    customMessage?: string;
  }): Promise<Notification> {
    const response = await this.client.post('/notifications/deadline-reminder', data);
    return response.data;
  }

  /**
   * Create custom notification - FIXED
   */
  async createCustomNotification(data: {
    applicationId?: string;
    message: string;
    eventDate: string;
    type?: string;
    channel?: string;
  }): Promise<Notification> {
    const response = await this.client.post('/notifications/custom', data);
    return response.data;
  }

  // File upload endpoints
  async uploadResume(applicationId: string, file: File): Promise<string> {
    const formData = new FormData();
    formData.append('file', file);
    formData.append('applicationId', applicationId);

    const response = await this.client.post('/files/upload/resume', formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    });
    return response.data;
  }

  async uploadCoverLetter(applicationId: string, file: File): Promise<string> {
    const formData = new FormData();
    formData.append('file', file);
    formData.append('applicationId', applicationId);

    const response = await this.client.post('/files/upload/coverletter', formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    });
    return response.data;
  }

  async deleteFile(id: string): Promise<string> {
    const response = await this.client.delete(`/files/delete/${id}`);
    return response.data;
  }

  async getPresignedUrl(id: string): Promise<string> {
    const response = await this.client.get(`/files/presigned/${id}`);
    return response.data;
  }

  // ===== AI: profile and matches =====
  // AI calls take longer than the default 10 s timeout.

  /** The latest profile, or null if the user hasn't built one yet. */
  async getProfile(): Promise<CandidateProfile | null> {
    try {
      const response = await this.client.get('/candidates/profile/latest');
      return response.data;
    } catch (error: any) {
      if (error.response?.status === 404) return null;
      throw error;
    }
  }

  /** Upload → AI reads the resume → profile. Reports each step through onStep. */
  async buildProfileFromResume(file: File, onStep?: (step: 'upload' | 'parse' | 'profile') => void): Promise<CandidateProfile> {
    onStep?.('upload');
    const formData = new FormData();
    formData.append('file', file);
    formData.append('type', 'Resume');
    const uploaded = await this.client.post('/files/library/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
      timeout: 60000,
    });
    const fileId: string = uploaded.data.id;

    onStep?.('parse');
    const parsed = await this.client.post<ResumeParseResult>(`/resumes/parse/v2/${fileId}`, null, { timeout: 180000 });
    if (parsed.data.status !== 'SUCCESS') {
      throw new Error(parsed.data.error || "We couldn't read that resume. Try a text-based PDF.");
    }

    onStep?.('profile');
    const profile = await this.client.post(`/candidates/profile/from-resume/v2/${fileId}`, null, { timeout: 60000 });
    return profile.data;
  }

  async updateProfile(data: CandidateProfileUpdate): Promise<CandidateProfile> {
    const response = await this.client.put('/candidates/profile/latest', data);
    return response.data;
  }

  /** The first call after new jobs arrive can take a while: their meaning is computed once, then cached. */
  async getMatches(limit = 20): Promise<JobMatch[]> {
    const response = await this.client.get('/matches/jobs', { params: { limit }, timeout: 180000 });
    return response.data;
  }

  // ===== AI credits =====
  async getCredits(): Promise<CreditSummary> {
    const response = await this.client.get('/credits');
    return response.data;
  }

  // ===== Payments =====
  /** Public: no sign-in needed. */
  async getPricing(): Promise<PublicPricing> {
    const response = await this.client.get('/billing/pricing');
    return response.data;
  }

  async getCreditPacks(): Promise<CreditPack[]> {
    const response = await this.client.get('/billing/packs');
    return response.data;
  }

  async createRazorpayOrder(packId: string): Promise<CheckoutOrder> {
    const response = await this.client.post('/billing/razorpay/orders', { packId });
    return response.data;
  }

  async verifyRazorpayPayment(payment: RazorpaySuccess): Promise<PaymentResult> {
    const response = await this.client.post('/billing/razorpay/verify', payment);
    return response.data;
  }

  async explainMatch(jobId: string): Promise<MatchExplanation> {
    const response = await this.client.post(`/matches/jobs/${jobId}/explanation`, null, { timeout: 120000 });
    return response.data;
  }

  // ===== AI: application assistant =====

  async getApplicationAssist(applicationId: string): Promise<Partial<Record<AssistKind, ApplicationAssistView>>> {
    const response = await this.client.get(`/applications/${applicationId}/assistant`);
    return response.data;
  }

  async generateApplicationAssist(
    applicationId: string,
    kind: AssistKind,
    options: { instructions?: string; regenerate?: boolean } = {},
  ): Promise<ApplicationAssistView> {
    const path = kind.toLowerCase().replace('_', '-');
    const response = await this.client.post(`/applications/${applicationId}/assistant/${path}`, options, { timeout: 120000 });
    return response.data;
  }

  // ===== AI: interview prep =====

  async getInterviewPrep(applicationId: string): Promise<InterviewPrepState> {
    const response = await this.client.get(`/applications/${applicationId}/interview`);
    return response.data;
  }

  async prepareInterview(
    applicationId: string,
    options: { focus?: string; regenerate?: boolean } = {},
  ): Promise<InterviewPrepState> {
    const response = await this.client.post(`/applications/${applicationId}/interview/questions`, options, { timeout: 120000 });
    return response.data;
  }

  async practiceInterviewAnswer(applicationId: string, questionId: string, answer: string): Promise<InterviewAnswer> {
    const response = await this.client.post(`/applications/${applicationId}/interview/answers`, { questionId, answer }, { timeout: 120000 });
    return response.data;
  }

  // ===== AI: follow-up emails (drafts only; the user sends them) =====

  async getFollowUpEmails(applicationId: string): Promise<FollowUpEmail[]> {
    const response = await this.client.get(`/applications/${applicationId}/emails`);
    return response.data;
  }

  async draftFollowUpEmail(
    applicationId: string,
    data: { purpose: EmailPurpose; recipientName?: string; notes?: string },
  ): Promise<FollowUpEmail> {
    const response = await this.client.post(`/applications/${applicationId}/emails`, data, { timeout: 120000 });
    return response.data;
  }

  // Feedback endpoints
  async submitFeedback(feedback: Omit<Feedback, 'id' | 'userId' | 'status' | 'createdAt' | 'updatedAt'>): Promise<Feedback> {
    const response = await this.client.post('/feedback', feedback);
    return response.data;
  }

  async getMyFeedback(): Promise<Feedback[]> {
    const response = await this.client.get('/feedback/my-feedback');
    return response.data;
  }

  async getAllFeedback(): Promise<Feedback[]> {
    const response = await this.client.get('/feedback/all');
    return response.data;
  }

  async getFeedbackById(id: string): Promise<Feedback> {
    const response = await this.client.get(`/feedback/${id}`);
    return response.data;
  }

  async updateFeedback(id: string, data: { status?: string; response?: string }): Promise<Feedback> {
    const response = await this.client.put(`/feedback/${id}`, data);
    return response.data;
  }

  async deleteFeedback(id: string): Promise<void> {
    await this.client.delete(`/feedback/${id}`);
  }
}

export const apiClient = new ApiClient();