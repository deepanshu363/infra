import { ActionCreatorWithPayload } from '@reduxjs/toolkit';
import { Form } from 'react-bootstrap';
import { FormEvent } from 'react';
import { RootState } from '../../../redux/store';
import { SET_PAGE_NUMBER } from '../../../redux/slices/tables';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export type SelectItemProps<T> = {
  id: string;
  set: ActionCreatorWithPayload<string>;
  selector: (state: RootState) => string;
  values: (state: RootState) => T[];
  label: (option: T) => string;
};

export const SelectItem = <T,>({ id, set, selector, values, label }: SelectItemProps<T>) => {
  const dispatch = useDispatch();
  const onChange = (e: FormEvent<HTMLSelectElement>) => {
    dispatch(SET_PAGE_NUMBER({ id, payload: 0 }));
    dispatch(set((e.target as HTMLSelectElement).value));
  };
  const _values = useAppSelector(values);
  const selected = useAppSelector(selector);
  return (
    <Form.Select
      onChange={onChange}
      value={selected}
      style={{
        marginTop: -7,
        overflow: 'hidden',
        textOverflow: 'ellipsis',
      }}
    >
      {_values.map((option, index) => (
        <option value={index} key={index}>
          {index + 1}. {label(option)}
        </option>
      ))}
    </Form.Select>
  );
};
