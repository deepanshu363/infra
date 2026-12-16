import { FormEventHandler, KeyboardEventHandler } from 'react';

export type LabelWithValue<T> = {
  label: string;
  value: T;
};

export type FormContextValues = {
  setForm: React.Dispatch<React.SetStateAction<HTMLFormElement | undefined>>;
  requestSubmit: () => void;
  onKeyDown: KeyboardEventHandler<any>;
  onSubmit: FormEventHandler<HTMLFormElement>;
};
