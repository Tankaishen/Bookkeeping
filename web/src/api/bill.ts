import client from './client';
import type { ApiResponse, Bill, BillListResponse } from '../types';

export interface BillListParams {
  page?: number;
  page_size?: number;
  type?: string;
  start_date?: string;
  end_date?: string;
  keyword?: string;
  category_id?: number;
}

export interface BillCreateData {
  type: string;
  amount: number;
  currency: string;
  category_id?: number | null;
  note?: string;
  bill_date: string;
  from_account?: string;
  to_account?: string;
  exchange_rate?: number;
}

export interface BillUpdateData extends BillCreateData {
  version: number;
}

export function listBills(ledgerId: number, params?: BillListParams) {
  return client.get<ApiResponse<BillListResponse>>(`/ledgers/${ledgerId}/bills`, { params });
}

export function createBill(ledgerId: number, data: BillCreateData) {
  return client.post<ApiResponse<Bill>>(`/ledgers/${ledgerId}/bills`, data);
}

export function getBill(ledgerId: number, id: number) {
  return client.get<ApiResponse<Bill>>(`/ledgers/${ledgerId}/bills/${id}`);
}

export function updateBill(ledgerId: number, id: number, data: BillUpdateData) {
  return client.put<ApiResponse<Bill>>(`/ledgers/${ledgerId}/bills/${id}`, data);
}

export function deleteBill(ledgerId: number, id: number) {
  return client.delete<ApiResponse<null>>(`/ledgers/${ledgerId}/bills/${id}`);
}

export function restoreBill(ledgerId: number, id: number) {
  return client.post<ApiResponse<Bill>>(`/ledgers/${ledgerId}/bills/${id}/restore`);
}

export function listTrash(ledgerId: number, params?: { page?: number; page_size?: number }) {
  return client.get<ApiResponse<BillListResponse>>(`/ledgers/${ledgerId}/bills/trash`, { params });
}

export function emptyTrash(ledgerId: number) {
  return client.delete<ApiResponse<null>>(`/ledgers/${ledgerId}/bills/trash`);
}

export function uploadAttachment(ledgerId: number, billId: number, file: File) {
  const formData = new FormData();
  formData.append('file', file);
  return client.post<ApiResponse<unknown>>(`/ledgers/${ledgerId}/bills/${billId}/attachments`, formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
}

export function deleteAttachment(ledgerId: number, billId: number, attachId: number) {
  return client.delete<ApiResponse<null>>(`/ledgers/${ledgerId}/bills/${billId}/attachments/${attachId}`);
}
