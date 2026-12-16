import { ActionCreatorWithPayload } from '@reduxjs/toolkit';
import { ControlHelp, WithLabel } from './WithLabel';
import { Form } from 'react-bootstrap';
import { ChangeEventHandler, useCallback } from 'react';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useFormContext } from './hooks/useFormContext';

type NumberControlProps = {
  name: string;
  help?: ControlHelp;
  set: ActionCreatorWithPayload<number | undefined>;
  selector: (state: RootState) => number | undefined;
  placeholder?: string;
  min?: number;
  max?: number;
  step?: number;
  required?: boolean;
};

/**
 * A number form control
 *
 * @param props The component props
 * @param props.name A name to use as label
 * @param props.help A help message to display on hover
 * @param props.set Redux action that updates the control value
 * @param props.selector Redux state that returns the control value
 * @param props.placeholder The placeholder to  display when the control has no value
 * @param props.min The minimum allowed value. Defaults to `1`
 * @param props.max The maximum allowed value
 * @param props.step The increment step between 2 valid values. Defaults to `1`
 * @param props.required Whether this is a mandatory field. Defaults to `true`
 */
export const NumberControl = ({
  name,
  help,
  set,
  selector,
  placeholder,
  min = 1,
  max,
  step = 1,
  required = true,
}: NumberControlProps) => {
  const dispatch = useDispatch();
  const value = useAppSelector(selector);
  const onChange: ChangeEventHandler = useCallback(
    e => {
      const value = (e.target as HTMLInputElement).value;
      if (!value) {
        dispatch(set(undefined));
      } else {
        dispatch(set(Number(value)));
      }
    },
    [dispatch, set],
  );
  const { onKeyDown } = useFormContext();
  const id = name.replace(/\s/g, '_').toLowerCase();
  return (
    <WithLabel name={name} help={help}>
      <Form.Control
        id={id}
        type="number"
        onChange={onChange}
        onKeyDown={onKeyDown}
        value={value || ''}
        placeholder={placeholder}
        min={min}
        max={max}
        step={step}
        required={required}
      />
    </WithLabel>
  );
};
