import { useContext } from 'react';
import { FormContext } from '../FormContext';

/**
 * Provides additional functionality for the form.
 *
 * See also `FormContext`.
 */
export const useFormContext = () => {
  const context = useContext(FormContext);
  if (!context) {
    throw new Error('Could not find a FormContext');
  }
  return context;
};
