import { Component } from '../../../../../redux/slices/launchpad/types';
import { SelectControl } from '../../../../Common/Form/SelectControl';
import { SET_TRIGGER_SOURCE_COMPONENT } from '../../../../../redux/slices/triggers';
import { sourceProductSelector } from '../../../../../redux/slices/triggers/helpers';
import { stringSelector } from '../../../../../redux/helpers/selectors';

export const SourceComponent = () => (
  <SelectControl
    name="Source component"
    set={SET_TRIGGER_SOURCE_COMPONENT}
    groups={[
      {
        selector: state =>
          sourceProductSelector(state)?.ComponentConfigs.filter(c => c.Active) ?? [],
      },
    ]}
    selector={state => stringSelector(state.triggers.trigger.SourceConfigId)}
    label={(t: Component) => t.LongName}
    value={(t: Component) => String(t.Id)}
    required
  />
);
