import client from './client';
import type { ApiResponse, Category } from '../types';

export function getCategoryTree(ledgerId: number, type?: string) {
  return client.get<ApiResponse<Category[]>>(`/ledgers/${ledgerId}/categories`, {
    params: type ? { type } : undefined,
  });
}

export function createCategory(ledgerId: number, data: { name: string; icon?: string; parent_id?: number | null; type: string; sort_order?: number }) {
  return client.post<ApiResponse<Category>>(`/ledgers/${ledgerId}/categories`, data);
}

export function batchCreateCategories(ledgerId: number, items: { name: string; icon?: string; parent_id?: number | null; type: string; sort_order?: number }[]) {
  return client.post<ApiResponse<Category[]>>(`/ledgers/${ledgerId}/categories/batch`, items);
}

export function updateCategory(ledgerId: number, id: number, data: { name?: string; icon?: string; sort_order?: number }) {
  return client.put<ApiResponse<Category>>(`/ledgers/${ledgerId}/categories/${id}`, data);
}

export function deleteCategory(ledgerId: number, id: number) {
  return client.delete<ApiResponse<null>>(`/ledgers/${ledgerId}/categories/${id}`);
}
