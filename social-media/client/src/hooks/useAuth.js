import { useEffect, useState } from 'react';
import { getData, mutate } from '../api/business.js';

export function useAuth() {
  const [state, setState] = useState({ user: null, loading: true, error: '' });

  useEffect(() => {
    let active = true;
    getData('auth/session').then(({ user }) => {
      if (active) setState({ user, loading: false, error: '' });
    }).catch(error => {
      if (active) setState({ user: null, loading: false, error: error.message });
    });
    return () => { active = false; };
  }, []);

  async function authenticate(mode, fields) {
    const { user } = await mutate('auth/' + mode, fields);
    setState({ user, loading: false, error: '' });
  }

  async function logout() {
    try {
      await mutate('auth/logout');
      setState({ user: null, loading: false, error: '' });
      return true;
    } catch (error) {
      setState(current => ({ ...current, error: error.message }));
      return false;
    }
  }

  return { ...state, authenticate, logout };
}
