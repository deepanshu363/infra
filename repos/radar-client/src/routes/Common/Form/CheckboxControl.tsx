import { ActionCreatorWithPayload } from '@reduxjs/toolkit';
import { FormEvent, ReactNode, useCallback } from 'react';
import { RootState } from '../../../redux/store';
import { useDispatch, useSelector } from 'react-redux';
import { useFormContext } from './hooks/useFormContext';
import { WithHover } from '../../Utility/WithHover';

export type CheckboxOption = {
  label: string;
  set: ActionCreatorWithPayload<boolean>;
  selector: (state: RootState) => boolean;
  help?: ReactNode;
};

/**
 * A single checkbox that is part of a form control with multiple checkboxes
 * @param props The component props
 * @param props.label The value to displaynext to the checkbox
 * @param props.set Redux action that updates the control value
 * @param props.selector Redux state that returns the control value
 * @param props.help The help text, if any, to display below the control
 */
export const CheckboxControl = ({ label, set, selector, help }: CheckboxOption) => {
  const dispatch = useDispatch();
  const checked = useSelector(selector);
  const onChange = useCallback(
    (e: FormEvent<HTMLInputElement>) => {
      const checked = (e.target as HTMLInputElement).checked;
      dispatch(set(checked));
    },
    [dispatch, set],
  );
  const { onKeyDown } = useFormContext();
  const control = (
    <label>
      <input
        type="checkbox"
        onChange={onChange}
        onKeyDown={onKeyDown}
        checked={checked}
        style={{ margin: '8px 7px 5px 7px' }}
      />
      {label}
    </label>
  );
  if (help) {
    return (
      <WithHover style={{ top: 36, left: 0 }} trigger={control}>
        {help}
      </WithHover>
    );
  } else {
    return control;
  }
};
