import { ActionCreatorWithPayload } from '@reduxjs/toolkit';
import { ControlHelp, WithLabel } from './WithLabel';
import { Form } from 'react-bootstrap';
import { FormEvent, useCallback } from 'react';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useFormContext } from './hooks/useFormContext';

type BoolControlProps = {
  name: string;
  help?: ControlHelp;
  set: ActionCreatorWithPayload<boolean>;
  selector: (state: RootState) => boolean;
};

/**
 * A boolean form control, use radio buttons to pick `Yes` or `No`
 *
 * @param props The component props
 * @param props.name A name to use as label
 * @param props.help A help message to display on hover
 * @param props.set Redux action that updates the control value
 * @param props.selector Redux state that returns the control value
 */
export const BoolControl = ({ name, help, set, selector }: BoolControlProps) => {
  const dispatch = useDispatch();
  const value = useAppSelector(selector);
  const onChange = useCallback(
    (yes: boolean) => (e: FormEvent<HTMLInputElement>) => {
      const value = (e.target as HTMLInputElement).checked;
      dispatch(set(yes ? value : !value));
    },
    [dispatch, set],
  );
  const { onKeyDown } = useFormContext();
  const id = name.replace(/\s/g, '_').toLowerCase();
  return (
    <WithLabel name={name} help={help}>
      <div id={id} style={{ display: 'flex', justifyContent: 'flex-start' }}>
        <Form.Check
          type="radio"
          id={id + '_yes'}
          label="Yes"
          onChange={onChange(true)}
          onKeyDown={onKeyDown}
          checked={value}
          style={{ margin: 7 }}
        />
        <Form.Check
          type="radio"
          id={id + '_no'}
          label="No"
          onChange={onChange(false)}
          onKeyDown={onKeyDown}
          checked={!value}
          style={{ margin: 7 }}
        />
      </div>
    </WithLabel>
  );
};
