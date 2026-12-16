import { DisabledSelectControl } from '../../../../Common/Form/DisabledSelectControl';

export const TargetProduct = () => (
  <DisabledSelectControl name="Target product" selector={state => state.product.name} />
);
