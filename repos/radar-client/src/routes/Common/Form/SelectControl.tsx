import { ActionCreatorWithPayload } from '@reduxjs/toolkit';
import { ChangeEventHandler, useCallback } from 'react';
import { ControlHelp, WithLabel } from './WithLabel';
import { Form } from 'react-bootstrap';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useFormContext } from './hooks/useFormContext';
import { WithOptgroup } from './WithOptgroup';

type Group<T> = {
  label?: string;
  values: T[];
};

type GroupSelector<T> = {
  label?: string;
  selector: (state: RootState) => T[];
};

export type SelectControlProps<T> = {
  mode?: 'New' | 'Select';
  loading?: (state: RootState) => boolean;
  name: string;
  help?: ControlHelp;
  label: (option: T) => string;
  value: (option: T) => string;
  groups: GroupSelector<T>[];
  selector: (state: RootState) => string;
  set: ActionCreatorWithPayload<string>;
  required?: boolean;
  disabled?: boolean | ((option: T) => boolean);
};

/**
 * Serialises a list of groups to a string, to use
 * in the comparator for the `useSelector()` hook
 *
 * @param groups The list of groups to serialise
 * @param value The function used to map one group value to a string
 * @returns The groups serialised by value
 */
export const valuesAsString = <T,>(groups: Group<T>[], value: (option: T) => string) =>
  groups
    .map(v => v.values)
    .flatMap(v => v.map(v => value(v)))
    .toString();

/**
 * A drop-down form control
 *
 * @param props The component props
 * @param props.mode The text to display when no value is selected
 * @param props.loading Redux selector to change `mode` to `'Loading'`
 * @param props.name A name to use as label
 * @param props.help A help message to display on hover
 * @param props.label The function to map the labels from objects returned by `selector` to `string`s
 * @param props.value The function to map the values from objects returned by `selector` to `string`s
 * @param props.groups A list of groups, each containing a label and a redux selector for the options
 * @param props.selector Redux state that returns the control value
 * @param props.set Redux action that updates the control value
 * @param props.required Whether this is a mandatory field. Defaults to `false`
 * @param props.disabled Whether this field is disabled. Either a boolean value to disable the entire
 *                       control, or a function that will be used to disable individual options.
 *                       Defaults to `false`
 */
export const SelectControl = <T,>({
  mode = 'Select',
  loading,
  name,
  help,
  label,
  value,
  groups,
  selector,
  set,
  required = false,
  disabled = false,
}: SelectControlProps<T>) => {
  const dispatch = useDispatch();
  const _loading = useAppSelector(loading || (() => false));
  const _options = useAppSelector(
    state => groups.map(group => ({ label: group.label, values: group.selector(state) })),
    (a, b) => valuesAsString(a, value) === valuesAsString(b, value),
  );
  const _selected = useAppSelector(selector);
  const onChange: ChangeEventHandler = useCallback(
    e => {
      dispatch(set((e.target as HTMLSelectElement).value));
    },
    [dispatch, set],
  );
  const { onKeyDown } = useFormContext();
  const id = name.replace(/\s/g, '_').toLowerCase();
  return (
    <WithLabel name={name} help={help}>
      <Form.Select
        id={id}
        onChange={onChange}
        onKeyDown={onKeyDown}
        value={_selected}
        required={required}
        disabled={typeof disabled === 'boolean' ? Boolean(disabled) : false}
      >
        {
          <option value="" key={-1} disabled={mode === 'Select'}>
            {_loading ? 'Loading' : mode} {name.toLowerCase()}
          </option>
        }
        {_options.map((group, index) => (
          <WithOptgroup label={group.label} key={index}>
            {group.values.map(option => (
              <option
                value={value(option)}
                key={value(option)}
                disabled={typeof disabled === 'function' ? disabled(option) : false}
              >
                {label(option)}
              </option>
            ))}
          </WithOptgroup>
        ))}
      </Form.Select>
    </WithLabel>
  );
};
