import { ActionCreatorWithPayload } from '@reduxjs/toolkit';
import { ControlHelp, WithLabel } from './WithLabel';
import { Form } from 'react-bootstrap';
import { ChangeEventHandler, useCallback } from 'react';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useFormContext } from './hooks/useFormContext';

type RegexValidationProp = {
  // How to check
  pattern: string;
  // What to tell the user
  title: string;
};

export type TextControlProps = {
  autoFocus?: boolean;
  name: string;
  help?: ControlHelp;
  set: ActionCreatorWithPayload<string>;
  selector: (state: RootState) => string;
  regex?: RegexValidationProp;
  maxLength?: number;
  placeholder?: string;
  required?: boolean;
  rows?: number;
};

/**
 * A text form control
 *
 * @param props The component props
 * @param props.autoFocus Whether to auto-focus this form control
 * @param props.name A name to use as label
 * @param props.help A help message to display on hover
 * @param props.set Redux action that updates the control value
 * @param props.selector Redux state that returns the control value
 * @param props.regex Optional regex pattern and title to validate the text against
 * @param props.maxLength Optional maximum input length
 * @param props.placeholder The placeholder to  display when the control has no value
 * @param props.required Whether this is a mandatory field. Defaults to `true`
 * @param props.rows If provided, displays a `textarea` and sets the number of rows
 */
export const TextControl = ({
  autoFocus,
  name,
  help,
  set,
  selector,
  regex,
  maxLength,
  placeholder,
  required = true,
  rows,
}: TextControlProps) => {
  const dispatch = useDispatch();
  const value = useAppSelector(selector);
  const onChange: ChangeEventHandler = useCallback(
    e => {
      const value = (e.target as HTMLInputElement).value;
      dispatch(set(value));
    },
    [dispatch, set],
  );
  const { onKeyDown } = useFormContext();
  const id = name.replace(/\s/g, '_').toLowerCase();
  return (
    <WithLabel name={name} help={help}>
      <Form.Control
        autoFocus={autoFocus}
        as={rows ? 'textarea' : undefined}
        id={id}
        maxLength={maxLength}
        onChange={onChange}
        onKeyDown={onKeyDown}
        placeholder={placeholder}
        required={required}
        rows={rows}
        value={value}
        {...regex}
      />
    </WithLabel>
  );
};
