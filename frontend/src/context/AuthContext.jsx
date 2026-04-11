import { createContext, useContext, useMemo, useState } from 'react';

const STORAGE_KEY = 'notification-pipeline-auth';
const AuthContext = createContext(null);

function loadInitialState() {
  const raw = window.localStorage.getItem(STORAGE_KEY);
  if (!raw) {
    return {
      token: null,
      adminUserId: null,
      username: null,
      tenants: [],
      selectedTenantId: null,
    };
  }

  try {
    return JSON.parse(raw);
  } catch {
    return {
      token: null,
      adminUserId: null,
      username: null,
      tenants: [],
      selectedTenantId: null,
    };
  }
}

export function AuthProvider({ children }) {
  const [state, setState] = useState(loadInitialState);

  const value = useMemo(
    () => ({
      ...state,
      isAuthenticated: Boolean(state.token),
      login(payload) {
        const nextState = {
          token: payload.token,
          adminUserId: payload.adminUserId,
          username: payload.username,
          tenants: payload.tenants,
          selectedTenantId: payload.tenants[0]?.id ?? null,
        };
        window.localStorage.setItem(STORAGE_KEY, JSON.stringify(nextState));
        setState(nextState);
      },
      logout() {
        window.localStorage.removeItem(STORAGE_KEY);
        setState({
          token: null,
          adminUserId: null,
          username: null,
          tenants: [],
          selectedTenantId: null,
        });
      },
      selectTenant(tenantId) {
        const nextState = { ...state, selectedTenantId: Number(tenantId) };
        window.localStorage.setItem(STORAGE_KEY, JSON.stringify(nextState));
        setState(nextState);
      },
      refreshProfile(profile) {
        const nextState = {
          ...state,
          adminUserId: profile.adminUserId,
          username: profile.username,
          tenants: profile.tenants,
          selectedTenantId:
            profile.tenants.some((tenant) => tenant.id === state.selectedTenantId)
              ? state.selectedTenantId
              : profile.tenants[0]?.id ?? null,
        };
        window.localStorage.setItem(STORAGE_KEY, JSON.stringify(nextState));
        setState(nextState);
      },
    }),
    [state]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return context;
}
