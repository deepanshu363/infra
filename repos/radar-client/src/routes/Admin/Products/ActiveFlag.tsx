import { BooleanValue } from '../../Common/BooleanValue';
import { IfAllowed, IfDisallowed } from '../../Auth/IfAllowed';
import { UPDATE_ACTIVE_FLAG_API } from '../../../redux/epics/products/updateActiveFlagEpic';
import { UpdateActiveFlag } from './UpdateActiveFlag';

type ActiveFlagProps = {
  active: boolean;
  productId: number;
};

export const ActiveFlag = ({ active, productId }: ActiveFlagProps) => (
  <>
    <IfAllowed api={UPDATE_ACTIVE_FLAG_API}>
      <UpdateActiveFlag productId={productId} />
    </IfAllowed>
    <IfDisallowed api={UPDATE_ACTIVE_FLAG_API}>
      <BooleanValue>{active}</BooleanValue>
    </IfDisallowed>
  </>
);
