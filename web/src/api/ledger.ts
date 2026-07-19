import client from './client';
import type { ApiResponse, Ledger, LedgerMember } from '../types';

export function listLedgers() {
  return client.get<ApiResponse<Ledger[]>>('/ledgers');
}

export function createLedger(data: { name: string; type: string }) {
  return client.post<ApiResponse<Ledger>>('/ledgers', data);
}

export function getLedger(id: number) {
  return client.get<ApiResponse<Ledger>>(`/ledgers/${id}`);
}

export function updateLedger(id: number, data: { name?: string; type?: string }) {
  return client.put<ApiResponse<Ledger>>(`/ledgers/${id}`, data);
}

export function deleteLedger(id: number) {
  return client.delete<ApiResponse<null>>(`/ledgers/${id}`);
}

export function listMembers(ledgerId: number) {
  return client.get<ApiResponse<LedgerMember[]>>(`/ledgers/${ledgerId}/members`);
}

export function addMember(ledgerId: number, data: { user_id: number; role?: string }) {
  return client.post<ApiResponse<LedgerMember>>(`/ledgers/${ledgerId}/members`, data);
}

export function removeMember(ledgerId: number, userId: number) {
  return client.delete<ApiResponse<null>>(`/ledgers/${ledgerId}/members/${userId}`);
}
