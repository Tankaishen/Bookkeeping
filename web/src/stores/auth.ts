import { create } from 'zustand';
import client from '../api/client';
import type { ApiResponse, AuthResponse, User } from '../types';

interface AuthState {
  user: User | null;
  isAuthenticated: boolean;
  login: (username: string, password: string) => Promise<void>;
  register: (username: string, email: string, password: string) => Promise<void>;
  logout: () => void;
  fetchProfile: () => Promise<void>;
}

export const useAuthStore = create<AuthState>((set) => ({
  user: null,
  isAuthenticated: !!localStorage.getItem('access_token'),

  login: async (username: string, password: string) => {
    const { data } = await client.post<ApiResponse<AuthResponse>>('/auth/login', {
      username,
      password,
    });
    const { user, tokens } = data.data;
    localStorage.setItem('access_token', tokens.access_token);
    localStorage.setItem('refresh_token', tokens.refresh_token);
    set({ user, isAuthenticated: true });
  },

  register: async (username: string, email: string, password: string) => {
    const { data } = await client.post<ApiResponse<AuthResponse>>('/auth/register', {
      username,
      email,
      password,
    });
    const { user, tokens } = data.data;
    localStorage.setItem('access_token', tokens.access_token);
    localStorage.setItem('refresh_token', tokens.refresh_token);
    set({ user, isAuthenticated: true });
  },

  logout: () => {
    localStorage.removeItem('access_token');
    localStorage.removeItem('refresh_token');
    set({ user: null, isAuthenticated: false });
  },

  fetchProfile: async () => {
    const { data } = await client.get<ApiResponse<User>>('/auth/me');
    set({ user: data.data, isAuthenticated: true });
  },
}));
