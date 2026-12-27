import { useSyncExternalStore } from 'react';

export function usePersonalization(advertising) {
  return useSyncExternalStore(advertising.subscribePersonalization, advertising.getPersonalization);
}
