import { createContext } from 'react';
import { FormContextValues } from './types';

/**
 * a custom React context that provides additional functionality for the form.
 */
export const FormContext = createContext<FormContextValues | undefined>(undefined);
