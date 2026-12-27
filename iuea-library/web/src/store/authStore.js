import { create } from 'zustand';
import { persist } from 'zustand/middleware';
import api from '../services/api';
import { errorText } from '../lib/format';

const useAuthStore = create(
  persist(
    (set, get) => {
      const signIn = async (path, body, fallback) => {
        set({ isLoading: true, error: null });
        try {
          const { data } = await api.post(path, body);
          if (data.user.role !== 'admin') {
            set({ isLoading: false, error: 'This account is not an admin. Use the Usomi app to read.' });
            return false;
          }
          set({ token: data.token, user: data.user, isLoading: false });
          return true;
        } catch (err) {
          set({ isLoading: false, error: errorText(err, fallback) });
          return false;
        }
      };

      return {
        user: null,
        token: null,
        isLoading: false,
        error: null,
        login: (credentials) => signIn('/auth/login', credentials, 'We could not sign you in. Check your connection and try again.'),
        loginWithGoogle: (idToken) => signIn('/auth/google', { idToken }, 'Google sign-in did not work. Try your email instead.'),

        loadUser: async () => {
          if (!get().token) return;
          set({ error: null });
          try {
            const { data } = await api.get('/auth/me');
            set({ user: data.user ?? data });
          } catch (err) {
            // Only a refused token ends the session; a dropped connection must not sign anyone out.
            set(err.response?.status === 401 ? { token: null, user: null } : { error: 'offline' });
          }
        },

        logout: () => set({ token: null, user: null, error: null }),
      };
    },
    // Renaming this key would sign every admin out.
    { name: 'iuea_auth', partialize: (state) => ({ token: state.token }) }
  )
);

export default useAuthStore;
