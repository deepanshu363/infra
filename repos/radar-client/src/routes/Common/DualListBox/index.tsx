import { Controls, SelectedProps } from './Controls';
import { Options, OptionsSelectors } from './Options';
import { PayloadActionCreator } from '@reduxjs/toolkit';
import { ReduxPair } from '../../types';

export type ActionsProps = {
  add: PayloadActionCreator<string[]>;
  remove: PayloadActionCreator<string[]>;
};

type DualListBoxProps = {
  actions: ActionsProps;
  disabled: boolean;
  filters: {
    available: ReduxPair<string>;
    active: ReduxPair<string>;
  };
  options: OptionsSelectors;
  selected: SelectedProps;
};

export const DualListBox = ({
  actions,
  disabled,
  filters,
  options,
  selected,
}: DualListBoxProps) => (
  <fieldset disabled={disabled} style={{ display: 'flex' }}>
    <Options
      name="available"
      filter={filters.available}
      options={options}
      select={selected.available}
    />
    <Controls actions={actions} options={options} selected={selected} />
    <Options name="active" filter={filters.active} options={options} select={selected.active} />
  </fieldset>
);
