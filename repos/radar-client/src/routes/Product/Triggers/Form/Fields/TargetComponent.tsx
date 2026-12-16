import { stringSelector } from '../../../../../redux/helpers/selectors';
import { Component } from '../../../../../redux/slices/launchpad/types';
import { SET_TRIGGER_TARGET_COMPONENT } from '../../../../../redux/slices/triggers';
import { SelectControl } from '../../../../Common/Form/SelectControl';

export const TargetComponent = () => (
  <SelectControl
    name="Target component"
    set={SET_TRIGGER_TARGET_COMPONENT}
    groups={[
      {
        selector: state =>
          state.launchpad.products
            .find(p => p.ProductID === state.product.id)
            ?.ComponentConfigs.filter(c => c.Active) ?? [],
      },
    ]}
    selector={state => stringSelector(state.triggers.trigger.TargetConfigId)}
    label={(t: Component) => t.LongName}
    value={(t: Component) => String(t.Id)}
    required
  />
);
