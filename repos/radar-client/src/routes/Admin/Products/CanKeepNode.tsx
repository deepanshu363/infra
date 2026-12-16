import { BooleanValue } from '../../Common/BooleanValue';
import { UPDATE_CAN_KEEP_API } from '../../../redux/epics/products/updateCanKeepEpic';
import { UpdateCanKeepNode } from './UpdateCanKeepNode';
import { usePermission } from '../../../hooks/usePermissions';

type CanKeepNodesProps = {
  active: boolean;
  canKeepNodes: boolean;
  productId: number;
};

export const CanKeepNode = ({ active, canKeepNodes, productId }: CanKeepNodesProps) => {
  const isAllowed = usePermission(UPDATE_CAN_KEEP_API);
  if (isAllowed && active) {
    return <UpdateCanKeepNode productId={productId} />;
  } else {
    return <BooleanValue>{canKeepNodes}</BooleanValue>;
  }
};
