import { AnyAction } from 'redux';
import { RootState } from '../../../../redux/store';
import { useEffect } from 'react';
import { useReloadContext } from './useReloadContext';

/**
 * Sets the reload action and selector for a page.
 *
 * @param action The action to dispatch when the reload button is clicked
 * @param fetching The redux selector that indicates in the fetch is in progress
 */
export const useReload = (
  name: string,
  action: AnyAction,
  fetching: (state: RootState) => boolean,
) => {
  const context = useReloadContext();
  useEffect(() => {
    context.setValues({ name, action, fetching });
    return () => {
      context.setValues(undefined);
    };
  }, []);
};
