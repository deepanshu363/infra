import { createContext } from 'react';
import { MemoryTableContextValues } from './types';

/**
 * a custom React context that provides static configuration for the table.
 * Its id, selectors, fetch action, columns specifications and whether to display the help.
 */
export const MemoryTableContext = createContext<MemoryTableContextValues<any> | undefined>(
  undefined,
);
