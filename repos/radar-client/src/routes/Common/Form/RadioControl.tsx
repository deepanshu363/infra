import { ActionCreatorWithPayload } from '@reduxjs/toolkit';
import { ControlHelp, WithLabel } from './WithLabel';
import { Form } from 'react-bootstrap';
import { ChangeEventHandler, ReactNode, useCallback } from 'react';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useFormContext } from './hooks/useFormContext';
import { WithHover } from '../../Utility/WithHover';

export type LabelWithValue<T> = {
  label: string;
  value: T;
  help?: ReactNode;
};

export type RadioControlProps<T> = {
  name: string;
  help?: ControlHelp;
  set: ActionCreatorWithPayload<T>;
  selector: (state: RootState) => T;
  options: LabelWithValue<T>[];
  disabled?: boolean;
};

/**
 * A radio form control
 *
 * @param props The component props
 * @param props.name A name to use as label
 * @param props.help A help message to display on hover
 * @param props.set Redux action that updates the control value
 * @param props.selector Redux state that returns the control value
 * @param props.options A list of available options
 * @param props.disabled Whether the control is disabled
 */
export const RadioControl = <T extends string>({
  name,
  help,
  set,
  selector,
  options,
  disabled,
}: RadioControlProps<T>) => {
  const dispatch = useDispatch();
  const selected = useAppSelector(selector);
  const onChange: ChangeEventHandler = useCallback(
    e => {
      const value = (e.target as HTMLInputElement).value;
      dispatch(set(value as T));
    },
    [dispatch, set],
  );
  const { onKeyDown } = useFormContext();
  const id = name.replace(/\s/g, '_').toLowerCase();
  return (
    <WithLabel name={name} help={help}>
      {options.map(option => {
        const control = (
          <Form.Check
            type="radio"
            id={id + '_' + option.value}
            label={option.label}
            key={option.value}
            onChange={onChange}
            onKeyDown={onKeyDown}
            value={option.value}
            checked={selected === option.value}
            disabled={disabled}
            style={{ margin: 7 }}
            inline
          />
        );
        if (option.help) {
          return (
            <WithHover style={{ top: 32, left: 12 }} trigger={control}>
              {option.help}
            </WithHover>
          );
        } else {
          return control;
        }
      })}
    </WithLabel>
  );
};
