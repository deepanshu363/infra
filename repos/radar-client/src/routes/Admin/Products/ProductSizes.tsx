import { ServerSizeBadge } from '../Servers/ServerSizeBadge';
import { UPDATE_VM_SIZE_API } from '../../../redux/epics/products/updateVmSizeEpic';
import { UpdateProductSize } from './UpdateProductSize';
import { usePermission } from '../../../hooks/usePermissions';
import { VmSize } from '../../../redux/slices/launchpad/types';

type ProductSizesProps = {
  active: boolean;
  maxVmSize: VmSize;
  productId: number;
};

export const ProductSizes = ({ active, maxVmSize, productId }: ProductSizesProps) => {
  const isAllowed = usePermission(UPDATE_VM_SIZE_API);
  if (isAllowed && active) {
    return <UpdateProductSize productId={productId} />;
  } else {
    return <ServerSizeBadge size={maxVmSize} />;
  }
};
