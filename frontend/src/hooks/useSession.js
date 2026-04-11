import { useQuery } from '@tanstack/react-query';
import { useEffect } from 'react';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../lib/api';

export function useSession() {
  const auth = useAuth();

  const query = useQuery({
    queryKey: ['session'],
    queryFn: () => apiRequest('/api/auth/me', { token: auth.token }),
    enabled: Boolean(auth.token),
    staleTime: 60_000,
  });

  useEffect(() => {
    if (query.data) {
      auth.refreshProfile(query.data);
    }
  }, [auth, query.data]);

  return query;
}
