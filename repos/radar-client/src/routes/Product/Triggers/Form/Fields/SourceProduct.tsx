import { stringSelector } from '../../../../../redux/helpers/selectors';
import { Product } from '../../../../../redux/slices/launchpad/types';
import { SET_TRIGGER_SOURCE_PRODUCT } from '../../../../../redux/slices/triggers';
import { SelectControl } from '../../../../Common/Form/SelectControl';

export const SourceProduct = () => (
  <SelectControl
    name="Source product"
    set={SET_TRIGGER_SOURCE_PRODUCT}
    groups={[{ selector: state => state.launchpad.products.filter(p => p.Active) }]}
    selector={state => stringSelector(state.triggers.trigger.SourceProductId)}
    label={(t: Product) => t.ProductLongName}
    value={(t: Product) => String(t.ProductID)}
    required
  />
);
