// API response wrapper
export interface ApiResponse<T> {
  code: number;
  message: string;
  data: T;
}

// Auth types
export interface User {
  id: number;
  username: string;
  email: string;
  avatar_url: string;
  status: number;
  created_at: string;
  updated_at: string;
}

export interface TokenResponse {
  access_token: string;
  refresh_token: string;
  token_type: string;
}

export interface AuthResponse {
  user: User;
  tokens: TokenResponse;
}

// Ledger types
export interface Ledger {
  id: number;
  name: string;
  owner_id: number;
  type: string; // personal, shared
  created_at: string;
  updated_at: string;
}

export interface LedgerMember {
  id: number;
  ledger_id: number;
  user_id: number;
  role: string; // admin, member
  joined_at: string;
}

// Category types
export interface Category {
  id: number;
  ledger_id: number;
  name: string;
  icon: string;
  parent_id: number | null;
  level: number;
  type: string; // income, expense
  sort_order: number;
  is_default: number;
  created_at: string;
  children?: Category[];
}

// Bill types
export interface BillAttachment {
  id: number;
  bill_id: number;
  file_url: string;
  file_name: string;
  file_size: number;
  mime_type: string;
  created_at: string;
}

export interface Transfer {
  id: number;
  bill_id: number;
  from_account: string;
  to_account: string;
  exchange_rate: number;
}

export interface Bill {
  id: number;
  ledger_id: number;
  user_id: number;
  type: string; // income, expense, transfer
  amount: number;
  currency: string;
  category_id: number | null;
  note: string;
  bill_date: string;
  source: string; // manual, ai, import
  version: number;
  deleted_at: string | null;
  created_at: string;
  updated_at: string;
  category?: Category;
  attachments?: BillAttachment[];
  transfer?: Transfer;
}

export interface BillListResponse {
  items: Bill[];
  total: number;
  page: number;
  page_size: number;
}

// Statistics types
export interface SummaryResponse {
  total_income: number;
  total_expense: number;
  balance: number;
}

export interface CategoryStat {
  category_id: number | null;
  category_name: string;
  total: number;
  percentage: number;
}

export interface TrendPoint {
  period: string;
  income: number;
  expense: number;
}

export interface ComparePoint {
  month: string;
  income: number;
  expense: number;
}

export interface TopItem {
  category_id: number | null;
  category_name: string;
  total: number;
}
