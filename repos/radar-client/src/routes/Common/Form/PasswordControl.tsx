import { ActionCreatorWithPayload } from '@reduxjs/toolkit';
import { ControlHelp, WithLabel } from './WithLabel';
import { Form } from 'react-bootstrap';
import { ChangeEventHandler, useCallback } from 'react';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useFormContext } from './hooks/useFormContext';

export type PasswordControlProps = {
  name: string;
  help?: ControlHelp;
  set: ActionCreatorWithPayload<string>;
  selector: (state: RootState) => string;
};

/**
 * A text form control
 *
 * @param props The component props
 * @param props.name A name to use as label
 * @param props.help A help message to display on hover
 * @param props.set Redux action that updates the control value
 * @param props.selector Redux state that returns the control value
 */
export const PasswordControl = ({ name, help, set, selector }: PasswordControlProps) => {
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
        id={id}
        type="password"
        onChange={onChange}
        onKeyDown={onKeyDown}
        required
        value={value}
      />
    </WithLabel>
  );
};
