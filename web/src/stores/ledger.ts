import { create } from 'zustand';
import client from '../api/client';
import type { ApiResponse, Ledger } from '../types';

interface LedgerState {
  ledgers: Ledger[];
  currentLedger: Ledger | null;
  fetchLedgers: () => Promise<void>;
  setCurrentLedger: (ledger: Ledger) => void;
}

export const useLedgerStore = create<LedgerState>((set) => ({
  ledgers: [],
  currentLedger: null,

  fetchLedgers: async () => {
    const { data } = await client.get<ApiResponse<Ledger[]>>('/ledgers');
    const ledgers = data.data;
    set((state) => ({
      ledgers,
      currentLedger: state.currentLedger || (ledgers.length > 0 ? ledgers[0] : null),
    }));
  },

  setCurrentLedger: (ledger: Ledger) => {
    set({ currentLedger: ledger });
  },
}));
