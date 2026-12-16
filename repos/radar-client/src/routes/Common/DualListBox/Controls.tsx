import { ActionsProps } from '.';
import { ControlButton } from './ControlButton';
import { FaAngleDoubleLeft, FaAngleDoubleRight, FaAngleLeft, FaAngleRight } from 'react-icons/fa';
import { OptionsSelectors } from './Options';
import { ReduxPair } from '../../types';

export type SelectedProps = {
  available: ReduxPair<string[]>;
  active: ReduxPair<string[]>;
};

type ControlsProps = {
  actions: ActionsProps;
  options: OptionsSelectors;
  selected: SelectedProps;
};

export const Controls = ({ actions, options, selected }: ControlsProps) => (
  <div
    style={{
      display: 'flex',
      flexDirection: 'column',
      paddingLeft: 10,
      paddingRight: 10,
      paddingTop: 45,
    }}
  >
    <ControlButton action={actions.add} selector={options.available}>
      <FaAngleDoubleRight className="text-success" size={20} />
      <br />
      Add all
    </ControlButton>
    <ControlButton action={actions.add} selector={selected.available.selector}>
      <FaAngleRight className="text-success" size={20} />
      <br />
      Add
    </ControlButton>
    <ControlButton action={actions.remove} selector={selected.active.selector}>
      <FaAngleLeft className="text-danger" size={20} />
      <br />
      Remove
    </ControlButton>
    <ControlButton action={actions.remove} selector={options.active}>
      <FaAngleDoubleLeft className="text-danger" size={20} />
      <br />
      Remove all
    </ControlButton>
  </div>
);
