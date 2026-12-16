import { FormContext } from './FormContext';
import { FormContextValues } from './types';
import { FormEventHandler, ReactNode, useState } from 'react';

type WithFormContextProps = {
  children: ReactNode;
  onSubmit: FormEventHandler<HTMLFormElement>;
};

export const WithFormContext = ({ children, onSubmit }: WithFormContextProps) => {
  const [form, setForm] = useState<HTMLFormElement | undefined>(undefined);
  const context: FormContextValues = {
    setForm,
    onSubmit,
    requestSubmit: () => {
      if (form !== undefined) {
        form.requestSubmit();
      }
    },
    onKeyDown: event => {
      if (!event.shiftKey && event.key === 'Enter' && form !== undefined) {
        form.requestSubmit();
      }
    },
  };
  return <FormContext.Provider value={context}>{children}</FormContext.Provider>;
};
