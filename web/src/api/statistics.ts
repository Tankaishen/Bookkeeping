import client from './client';
import type {
  ApiResponse,
  SummaryResponse,
  CategoryStat,
  TrendPoint,
  ComparePoint,
  TopItem,
} from '../types';

export interface StatisticsParams {
  start?: string;
  end?: string;
  type?: string;
  currency?: string;
  granularity?: string;
  limit?: number;
  level?: number;
}

export function getSummary(ledgerId: number, params?: StatisticsParams) {
  return client.get<ApiResponse<SummaryResponse>>(
    `/ledgers/${ledgerId}/statistics/summary`,
    { params }
  );
}

export function getByCategory(ledgerId: number, params?: StatisticsParams) {
  return client.get<ApiResponse<CategoryStat[]>>(
    `/ledgers/${ledgerId}/statistics/by-category`,
    { params }
  );
}

export function getTrend(ledgerId: number, params?: StatisticsParams) {
  return client.get<ApiResponse<TrendPoint[]>>(
    `/ledgers/${ledgerId}/statistics/trend`,
    { params }
  );
}

export function getCompare(ledgerId: number, params?: StatisticsParams) {
  return client.get<ApiResponse<ComparePoint[]>>(
    `/ledgers/${ledgerId}/statistics/compare`,
    { params }
  );
}

export function getTop(ledgerId: number, params?: StatisticsParams) {
  return client.get<ApiResponse<TopItem[]>>(
    `/ledgers/${ledgerId}/statistics/top`,
    { params }
  );
}
