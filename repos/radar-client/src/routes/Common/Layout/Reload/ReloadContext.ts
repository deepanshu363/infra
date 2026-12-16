import { createContext } from 'react';
import { ReloadContextValues } from './types';

/**
 * Context for assigning the reload action and selector to a page
 */
export const ReloadContext = createContext<ReloadContextValues | undefined>(undefined);
