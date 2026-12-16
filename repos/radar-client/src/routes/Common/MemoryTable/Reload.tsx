import { useReload } from '../Layout/Reload/useReload';
import { useTableContext } from './hooks/useTableContext';

/**
 * Displays the reload button
 */
export const Reload = () => {
  const context = useTableContext();
  if (context.fetch) {
    useReload(context.id, context.fetch, context.selectors.fetching);
  }
  return null;
};
