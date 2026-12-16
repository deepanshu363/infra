import { useContext } from 'react';
import { MemoryTableContext } from '../MemoryTableContext';

/**
 * Provides the Any static configuration for the table,
 * such as its id, selectors and columns specifications.
 *
 * See also `MemoryTableContextValues`.
 */
export const useTableContext = () => {
  const context = useContext(MemoryTableContext);
  if (!context) {
    throw new Error('Could not find a MemoryTableContext');
  }
  return context;
};
