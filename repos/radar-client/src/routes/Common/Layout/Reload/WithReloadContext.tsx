import { ReloadContext } from './ReloadContext';
import { ReloadValues } from './types';
import { useState } from 'react';
import { WithChildrenProps } from '../../../Utility/WithChildrenProps';

/**
 * Provides the reload context to its children.
 *
 * The reload context allows its children to specify which action
 * to dispatch to reload the page and how to select the fetching
 * state from redux. This allows individual pages to integrate
 * with the reload functionality in the `Page` component by
 * calling the `useReload` hook.
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 */
export const WithReloadContext = ({ children }: WithChildrenProps) => {
  const [values, setValues] = useState<ReloadValues | undefined>();
  return <ReloadContext.Provider value={{ values, setValues }}>{children}</ReloadContext.Provider>;
};
