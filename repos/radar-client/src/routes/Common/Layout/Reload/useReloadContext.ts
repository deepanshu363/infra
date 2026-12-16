import { useContext } from 'react';
import { ReloadContext } from './ReloadContext';

/**
 * Returns the reload context for a page.
 *
 * See `ReloadContext`.
 */
export const useReloadContext = () => {
  const context = useContext(ReloadContext);
  if (!context) {
    throw new Error('Could not find a ReloadContext');
  }
  return context;
};
